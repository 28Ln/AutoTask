/*
 * Copyright (c) 2026 AutoTask platform.
 *
 * DEBUG-ONLY fixture harness. Compiled into debug builds only (src/debug); never in
 * src/main, never in release. Provides boundary-state UI datasets for screenshot
 * acceptance. The production data path keeps reading the real repositories; this only
 * substitutes the aggregate [PlatformUiState] when the toggle file `files/ui_fixture.mode`
 * exists, and the evidence captured under it is labelled SIMULATED.
 */

package top.xjunz.tasker.ui.platform.fixture

import top.xjunz.tasker.app
import top.xjunz.tasker.ui.platform.PlatformUiState
import top.xjunz.tasker.ui.platform.data.RunItem
import top.xjunz.tasker.ui.platform.data.TaskItem
import top.xjunz.tasker.ui.platform.data.TaskType
import java.io.File

object DebugStateFixtures {

    private const val TOGGLE_FILE = "ui_fixture.mode"

    private val toggle: String?
        get() = runCatching {
            val f = File(app.filesDir, TOGGLE_FILE)
            if (f.exists()) f.readText().trim().ifBlank { null } else null
        }.getOrNull()

    fun apply(state: PlatformUiState): PlatformUiState {
        val mode = toggle ?: return state
        return when {
            mode.startsWith("error") -> throw IllegalStateException("ui fixture: forced load error")
            mode.startsWith("empty") -> state.copy(tasks = emptyList(), runs = emptyList())
            mode.startsWith("idle") -> state.copy(
                service = state.service.copy(running = true),
                runs = emptyList()
            )
            mode.startsWith("running") -> state.withRunningRun()
            mode.startsWith("tasks220") -> state.withTasks(220, groups = 6)
            mode.startsWith("tasks48") -> state.withTasks(48, groups = 6)
            mode.startsWith("logs2000") -> state.withLogs(2000)
            else -> state
        }
    }

    private fun PlatformUiState.withRunningRun(): PlatformUiState {
        val now = System.currentTimeMillis()
        // 冻结起始时间：toggle 文件可写 "running:<epochMs>"，保证多次 reload 计时不重置。
        val startedAt = toggle?.substringAfter(':', "")?.toLongOrNull() ?: (now - 42_000)
        val task = tasks.firstOrNull() ?: fakeTask(0)
        val run = RunItem(
            id = "fixture-running",
            taskId = task.id,
            taskTitle = task.title,
            startedAt = startedAt,
            endedAt = 0,
            successful = false,
            running = true,
            durationMs = null,
            log = null,
            completedSteps = 2,
            totalSteps = 6,
            currentStep = "点击「下跌」"
        )
        return copy(
            tasks = if (tasks.isEmpty()) listOf(task) else tasks,
            runs = listOf(run) + runs
        )
    }

    private fun PlatformUiState.withTasks(count: Int, groups: Int): PlatformUiState {
        val names = listOf("日常", "内容", "系统", "工具", "事件合约", "归档")
        val list = (0 until count).map { i ->
            val group = names[i % groups]
            val resident = i % 3 != 0
            TaskItem(
                id = "fixture-$i",
                checksum = 1000L + i,
                title = "示例任务 $i · $group",
                description = "边界样本数据（SIMULATED）",
                group = group,
                type = if (resident) TaskType.RESIDENT else TaskType.ONESHOT,
                enabled = resident && i % 5 != 0,
                preload = false,
                updatedAt = System.currentTimeMillis() - i * 60_000L
            )
        }
        return copy(tasks = list)
    }

    private fun PlatformUiState.withLogs(count: Int): PlatformUiState {
        val now = System.currentTimeMillis()
        val logs = (0 until count).map { i ->
            RunItem(
                id = "fixture-run-$i",
                taskId = "fixture-$i",
                taskTitle = "示例运行 $i",
                startedAt = now - i * 60_000L,
                endedAt = now - i * 60_000L + 1_900L,
                successful = i % 7 != 0,
                running = false,
                durationMs = 1_900L,
                log = "step ok",
                completedSteps = 6,
                totalSteps = 6,
                currentStep = null
            )
        }
        return copy(runs = logs)
    }

    private fun fakeTask(i: Int) = TaskItem(
        id = "fixture-$i",
        checksum = 1000L + i,
        title = "示例任务 $i",
        description = "SIMULATED",
        group = "日常",
        type = TaskType.RESIDENT,
        enabled = true,
        preload = false,
        updatedAt = System.currentTimeMillis()
    )
}
