/*
 * Copyright (c) 2026 fusion. All rights reserved.
 */

package top.xjunz.tasker.ui.task.editor

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import top.xjunz.tasker.R
import top.xjunz.tasker.databinding.DialogTaskMetadataEditorBinding
import top.xjunz.tasker.engine.task.XTask.Metadata
import top.xjunz.tasker.ktx.*
import top.xjunz.tasker.task.storage.TaskStorage
import top.xjunz.tasker.ui.base.BaseDialogFragment
import top.xjunz.tasker.util.ClickListenerUtil.setNoDoubleClickListener

/**
 * @author fusion 2026/03/10
 */
class TaskMetadataEditor : BaseDialogFragment<DialogTaskMetadataEditorBinding>() {

    override val isFullScreen: Boolean = false

    private class InnerViewModel : ViewModel() {

        lateinit var onCompletion: () -> Unit

        lateinit var metadata: Metadata
    }

    private val viewModel by viewModels<InnerViewModel>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        showSoftInput(binding.etTaskName)
        binding.btnCancel.setNoDoubleClickListener {
            dismiss()
        }
        binding.etTaskName.setText(viewModel.metadata.title)
        binding.etTaskDesc.setText(viewModel.metadata.description)
        initGroupEditor()
        initSignalsEditor()
        if (viewModel.metadata.title == R.string.unnamed_task.str) {
            binding.etTaskName.selectAll()
        } else {
            binding.etTaskName.setSelectionToEnd()
        }
        binding.btnComplete.setNoDoubleClickListener {
            if (binding.etTaskName.textString.isEmpty()) {
                toast(R.string.error_empty_input)
                binding.etTaskName.shake()
                return@setNoDoubleClickListener
            }
            viewModel.metadata.title = binding.etTaskName.textString
            viewModel.metadata.description = binding.etTaskDesc.textString
            // 分组留空即视为未分组（null）
            val group = binding.etTaskGroup.textString.trim()
            viewModel.metadata.group = group.ifEmpty { null }
            applySignalsEditor()
            viewModel.onCompletion()
            dismiss()
        }
    }

    /**
     * 初始化订阅信号输入框（fusion 新增）：逗号分隔的信号名列表。
     * 空输入 = 订阅分组内所有信号（null）；填入则仅订阅列出的信号。
     */
    private fun initSignalsEditor() {
        val signals = viewModel.metadata.signals
        if (!signals.isNullOrEmpty()) {
            binding.etTaskSignals.setText(signals.joinToString(","))
            binding.etTaskSignals.setSelectionToEnd()
        }
    }

    private fun applySignalsEditor() {
        val input = binding.etTaskSignals.textString
        if (input.isBlank()) {
            // null = 订阅所有信号
            viewModel.metadata.signals = null
        } else {
            val parsed = input.split(',', '，').map { it.trim() }.filter { it.isNotEmpty() }
            // 空列表 = 不订阅任何信号
            viewModel.metadata.signals = parsed
        }
    }

    /**
     * 初始化分组输入框：回显当前分组，并通过下拉候选提供已有分组（去重、排序），
     * 方便直接选择，也允许输入新分组名。
     */
    private fun initGroupEditor() {
        val existingGroups = TaskStorage.getAllTasks()
            .mapNotNull { it.metadata.group }
            .distinct()
            .sorted()
        val adapter = ArrayAdapter(
            requireContext(), android.R.layout.simple_list_item_1, existingGroups
        )
        binding.etTaskGroup.setAdapter(adapter)
        if (viewModel.metadata.group != null) {
            binding.etTaskGroup.setText(viewModel.metadata.group)
            binding.etTaskGroup.setSelectionToEnd()
        }
    }

    fun init(initialMetadata: Metadata, doOnCompletion: () -> Unit) =
        doWhenCreated {
            viewModel.metadata = initialMetadata
            viewModel.onCompletion = doOnCompletion
        }
}
