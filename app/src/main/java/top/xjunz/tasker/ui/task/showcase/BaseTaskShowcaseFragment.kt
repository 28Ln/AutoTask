/*
 * Copyright (c) 2026 fusion. All rights reserved.
 */

package top.xjunz.tasker.ui.task.showcase

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.core.view.doOnPreDraw
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.RecyclerView.ViewHolder
import com.google.android.material.transition.platform.MaterialFadeThrough
import com.google.android.material.transition.platform.MaterialSharedAxis
import top.xjunz.tasker.BuildConfig
import top.xjunz.tasker.R
import top.xjunz.tasker.app
import top.xjunz.tasker.databinding.FragmentTaskShowcaseBinding
import top.xjunz.tasker.databinding.ItemTaskGroupHeaderBinding
import top.xjunz.tasker.databinding.ItemTaskShowcaseBinding
import top.xjunz.tasker.engine.task.XTask
import top.xjunz.tasker.ktx.*
import top.xjunz.tasker.service.serviceController
import top.xjunz.tasker.task.runtime.LocalTaskManager
import top.xjunz.tasker.task.runtime.LocalTaskManager.isEnabled
import top.xjunz.tasker.task.storage.TaskStorage.X_TASK_FILE_SUFFIX
import top.xjunz.tasker.task.storage.TaskStorage.fileOnStorage
import top.xjunz.tasker.ui.base.BaseFragment
import top.xjunz.tasker.ui.main.ColorScheme
import top.xjunz.tasker.ui.main.MainViewModel
import top.xjunz.tasker.ui.main.ScrollTarget
import top.xjunz.tasker.util.ClickListenerUtil.setNoDoubleClickListener
import top.xjunz.tasker.util.formatTime
import java.io.File
import java.util.*

/**
 * 任务列表条目的统一模型：分组头或任务条目。
 *
 * 顶层声明以便 [TaskShowcaseViewModel] 等公共 API 复用。
 */
sealed class TaskListEntry {

    /**
     * 分组头。group 为 null 表示"未分组"桶。
     */
    class Group(val group: String?, val tasks: List<XTask>) : TaskListEntry()

    /**
     * 任务条目。
     */
    class Task(val task: XTask) : TaskListEntry()
}

/**
 * @author fusion 2026/03/10
 */
abstract class BaseTaskShowcaseFragment : BaseFragment<FragmentTaskShowcaseBinding>(),
    ScrollTarget {

    override val bindingRequiredSuperClassDepth: Int = 2

    protected val viewModel by activityViewModels<TaskShowcaseViewModel>()

    private val mvm by activityViewModels<MainViewModel>()

    protected val taskList = mutableListOf<XTask>()

    protected val adapter = TaskAdapter()

    /**
     * 任务列表是否按分组展示。默认开启；仅当所有任务都未分组时，分组头会自动省略，
     * 行为与未引入分组前保持一致。
     */
    protected var showGroups = true

    /**
     * 分组折叠状态（内存态，按分组名记录；key 为 null 时表示"未分组"桶）。
     */
    private val collapsedGroups = mutableMapOf<String?, Boolean>()

    abstract fun initTaskList(): List<XTask>

    abstract val index: Int

    @SuppressLint("ClickableViewAccessibility")
    protected inner class TaskViewHolder(val binding: ItemTaskShowcaseBinding) :
        ViewHolder(binding.root) {
        init {
            binding.msEnabled.setOnInteractiveCheckedChangedListener { v, isChecked ->
                // Do not toggle the Switch instantly, because we want a confirmation.
                v.isChecked = !isChecked
                getTask(adapterPosition)?.let {
                    onTaskToggleRequested(it)
                }
            }
            binding.ibDelete.setNoDoubleClickListener {
                getTask(adapterPosition)?.let {
                    viewModel.requestDeleteTask.value = it
                }
            }
            binding.ibRun.setNoDoubleClickListener {
                getTask(adapterPosition)?.let {
                    viewModel.requestToggleTask.value = it
                }
            }
            binding.ibSnapshot.setNoDoubleClickListener {
                val task = getTask(adapterPosition) ?: return@setNoDoubleClickListener
                if (LocalTaskManager.getSnapshotCount(task) == 0) {
                    toast(R.string.no_task_snapshots)
                    return@setNoDoubleClickListener
                }
                viewModel.requestTrackTask.value = task
            }
            binding.ibEdit.setNoDoubleClickListener {
                getTask(adapterPosition)?.let {
                    viewModel.requestEditTask.value = it to null
                }
            }
            binding.ibShare.setNoDoubleClickListener {
                val task = getTask(adapterPosition) ?: return@setNoDoubleClickListener
                val origin = task.fileOnStorage
                val target = File(
                    app.getSharedFileCacheDir(),
                    task.title.replace('/', '\\') + X_TASK_FILE_SUFFIX
                )
                origin.copyRecursively(target, true)
                mvm.requestShareFile.value = target
            }
        }
    }

    /**
     * 分组头 ViewHolder：点击头部折叠/展开；Switch 批量启用/禁用该组常驻任务。
     */
    protected inner class GroupViewHolder(val binding: ItemTaskGroupHeaderBinding) :
        ViewHolder(binding.root) {
        init {
            binding.root.setNoDoubleClickListener {
                val pos = adapterPosition
                if (pos < 0 || pos >= entries.size) return@setNoDoubleClickListener
                val group = (entries[pos] as TaskListEntry.Group).group
                collapsedGroups[group] = !(collapsedGroups[group] ?: true)
                rebuildEntries()
                adapter.notifyDataSetChanged()
            }
            binding.msGroupEnabled.setOnInteractiveCheckedChangedListener { v, isChecked ->
                // Do not toggle the Switch instantly, because we want a confirmation.
                v.isChecked = !isChecked
                val pos = adapterPosition
                if (pos < 0 || pos >= entries.size) return@setOnInteractiveCheckedChangedListener
                val group = entries[pos] as TaskListEntry.Group
                val residents = group.tasks.filter { it.isResident }
                if (residents.isEmpty()) return@setOnInteractiveCheckedChangedListener
                val allEnabled = residents.all { it.isEnabled }
                // 复用单任务启停的确认对话框范式；确认后批量切换组内所有常驻任务。
                requireContext().makeSimplePromptDialog(
                    msg = if (allEnabled) {
                        R.string.prompt_disable_task.text
                    } else {
                        R.string.prompt_enable_task.text
                    }
                ) {
                    viewModel.toggleGroup(group)
                }.setNeutralButton(
                    if (allEnabled) R.string.enable_group else R.string.disable_group
                ) { _, _ ->
                    // 中性按钮执行与确认相反的操作：把组内另一半状态的任务也切换掉。
                    residents.forEach { task ->
                        if (allEnabled != task.isEnabled) {
                            viewModel.toggleTask(task)
                        }
                    }
                    viewModel.onGroupToggled.value = group.group
                }.show().also { dialog ->
                    dialog.getButton(android.content.DialogInterface.BUTTON_NEUTRAL)
                        .setTextColor(ColorScheme.colorError)
                }
            }
            // 分组控制页入口：点按调节图标打开 GroupPanelDialog（风控配置/最近信号/统计）
            binding.ibGroupPanel.setNoDoubleClickListener {
                val pos = adapterPosition
                if (pos < 0 || pos >= entries.size) return@setNoDoubleClickListener
                GroupPanelDialog()
                    .init((entries[pos] as TaskListEntry.Group).group)
                    .show(requireActivity().supportFragmentManager)
            }
        }
    }

    /**
     * 当前渲染条目（分组头 + 可见任务），由 [rebuildEntries] 依据 [taskList] 与折叠状态重建。
     */
    protected val entries = mutableListOf<TaskListEntry>()

    /**
     * 由 [taskList] 重建 [entries]。分组按名称稳定排序，"未分组"桶固定放最后；
     * 已折叠的分组只保留分组头。
     */
    protected fun rebuildEntries() {
        entries.clear()
        if (!showGroups) {
            taskList.forEach { entries.add(TaskListEntry.Task(it)) }
            return
        }
        val grouped = linkedMapOf<String?, MutableList<XTask>>()
        taskList.forEach { task ->
            grouped.getOrPut(task.metadata.group) { mutableListOf() }.add(task)
        }
        val named = grouped.keys.filterNotNull().sorted()
        named.forEach { group ->
            val tasks = grouped.getValue(group)
            entries.add(TaskListEntry.Group(group, tasks))
            if (collapsedGroups[group] != true) {
                tasks.forEach { entries.add(TaskListEntry.Task(it)) }
            }
        }
        // 未分组任务归入"其他"组，置于列表最后
        val ungrouped = grouped[null]
        if (!ungrouped.isNullOrEmpty()) {
            entries.add(TaskListEntry.Group(null, ungrouped))
            if (collapsedGroups[null] != true) {
                ungrouped.forEach { entries.add(TaskListEntry.Task(it)) }
            }
        }
    }

    /**
     * 折叠态变化等整体刷新时使用；任务数量与顺序仍由各 Fragment 维护。
     */
    protected fun refreshEntriesAndNotify() {
        rebuildEntries()
        adapter.notifyDataSetChanged()
    }

    /**
     * 分组头中的开关状态：仅当组内全部常驻任务都启用时视为开启，否则关闭。
     */
    private fun isGroupFullyEnabled(group: List<XTask>): Boolean {
        val residents = group.filter { it.isResident }
        if (residents.isEmpty()) return false
        return residents.all { it.isEnabled }
    }

    private val itemTouchHelperCallback =
        object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.DOWN or ItemTouchHelper.UP, 0) {

            override fun isLongPressDragEnabled(): Boolean = !showGroups

            override fun getMovementFlags(
                recyclerView: RecyclerView,
                viewHolder: ViewHolder
            ): Int {
                // 分组模式下条目跨越分组移动会打乱分组结构，禁用拖拽。
                if (showGroups) return 0
                return super.getMovementFlags(recyclerView, viewHolder)
            }

            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: ViewHolder,
                target: ViewHolder
            ): Boolean {
                val from = viewHolder.adapterPosition
                val to = target.adapterPosition
                if (from < 0 || to < 0) return false
                if (showGroups) return false
                Collections.swap(taskList, from, to)
                adapter.notifyItemMoved(from, to)
                return true
            }

            override fun onSwiped(viewHolder: ViewHolder, direction: Int) {
                /* no-op */
            }

        }

    companion object {
        const val PAYLOAD_ENABLED_STATUS = 1
        const val VIEW_TYPE_TASK = 0
        const val VIEW_TYPE_GROUP_HEADER = 1
    }

    /**
     * 将 adapter position 解析为任务对象；分组头位置返回 null。
     */
    private fun getTask(position: Int): XTask? {
        if (position < 0 || position >= entries.size) return null
        val entry = entries[position]
        return (entry as? TaskListEntry.Task)?.task
    }

    protected inner class TaskAdapter : RecyclerView.Adapter<ViewHolder>() {

        override fun getItemViewType(position: Int): Int {
            return when (entries.getOrNull(position)) {
                is TaskListEntry.Group -> VIEW_TYPE_GROUP_HEADER
                else -> VIEW_TYPE_TASK
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            return when (viewType) {
                VIEW_TYPE_GROUP_HEADER -> GroupViewHolder(
                    ItemTaskGroupHeaderBinding.inflate(
                        requireActivity().layoutInflater, parent, false
                    )
                )

                else -> TaskViewHolder(
                    ItemTaskShowcaseBinding.inflate(
                        requireActivity().layoutInflater, parent, false
                    )
                )
            }
        }

        private fun bindEnabledState(
            animate: Boolean,
            task: XTask,
            b: ItemTaskShowcaseBinding
        ) {
            b.container.strokeColor = com.google.android.material.R.attr.colorOutline.attrColor
            b.msEnabled.isChecked = task.isEnabled
            if (task.isEnabled) {
                b.msEnabled.setText(R.string.is_enabled)
                if (serviceController.isServiceRunning) {
                    b.wave.fadeIn()
                    b.ibSnapshot.isVisible = true
                    b.container.strokeColor = ColorScheme.colorPrimary
                    b.container.cardElevation = 1.dpFloat
                } else {
                    b.wave.fadeOut(animate)
                }
            } else {
                b.msEnabled.setText(R.string.not_is_enabled)
                b.wave.fadeOut(animate)
            }
            if (task.isOneshot) {
                b.ibSnapshot.isVisible = true
            }
            if (task.isEnabled) {
                val pauseInfo = LocalTaskManager.getTaskPauseInfo(task)
                val start = pauseInfo[0]
                val duration = pauseInfo[1]
                if (start != -1L) {
                    b.tvLabel.isVisible = true
                    b.tvLabel.text =
                        R.string.format_pause_until.format((start + duration).formatTime())
                } else {
                    b.tvLabel.isVisible = false
                }
            } else {
                b.tvLabel.isVisible = false
            }
        }

        private fun bindGroupHeader(group: TaskListEntry.Group, b: ItemTaskGroupHeaderBinding) {
            val name = group.group ?: R.string.ungrouped.str
            b.tvGroupName.text =
                R.string.format_group_task_count.format(name, group.tasks.size)
            b.ivExpand.setImageResource(
                if (collapsedGroups[group.group] == true) R.drawable.ic_baseline_expand_more_24
                else R.drawable.ic_baseline_expand_less_24
            )
            val hasResidents = group.tasks.any { it.isResident }
            b.msGroupEnabled.isInvisible = !hasResidents
            if (hasResidents) {
                b.msGroupEnabled.isChecked = isGroupFullyEnabled(group.tasks)
                if (isGroupFullyEnabled(group.tasks)) {
                    b.msGroupEnabled.setText(R.string.is_enabled)
                } else {
                    b.msGroupEnabled.setText(R.string.not_is_enabled)
                }
            }
        }

        override fun onBindViewHolder(
            holder: ViewHolder,
            position: Int,
            payloads: MutableList<Any>
        ) {
            if (payloads.firstOrNull() == PAYLOAD_ENABLED_STATUS) {
                when (val entry = entries.getOrNull(position)) {
                    is TaskListEntry.Task -> if (holder is TaskViewHolder) {
                        bindEnabledState(true, entry.task, holder.binding)
                    }

                    is TaskListEntry.Group -> if (holder is GroupViewHolder) {
                        bindGroupHeader(entry, holder.binding)
                    }

                    else -> super.onBindViewHolder(holder, position, payloads)
                }
            } else {
                super.onBindViewHolder(holder, position, payloads)
            }
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            when (val entry = entries.getOrNull(position)) {
                is TaskListEntry.Group -> (holder as GroupViewHolder).let {
                    bindGroupHeader(entry, it.binding)
                }

                is TaskListEntry.Task -> {
                    val task = entry.task
                    val metadata = task.metadata
                    val b = (holder as TaskViewHolder).binding
                    b.tvTaskName.text = metadata.title
                    if (BuildConfig.DEBUG) {
                        b.tvAuthor.isVisible = true
                        b.tvAuthor.text = task.fileOnStorage.name
                    } else {
                        b.tvAuthor.text = metadata.author
                    }
                    if (metadata.description.isNullOrEmpty()) {
                        b.tvTaskDesc.text = R.string.no_desc_provided.text
                        b.tvTaskDesc.isEnabled = false
                    } else {
                        b.tvTaskDesc.text = metadata.spannedDescription
                        b.tvTaskDesc.isEnabled = true
                    }
                    if (task.isOneshot) {
                        b.msEnabled.isInvisible = true
                    } else if (task.isResident) {
                        b.ibRun.isInvisible = true
                    }
                    // b.tvBadge.isVisible = task.isPreload
                    b.ibSnapshot.isVisible = false
                    bindEnabledState(false, task, b)
                }

                null -> Unit
            }
        }

        override fun getItemCount() = entries.size

    }

    /**
     * 任务启停前的确认入口，子类/分组开关共用；默认转发到全局确认对话框。
     */
    protected open fun onTaskToggleRequested(task: XTask) {
        viewModel.requestToggleTask.value = task
    }

    protected fun togglePlaceholder(visible: Boolean) {
        binding.root.beginAutoTransition(binding.groupPlaceholder, MaterialFadeThrough())
        binding.groupPlaceholder.isVisible = visible
    }

    override fun getScrollTarget(): RecyclerView? {
        return if (isAdded) binding.rvTaskList else null
    }

    protected fun notifyBadgeNumberChanged() {
        mvm.taskNumbers[index].value = taskList.size
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        ItemTouchHelper(itemTouchHelperCallback).attachToRecyclerView(binding.rvTaskList)
        binding.btnPresetTasksShortcut.setNoDoubleClickListener {
            TaskCollectionSelectorDialog().show(requireActivity().supportFragmentManager)
        }
        observe(mvm.appbarHeight) {
            binding.rvTaskList.updatePadding(top = it)
        }
        observe(mvm.paddingBottom) {
            binding.rvTaskList.updatePadding(bottom = it)
        }
        observe(mvm.allTaskLoaded) {
            taskList.clear()
            taskList.addAll(initTaskList())
            rebuildEntries()
            notifyBadgeNumberChanged()
            if (mvm.paddingBottom.isNull()) {
                binding.rvTaskList.doOnPreDraw {
                    binding.rvTaskList.beginAutoTransition(
                        MaterialSharedAxis(MaterialSharedAxis.Z, true)
                    )
                    binding.rvTaskList.adapter = adapter
                }
            } else {
                binding.rvTaskList.adapter = adapter
            }
            if (taskList.isEmpty()) togglePlaceholder(true)
        }
        observe(mvm.isServiceRunning) {
            adapter.notifyItemRangeChanged(0, entries.size, PAYLOAD_ENABLED_STATUS)
        }
        observeTransient(viewModel.onTaskDeleted) {
            val index = taskList.indexOf(it)
            if (index > -1) {
                taskList.removeAt(index)
                refreshEntriesAndNotify()
                if (taskList.isEmpty()) togglePlaceholder(true)
                notifyBadgeNumberChanged()
            }
        }
        observeTransient(viewModel.onTaskUpdated) {
            val idx = taskList.indexOf(it)
            if (idx > -1) {
                taskList[idx] = it
            }
            refreshEntriesAndNotify()
        }
        observeTransient(viewModel.onTaskPauseStateChanged) { cs ->
            val index = taskList.indexOfFirst { it.checksum == cs }
            if (index >= 0) {
                refreshEntriesAndNotify()
            }
        }
        // 分组开关批量切换后，同步刷新受影响任务的启用状态显示
        observeTransient(viewModel.onGroupToggled) {
            refreshEntriesAndNotify()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        LocalTaskManager.setOnTaskPausedStateChangedListener(null)
    }
}
