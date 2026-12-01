/*
 * Copyright (c) 2026. Fusion project - pure signal logic (no Android deps).
 */

package top.xjunz.tasker.task.signal

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 信号链路中**不依赖 Android** 的纯逻辑。
 *
 * 单独抽出来的理由（审计 §9.5）：`SignalHub` 是一个 object，构造时就碰
 * `Preferences` / `Context`，导致整条信号链路在 JVM 单测里根本无法实例化，
 * 于是 signal/risk/presets 三个模块的自动化测试长期为零。
 * 把可判定逻辑挪到这里之后，重复投递、丢单、幂等、JSON 解析都能在 `./gradlew test` 里跑。
 *
 * 本文件**禁止** import 任何 `android.*`，否则它就又不可测了。
 *
 * @author fusion 2026/11/8
 */

/**
 * 有界 FIFO 信号队列（按分组）。
 *
 * 语义选择（审计 N3）：
 * - **消费式**：`poll` 取出即删，避免 P0-4 的「重复下单」；
 * - **不覆盖**：同一分组的多条信号按顺序排队，避免 N3 的「静默丢单」；
 * - **丢最旧**：超容量时淘汰最早的。信号有时效性，积压说明消费端已经落后，
 *   保留最新的一条才有执行价值。
 */
class PendingSignalQueue(private val capacity: Int = 32) {

    init {
        require(capacity > 0) { "capacity must be positive" }
    }

    private val queues = HashMap<String, ArrayDeque<String>>()

    /** 入队；返回因超容量被淘汰的最旧一条（无淘汰返回 null） */
    @Synchronized
    fun offer(group: String, payload: String): String? {
        val deque = queues.getOrPut(group) { ArrayDeque() }
        val evicted = if (deque.size >= capacity) deque.removeFirst() else null
        deque.addLast(payload)
        return evicted
    }

    /** 取出并删除该分组最旧的一条；空队列返回 null */
    @Synchronized
    fun poll(group: String): String? {
        val deque = queues[group] ?: return null
        val head = deque.removeFirstOrNull()
        if (deque.isEmpty()) queues.remove(group)
        return head
    }

    @Synchronized
    fun size(group: String): Int = queues[group]?.size ?: 0

    @Synchronized
    fun clear() = queues.clear()
}

/**
 * 幂等去重缓存（审计 P0-5）。
 *
 * 外部系统的网络重试会重复投递同一条信号，不拦就是重复下单。
 * 用 signal_id + TTL，而不是永久去重：id 空间由调用方决定，
 * 永久保留会无界增长，也可能误杀很久以后合法复用同一 id 的信号。
 */
class IdempotencyCache(
    private val ttlMs: Long = 10 * 60 * 1000L,
    private val maxEntries: Int = 512,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    private val seen = HashMap<String, Long>()

    /**
     * 登记并判定。首次见到返回 true（放行），TTL 内重复返回 false（拦截）。
     * TTL 已过的同 id 视为新信号，重新登记。
     */
    @Synchronized
    fun tryAccept(id: String): Boolean {
        val now = clock()
        if (seen.size >= maxEntries) {
            seen.entries.removeIf { now - it.value > ttlMs }
            // 清理后仍然满，说明是高频涌入；淘汰最早登记的一条，保证不会无界增长
            if (seen.size >= maxEntries) {
                seen.entries.minByOrNull { it.value }?.let { seen.remove(it.key) }
            }
        }
        val prev = seen[id]
        if (prev != null && now - prev <= ttlMs) return false
        seen[id] = now
        return true
    }

    @Synchronized
    fun size(): Int = seen.size
}

/**
 * 信号 JSON 的解析（审计 P1-3）。
 *
 * 原实现用贪婪正则 `"params"\s*:\s*(\{.*})`，一旦 params 后面还有字段就会吞掉尾部，
 * 嵌套对象也无法正确配对花括号。这里改用 kotlinx.serialization 做真正的解析。
 */
object SignalPayload {

    private val json = Json { ignoreUnknownKeys = true }

    /** 解析整条信号 JSON；非法 JSON 返回 null */
    fun parse(raw: String): JsonObject? =
        runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()

    /** 取 signal 字段 */
    fun signalName(raw: String): String? =
        (parse(raw)?.get("signal") as? JsonPrimitive)?.contentOrNull

    /**
     * 取 params 字段的 JSON 文本；无 params 时退回整条 JSON（保持原有对外契约）。
     */
    fun paramsOrWhole(raw: String): String? {
        val obj = parse(raw) ?: return null
        return obj["params"]?.toString() ?: raw
    }
}

/**
 * 事件类型 → 信号名（审计 N2）。
 *
 * 原实现的 when 分支漏了 `EVENT_SIGNAL_RECEIVED`(24)，导致风控把每条平台信号
 * 都记成 `event#24`，分组面板与审计日志的 signal 字段全部失真。
 *
 * 这里用常量入参而不是 `Event` 对象，是为了能在 JVM 单测里直接覆盖全部 24 个分支。
 */
/**
 * HTTP 请求体边界判定（审计 D06）。
 *
 * 原实现对 Content-Length 直接 `toIntOrNull() ?: 0`，随后按声明长度
 * `CharArray(contentLength)` 分配；一个 email 级请求就能让服务 OOM。
 * 这里把「缺省 / 非法 / 超限 / 合法」做成纯函数，Socket 层只照结果执行。
 */
object SignalHttp {

    enum class BodyCheck {
        /** Content-Length 缺省（空 body）或合法且未超限 */
        OK,

        /** 有 Content-Length 但不是非负整数 */
        INVALID,

        /** 声明长度超过上限 */
        TOO_LARGE,
    }

    fun checkContentLength(contentLength: String?, maxBytes: Int): BodyCheck {
        if (contentLength == null) return BodyCheck.OK
        val n = contentLength.toIntOrNull() ?: return BodyCheck.INVALID
        if (n < 0) return BodyCheck.INVALID
        if (n > maxBytes) return BodyCheck.TOO_LARGE
        return BodyCheck.OK
    }

    /** 实际读出的 UTF-8 字节数也要再校验一次，防止声明值与实际值不一致。 */
    fun checkBodyBytes(body: String, maxBytes: Int): BodyCheck =
        if (body.toByteArray(Charsets.UTF_8).size > maxBytes) BodyCheck.TOO_LARGE else BodyCheck.OK

    fun responseFor(check: BodyCheck): Pair<Int, String> = when (check) {
        BodyCheck.OK -> 200 to ""
        BodyCheck.INVALID -> 400 to """{"ok":false,"error":"invalid Content-Length"}"""
        BodyCheck.TOO_LARGE -> 413 to """{"ok":false,"error":"body too large"}"""
    }
}

/**
 * 同组同信号派发闸门（审计 D05）。
 *
 * 同一分组在一次信号到达时可能匹配多个任务；若逐任务 launch，一次信号会
 * 下单 N 次。这里在派发入口按 (group, signal) 做**同步**幂等：
 * - 同一批内第二次出现直接拒绝；
 * - 进程内短窗口（默认 800ms）内跨批重复也拒绝；
 * - 先占用再执行，避免异步 launch 抢先前风控尚未记账。
 */
class GroupSignalGate(
    private val windowMs: Long = 800L,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val seen = HashMap<String, Long>()

    @Synchronized
    fun tryAcquire(group: String, signal: String): Boolean {
        val now = clock()
        val key = "$group\u0000$signal"
        val last = seen[key]
        if (last != null && now - last < windowMs) return false
        seen[key] = now
        if (seen.size > 512) {
            seen.entries.removeIf { now - it.value >= windowMs }
            if (seen.size > 512) {
                seen.entries.minByOrNull { it.value }?.let { seen.remove(it.key) }
            }
        }
        return true
    }

    @Synchronized
    fun clear() = seen.clear()
}

object SignalEventNames {

    const val EVENT_UNDEFINED = -1
    const val EVENT_ON_PACKAGE_ENTERED = 1
    const val EVENT_ON_PACKAGE_EXITED = 2
    const val EVENT_ON_CONTENT_CHANGED = 3
    const val EVENT_ON_NOTIFICATION_RECEIVED = 4
    const val EVENT_ON_NEW_WINDOW = 5
    const val EVENT_ON_PRIMARY_CLIP_CHANGED = 6
    const val EVENT_ON_TICK = 7
    const val EVENT_ON_TOAST_RECEIVED = 8
    const val EVENT_ON_FILE_CREATED = 9
    const val EVENT_ON_FILE_DELETED = 10
    const val EVENT_ON_WIFI_CONNECTED = 11
    const val EVENT_ON_WIFI_DISCONNECTED = 12
    const val EVENT_ON_NETWORK_AVAILABLE = 13
    const val EVENT_ON_NETWORK_UNAVAILABLE = 14
    const val EVENT_SCREEN_ON = 15
    const val EVENT_SCREEN_OFF = 16
    const val EVENT_POWER_CONNECTED = 17
    const val EVENT_POWER_DISCONNECTED = 18
    const val EVENT_BATTERY_CAPACITY_CHANGED = 19
    const val EVENT_PACKAGE_ADDED = 20
    const val EVENT_PACKAGE_REMOVED = 21
    const val EVENT_KEYGUARD_LOCKED = 22
    const val EVENT_KEYGUARD_UNLOCKED = 23
    const val EVENT_SIGNAL_RECEIVED = 24

    fun of(type: Int): String = when (type) {
        EVENT_ON_PACKAGE_ENTERED -> "pkgEntered"
        EVENT_ON_PACKAGE_EXITED -> "pkgExited"
        EVENT_ON_CONTENT_CHANGED -> "contentChanged"
        EVENT_ON_NOTIFICATION_RECEIVED -> "notificationReceived"
        EVENT_ON_NEW_WINDOW -> "newWindow"
        EVENT_ON_PRIMARY_CLIP_CHANGED -> "clipChanged"
        EVENT_ON_TICK -> "tick"
        EVENT_ON_TOAST_RECEIVED -> "toastReceived"
        EVENT_ON_FILE_CREATED -> "fileCreated"
        EVENT_ON_FILE_DELETED -> "fileDeleted"
        EVENT_ON_WIFI_CONNECTED -> "wifiConnected"
        EVENT_ON_WIFI_DISCONNECTED -> "wifiDisconnected"
        EVENT_ON_NETWORK_AVAILABLE -> "networkAvailable"
        EVENT_ON_NETWORK_UNAVAILABLE -> "networkUnavailable"
        EVENT_SCREEN_ON -> "screenOn"
        EVENT_SCREEN_OFF -> "screenOff"
        EVENT_POWER_CONNECTED -> "powerConnected"
        EVENT_POWER_DISCONNECTED -> "powerDisconnected"
        EVENT_BATTERY_CAPACITY_CHANGED -> "batteryChanged"
        EVENT_PACKAGE_ADDED -> "pkgAdded"
        EVENT_PACKAGE_REMOVED -> "pkgRemoved"
        EVENT_KEYGUARD_LOCKED -> "keyguardLocked"
        EVENT_KEYGUARD_UNLOCKED -> "keyguardUnlocked"
        EVENT_SIGNAL_RECEIVED -> "signalReceived"
        else -> "event#$type"
    }
}
