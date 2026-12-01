/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.task.risk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** D08：admit 三态的纯逻辑回归。 */
class RiskPolicyTest {

    @Test
    fun `allow when no risk rule hits`() {
        val policy = RiskPolicy(clock = { 40_000 })
        val result = policy.evaluate(
            RiskPolicy.Config(cooldownSec = 30, budgetPerHour = 3, confirmRequired = false),
            lastExecAt = null,
            window = emptyList(),
            now = 40_000,
        )
        assertTrue(result is RiskPolicy.Result.Allow)
        assertEquals(RiskPolicy.Decision.ALLOW, policy.decide(result))
    }

    @Test
    fun `deny during cooldown`() {
        val policy = RiskPolicy(clock = { 10_000 })
        val result = policy.evaluate(
            RiskPolicy.Config(cooldownSec = 30, budgetPerHour = 3, confirmRequired = false),
            lastExecAt = 9_000,
            window = listOf(9_000),
            now = 10_000,
        )
        assertTrue(result is RiskPolicy.Result.Deny)
        assertEquals(RiskPolicy.Decision.DENY, policy.decide(result))
    }

    @Test
    fun `queue when confirm required`() {
        val policy = RiskPolicy(clock = { 10_000 })
        val result = policy.evaluate(
            RiskPolicy.Config(cooldownSec = 0, budgetPerHour = 0, confirmRequired = true),
            lastExecAt = null,
            window = emptyList(),
            now = 10_000,
        )
        assertTrue(result is RiskPolicy.Result.Queued)
        assertEquals(RiskPolicy.Decision.QUEUED_CONFIRM, policy.decide(result))
    }

    @Test
    fun `deny when hourly budget is exhausted`() {
        val policy = RiskPolicy(clock = { 10_000 })
        val result = policy.evaluate(
            RiskPolicy.Config(cooldownSec = 0, budgetPerHour = 2, confirmRequired = false),
            lastExecAt = null,
            window = listOf(9_000, 9_500),
            now = 10_000,
        )
        assertTrue(result is RiskPolicy.Result.Deny)
    }
}
