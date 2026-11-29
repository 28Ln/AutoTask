/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import top.xjunz.tasker.core.AppConfig
import top.xjunz.tasker.task.risk.SignalHub as RiskSignalHub
import top.xjunz.tasker.task.signal.SignalHub as TaskSignalHub
import top.xjunz.tasker.task.signal.SignalPayload

data class InboxItem(
    val id: String,
    val taskId: String,
    val taskTitle: String,
    val group: String,
    val signal: String,
    val amount: String?,
    val queuedAt: Long,
    val expiresAt: Long
) {
    fun isExpired(now: Long = System.currentTimeMillis()): Boolean = now >= expiresAt

    fun remainingMs(now: Long = System.currentTimeMillis()): Long = (expiresAt - now).coerceAtLeast(0)
}

/**
 * 收件箱只读风控层的待确认队列；TTL 与 risk SignalHub 的真实清理窗口一致。
 * 金额从该分组最近一次信号 JSON 的 params.amount 读取，不存在时保持 null。
 */
class InboxRepository {

    fun load(now: Long = System.currentTimeMillis()): List<InboxItem> {
        return RiskSignalHub.pendingConfirmations(now).map { pending ->
            val amount = amountOf(pending.group)
            InboxItem(
                id = "${pending.group}:${pending.ts}:${pending.signal}",
                taskId = pending.task.metadata.identifier,
                taskTitle = pending.task.title,
                group = RiskSignalHub.displayGroup(pending.group),
                signal = pending.signal,
                amount = amount,
                queuedAt = pending.ts,
                expiresAt = pending.ts + AppConfig.Inbox.PENDING_TTL_MS
            )
        }.sortedBy { it.queuedAt }
    }

    private fun amountOf(group: String): String? {
        val raw = synchronized(TaskSignalHub.lastSignalByGroup) {
            TaskSignalHub.lastSignalByGroup[group]
        } ?: return null
        val root = SignalPayload.parse(raw) ?: return null
        val params = root["params"] as? JsonObject ?: root
        return (params["amount"] as? JsonPrimitive)?.contentOrNull
    }
}
