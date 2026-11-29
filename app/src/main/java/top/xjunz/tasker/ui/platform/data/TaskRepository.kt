/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.data

import top.xjunz.tasker.engine.task.XTask
import top.xjunz.tasker.task.runtime.LocalTaskManager
import top.xjunz.tasker.task.storage.TaskStorage

enum class TaskType {
    RESIDENT,
    ONESHOT,
    UNKNOWN
}

data class TaskItem(
    val id: String,
    val checksum: Long,
    val title: String,
    val description: String?,
    val group: String?,
    val type: TaskType,
    val enabled: Boolean,
    val preload: Boolean,
    val updatedAt: Long
)

/**
 * 只读任务快照；不在 UI 层复制 TaskStorage 的写入语义。
 */
class TaskRepository {

    fun load(): List<TaskItem> {
        return project(TaskStorage.getAllTasks())
    }

    fun project(tasks: List<XTask>): List<TaskItem> {
        val enabled = LocalTaskManager.getEnabledResidentTasks().toSet()
        return tasks.map { task -> projectMetadata(task.metadata, task in enabled) }
            .sortedWith(compareBy<TaskItem> { it.group ?: "\uFFFF" }.thenBy { it.title })
    }

    fun projectMetadata(metadata: XTask.Metadata, enabled: Boolean): TaskItem {
        return TaskItem(
            id = metadata.identifier,
            checksum = metadata.checksum,
            title = metadata.title,
            description = metadata.description,
            group = metadata.group,
            type = when (metadata.taskType) {
                XTask.TYPE_RESIDENT -> TaskType.RESIDENT
                XTask.TYPE_ONESHOT -> TaskType.ONESHOT
                else -> TaskType.UNKNOWN
            },
            enabled = enabled,
            preload = metadata.isPreload,
            updatedAt = metadata.modificationTimestamp
        )
    }

    private fun XTask.toItem(enabled: Boolean): TaskItem = projectMetadata(metadata, enabled)
}
