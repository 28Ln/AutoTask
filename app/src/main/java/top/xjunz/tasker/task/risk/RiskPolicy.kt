/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.task.risk

/**
 * D08：把 admit 的「允许 / 拒绝 / 待确认」三态抽成纯逻辑，供 JVM 单测覆盖。
 *
 * 真实 [SignalHub.admit] 仍依赖 Android SharedPreferences 的 GroupRiskConfig；
 * 这里只承载不依赖存储的判定，避免测试为了跑一条规则启动 Android 环境。
 */
class RiskPolicy(
    private val clock: () -> Long = System::currentTimeMillis,
) {

    data class Config(
        val cooldownSec: Int,
        val budgetPerHour: Int,
        val confirmRequired: Boolean,
    )

    enum class Decision {
        ALLOW,
        DENY,
        QUEUED_CONFIRM,
    }

    sealed class Result {
        data object Allow : Result()
        data class Deny(val reason: String) : Result()
        data object Queued : Result()
    }

    /** 冷却窗口与小时预算的纯判定。 */
    fun evaluate(
        config: Config,
        lastExecAt: Long?,
        window: List<Long>,
        now: Long = clock(),
        windowMs: Long = 3_600_000L,
    ): Result {
        if (config.cooldownSec > 0) {
            val remainMs = config.cooldownSec * 1000L - (now - (lastExecAt ?: 0L))
            if (remainMs > 0) {
                return Result.Deny("冷却中，剩余 ${remainMs / 1000 + 1}s")
            }
        }
        if (config.budgetPerHour > 0) {
            val active = window.filter { now - it <= windowMs }
            if (active.size >= config.budgetPerHour) {
                return Result.Deny("超出每小时执行预算(${config.budgetPerHour})")
            }
        }
        return if (config.confirmRequired) Result.Queued else Result.Allow
    }

    /** 把纯判定映射为对外的三态；方便测试和 UI/HTTP 共用。 */
    fun decide(result: Result): Decision = when (result) {
        is Result.Allow -> Decision.ALLOW
        is Result.Deny -> Decision.DENY
        is Result.Queued -> Decision.QUEUED_CONFIRM
    }
}
