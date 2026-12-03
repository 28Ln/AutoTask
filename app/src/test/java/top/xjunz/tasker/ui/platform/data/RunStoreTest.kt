/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RunStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun item(
        id: String,
        startedAt: Long,
        log: String? = null,
        successful: Boolean = true,
    ) = RunItem(
        id = id,
        taskId = "task-1",
        taskTitle = "Demo",
        startedAt = startedAt,
        endedAt = startedAt + 1_000,
        successful = successful,
        running = false,
        durationMs = 1_000,
        log = log,
        completedSteps = 2,
        totalSteps = 3,
        currentStep = "step",
    )

    @Test
    fun `append then load returns newest first`() {
        val file = tmp.newFile("runs.jsonl")
        RunStore.append(file, item("old", 1_000))
        RunStore.append(file, item("new", 2_000))

        val loaded = RunStore.load(file, now = 10_000, retentionDays = 7, maxEntries = 2_000)

        assertEquals(listOf("new", "old"), loaded.map { it.id })
        assertEquals("Demo", loaded.first().taskTitle)
        assertEquals(2, loaded.first().completedSteps)
    }

    @Test
    fun `corrupt line is skipped instead of failing the page`() {
        val file = tmp.newFile("runs.jsonl")
        RunStore.append(file, item("ok", 1_000))
        file.appendText("{not-json}\n")

        val loaded = RunStore.load(file, now = 10_000, retentionDays = 7, maxEntries = 2_000)

        assertEquals(1, loaded.size)
        assertEquals("ok", loaded.first().id)
    }

    @Test
    fun `retention drops old runs`() {
        val file = tmp.newFile("runs.jsonl")
        val now = 10L * 86_400_000
        RunStore.append(file, item("old", now - 8L * 86_400_000))
        RunStore.append(file, item("fresh", now - 1L * 86_400_000))

        val loaded = RunStore.load(file, now = now, retentionDays = 7, maxEntries = 2_000)

        assertEquals(listOf("fresh"), loaded.map { it.id })
    }

    @Test
    fun `max entries keeps newest`() {
        val file = tmp.newFile("runs.jsonl")
        (1..5).forEach { RunStore.append(file, item("r$it", it.toLong())) }

        val loaded = RunStore.load(file, now = 10_000, retentionDays = 30, maxEntries = 3)

        assertEquals(listOf("r5", "r4", "r3"), loaded.map { it.id })
    }

    @Test
    fun `secrets in run log are redacted on append`() {
        val file = tmp.newFile("runs.jsonl")
        RunStore.append(
            file,
            item("secret", 1_000, log = "Authorization: Bearer abc.def\napi_key=sk-super-secret-value")
        )

        val text = file.readText()
        assertFalse(text.contains("abc.def"))
        assertFalse(text.contains("sk-super-secret-value"))
        assertTrue(text.contains("***"))
    }
}
