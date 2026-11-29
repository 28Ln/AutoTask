/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.data

import top.xjunz.tasker.Preferences
import top.xjunz.tasker.service.OperatingMode
import top.xjunz.tasker.service.serviceController

data class ServiceState(
    val running: Boolean,
    val mode: String,
    val signalEnabled: Boolean,
    val signalPort: Int,
    /** 服务启动时间戳；0 表示未运行或不可得。用于服务卡 UPTIME。 */
    val startTimestamp: Long = 0L
) {
    fun uptimeMs(now: Long = System.currentTimeMillis()): Long =
        if (!running || startTimestamp <= 0) 0L else (now - startTimestamp).coerceAtLeast(0L)
}

class ServiceRepository {

    fun load(): ServiceState {
        val mode = runCatching { OperatingMode.CURRENT.name }
            .getOrElse { "unknown" }
        val start = runCatching { serviceController.startTimestamp }.getOrDefault(0L)
        return ServiceState(
            running = serviceController.isServiceRunning,
            mode = mode,
            signalEnabled = Preferences.signalEnabled,
            signalPort = Preferences.signalPort,
            startTimestamp = start
        )
    }
}
