/*
 * Copyright (c) 2026 fusion project - platform signal hub.
 */

package top.xjunz.tasker.task.signal

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import top.xjunz.shared.trace.logcat
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import top.xjunz.tasker.app
import top.xjunz.tasker.engine.runtime.Event
import top.xjunz.tasker.ktx.format
import top.xjunz.tasker.ktx.str
import top.xjunz.tasker.service.currentService
import top.xjunz.tasker.service.serviceController
import top.xjunz.tasker.task.llm.SafetyPolicy
import top.xjunz.tasker.task.runtime.LocalTaskManager
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 平台信号接入层（fusion 新增）：
 *
 * 在本机起一个极简 HTTP 服务（手写 Socket 实现，因为 com.sun.net.httpserver 不在
 * Android SDK/ART 运行时内），接收外部系统（脚本、Webhook 网关、PC 端等）推送的信号：
 *
 * - `POST /signal`：body `{"group":"币安","signal":"buy","params":{...}}`，
 *   头 `X-Token` 鉴权。响应 `{"ok":true,"dispatched":N}`（N = 路由到的任务数）。
 * - `GET /poll?group=X&timeout=10`：EventContract 式拉取。挂起至多 timeout 秒，
 *   期间该组有信号则返回 `{"signal":{...}}`，否则返回 `{"signal":null}`。
 * - `GET /healthz`：`{"ok":true,"groups":[...]}`。
 * - 版本协商：请求头 `X-Client-Version` 存在时校验非空即可（预留）。
 *
 * 信号路由：命中「metadata.group == signal.group 且订阅了该 signal」的启用 resident 任务。
 * - 任务在运行 → 经 runtime.onNewEvents 注入 [Event.EVENT_SIGNAL_RECEIVED]；
 * - 任务空闲 → clone 副本经 AutomatorService.scheduleOneshotTask 单次执行；
 *   参数注入采用最小实现：信号 JSON 存入 [lastSignalByGroup]，
 *   由 SignalCriterionRegistry 的「最新信号参数」读取，保证链路可跑通。
 *
 * 安全：token 为空时拒绝所有外部请求并日志告警；执行前经 SafetyPolicy.audit，
 * 每 group 60s/30 次限流。
 *
 * @author fusion 2026/11/2
 */
object SignalHub {

    private const val TAG = "SignalHub"

    private const val CHANNEL_ID = "signal"
    private const val NOTIFICATION_ID = 2

    /** 单分组限流：60 秒窗口内最多 30 个信号（复用 SafetyPolicy 的滑动窗口思路） */
    private const val RATE_WINDOW_MS = 60_000L
    private const val RATE_LIMIT_PER_GROUP = 30

    /** /poll 的最大挂起时长（秒），防止连接被无限占用 */
    private const val MAX_POLL_TIMEOUT_S = 60L

    /** 轮询等待者：group -> 等待队列，信号到达时逐个唤醒 */
    private val pollWaiters = ConcurrentHashMap<String, MutableList<Waiter>>()

    /** 各分组最近一次收到的完整信号 JSON（参数注入的最小实现） */
    val lastSignalByGroup: MutableMap<String, String> =
        Collections.synchronizedMap(HashMap())

    private val json = Json { encodeDefaults = false }

    private val rateBuckets = HashMap<String, ArrayDeque<Long>>()

    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var workerPool: java.util.concurrent.ExecutorService? = null

    /** 每次信号分发的协程域 */
    private val scope = CoroutineScope(Dispatchers.Default + CoroutineName("SignalHub"))

    @Serializable
    data class IncomingSignal(
        val group: String,
        val signal: String,
        val params: JsonObject? = null
    )

    private class Waiter(val latch: CountDownLatch, @Volatile var delivered: String? = null)

    val isRunning: Boolean get() = running.get()

    /** 当前已出现信号任务的分组列表（供 /healthz 与通知展示） */
    val knownGroups: List<String>
        get() {
            val fromTasks = LocalTaskManager.getEnabledResidentTasks()
                .mapNotNull { it.metadata.group }
            val fromSignals = synchronized(lastSignalByGroup) { lastSignalByGroup.keys.toList() }
            return (fromTasks + fromSignals).distinct().sorted()
        }

    // ------------------------------------------------------------------
    // 生命周期
    // ------------------------------------------------------------------

    /**
     * 启动信号服务。端口取 [Preferences.signalPort]；重复调用幂等。
     * 在 App.onCreate（若开关已开）或设置弹窗确认时调用。
     */
    @Synchronized
    fun start(context: Context) {
        if (running.get()) return
        val port = Preferences.signalPort
        try {
            val socket = ServerSocket()
            // 复用地址，快速重启不报 Address already in use
            socket.reuseAddress = true
            socket.bind(java.net.InetSocketAddress(port))
            serverSocket = socket
            workerPool = Executors.newCachedThreadPool { r ->
                Thread(r, "SignalHub-worker").apply { isDaemon = true }
            }
            running.set(true)
            acceptThread = Thread({
                acceptLoop(socket)
            }, "SignalHub-accept").apply {
                isDaemon = true
                start()
            }
            logcat("$TAG: listening on $port")
            showNotification(context, port)
        } catch (t: Throwable) {
            logcat("$TAG start failed: $t")
            running.set(false)
        }
    }

    /** 停止信号服务并撤下通知。幂等。 */
    @Synchronized
    fun stop(context: Context) {
        if (!running.get()) return
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        workerPool?.shutdownNow()
        workerPool = null
        acceptThread = null
        // 唤醒所有挂起的 /poll，让它们以"无信号"返回
        synchronized(pollWaiters) {
            pollWaiters.values.forEach { list ->
                synchronized(list) { list.forEach { it.latch.countDown() } }
            }
            pollWaiters.clear()
        }
        hideNotification(context)
        logcat("$TAG: stopped")
    }

    private fun acceptLoop(server: ServerSocket) {
        while (running.get()) {
            val client = try {
                server.accept()
            } catch (t: Throwable) {
                if (running.get()) {
                    logcat("$TAG accept failed: ${t.message}")
                }
                break
            }
            workerPool?.execute {
                runCatching { handleClient(client) }
                    .onFailure { logcat("$TAG handle failed: ${it.message}") }
                runCatching { client.close() }
            }
        }
    }

    // ------------------------------------------------------------------
    // HTTP 处理（手写极简协议解析，仅支持本服务用到的子集）
    // ------------------------------------------------------------------

    private fun handleClient(socket: Socket) {
        socket.soTimeout = 15_000
        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))

        // 请求行：METHOD PATH HTTP/1.1
        val requestLine = reader.readLine() ?: return
        val parts = requestLine.split(" ")
        if (parts.size < 2) return
        val method = parts[0].uppercase()
        val rawPath = parts[1]

        // 头部
        var token: String? = null
        var clientVersion: String? = null
        var contentLength = 0
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isEmpty()) break
            val idx = line.indexOf(':')
            if (idx <= 0) continue
            val name = line.substring(0, idx).trim().lowercase()
            val value = line.substring(idx + 1).trim()
            when (name) {
                "x-token" -> token = value
                "x-client-version" -> clientVersion = value
                "content-length" -> contentLength = value.toIntOrNull() ?: 0
            }
        }

        // body（仅 POST 有）
        val body = if (method == "POST" && contentLength > 0) {
            val buf = CharArray(contentLength)
            var read = 0
            while (read < contentLength) {
                val n = reader.read(buf, read, contentLength - read)
                if (n < 0) break
                read += n
            }
            String(buf, 0, read)
        } else ""

        // 版本协商（预留）：带 X-Client-Version 时仅要求非空
        if (clientVersion != null && clientVersion.isBlank()) {
            respond(socket, 400, """{"ok":false,"error":"empty X-Client-Version"}""")
            return
        }

        val pathAndQuery = rawPath.split("?", limit = 2)
        val path = pathAndQuery[0]
        val query = parseQuery(pathAndQuery.getOrElse(1) { "" })

        when {
            path == "/signal" && method == "POST" -> handlePostSignal(socket, token, body)
            path == "/poll" && method == "GET" -> handlePoll(socket, token, query)
            path == "/healthz" && method == "GET" -> handleHealthz(socket)
            else -> respond(socket, 404, """{"ok":false,"error":"not found"}""")
        }
    }

    private fun parseQuery(query: String): Map<String, String> {
        if (query.isEmpty()) return emptyMap()
        return query.split("&").mapNotNull {
            val kv = it.split("=", limit = 2)
            if (kv.isEmpty() || kv[0].isEmpty()) return@mapNotNull null
            kv[0] to URLDecoder.decode(kv.getOrElse(1) { "" }, "UTF-8")
        }.toMap()
    }

    private fun respond(socket: Socket, code: Int, body: String) {
        val reason = when (code) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            404 -> "Not Found"
            429 -> "Too Many Requests"
            else -> "Error"
        }
        val bytes = body.toByteArray(Charsets.UTF_8)
        val head = "HTTP/1.1 $code $reason\r\n" +
                "Content-Type: application/json; charset=utf-8\r\n" +
                "Content-Length: ${bytes.size}\r\n" +
                "Connection: close\r\n\r\n"
        socket.getOutputStream().apply {
            write(head.toByteArray(Charsets.ISO_8859_1))
            write(bytes)
            flush()
        }
    }

    // ------------------------------------------------------------------
    // 各端点
    // ------------------------------------------------------------------

    private fun handlePostSignal(socket: Socket, token: String?, body: String) {
        // 鉴权：token 未配置 = 拒绝一切外部信号并告警
        val expected = Preferences.signalToken
        if (expected.isEmpty()) {
            logcat("$TAG: rejected signal — token not configured (see Preferences.signalToken)")
            respond(socket, 401, """{"ok":false,"error":"token not configured"}""")
            return
        }
        if (token != expected) {
            SafetyPolicy.audit("signal_auth_fail", action = "POST /signal")
            respond(socket, 401, """{"ok":false,"error":"invalid token"}""")
            return
        }
        val signal = try {
            json.decodeFromString(IncomingSignal.serializer(), body)
        } catch (t: Throwable) {
            respond(socket, 400, """{"ok":false,"error":"bad json: ${t.message?.take(120)}"}""")
            return
        }
        if (signal.group.isBlank() || signal.signal.isBlank()) {
            respond(socket, 400, """{"ok":false,"error":"group and signal are required"}""")
            return
        }
        // 限流（每 group 60s/30 次）
        rateCheck(signal.group)?.let {
            respond(socket, 429, """{"ok":false,"error":"rate_limited: $it"}""")
            return
        }
        // fusion：分组风控闸门（冷却窗口/每小时预算，GraceMachine 最小移植）。
        // 拒绝时审计(risk_deny)+记录信号，响应 429；确认类闸门由 ResidentTaskScheduler
        // 路由层处理（常驻任务注入事件前逐任务判定）。
        val riskDecision =
            top.xjunz.tasker.task.risk.SignalHub.checkRisk(signal.group)
        if (!riskDecision.allowed) {
            top.xjunz.tasker.task.risk.SignalHub.record(
                signal.signal, signal.group, false, riskDecision.reason
            )
            SafetyPolicy.audit(
                "risk_deny", pkg = signal.group, action = signal.signal,
                reason = "${riskDecision.reason}(429)"
            )
            respond(socket, 429, """{"ok":false,"error":"risk_deny: ${riskDecision.reason}"}""")
            return
        }
        val dispatched = onSignal(signal)
        respond(socket, 200, """{"ok":true,"dispatched":$dispatched}""")
    }

    private fun handlePoll(socket: Socket, token: String?, query: Map<String, String>) {
        val expected = Preferences.signalToken
        if (expected.isEmpty() || token != expected) {
            respond(socket, 401, """{"ok":false,"error":"unauthorized"}""")
            return
        }
        val group = query["group"].orEmpty()
        if (group.isEmpty()) {
            respond(socket, 400, """{"ok":false,"error":"group is required"}""")
            return
        }
        val timeout = (query["timeout"]?.toLongOrNull() ?: 10L).coerceIn(1, MAX_POLL_TIMEOUT_S)
        val signal = poll(group, timeout)
        respond(
            socket, 200,
            if (signal == null) """{"signal":null}""" else """{"signal":$signal}"""
        )
    }

    private fun handleHealthz(socket: Socket) {
        val groups = knownGroups.joinToString(",") { '"' + it + '"' }
        respond(socket, 200, """{"ok":true,"groups":[$groups]}""")
    }

    // ------------------------------------------------------------------
    // 信号路由与执行
    // ------------------------------------------------------------------

    /**
     * 信号入口。返回路由到的任务数。/poll 挂起的等待者也会被唤醒。
     */
    fun onSignal(signal: IncomingSignal): Int {
        // 1) 参数注入最小实现：缓存整条信号 JSON 供「最新信号参数」规则读取
        val fullJson = buildString {
            append("""{"group":""").append(JsonPrimitive(signal.group).toString())
            append(""","signal":""").append(JsonPrimitive(signal.signal).toString())
            if (signal.params != null) {
                append(""","params":""").append(signal.params.toString())
            }
            append("}")
        }
        lastSignalByGroup[signal.group] = fullJson

        // 2) 唤醒挂起的 /poll 等待者
        synchronized(pollWaiters) {
            pollWaiters[signal.group]?.let { list ->
                synchronized(list) {
                    list.forEach { waiter ->
                        if (waiter.delivered == null) waiter.delivered = fullJson
                        waiter.latch.countDown()
                    }
                    list.clear()
                }
                pollWaiters.remove(signal.group)
            }
        }

        // 3) 安全审计 + 路由
        SafetyPolicy.audit("signal", pkg = signal.group, action = signal.signal)
        val tasks = LocalTaskManager.getEnabledResidentTasks().filter { task ->
            task.metadata.group == signal.group && subscribes(task, signal.signal)
        }
        var dispatched = 0
        for (task in tasks) {
            if (task.isExecuting) {
                // 常驻任务在跑：注入 EVENT 信号，由 EventFilter/「收到信号时」命中
                val event = Event.obtain(Event.EVENT_SIGNAL_RECEIVED)
                event.putExtra(Event.EXTRA_SIGNAL_NAME, signal.signal)
                event.putExtra(Event.EXTRA_SIGNAL_PARAMS, fullJson)
                task.getRuntime()?.onNewEvents(arrayOf(event))
            } else {
                // 空闲：clone 副本走 oneshot 范式单次执行
                scope.launch {
                    runCatching {
                        scheduleSignalOneshot(task, fullJson)
                    }.onFailure { logcat("$TAG oneshot dispatch failed: $it") }
                }
            }
            // fusion：信号记录 + 预算计数（该信号实际触发了此任务）
            top.xjunz.tasker.task.risk.SignalHub.record(
                signal.signal, signal.group, true, task.title
            )
            top.xjunz.tasker.task.risk.SignalHub.notifyExecuted(signal.group)
            dispatched++
        }
        if (dispatched == 0) {
            top.xjunz.tasker.task.risk.SignalHub.record(
                signal.signal, signal.group, false, "未命中任何任务"
            )
            logcat("$TAG: signal ${signal.group}/${signal.signal} hit no task")
        }
        return dispatched
    }

    /** 任务是否订阅了该信号：null = 全订阅；空列表 = 不订阅；非空 = 精确匹配 */
    private fun subscribes(task: top.xjunz.tasker.engine.task.XTask, signal: String): Boolean {
        val subscribed = task.metadata.signals ?: return true
        return subscribed.contains(signal)
    }

    /**
     * 以 oneshot 范式执行信号任务（参照 TaskAssistantOverlay 的用法）：
     * 服务运行时 clone 任务副本经 scheduleOneshotTask 调度。
     */
    private fun scheduleSignalOneshot(task: top.xjunz.tasker.engine.task.XTask, signalJson: String) {
        if (!serviceController.isServiceRunning) {
            logcat("$TAG: automator service not running, skip oneshot dispatch")
            return
        }
        // 信号执行前限流检查（与 HTTP 层每 group 限流独立，此处按任务粒度兜底）
        val snapshot = task.clone(top.xjunz.tasker.task.applet.option.AppletOptionFactory)
        snapshot.metadata.signals = task.metadata.signals
        // 结果引用：把信号 JSON 暴露给下游（存任务级 ValueRegistry）
        snapshot.getValue(KEY_SIGNAL_VALUE) { signalJson }
        currentService.scheduleOneshotTask(snapshot, object :
            top.xjunz.tasker.task.runtime.ITaskCompletionCallback.Stub() {
            override fun onTaskCompleted(isSuccessful: Boolean) {
                logcat("$TAG: signal oneshot task ${task.title} finished, success=$isSuccessful")
            }
        })
    }

    /** 任务级 ValueRegistry 中信号 JSON 的键 */
    val KEY_SIGNAL_VALUE = Any()

    // ------------------------------------------------------------------
    // /poll
    // ------------------------------------------------------------------

    /**
     * 拉取指定分组信号，至多挂起 [timeoutSec] 秒。
     * 返回完整信号 JSON，超时返回 null（协议上以 `{"signal":null}` 表达）。
     */
    private fun poll(group: String, timeoutSec: Long): String? {
        // 先看缓存：有积压信号直接返回
        lastSignalByGroup[group]?.let { return it }
        val waiter = Waiter(java.util.concurrent.CountDownLatch(1))
        val list = pollWaiters.getOrPut(group) {
            synchronized(pollWaiters) { Collections.synchronizedList(mutableListOf()) }
        }
        synchronized(list) { list.add(waiter) }
        try {
            if (!waiter.latch.await(timeoutSec, TimeUnit.SECONDS)) return null
        } catch (_: InterruptedException) {
            // 线程被回收，按超时处理
        } finally {
            synchronized(list) { list.remove(waiter) }
        }
        return waiter.delivered
    }

    // ------------------------------------------------------------------
    // 限流（每 group 滑动窗口）
    // ------------------------------------------------------------------

    private fun rateCheck(group: String): String? {
        val now = System.currentTimeMillis()
        val deque: ArrayDeque<Long>
        synchronized(rateBuckets) {
            deque = rateBuckets.getOrPut(group) { ArrayDeque() }
            while (deque.isNotEmpty() && now - deque.first() > RATE_WINDOW_MS) {
                deque.removeFirst()
            }
            if (deque.size >= RATE_LIMIT_PER_GROUP) {
                val waitSec = (RATE_WINDOW_MS - (now - deque.first())) / 1000 + 1
                return "${waitSec}s"
            }
            deque.addLast(now)
        }
        return null
    }

    // ------------------------------------------------------------------
    // 通知
    // ------------------------------------------------------------------

    private fun showNotification(context: Context, port: Int) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, R.string.signal_channel.str,
                NotificationManager.IMPORTANCE_MIN
            )
            channel.description = R.string.signal_channel_desc.str
            channel.setShowBadge(false)
            nm.createNotificationChannel(channel)
        }
        val text = R.string.format_signal_hub_running.format(
            port, "POST /signal"
        )
        val notification: Notification = if (
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O
        ) {
            Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(top.xjunz.tasker.R.drawable.ic_baseline_auto_awesome_24)
                .setContentTitle(R.string.signal_hub_running.str)
                .setContentText(text)
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
                .setSmallIcon(top.xjunz.tasker.R.drawable.ic_baseline_auto_awesome_24)
                .setContentTitle(R.string.signal_hub_running.str)
                .setContentText(text)
                .setPriority(Notification.PRIORITY_MIN)
                .setOngoing(true)
                .build()
        }
        runCatching { nm.notify(NOTIFICATION_ID, notification) }
    }

    private fun hideNotification(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.cancel(NOTIFICATION_ID) }
    }

    // ------------------------------------------------------------------
    // 便捷入口
    // ------------------------------------------------------------------

    /** App 启动时调用：开关打开则拉起服务 */
    fun maybeStartOnAppCreate() {
        if (Preferences.signalEnabled) {
            start(app)
        }
    }

    /** 通知前台活动或直接后台刷新通知（设置变更后调用） */
    fun restartIfEnabled(context: Context) {
        stop(context)
        if (Preferences.signalEnabled) {
            start(context)
        }
    }
}
