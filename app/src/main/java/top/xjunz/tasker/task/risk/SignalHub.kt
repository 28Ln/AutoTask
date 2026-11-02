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
     * 返回 true 表示可以立即执行；false 表示被拒绝（冷却/超预算，已审计）或已进入待确认队列。
     */
    fun admit(group: String, signal: String, task: XTask, events: Array<Event>): Boolean {
        val config = GroupRiskConfig.load(group)
        val decision = checkRisk(group)
        if (!decision.allowed) {
            SafetyPolicy.audit("risk_deny", group, signal, "${decision.reason}(429)")
            record(signal, group, false, decision.reason)
            return false
        }
        if (config.confirmRequired) {
            queueConfirm(group, signal, task, events)
            record(signal, group, false, "待用户确认")
            return false
        }
        record(signal, group, true, task.title)
        return true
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
    fun signalNameOf(events: Array<Event>): String {
        if (events.isEmpty()) return "manual"
        return events.joinToString("+") { eventTypeName(it.type) }
    }

    private fun eventTypeName(type: Int): String {
        return when (type) {
            Event.EVENT_ON_PACKAGE_ENTERED -> "pkgEntered"
            Event.EVENT_ON_PACKAGE_EXITED -> "pkgExited"
            Event.EVENT_ON_CONTENT_CHANGED -> "contentChanged"
            Event.EVENT_ON_NOTIFICATION_RECEIVED -> "notificationReceived"
            Event.EVENT_ON_NEW_WINDOW -> "newWindow"
            Event.EVENT_ON_PRIMARY_CLIP_CHANGED -> "clipChanged"
            Event.EVENT_ON_TICK -> "tick"
            Event.EVENT_ON_TOAST_RECEIVED -> "toastReceived"
            Event.EVENT_ON_FILE_CREATED -> "fileCreated"
            Event.EVENT_ON_FILE_DELETED -> "fileDeleted"
            Event.EVENT_ON_WIFI_CONNECTED -> "wifiConnected"
            Event.EVENT_ON_WIFI_DISCONNECTED -> "wifiDisconnected"
            Event.EVENT_ON_NETWORK_AVAILABLE -> "networkAvailable"
            Event.EVENT_ON_NETWORK_UNAVAILABLE -> "networkUnavailable"
            Event.EVENT_SCREEN_ON -> "screenOn"
            Event.EVENT_SCREEN_OFF -> "screenOff"
            Event.EVENT_POWER_CONNECTED -> "powerConnected"
            Event.EVENT_POWER_DISCONNECTED -> "powerDisconnected"
            Event.EVENT_BATTERY_CAPACITY_CHANGED -> "batteryChanged"
            Event.EVENT_PACKAGE_ADDED -> "pkgAdded"
            Event.EVENT_PACKAGE_REMOVED -> "pkgRemoved"
            Event.EVENT_KEYGUARD_LOCKED -> "keyguardLocked"
            Event.EVENT_KEYGUARD_UNLOCKED -> "keyguardUnlocked"
            else -> "event#$type"
        }
    }

}
