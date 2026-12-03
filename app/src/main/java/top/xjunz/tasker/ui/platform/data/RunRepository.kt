/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.data

import top.xjunz.tasker.Preferences
import top.xjunz.tasker.core.AppConfig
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
 * 运行记录优先读持久化 JSONL，再合并 [LocalTaskManager] 的内存快照。
 *
 * 内存快照只保留最近 10 条/任务且进程死亡即丢；RunStore 负责跨进程追溯。
 * 同一 id 以内存快照为准（它可能有更新的 running/last-step 状态）。
 */
class RunRepository {

    fun load(tasks: List<XTask> = TaskStorage.getAllTasks()): List<RunItem> {
        val snapshotDays = safeSetting(
            { Preferences.snapshotRetentionDays },
            AppConfig.Diagnostics.SNAPSHOT_RETENTION_DAYS
        )
        val logDays = safeSetting(
            { Preferences.logRetentionDays },
            AppConfig.Diagnostics.LOG_RETENTION_DAYS
        )
        val snapshotCutoff = System.currentTimeMillis() - snapshotDays.coerceAtLeast(1) * 86_400_000L
        tasks.forEach { it.trimSnapshots(snapshotCutoff) }
        val live = tasks.flatMap { task -> snapshotsOf(task) }
        val persisted = RunStore.load(retentionDays = logDays)
        return (persisted + live)
            .distinctBy { it.id }
            .sortedByDescending { it.startedAt }
    }

    /**
     * JVM contract tests construct RunRepository without an Application. Fall
     * back to AppConfig defaults instead of making the page unreadable.
     */
    private fun safeSetting(read: () -> Int, fallback: Int): Int =
        try {
            read()
        } catch (_: Throwable) {
            fallback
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
