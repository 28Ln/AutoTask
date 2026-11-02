/*
 * Copyright (c) 2026 fusion. All rights reserved.
 */

package top.xjunz.tasker.ui.task.showcase

import android.os.Bundle
import android.view.View
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import top.xjunz.tasker.R
import top.xjunz.tasker.databinding.DialogGroupPanelBinding
import top.xjunz.tasker.engine.task.XTask
import top.xjunz.tasker.ktx.*
import top.xjunz.tasker.task.risk.GroupRiskConfig
import top.xjunz.tasker.task.risk.SignalHub
import top.xjunz.tasker.task.runtime.LocalTaskManager
import top.xjunz.tasker.task.runtime.LocalTaskManager.isEnabled
import top.xjunz.tasker.task.storage.TaskStorage
import top.xjunz.tasker.ui.base.BaseDialogFragment
import top.xjunz.tasker.util.ClickListenerUtil.setNoDoubleClickListener
import top.xjunz.tasker.util.formatTime

/**
 * 分组控制页（最小可用版）：展示组内任务统计、组开关、风控配置与最近 5 条信号。
 *
 * 数据来源：
 * - 任务集合实时取自 [TaskStorage]（避免持有旧引用）；
 * - 风控配置读写自 [GroupRiskConfig]（Preferences，键前缀 risk_<group>_）；
 * - 最近信号来自 [SignalHub] 的内存 ring buffer（仅内存，无持久化）。
 *
 * @author fusion 2026/11/2
 */
class GroupPanelDialog : BaseDialogFragment<DialogGroupPanelBinding>() {

    override val isFullScreen: Boolean = false

    private class InnerViewModel : ViewModel() {

        var group: String? = null

        val onGroupChanged = MutableLiveData<Unit>()
    }

    private val viewModel by viewModels<InnerViewModel>()

    /** 与任务列表页共享的 showcase ViewModel，组开关批量启停复用其 toggleTask */
    private val parentViewModel by activityViewModels<TaskShowcaseViewModel>()

    /** 当前组内任务（onViewCreated 时快照，组开关操作后重取） */
    private var groupTasks: List<XTask> = emptyList()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        renderStats()
        initGroupSwitch()
        initRiskConfig()
        renderRecentSignals()
        binding.btnCancel.setNoDoubleClickListener {
            dismiss()
        }
        binding.btnSave.setNoDoubleClickListener {
            applyRiskConfig()
        }
        // 分组开关批量切换后（TaskShowcaseViewModel 广播），重取任务并刷新统计与开关态
        observeTransient(viewModel.onGroupChanged) {
            renderStats()
            syncGroupSwitch()
            renderRecentSignals()
        }
    }

    /** 当前分组 key：TaskListEntry.Group 的 group（null=未分组桶）→ SignalHub 的 "default" */
    private fun storageGroupKey(): String {
        val g = viewModel.group
        return if (g.isNullOrEmpty()) SignalHub.GROUP_DEFAULT else g
    }

    private fun displayGroupName(): String {
        return viewModel.group ?: R.string.ungrouped.str
    }

    private fun reloadGroupTasks() {
        groupTasks = TaskStorage.getAllTasks().filter {
            it.metadata.group == viewModel.group
        }
    }

    private fun renderStats() {
        reloadGroupTasks()
        val enabledCount = groupTasks.count { it.isEnabled }
        binding.tvTitle.text = displayGroupName()
        binding.tvStats.text =
            R.string.format_group_stats.format(groupTasks.size, enabledCount)
        binding.msGroupEnabled.isEnabled = groupTasks.any { it.isResident }
    }

    private fun initGroupSwitch() {
        syncGroupSwitch()
        binding.msGroupEnabled.setOnInteractiveCheckedChangedListener { v, isChecked ->
            // Do not toggle the Switch instantly, because we want a confirmation.
            v.isChecked = !isChecked
            val residents = groupTasks.filter { it.isResident }
            if (residents.isEmpty()) return@setOnInteractiveCheckedChangedListener
            val allEnabled = residents.all { it.isEnabled }
            requireContext().makeSimplePromptDialog(
                msg = if (allEnabled) {
                    R.string.prompt_disable_task.text
                } else {
                    R.string.prompt_enable_task.text
                }
            ) {
                residents.forEach { task ->
                    if (allEnabled == task.isEnabled) {
                        parentViewModel.toggleTask(task)
                    }
                }
                viewModel.onGroupChanged.value = Unit
            }.show()
        }
    }

    private fun syncGroupSwitch() {
        val residents = groupTasks.filter { it.isResident }
        binding.msGroupEnabled.isChecked =
            residents.isNotEmpty() && residents.all { it.isEnabled }
    }

    private fun initRiskConfig() {
        val config = GroupRiskConfig.load(storageGroupKey())
        binding.etCooldown.setText(config.cooldownSec.toString())
        binding.etBudget.setText(config.budgetPerHour.toString())
        binding.msConfirmRequired.isChecked = config.confirmRequired
    }

    private fun applyRiskConfig() {
        val cooldown = binding.etCooldown.textString.trim().toIntOrNull() ?: 0
        val budget = binding.etBudget.textString.trim().toIntOrNull() ?: 0
        if (cooldown < 0 || budget < 0) {
            toast(R.string.error_input_not_in_range)
            return
        }
        GroupRiskConfig.save(
            storageGroupKey(), GroupRiskConfig.RiskConfig(
                cooldownSec = cooldown,
                budgetPerHour = budget,
                confirmRequired = binding.msConfirmRequired.isChecked,
            )
        )
        toast(R.string.risk_config_saved)
        dismiss()
    }

    private fun renderRecentSignals() {
        val signals = SignalHub.recentSignals(storageGroupKey(), 5)
        binding.tvSignals.text = if (signals.isEmpty()) {
            R.string.no_recent_signals.str
        } else {
            signals.joinToString("\n") { record ->
                val hit = if (record.hit) R.string.signal_hit.str
                else R.string.signal_miss.str
                val detail = record.detail?.let { " · $it" } ?: ""
                "${record.ts.formatTime()} ${record.signal} → $hit$detail"
            }
        }
    }

    fun init(group: String?): GroupPanelDialog = doWhenCreated {
        viewModel.group = group
    }

}
