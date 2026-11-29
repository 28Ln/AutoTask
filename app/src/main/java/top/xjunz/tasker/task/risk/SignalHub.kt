/*
 * Copyright (c) 2026. Fusion project - signal hub & risk gate (GraceMachine minimal port).
 */

package top.xjunz.tasker.task.risk

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import top.xjunz.tasker.R
import top.xjunz.tasker.app
import top.xjunz.tasker.core.AppConfig
import top.xjunz.tasker.engine.runtime.Event
import top.xjunz.tasker.engine.task.XTask
import top.xjunz.tasker.ktx.format
import top.xjunz.tasker.ktx.str
import top.xjunz.tasker.task.llm.SafetyPolicy

/**
 * 信号中枢（GraceMachine 风控最小移植版）：
 * 1. 信号记录 ring buffer（内存 100 条），供分组控制页展示最近信号（含时间/信号名/是否命中任务）
 * 2. 分组级风控闸门：冷却窗口（两次执行最小间隔）/ 每小时执行预算 / 执行前用户通知确认
 * 3. 拒绝时写入 [SafetyPolicy] 审计日志（kind="risk_deny"），判定码 429 供上层（如 HTTP 接口）直接映射
 *
 * 计数采用内存滑动窗口（参考 SafetyPolicy.rateCheck 的 ArrayDeque 模式）。
 * 注意：确认放行后的实际执行依赖 [executionLauncher]（由 AutomatorService 在事件分发器初始化时接线）。
 *
 * @author fusion 2026/11/2
 */
object SignalHub {

    /** 未分组任务的默认分组键（存储值），展示时用 [displayGroup] 转为本地化名称 */
    const val GROUP_DEFAULT = "default"

    /** 确认通知携带的分组 extra key */
    const val EXTRA_GROUP = "risk_confirm_group"

    /** 确认放行广播 action */
    const val ACTION_CONFIRM = "top.xjunz.tasker.action.RISK_CONFIRM"

    private const val MAX_RECORDS = 100

    private const val MAX_PENDING_PER_GROUP = 10

    private const val CONFIRM_CHANNEL_ID = "risk_confirm"

    private const val BUDGET_WINDOW_MS = 3_600_000L

    /** 单条信号记录：时间戳 / 信号名 / 分组 / 是否命中任务 / 附加说明（拒绝原因等） */
    data class SignalRecord(
        val ts: Long,
        val signal: String,
        val group: String,
        val hit: Boolean,
        val detail: String? = null,
    )

    /** 风控判定结果：放行与否、HTTP 语义状态码（200 放行 / 429 拒绝）、拒绝原因 */
    class RiskDecision(val allowed: Boolean, val code: Int, val reason: String? = null)

    /**
     * [admit] 的判定结果。必须区分「拒绝」与「排队待确认」——
     * 二者都不可立即执行，但对外语义完全不同（429 拒绝 vs 200 已受理待确认）。
     * 审计 N4：此前统一返回 Boolean，HTTP 层只能报 `dispatched:0`，
     * 用户会把「在等确认」误读成「没命中任务」。
     */
    enum class AdmitResult {
        /** 放行，可立即执行 */
        ALLOW,

        /** 被冷却窗口 / 每小时预算拒绝 */
        DENY,

        /** 已进入待用户确认队列 */
        QUEUED_CONFIRM,
    }

    /** 等待用户确认的挂起执行 */
    data class PendingExecution(
        val group: String,
        val signal: String,
        val task: XTask,
        val events: Array<Event>,
        val ts: Long,
    )

    /** 信号记录 ring buffer（最旧在首） */
    private val records = ArrayDeque<SignalRecord>()

    /** 各分组上次执行时间戳（冷却窗口用） */
    private val lastExecAt = HashMap<String, Long>()

    /** 各分组执行时间滑动窗口（每小时预算用） */
    private val execWindow = HashMap<String, ArrayDeque<Long>>()

    /** 各分组等待用户确认的挂起执行队列 */
    private val pendingConfirm = HashMap<String, ArrayDeque<PendingExecution>>()

    /**
     * 确认放行后的任务执行器，由 AutomatorService 在 initEventDispatcher 时接线到
     * ResidentTaskScheduler.launchConfirmedTask；服务未运行时为 null。
     */
    @Volatile
    var executionLauncher: ((task: XTask, events: Array<Event>) -> Unit)? = null

    /** 记录一条信号到 ring buffer */
    @Synchronized
    fun record(signal: String, group: String, hit: Boolean, detail: String? = null) {
        records.addLast(SignalRecord(System.currentTimeMillis(), signal, group, hit, detail))
        while (records.size > MAX_RECORDS) {
            records.removeFirst()
        }
    }

    /** 取某分组最近 [limit] 条信号（最新在前） */
    @Synchronized
    fun recentSignals(group: String, limit: Int = 5): List<SignalRecord> {
        return records.filter { it.group == group }.takeLast(limit).reversed()
    }

    /**
     * 只读快照：当前等待用户确认的挂起执行。
     *
     * 读取时顺手清掉超过 [AppConfig.Inbox.PENDING_TTL_MS] 的条目；这样 UI 的
     * 收件箱 TTL 与真实队列一致，不会出现“页面显示已过期、后台仍可确认”的分裂。
     */
    @Synchronized
    fun pendingConfirmations(now: Long = System.currentTimeMillis()): List<PendingExecution> {
        val expiredGroups = mutableListOf<String>()
        val ttl = AppConfig.Inbox.PENDING_TTL_MS
        val iterator = pendingConfirm.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val deque = entry.value
            while (deque.isNotEmpty() && now - deque.first().ts >= ttl) {
                deque.removeFirst()
            }
            if (deque.isEmpty()) {
                expiredGroups.add(entry.key)
                iterator.remove()
            }
        }
        expiredGroups.forEach { cancelConfirmNotification(it) }
        return pendingConfirm.values.flatMap { it.toList() }
    }

    /**
     * 最近信号（跨分组，最新在前）。只读展示用，不触发执行、不改风控状态。
     */
    @Synchronized
    fun recentRecords(limit: Int = 10): List<SignalRecord> {
        return records.takeLast(limit).reversed()
    }

    /**
     * 分组风控检查（冷却窗口 + 每小时预算）。返回 null 表示放行；
     * 否则返回 429 判定（调用方应记审计并放弃本次执行）。
     */
    @Synchronized
    fun checkRisk(group: String): RiskDecision {
        val config = GroupRiskConfig.load(group)
        val now = System.currentTimeMillis()
        if (config.cooldownSec > 0) {
            val last = lastExecAt[group] ?: 0L
            val remainMs = config.cooldownSec * 1000L - (now - last)
            if (remainMs > 0) {
                return RiskDecision(false, 429, "冷却中，剩余 ${remainMs / 1000 + 1}s")
            }
        }
        if (config.budgetPerHour > 0) {
            val window = execWindow.getOrPut(group) { ArrayDeque() }
            while (window.isNotEmpty() && now - window.first() > BUDGET_WINDOW_MS) {
                window.removeFirst()
            }
            if (window.size >= config.budgetPerHour) {
                return RiskDecision(
                    false, 429, "超出每小时执行预算(${config.budgetPerHour})"
                )
            }
        }
        return RiskDecision(true, 200)
    }

    /** 记录一次实际执行（冷却窗口与每小时预算的计数点） */
    @Synchronized
    fun notifyExecuted(group: String) {
        val now = System.currentTimeMillis()
        lastExecAt[group] = now
        val window = execWindow.getOrPut(group) { ArrayDeque() }
        window.addLast(now)
        while (window.isNotEmpty() && now - window.first() > BUDGET_WINDOW_MS) {
            window.removeFirst()
        }
    }

    /**
     * 信号路由前的总闸门（风控 + 确认 + 信号记录）。
     *
     * 审计 N4：返回三态而非 Boolean。「拒绝」与「排队待确认」都不可立即执行，
     * 但对调用方（HTTP 接口）的语义完全不同，必须能区分。
     */
    fun admit(group: String, signal: String, task: XTask, events: Array<Event>): AdmitResult {
        val config = GroupRiskConfig.load(group)
        val decision = checkRisk(group)
        if (!decision.allowed) {
            SafetyPolicy.audit("risk_deny", group, signal, "${decision.reason}(429)")
            record(signal, group, false, decision.reason)
            return AdmitResult.DENY
        }
        if (config.confirmRequired) {
            queueConfirm(group, signal, task, events)
            record(signal, group, false, "待用户确认")
            return AdmitResult.QUEUED_CONFIRM
        }
        record(signal, group, true, task.title)
        return AdmitResult.ALLOW
    }

    /** 将执行挂起进入待确认队列，并发出确认通知 */
    private fun queueConfirm(group: String, signal: String, task: XTask, events: Array<Event>) {
        synchronized(this) {
            val deque = pendingConfirm.getOrPut(group) { ArrayDeque() }
            deque.addLast(
                PendingExecution(group, signal, task, events, System.currentTimeMillis())
            )
            while (deque.size > MAX_PENDING_PER_GROUP) {
                deque.removeFirst()
            }
        }
        postConfirmNotification(group, signal)
    }

    /** 用户点击通知「放行」后回调：清空该分组挂起队列并执行 */
    @Synchronized
    fun onUserConfirmed(group: String) {
        val deque = pendingConfirm.remove(group) ?: return
        val launcher = executionLauncher
        cancelConfirmNotification(group)
        while (deque.isNotEmpty()) {
            val pending = deque.removeFirst()
            if (launcher == null) {
                record(pending.signal, group, false, "确认放行失败：服务未运行")
                continue
            }
            record(pending.signal, group, true, "${pending.task.title}（已确认放行）")
            launcher.invoke(pending.task, pending.events)
            notifyExecuted(group)
        }
    }

    private fun postConfirmNotification(group: String, signal: String) {
        runCatching {
            val context = app
            val nm = context.getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CONFIRM_CHANNEL_ID,
                    R.string.risk_confirm_channel.str,
                    NotificationManager.IMPORTANCE_HIGH
                )
                channel.description = R.string.risk_confirm_channel_desc.str
                nm.createNotificationChannel(channel)
            }
            val intent = Intent(context, RiskConfirmReceiver::class.java)
                .setAction(ACTION_CONFIRM)
                .putExtra(EXTRA_GROUP, group)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                group.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(context, CONFIRM_CHANNEL_ID)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(context).setPriority(Notification.PRIORITY_HIGH)
            }
            val notification = builder
                .setSmallIcon(R.drawable.ic_baseline_auto_awesome_24)
                .setContentTitle(R.string.risk_confirm_title.str)
                .setContentText(R.string.format_risk_confirm_msg.format(group, signal))
                .setContentIntent(pendingIntent)
                .addAction(0, R.string.risk_allow_action.str, pendingIntent)
                .setAutoCancel(true)
                .build()
            nm.notify(group.hashCode(), notification)
        }
    }

    private fun cancelConfirmNotification(group: String) {
        runCatching {
            val nm = app.getSystemService(NotificationManager::class.java)
            nm.cancel(group.hashCode())
        }
    }

    /** 分组展示名：默认分组本地化，其余原样 */
    fun displayGroup(group: String): String {
        return if (group == GROUP_DEFAULT) R.string.default_group_name.str else group
    }

    /** 将事件数组转成短信号名（复用 Event.toString 的类型命名风格） */
    /**
     * 从事件数组推导信号名，用于风控记录与审计。
     *
     * 审计 N2：平台信号的类型是 [Event.EVENT_SIGNAL_RECEIVED](24)，而下面的 when
     * 分支曾止于 [Event.EVENT_KEYGUARD_UNLOCKED](23)，导致信号名被记成 `event#24`，
     * 分组面板「最近信号」与审计日志的 signal 字段全部失真。
     *
     * 平台信号还有第二个坑：真正有意义的名字在 extra 里（EXTRA_SIGNAL_NAME = "UP"/"DOWN"），
     * 事件类型名只是 "signalReceived"。风控的冷却/预算按**信号名**记账，若用类型名，
     * UP 与 DOWN 会共用同一个计数桶——两个方向互相吃掉对方的预算。故优先取 extra。
     */
    fun signalNameOf(events: Array<Event>): String {
        if (events.isEmpty()) return "manual"
        return events.joinToString("+") { event ->
            if (event.type == Event.EVENT_SIGNAL_RECEIVED) {
                val name = runCatching {
                    event.getExtra<String>(Event.EXTRA_SIGNAL_NAME)
                }.getOrNull()
                if (!name.isNullOrBlank()) name else "signalReceived"
            } else {
                eventTypeName(event.type)
            }
        }
    }

    private fun eventTypeName(type: Int): String =
        top.xjunz.tasker.task.signal.SignalEventNames.of(type)

}
