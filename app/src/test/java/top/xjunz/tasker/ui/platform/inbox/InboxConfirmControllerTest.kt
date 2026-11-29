/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.inbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import top.xjunz.tasker.ui.platform.data.InboxItem

/**
 * 收件箱确认状态机单测：逐条勾选、撤销窗口、过期不可执行、无全选。
 */
class InboxConfirmControllerTest {

    private fun item(id: String, expiresAt: Long = 10_000L): InboxItem = InboxItem(
        id = id,
        taskId = "t-$id",
        taskTitle = "任务 $id",
        group = "binance",
        signal = "UP",
        amount = "1200",
        queuedAt = 0L,
        expiresAt = expiresAt
    )

    @Test
    fun toggleIsPerItemAndNeverSelectAll() {
        val c = InboxConfirmController(now = { 0L })
        val a = item("a")
        val b = item("b")
        assertTrue(c.toggle(a, at = 0L))
        assertEquals(1, c.selectedCount())
        assertTrue(c.isSelected("a"))
        assertFalse(c.isSelected("b"))
        assertTrue(c.toggle(b, at = 0L))
        assertEquals(2, c.selectedCount())
    }

    @Test
    fun expiredItemCannotBeSelectedOrCommitted() {
        val c = InboxConfirmController(now = { 9_000L })
        val expired = item("x", expiresAt = 1_000L)
        assertFalse(c.toggle(expired, at = 9_000L))
        assertEquals(0, c.selectedCount())
        assertTrue(c.beginConfirm(listOf(expired), at = 9_000L).isEmpty())
    }

    @Test
    fun beginConfirmReturnsOnlySelectedNonExpired() {
        val c = InboxConfirmController(now = { 0L })
        val a = item("a")
        val b = item("b")
        c.toggle(a, at = 0L)
        c.toggle(b, at = 0L)
        val pending = c.beginConfirm(listOf(a, b), at = 0L)
        assertEquals(setOf("a", "b"), pending.map { it.id }.toSet())
    }

    @Test
    fun commitOnlyAfterUndoWindow() {
        val c = InboxConfirmController(now = { 0L })
        val a = item("a")
        c.toggle(a, at = 0L)
        c.beginConfirm(listOf(a), at = 1_000L)
        // 窗口内不提交
        assertTrue(c.commit(listOf(a), at = 3_000L).isEmpty())
        // 窗口到期才提交
        val committed = c.commit(listOf(a), at = 1_000L + InboxConfirmController.UNDO_WINDOW_MS)
        assertEquals(listOf("a"), committed.map { it.id })
    }

    @Test
    fun undoWithinWindowRevertsSelectionAndReset() {
        val c = InboxConfirmController(now = { 0L })
        val a = item("a")
        c.toggle(a, at = 0L)
        c.beginConfirm(listOf(a), at = 1_000L)
        assertTrue(c.snapshot().undoAvailable(2_000L))
        assertTrue(c.undo(at = 2_000L))
        // 撤销后选择清空、不再待提交
        assertEquals(0, c.selectedCount())
        assertEquals(InboxConfirmController.Phase.IDLE, c.snapshot().phase)
        assertTrue(c.commit(listOf(a), at = 999_999L).isEmpty())
    }

    @Test
    fun undoOutsideWindowFails() {
        val c = InboxConfirmController(now = { 0L })
        val a = item("a")
        c.toggle(a, at = 0L)
        c.beginConfirm(listOf(a), at = 1_000L)
        assertFalse(c.undo(at = 1_000L + InboxConfirmController.UNDO_WINDOW_MS))
    }

    @Test
    fun settleRecordsKeepRecentFirst() {
        val c = InboxConfirmController(now = { 0L })
        c.markSettled(listOf(item("a")), at = 0L)
        c.markSettled(listOf(item("b")), at = 1L)
        assertEquals(listOf("b", "a"), c.settledRecords.map { it.id })
    }

    @Test
    fun settleRecordsCappedAtTwentyKeepingNewest() {
        val c = InboxConfirmController(now = { 0L })
        // 连续处理 25 批，每批 1 条；记录上限 20，保留最新 20 条（id 25..6）。
        for (i in 1..25) c.markSettled(listOf(item("i$i")), at = i.toLong())
        assertEquals(20, c.settledRecords.size)
        assertEquals("i25", c.settledRecords.first().id)
        assertEquals("i6", c.settledRecords.last().id)
    }
}