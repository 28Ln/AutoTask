/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.inbox

import top.xjunz.tasker.ui.platform.data.InboxItem

/**
 * 收件箱确认状态机（纯 Kotlin，可 JVM 单测）。
 *
 * 语义：
 * - 逐条勾选，**不提供全选**；未选条目保留在队列。
 * - 确认后进入 [UNDO_WINDOW_MS] 撤销窗口；窗口内可 [undo] 回滚，不执行任何动作。
 * - 窗口结束才真正 [commit]；只把「已选且未过期」的条目交给 executor。
 * - 过期条目（TTL）不会被执行，也不会被勾选。
 *
 * 不触碰交易风控：本类只决定“哪些条目要提交”，真正执行由调用方提供的 executor 决定，
 * 且调用方只对完整覆盖同一分组的选中项执行，避免整组放行。
 */
class InboxConfirmController(
    private val now: () -> Long = System::currentTimeMillis
) {

    enum class Phase { IDLE, CONFIRM_PENDING, COMMITTED }

    data class Snapshot(
        val selectedIds: Set<String>,
        val phase: Phase,
        val commitBaseAt: Long,
        val undoDeadline: Long
    ) {
        fun undoRemainingMs(now: Long): Long = (undoDeadline - now).coerceAtLeast(0)
        fun undoAvailable(now: Long): Boolean = phase == Phase.CONFIRM_PENDING && now < undoDeadline
    }

    private val selected = linkedSetOf<String>()
    private var phase = Phase.IDLE
    private var commitBaseAt = 0L
    private var undoDeadline = 0L

    fun snapshot(): Snapshot = Snapshot(selected.toSet(), phase, commitBaseAt, undoDeadline)

    fun isSelected(id: String): Boolean = id in selected

    /** 逐条切换；过期条目不可选。返回是否发生变化。 */
    fun toggle(item: InboxItem, at: Long = now()): Boolean {
        if (item.isExpired(at)) return false
        if (phase == Phase.CONFIRM_PENDING) return false
        return if (!selected.add(item.id)) {
            selected.remove(item.id); true
        } else true
    }

    fun selectedCount(): Int = selected.size

    /**
     * 进入确认窗口。返回真正会提交的条目（已选、未过期）。
     */
    fun beginConfirm(items: List<InboxItem>, at: Long = now()): List<InboxItem> {
        if (selected.isEmpty()) return emptyList()
        val valid = items.filter { it.id in selected && !it.isExpired(at) }
        if (valid.isEmpty()) return emptyList()
        phase = Phase.CONFIRM_PENDING
        commitBaseAt = at
        undoDeadline = at + UNDO_WINDOW_MS
        return valid
    }

    /** 撤销窗口内回滚；窗口外返回 false（已提交，不可撤销）。 */
    fun undo(at: Long = now()): Boolean {
        if (phase != Phase.CONFIRM_PENDING) return false
        if (at >= undoDeadline) return false
        phase = Phase.IDLE
        // 已提交的选择回到队列：清空选择、保留条目。
        val revert = selected.toList()
        selected.clear()
        return revert.isNotEmpty()
    }

    /** 窗口到期后提交：返回应执行的条目。 */
    fun commit(items: List<InboxItem>, at: Long = now()): List<InboxItem> {
        if (phase != Phase.CONFIRM_PENDING) return emptyList()
        if (at < undoDeadline) return emptyList()
        val valid = items.filter { it.id in selected && !it.isExpired(at) }
        phase = Phase.COMMITTED
        selected.clear()
        return valid
    }

    /** 直接结束（离开页面/刷新时丢弃未提交选择）。 */
    fun reset() {
        selected.clear()
        phase = Phase.IDLE
        commitBaseAt = 0L
        undoDeadline = 0L
    }

    /** 已确认处理记录（仅供「最近处理」展示，活跃确认中不重复计）。 */
    private val settled = mutableListOf<Settled>()
    private val settledUndoable = linkedSetOf<String>()

    data class Settled(
        val id: String,
        val title: String,
        val detail: String,
        val at: Long,
        val undone: Boolean
    )

    /** 提交成功后写入处理记录。 */
    fun markSettled(items: List<InboxItem>, at: Long = now()): List<Settled> {
        val created = items.map {
            Settled(
                id = it.id,
                title = it.taskTitle,
                detail = "${it.group} · ${it.amount ?: "—"}",
                at = at,
                undone = false
            )
        }
        settled.addAll(0, created)
        created.forEach { settledUndoable.add(it.id) }
        while (settled.size > 20) settled.removeAt(settled.lastIndex)
        return created
    }

    /** 处理记录里“5 秒内可撤销”的条目（仅展示用途；提交后风控不可回滚，文案不承诺后台撤回）。 */
    fun recentlySettled(at: Long = now()): List<Settled> =
        settled.filter { it.at + UNDO_WINDOW_MS > at }

    val settledRecords: List<Settled> get() = settled

    companion object {
        const val UNDO_WINDOW_MS = 5_000L
    }
}