/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.core.logging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogSanitizerTest {

    @Test
    fun `redacts bearer tokens`() {
        val out = LogSanitizer.redact("Authorization: Bearer abc.def.ghi")
        assertFalse(out.contains("abc.def.ghi"))
        assertTrue(out.contains("***"))
    }

    @Test
    fun `redacts key value secrets`() {
        val out = LogSanitizer.redact("api_key=sk-live-1234567890 token: abc123 password=hunter2")
        assertFalse(out.contains("sk-live-1234567890"))
        assertFalse(out.contains("abc123"))
        assertFalse(out.contains("hunter2"))
    }

    @Test
    fun `redacts sk style keys anywhere`() {
        val out = LogSanitizer.redact("failed with sk-abcdefghijklmnop")
        assertEquals("failed with sk-***", out)
    }

    @Test
    fun `keeps normal prose`() {
        val text = "task started, 3 steps, duration 1200ms"
        assertEquals(text, LogSanitizer.redact(text))
    }
}
