/*
 * Copyright (c) 2026 fusion project - platform signal hub.
 */

package top.xjunz.tasker.task.signal

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import top.xjunz.shared.trace.logcat
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import top.xjunz.tasker.app
import top.xjunz.tasker.core.AppConfig
import top.xjunz.tasker.engine.runtime.Event
import top.xjunz.tasker.ktx.format
import top.xjunz.tasker.ktx.str
import top.xjunz.tasker.service.currentService
import top.xjunz.tasker.service.serviceController
import top.xjunz.tasker.service.A11yAutomatorService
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

    private const val TAG = "SignalIngress"

    private const val CHANNEL_ID = "signal"
    private const val NOTIFICATION_ID = 2

    /** 单分组限流：60 秒窗口内最多 30 个信号（复用 SafetyPolicy 的滑动窗口思路） */
    private const val RATE_WINDOW_MS = AppConfig.Signal.RATE_WINDOW_MS
    private const val RATE_LIMIT_PER_GROUP = AppConfig.Signal.RATE_LIMIT_PER_GROUP

    /** /poll 的最大挂起时长（秒），防止连接被无限占用 */
    private const val MAX_POLL_TIMEOUT_S = AppConfig.Signal.MAX_POLL_TIMEOUT_SECONDS

    /** 轮询等待者：group -> 等待队列，信号到达时逐个唤醒 */
    private val pollWaiters = ConcurrentHashMap<String, MutableList<Waiter>>()

    /** 各分组最近一次收到的完整信号 JSON（参数注入的最小实现，供「最新信号参数」判定读取） */
    val lastSignalByGroup: MutableMap<String, String> =
        Collections.synchronizedMap(HashMap())

    /**
     * /poll 的待消费信号队列：group -> FIFO。
     * 与 [lastSignalByGroup] 分离：后者是「最近信号」的只读快照，前者是**消费式**投递。
     *
     * 审计 P0-4 修复时曾误用 `ConcurrentHashMap<String, String>`（每组单值覆盖写），
     * 结果从「重复投递」变成了「静默丢单」——两次 POST 之间只要没有 /poll 取走，
     * 前一条就永久消失（审计 N3）。交易场景下漏单与重复下单同样致命，故改为有界 FIFO。
     *
     * 实现已抽到 [PendingSignalQueue]（纯 Kotlin，可在 JVM 单测里跑）。
     */
    private val pendingSignals = PendingSignalQueue(MAX_PENDING_PER_GROUP)

    private const val MAX_PENDING_PER_GROUP = AppConfig.Signal.MAX_PENDING_PER_GROUP

    /**
     * 幂等去重表（审计 P0-5）：外部系统网络重试同一条 POST 时，不拦就是重复下单。
     * 实现已抽到 [IdempotencyCache]（纯 Kotlin，可在 JVM 单测里跑）。
     */
    private val idempotency = IdempotencyCache(IDEMPOTENCY_TTL_MS)

    private const val IDEMPOTENCY_TTL_MS = AppConfig.Signal.IDEMPOTENCY_TTL_MS

    private val json = Json { encodeDefaults = false }

    private val rateBuckets = HashMap<String, ArrayDeque<Long>>()

    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var workerPool: java.util.concurrent.ExecutorService? = null

    @Serializable
    data class IncomingSignal(
        val group: String,
        val signal: String,
        val params: JsonObject? = null,
        /**
         * 幂等键（审计 P0-5）。外部系统重试同一笔信号时必须携带相同的 id，
         * 服务端在 TTL 窗口内去重。缺省为 null 表示不参与去重（兼容旧客户端）。
         */
        val signal_id: String? = null
    )

    private class Waiter(val latch: CountDownLatch, @Volatile var delivered: String? = null)

    val isRunning: Boolean get() = running.get()

    /** D24：首次读取时从磁盘恢复最近信号；之后只写内存并异步落盘。 */
    private val stateLoaded = AtomicBoolean(false)

    private fun ensureStateLoaded() {
        if (!stateLoaded.compareAndSet(false, true)) return
        runCatching { lastSignalByGroup.putAll(SignalStateStore.load()) }
    }

    private fun persistLastSignals() {
        runCatching {
            val snapshot = synchronized(lastSignalByGroup) { HashMap(lastSignalByGroup) }
            SignalStateStore.save(snapshot)
        }
    }

    /** D12：平台页与 /healthz 共用同一份进程内计数。 */
    fun metricsSnapshot(): SignalMetrics.Snapshot = SignalMetrics.snapshot()

    /** 当前已出现信号任务的分组列表（供 /healthz 与通知展示） */
    val knownGroups: List<String>
        get() {
            ensureStateLoaded()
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
        ensureStateLoaded()
        val port = Preferences.signalPort
        try {
            val socket = ServerSocket()
            // 复用地址，快速重启不报 Address already in use
            socket.reuseAddress = true
            // D07：只绑定回环，局域网/热点内其他设备无法直连；
            // 需要跨设备时走 `adb reverse tcp:<port> tcp:<port>`。
            socket.bind(
                java.net.InetSocketAddress(
                    java.net.InetAddress.getLoopbackAddress(), port
                )
            )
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
        var contentLength: String? = null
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
                "content-length" -> contentLength = value
            }
        }

        // D06：先按声明的 Content-Length 做边界判定，再决定是否分配/读取 body。
        val bodyCheck = SignalHttp.checkContentLength(
            contentLength, AppConfig.Signal.MAX_BODY_BYTES
        )
        if (bodyCheck != SignalHttp.BodyCheck.OK) {
            val (code, error) = SignalHttp.responseFor(bodyCheck)
            respond(socket, code, error)
            return
        }
        val declaredLength = contentLength?.toIntOrNull() ?: 0

        // body（仅 POST 有）；声明值已保证 ≤64KB，分配有界。
        val body = if (method == "POST" && declaredLength > 0) {
            val buf = CharArray(declaredLength)
            var read = 0
            while (read < declaredLength) {
                val n = reader.read(buf, read, declaredLength - read)
                if (n < 0) break
                read += n
            }
            String(buf, 0, read)
        } else ""
        if (method == "POST") {
            val actualCheck = SignalHttp.checkBodyBytes(body, AppConfig.Signal.MAX_BODY_BYTES)
            if (actualCheck != SignalHttp.BodyCheck.OK) {
                val (code, error) = SignalHttp.responseFor(actualCheck)
                respond(socket, code, error)
                return
            }
        }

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
            path == "/healthz" && method == "GET" -> handleHealthz(socket, token)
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
            413 -> "Payload Too Large"
            429 -> "Too Many Requests"
            503 -> "Service Unavailable"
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
        // 幂等去重（审计 P0-5）：同一 signal_id 在 TTL 窗口内只受理一次。
        // 外部系统的网络重试会重复 POST，不拦就是重复下单。
        if (!signal.signal_id.isNullOrBlank() && isDuplicate(signal.signal_id)) {
            SignalMetrics.onDuplicate()
            logcat("$TAG: duplicate signal_id=${signal.signal_id}, ignored")
            SafetyPolicy.audit("signal_duplicate", pkg = signal.group, action = signal.signal)
            respond(socket, 200, """{"ok":true,"duplicate":true,"dispatched":0}""")
            return
        }
        // 限流（每 group 60s/30 次）
        rateCheck(signal.group)?.let {
            SignalMetrics.onDenied()
            respond(socket, 429, """{"ok":false,"error":"rate_limited: $it"}""")
            return
        }
        // fusion：分组风控闸门（冷却窗口/每小时预算，GraceMachine 最小移植）。
        // 拒绝时审计(risk_deny)+记录信号，响应 429；确认类闸门由 ResidentTaskScheduler
        // 路由层处理（常驻任务注入事件前逐任务判定）。
        //
        // 注意：这里只做「信号到达时」的预检。真正的闸门是 admit()（在 dispatch 内逐任务判定），
        // 两处都会调 checkRisk。预检的价值是让明显会被拒的信号不必进入路由。
        val riskDecision =
            top.xjunz.tasker.task.risk.SignalHub.checkRisk(signal.group)
        if (!riskDecision.allowed) {
            SignalMetrics.onDenied()
            top.xjunz.tasker.task.risk.SignalHub.record(
                signal.signal, signal.group, false, riskDecision.reason, signal.signal_id
            )
            SafetyPolicy.audit(
                "risk_deny", pkg = signal.group, action = signal.signal,
                reason = "${riskDecision.reason}(429)"
            )
            respond(socket, 429, """{"ok":false,"error":"risk_deny: ${riskDecision.reason}"}""")
            return
        }
        // D14：只判断 Service 存活不够；A11y 连接可能已断，而 serviceController
        // 仍为 true。这里要求 instance 与 A11y 自动化器都在，否则明确 503，
        // 让上游知道“执行器不可用”，不要误读成“没有任务”。
        if (!serviceController.isServiceRunning || A11yAutomatorService.get() == null) {
            SignalMetrics.onExecutorDown()
            logcat("$TAG: executor unavailable, reject signal ${signal.group}/${signal.signal}")
            respond(
                socket, 503,
                """{"ok":false,"error":"executor_down","status":"executor_down"}"""
            )
            return
        }
        val dispatched = onSignal(signal)
        // 审计 N4：把「执行了 / 待确认 / 没命中」三态如实回报。
        // 此前只报 dispatched 一个数字，开启「执行前确认」时是 0，
        // 与「信号没命中任何任务」无法区分，运维会误判为配置错误并重发。
        val status = when {
            dispatched.admitted > 0 -> "executing"
            dispatched.queuedForConfirm > 0 -> "pending_confirm"
            dispatched.denied > 0 -> "denied"
            dispatched.droppedBusy > 0 -> "dropped_busy"
            dispatched.deduped > 0 -> "deduped"
            else -> "no_task"
        }
        respond(
            socket, 200,
            """{"ok":true,"dispatched":${dispatched.admitted},""" +
                """"status":"$status",""" +
                """"queued":${dispatched.queuedForConfirm},""" +
                """"denied":${dispatched.denied},""" +
                """"dropped_busy":${dispatched.droppedBusy},""" +
                """"deduped":${dispatched.deduped}}"""
        )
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

    /**
     * 健康检查。审计 P2：原先完全无鉴权，局域网内任何人都能枚举分组名。
     * 现在只暴露最小信息：是否运行。分组列表需要带 token 才返回——
     * 分组名本身就是业务信息（例如 "binance"），不应匿名可读。
     */
    private fun handleHealthz(socket: Socket, token: String?) {
        val expected = Preferences.signalToken
        val authorized = expected.isNotEmpty() && token == expected
        val body = if (authorized) {
            val groups = knownGroups.joinToString(",") { '"' + it + '"' }
            """{"ok":true,"groups":[$groups],"metrics":${SignalMetrics.snapshot().asJson()}}"""
        } else {
            """{"ok":true}"""
        }
        respond(socket, 200, body)
    }

    // ------------------------------------------------------------------
    // 信号路由与执行
    // ------------------------------------------------------------------

    /**
     * 信号入口。返回路由到的任务数。/poll 挂起的等待者也会被唤醒。
     */
    fun onSignal(signal: IncomingSignal): top.xjunz.tasker.task.runtime.ResidentTaskScheduler.DispatchResult {
        SignalMetrics.onReceived()
        ensureStateLoaded()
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
        persistLastSignals()

        // 2) 投递给 /poll：有挂起的等待者就直接唤醒，否则压入消费队列（有界 FIFO）
        var deliveredToWaiter = false
        synchronized(pollWaiters) {
            pollWaiters[signal.group]?.let { list ->
                synchronized(list) {
                    list.forEach { waiter ->
                        if (waiter.delivered == null) {
                            waiter.delivered = fullJson
                            deliveredToWaiter = true
                        }
                        waiter.latch.countDown()
                    }
                    list.clear()
                }
                pollWaiters.remove(signal.group)
            }
        }
        if (!deliveredToWaiter) {
            pendingSignals.offer(signal.group, fullJson)?.let {
                SignalMetrics.onDroppedQueue()
                logcat("$TAG: pending queue for ${signal.group} overflow, dropped oldest")
            }
        }

        // 3) 安全审计 + 路由
        //    fusion：必须走 ResidentTaskScheduler.dispatch —— 它是全系统唯一带
        //    风控闸门（admit：冷却/每小时预算/执行前人工确认）的执行入口。
        //    审计 P0-3：这里原先自己派发，绕过了 admit()，导致「执行前确认」永不生效。
        SafetyPolicy.audit("signal", pkg = signal.group, action = signal.signal)
        val tasks = LocalTaskManager.getEnabledResidentTasks().filter { task ->
            task.metadata.group == signal.group && subscribes(task, signal.signal)
        }
        val event = Event.obtain(Event.EVENT_SIGNAL_RECEIVED)
        event.putExtra(Event.EXTRA_SIGNAL_NAME, signal.signal)
        event.putExtra(Event.EXTRA_SIGNAL_PARAMS, fullJson)
        val events = arrayOf(event)

        val dispatched = if (serviceController.isServiceRunning) {
            currentService.residentTaskScheduler.dispatch(tasks, events)
        } else {
            logcat("$TAG: automator service not running, skip signal dispatch")
            top.xjunz.tasker.task.runtime.ResidentTaskScheduler.DispatchResult(0, 0, 0, 0)
        }
        if (dispatched.admitted > 0) {
            SignalMetrics.onHit()
            top.xjunz.tasker.task.risk.SignalHub.record(
                signal.signal, signal.group, true, "已执行", signal.signal_id
            )
        }
        if (dispatched.denied > 0) {
            SignalMetrics.onDenied()
        }
        if (dispatched.droppedBusy > 0) {
            SignalMetrics.onDroppedBusy()
            // 这一条以前被记成 admitted，接口报成功但任务根本没收到（审计 N1）
            logcat(
                "$TAG: ${dispatched.droppedBusy} task(s) busy without WaitFor, " +
                    "signal ${signal.group}/${signal.signal} dropped"
            )
        }
        if (dispatched.queuedForConfirm > 0) {
            top.xjunz.tasker.task.risk.SignalHub.record(
                signal.signal, signal.group, true, "待确认", signal.signal_id
            )
        } else if (dispatched.total == 0) {
            top.xjunz.tasker.task.risk.SignalHub.record(
                signal.signal, signal.group, false, "no_task", signal.signal_id
            )
        }
        if (dispatched.total == 0) {
            logcat("$TAG: signal ${signal.group}/${signal.signal} hit no task")
        }
        return dispatched
    }

    /** 任务是否订阅了该信号：null = 全订阅；空列表 = 不订阅；非空 = 精确匹配 */
    private fun subscribes(task: top.xjunz.tasker.engine.task.XTask, signal: String): Boolean {
        val subscribed = task.metadata.signals ?: return true
        return subscribed.contains(signal)
    }

    // ------------------------------------------------------------------
    // /poll
    // ------------------------------------------------------------------

    /**
     * 幂等判定：首次见到该 id 返回 false 并登记；TTL 内再次见到返回 true。
     */
    private fun isDuplicate(id: String): Boolean = !idempotency.tryAccept(id)

    /**
     * 拉取指定分组信号，至多挂起 [timeoutSec] 秒。
     * 返回完整信号 JSON，超时返回 null（协议上以 `{"signal":null}` 表达）。
     *
     * fusion：**消费式**读取。审计 P0-4——原先直接从 [lastSignalByGroup] 返回且永不
     * 清除，只要该组收过一次信号，后续每次 /poll 都会立即拿到同一条历史信号，
     * 轮询客户端据此会重复下单。现在积压信号被取出即删；无积压则挂起等新信号。
     */
    private fun poll(group: String, timeoutSec: Long): String? {
        // 先看积压：取出即消费，保证一条信号只被一个 /poll 拿到一次
        pendingSignals.poll(group)?.let { return it }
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
