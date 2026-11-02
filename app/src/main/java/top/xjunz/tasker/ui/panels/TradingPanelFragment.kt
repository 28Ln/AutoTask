/*
 * Copyright (c) 2026 fusion project - trading panel page.
 */

package top.xjunz.tasker.ui.panels

import android.os.Bundle
import android.view.View
import androidx.recyclerview.widget.RecyclerView
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import top.xjunz.tasker.databinding.FragmentTradingPanelBinding
import top.xjunz.tasker.ktx.format
import top.xjunz.tasker.ktx.show
import top.xjunz.tasker.ktx.str
import top.xjunz.tasker.task.risk.SignalHub
import top.xjunz.tasker.task.signal.SignalHub as HttpSignalHub
import top.xjunz.tasker.ui.base.BaseFragment
import top.xjunz.tasker.ui.main.MainOption
import top.xjunz.tasker.ui.main.ScrollTarget
import top.xjunz.tasker.ui.task.showcase.TaskCollectionSelectorDialog
import top.xjunz.tasker.ui.task.showcase.GroupPanelDialog
import top.xjunz.tasker.util.ClickListenerUtil.setNoDoubleClickListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 交易业务面板（fusion 新增）：信号中心状态/开关、预置任务入口、
 * 分组控制台入口与最近信号一览。
 *
 * @author fusion 2026/11/2
 */
class TradingPanelFragment : BaseFragment<FragmentTradingPanelBinding>(), ScrollTarget {

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    override fun getScrollTarget(): RecyclerView? {
        return null
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.btnSignalSettings.setNoDoubleClickListener {
            showSignalPlatformDialog()
        }
        binding.btnSignalToggle.setNoDoubleClickListener {
            Preferences.signalEnabled = !Preferences.signalEnabled
            HttpSignalHub.restartIfEnabled(requireContext())
            refreshSignalStatus()
        }
        binding.cardPresets.setNoDoubleClickListener {
            TaskCollectionSelectorDialog().show(requireActivity().supportFragmentManager)
        }
        binding.cardGroups.setNoDoubleClickListener {
            GroupPanelDialog().init(null).show(childFragmentManager)
        }
        refreshSignalStatus()
        refreshRecentSignals()
    }

    override fun onResume() {
        super.onResume()
        refreshSignalStatus()
        refreshRecentSignals()
    }

    private fun refreshSignalStatus() {
        val running = HttpSignalHub.isRunning && Preferences.signalEnabled
        binding.tvSignalStatus.text = if (running) {
            R.string.format_signal_status_on.format(Preferences.signalPort)
        } else {
            R.string.format_signal_status_off.str
        }
        binding.btnSignalToggle.text =
            if (running) R.string.signal_disable.str else R.string.signal_enable.str
    }

    private fun refreshRecentSignals() {
        val all = SignalHub.recentSignals(SignalHub.GROUP_DEFAULT, 5)
        binding.tvRecentSignals.text = if (all.isEmpty()) {
            R.string.no_recent_signals.str
        } else {
            all.joinToString("\n") { record ->
                val hit = if (record.hit) R.string.signal_hit.str else R.string.signal_miss.str
                "${timeFormat.format(Date(record.ts))}  ${record.group} · ${record.signal}  $hit"
            }
        }
    }

    private fun showSignalPlatformDialog() {
        // 与 About 页一致的链式配置: 端口 → 令牌 → 启停
        top.xjunz.tasker.ui.common.TextEditorDialog().init(
            R.string.signal_port.str, Preferences.signalPort.toString()
        ) { input ->
            val port = input.toIntOrNull()
            if (port == null || port !in 1..65535) {
                R.string.error_empty_input.str
            } else {
                Preferences.signalPort = port
                top.xjunz.tasker.ui.common.TextEditorDialog().init(
                    R.string.signal_token.str, Preferences.signalToken
                ) { token ->
                    Preferences.signalToken = token.trim()
                    HttpSignalHub.restartIfEnabled(requireContext())
                    refreshSignalStatus()
                    null
                }.setAllowEmptyInput()
                    .setHint(R.string.signal_token.str)
                    .show(childFragmentManager)
                null
            }
        }.setAllowEmptyInput().setHint("8765").show(childFragmentManager)
    }
}
