/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform

import top.xjunz.tasker.Preferences
import top.xjunz.tasker.core.AppConfig

/**
 * AT-UI-029 灰度开关。
 *
 * `ui_platform_v2` 的解析优先级（高到低）：
 * 1. 远程/本地强制覆盖 [override]（灰度阶段由发版脚本写入，缺省 null）；
 * 2. 用户本地选择 [Preferences.uiPlatformV2]（设置/关于里可切）；
 * 3. 编译默认 [AppConfig.Platform.UI_PLATFORM_V2_DEFAULT]（当前 false = 保守全量回滚态）。
 *
 * 关闭即启动旧 5 tab 壳，旧壳资源与代码完整保留，不删不改。
 *
 * 监控指标（进程内计数，供日志/面板读取；production 可接远端）：
 * - crashCount：崩溃次数（CrashReportActivity 计数）
 * - misTapCount：任务误触（高风险误点）
 * - confirmErrorCount：收件箱确认错误（确认了非预期条目）
 * - pageLaunchMs：页面启动耗时采样
 */
object FeatureFlags {

    /** 灰度/远程覆盖；null 表示未设置。发布脚本可写 preferences 或远端下发。 */
    @Volatile
    var override: Boolean? = null

    /** 最终生效值：override > 本地 > 默认。 */
    val platformV2Enabled: Boolean
        get() = override ?: runCatching { Preferences.uiPlatformV2 }
            .getOrDefault(AppConfig.Platform.UI_PLATFORM_V2_DEFAULT)
}

/** 轻量运行指标（进程内），用于 AT-UI-029 监控项；重启归零，仅作观测。 */
object PlatformMetrics {
    private val counters = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val pageLaunch = java.util.concurrent.ConcurrentHashMap<String, Long>()

    fun increment(name: String) = counters.merge(name, 1L, Long::plus)
    fun value(name: String): Long = counters[name] ?: 0L
    fun recordPageLaunch(route: String, ms: Long) { pageLaunch[route] = ms }
    fun pageLaunchMs(route: String): Long? = pageLaunch[route]

    fun snapshot(): Map<String, Long> = HashMap(counters)
}