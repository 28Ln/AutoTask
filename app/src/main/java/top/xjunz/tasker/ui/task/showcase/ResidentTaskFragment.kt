/*
 * Copyright (c) 2026 fusion. All rights reserved.
 */

package top.xjunz.tasker.ui.task.showcase

import android.os.Bundle
import android.view.View
import androidx.recyclerview.widget.DiffUtil
import top.xjunz.tasker.engine.task.XTask
import top.xjunz.tasker.ktx.observeTransient
import top.xjunz.tasker.task.runtime.LocalTaskManager.isEnabled
import top.xjunz.tasker.task.storage.TaskStorage

/**
 * @author fusion 2026/03/10
 */
class ResidentTaskFragment : BaseTaskShowcaseFragment() {

    private val taskComparator = Comparator<XTask> { o1, o2 ->
        var ret = o1.isEnabled.compareTo(o2.isEnabled)
        if (ret == 0) {
            ret = (o1.metadata.group ?: "").compareTo(o2.metadata.group ?: "")
        }
        if (ret == 0) {
            ret = -o1.metadata.modificationTimestamp.compareTo(o2.metadata.modificationTimestamp)
        }
        return@Comparator ret
    }

    override fun initTaskList(): List<XTask> {
        return TaskStorage.getResidentTasks().sortedWith(taskComparator)
    }

    override val index: Int = 1

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        observeTransient(viewModel.onNewTaskAdded) {
            // This may happen when the page is not yet enter its stage while
            // a new task is added.
            if (taskList.contains(it)) return@observeTransient
            if (it.metadata.taskType != XTask.TYPE_RESIDENT) return@observeTransient
            taskList.add(it)
            if (taskList.size == 1) togglePlaceholder(false)
            // adapter.notifyItemInserted(taskList.lastIndex)
            notifyBadgeNumberChanged()
            updateList(it)
        }
        observeTransient(viewModel.onTaskToggled) {
            updateList(it)
        }
    }

    private fun updateList(task: XTask) {
        oldEntries.clear()
        oldEntries.addAll(entries)
        taskList.sortWith(taskComparator)
        rebuildEntries()
        val diffCallback = object : DiffUtil.Callback() {
            override fun getOldListSize(): Int {
                return oldEntries.size
            }

            override fun getNewListSize(): Int {
                return entries.size
            }

            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                return sameEntry(oldEntries[oldItemPosition], entries[newItemPosition])
            }

            override fun areContentsTheSame(
                oldItemPosition: Int,
                newItemPosition: Int
            ): Boolean {
                val old = oldEntries[oldItemPosition]
                val new = entries[newItemPosition]
                if (old is TaskListEntry.Group && new is TaskListEntry.Group) {
                    // 分组头的任务集合不变即视为内容相同；启用状态变化走 payload 刷新
                    return old.tasks.size == new.tasks.size
                            && old.tasks.all { o ->
                        val n = new.tasks.firstOrNull { it === o } ?: return@all false
                        o.isEnabled == n.isEnabled
                    }
                }
                if (old is TaskListEntry.Task && new is TaskListEntry.Task) {
                    return old.task === new.task && old.task.isEnabled == new.task.isEnabled
                }
                return false
            }

            override fun getChangePayload(oldItemPosition: Int, newItemPosition: Int): Any {
                return PAYLOAD_ENABLED_STATUS
            }
        }
        DiffUtil.calculateDiff(diffCallback, true).dispatchUpdatesTo(adapter)
    }

    /**
     * 判断两个条目是否代表同一实体（同任务或同分组）。
     */
    private fun sameEntry(a: TaskListEntry, b: TaskListEntry): Boolean {
        if (a is TaskListEntry.Group && b is TaskListEntry.Group) return a.group == b.group
        if (a is TaskListEntry.Task && b is TaskListEntry.Task) return a.task === b.task
        return false
    }

    private val oldEntries = mutableListOf<TaskListEntry>()
}
