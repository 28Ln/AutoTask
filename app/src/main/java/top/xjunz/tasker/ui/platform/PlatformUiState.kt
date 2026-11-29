/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform

import top.xjunz.tasker.task.applet.option.AppletOptionFactory
import top.xjunz.tasker.task.storage.TaskStorage
import top.xjunz.tasker.ui.platform.data.InboxItem
import top.xjunz.tasker.ui.platform.data.InboxRepository
import top.xjunz.tasker.ui.platform.data.LlmRepository
import top.xjunz.tasker.ui.platform.data.LlmState
import top.xjunz.tasker.ui.platform.data.RunItem
import top.xjunz.tasker.ui.platform.data.RunRepository
import top.xjunz.tasker.ui.platform.data.ServiceRepository
import top.xjunz.tasker.ui.platform.data.ServiceState
import top.xjunz.tasker.ui.platform.data.SignalRepository
import top.xjunz.tasker.ui.platform.data.SignalState
import top.xjunz.tasker.ui.platform.data.TaskItem
import top.xjunz.tasker.ui.platform.data.TaskRepository
import top.xjunz.tasker.ui.platform.data.TaskType
import top.xjunz.tasker.ui.platform.data.TemplatePackageItem
import top.xjunz.tasker.ui.platform.data.TemplateRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 页面只从这里取数；不直接读 TaskStorage / Preferences / serviceController。
 */
data class PlatformUiState(
    val loadedAt: Long,
    val tasks: List<TaskItem>,
    val runs: List<RunItem>,
    val inbox: List<InboxItem>,
    val service: ServiceState,
    val templates: List<TemplatePackageItem>,
    val signal: SignalState,
    val llm: LlmState
) {
    val enabledTaskCount: Int get() = tasks.count { it.enabled }
    val residentTaskCount: Int get() = tasks.count { it.type == TaskType.RESIDENT && it.enabled }
    val activeRunCount: Int get() = runs.count { it.running }
    val inboxCount: Int get() = inbox.size
}

/**
 * 七个 repository 的唯一聚合入口。只读现有数据源，不改 .xtsk 格式与 TaskStorage schema。
 */
class PlatformStateRepository(
    private val taskRepository: TaskRepository = TaskRepository(),
    private val runRepository: RunRepository = RunRepository(),
    private val inboxRepository: InboxRepository = InboxRepository(),
    private val serviceRepository: ServiceRepository = ServiceRepository(),
    private val templateRepository: TemplateRepository = TemplateRepository(),
    private val signalRepository: SignalRepository = SignalRepository(),
    private val llmRepository: LlmRepository = LlmRepository()
) {

    suspend fun load(): PlatformUiState = loadMutex.withLock {
        AppletOptionFactory.preloadIfNeeded()
        if (!TaskStorage.storageTaskLoaded) {
            TaskStorage.loadAllTasks()
        }
        val storedTasks = TaskStorage.getAllTasks()
        PlatformUiState(
            loadedAt = System.currentTimeMillis(),
            tasks = taskRepository.project(storedTasks),
            runs = runRepository.load(storedTasks),
            inbox = inboxRepository.load(),
            service = serviceRepository.load(),
            templates = templateRepository.load(),
            signal = signalRepository.load(),
            llm = llmRepository.load()
        ).let(DebugStateOverride::apply)
    }

    private companion object {
        /**
         * Live Bar 与工具页会在同一启动窗口并发取状态；TaskStorage.loadAllTasks
         * 不是可重入的，必须串行化首次加载，避免重复读文件与重复 addTask。
         */
        val loadMutex = Mutex()
    }
}
