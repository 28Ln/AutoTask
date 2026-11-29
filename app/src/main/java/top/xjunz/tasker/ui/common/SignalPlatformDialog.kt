/*
 * Copyright (c) 2026. Fusion project - signal platform settings dialog.
 */

package top.xjunz.tasker.ui.common

import androidx.fragment.app.Fragment
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import top.xjunz.tasker.core.AppConfig
import top.xjunz.tasker.ktx.show
import top.xjunz.tasker.ktx.str
import top.xjunz.tasker.ktx.toast

/**
 * 平台设置三连弹窗：端口 → 令牌 → 总开关。
 *
 * 审计 P2：这段逻辑原先在 [top.xjunz.tasker.ui.main.AboutFragment] 与
 * [top.xjunz.tasker.ui.panels.TradingPanelFragment] 各有一份，且两处行为不一致——
 * TradingPanel 版本**没有**第三段开关，改完端口/令牌后不弹开关，用户以为设置没生效。
 * 抽成唯一实现，`onChanged` 由调用方决定刷新什么（About 刷新列表项，Trading 刷新状态卡）。
 *
 * @param onChanged 配置变更并已重启 SignalHub 后回调
 * @author fusion 2026/11/8
 */
fun Fragment.showSignalPlatformDialog(onChanged: () -> Unit = {}) {
    TextEditorDialog().init(
        R.string.signal_port.str, Preferences.signalPort.toString()
    ) { input ->
        val port = input.toIntOrNull()
        if (port == null || port !in 1..65535) {
            R.string.error_empty_input.str
        } else {
            Preferences.signalPort = port
            TextEditorDialog().init(
                R.string.signal_token.str, Preferences.signalToken
            ) { token ->
                Preferences.signalToken = token.trim()
                showSignalEnabledDialog(onChanged)
                null
            }.setAllowEmptyInput()
                .setHint(R.string.signal_token.str)
                .show(childFragmentManager)
            null
        }
    }.setAllowEmptyInput()
        .setHint(AppConfig.Signal.DEFAULT_PORT.toString())
        .show(childFragmentManager)
}

/** 第二段：信号服务总开关，确认后立即启停 SignalHub */
private fun Fragment.showSignalEnabledDialog(onChanged: () -> Unit) {
    val options = arrayOf(R.string.toggle_off.str, R.string.toggle_on.str)
    val current = Preferences.signalEnabled
    val title = R.string.signal_enabled.str + "（" +
            (if (current) R.string.toggle_on else R.string.toggle_off).str + "）"
    TextEditorDialog().init(title, options[if (current) 1 else 0]) { input ->
        val enable = input == options[1]
        if (enable != current) {
            Preferences.signalEnabled = enable
        }
        // 无论是否变化都按当前配置重启，保证端口/令牌即时生效
        top.xjunz.tasker.task.signal.SignalHub.restartIfEnabled(requireContext())
        toast(
            if (Preferences.signalEnabled) R.string.signal_hub_running.str
            else R.string.signal_hub_stopped.str
        )
        onChanged()
        null
    }.setAllowEmptyInput().setDropDownData(options, options).show(childFragmentManager)
}
