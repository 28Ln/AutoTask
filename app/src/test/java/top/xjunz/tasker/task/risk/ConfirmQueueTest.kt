/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.task.risk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * D04 回归：确认必须逐条，禁止同组后到覆盖前到，禁止一次放行整组。
 */
class ConfirmQueueTest {

    @Test
    fun `same group entries keep independent ids and order`() {
        val q = ConfirmQueue<String>(capacity = 10, ttlMs = 10_000, clock = { 0L })
        val up = q.add("binance", "UP")
        val down = q.add("binance", "DOWN")

        assertNotEquals("同组两条必须不同 id", up.entry.id, down.entry.id)
        assertEquals(listOf("UP", "DOWN"), q.snapshot().map { it.value })
    }

    @Test
    fun `remove only the requested entry`() {
        val q = ConfirmQueue<String>(capacity = 10, ttlMs = 10_000, clock = { 0L })
        val up = q.add("binance", "UP")
        q.add("binance", "DOWN")

        assertEquals("UP", q.remove(up.entry.id)?.value)
        assertEquals(listOf("DOWN"), q.snapshot().map { it.value })
        assertNull(q.remove(up.entry.id))
    }

    @Test
    fun `overflow evicts only oldest and reports it`() {
        val q = ConfirmQueue<String>(capacity = 2, ttlMs = 10_000, clock = { 0L })
        q.add("g", "a")
        q.add("g", "b")
        val third = q.add("g", "c")

        assertEquals("a", third.evicted?.value)
        assertEquals(listOf("b", "c"), q.snapshot().map { it.value })
    }

    @Test
    fun `ttl expiry removes pending from snapshot and confirm`() {
        var now = 0L
        val q = ConfirmQueue<String>(capacity = 10, ttlMs = 1_000, clock = { now })
        val entry = q.add("g", "old").entry
        now = 1_000

        assertTrue(q.snapshot().isEmpty())
        assertNull(q.remove(entry.id))
        assertFalse(entry.id <= 0)
    }
}
