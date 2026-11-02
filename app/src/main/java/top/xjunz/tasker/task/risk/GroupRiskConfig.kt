/*
 * Copyright (c) 2026. Fusion project - per-group risk configuration.
 */

package top.xjunz.tasker.task.risk

import androidx.core.content.edit
import top.xjunz.tasker.app

/**
 * 分组级风控配置，持久化到全局 Preferences，键前缀 "risk_<group>_"：
 * - risk_<group>_cooldown  冷却窗口秒数（两次执行最小间隔，0=不限）
 * - risk_<group>_budget    每小时最大执行次数（0=不限）
 * - risk_<group>_confirm   信号触发后需用户点通知确认才执行
 *
 * @author fusion 2026/11/2
 */
object GroupRiskConfig {

    data class RiskConfig(
        val cooldownSec: Int = 0,
        val budgetPerHour: Int = 0,
        val confirmRequired: Boolean = false,
    )

    private const val KEY_PREFIX = "risk_"

    private val prefs by lazy {
        app.sharedPrefsOf("global")
    }

    private fun key(group: String, field: String): String {
        return "$KEY_PREFIX${group}_$field"
    }

    fun load(group: String): RiskConfig {
        return RiskConfig(
            cooldownSec = prefs.getInt(key(group, "cooldown"), 0),
            budgetPerHour = prefs.getInt(key(group, "budget"), 0),
            confirmRequired = prefs.getBoolean(key(group, "confirm"), false),
        )
    }

    fun save(group: String, config: RiskConfig) {
        prefs.edit {
            putInt(key(group, "cooldown"), config.cooldownSec)
            putInt(key(group, "budget"), config.budgetPerHour)
            putBoolean(key(group, "confirm"), config.confirmRequired)
        }
    }

}
