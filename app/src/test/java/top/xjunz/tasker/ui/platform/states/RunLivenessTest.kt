/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.states

import org.junit.Assert.assertEquals
import org.junit.Test

/** AT-UI-021 运行存活判定。 */
class RunLivenessTest {

    @Test
    fun freshRunningIsActive() {
        val now = 1_000_000L
        assertEquals(RunLiveness.State.ACTIVE, RunLiveness.classify(true, false, now - 1_000, 0, now))
    }

    @Test
    fun staleRunningIsInterrupted() {
        val now = 1_000_000L
        assertEquals(
            RunLiveness.State.INTERRUPTED,
            RunLiveness.classify(true, false, now - RunLiveness.STALE_MS - 1, 0, now)
        )
    }

    @Test
    fun finishedStates() {
        assertEquals(RunLiveness.State.DONE_OK, RunLiveness.classify(false, true, 0, 10, 10))
        assertEquals(RunLiveness.State.DONE_FAIL, RunLiveness.classify(false, false, 0, 10, 10))
    }
}