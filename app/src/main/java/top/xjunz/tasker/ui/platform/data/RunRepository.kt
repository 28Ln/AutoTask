/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.data

import top.xjunz.tasker.engine.applet.base.Applet
import top.xjunz.tasker.engine.applet.base.Flow
import top.xjunz.tasker.engine.task.TaskSnapshot
import top.xjunz.tasker.engine.task.XTask
import top.xjunz.tasker.task.runtime.LocalTaskManager
import top.xjunz.tasker.task.storage.TaskStorage

data class RunItem(
    val id: String,
    val taskId: String,
    val taskTitle: String,
    val startedAt: Long,
    val endedAt: Long,
    val successful: Boolean,
    val running: Boolean,
    val durationMs: Long?,
    val log: String?,
    val completedSteps: Int = 0,
    val totalSteps: Int = 0,
    val currentStep: String? = null
)

/**
 * 运行记录来自 [LocalTaskManager] 的 TaskSnapshot，与任务列表共用同一份任务对象。
 */
class RunRepository {

    fun load(tasks: List<XTask> = TaskStorage.getAllTasks()): List<RunItem> {
        return tasks.flatMap { task -> snapshotsOf(task) }
            .sortedByDescending { it.startedAt }
    }

    fun projectSnapshot(task: XTask, snapshot: TaskSnapshot): RunItem {
        val flow = task.flow
        val totalSteps = flow?.let(::countLeafSteps) ?: 0
        var completedSteps = snapshot.successes.size
        var currentStep: String? = null
        if (flow != null) {
            runCatching { snapshot.loadApplets(flow) }.onSuccess {
                completedSteps = snapshot.succeededApplets.count { it !is Flow }
                currentStep = snapshot.currentApplet?.let(::stepLabel)
            }
        }
        return RunItem(
            id = snapshot.id.ifBlank { "${task.metadata.identifier}-${snapshot.startTimestamp}" },
            taskId = task.metadata.identifier,
            taskTitle = task.title,
            startedAt = snapshot.startTimestamp,
            endedAt = snapshot.endTimestamp,
            successful = snapshot.isSuccessful,
            running = snapshot.isRunning,
            durationMs = if (snapshot.isRunning) null else snapshot.duration.toLong(),
            log = snapshot.log,
            completedSteps = completedSteps.coerceAtMost(totalSteps),
            totalSteps = totalSteps,
            currentStep = currentStep
        )
    }

    fun projectSnapshot(taskId: String, taskTitle: String, snapshot: TaskSnapshot): RunItem {
        return RunItem(
            id = snapshot.id.ifBlank { "$taskId-${snapshot.startTimestamp}" },
            taskId = taskId,
            taskTitle = taskTitle,
            startedAt = snapshot.startTimestamp,
            endedAt = snapshot.endTimestamp,
            successful = snapshot.isSuccessful,
            running = snapshot.isRunning,
            durationMs = if (snapshot.isRunning) null else snapshot.duration.toLong(),
            log = snapshot.log
        )
    }

    private fun countLeafSteps(flow: Flow): Int = flow.sumOf { applet ->
        if (applet is Flow) countLeafSteps(applet) else 1
    }

    private fun stepLabel(applet: Applet): String {
        return applet.comment?.takeIf { it.isNotBlank() } ?: applet.toString()
    }

    private fun snapshotsOf(task: XTask): List<RunItem> {
        // Only tasks registered with LocalTaskManager (resident/one-shot) have snapshots.
        // getAllSnapshots(requireTask) throws for a task that was never enabled.
        if (LocalTaskManager.getSnapshotCount(task) == 0) return emptyList()
        return LocalTaskManager.getAllSnapshots(task).map { snapshot ->
            projectSnapshot(task, snapshot)
        }
    }
}
