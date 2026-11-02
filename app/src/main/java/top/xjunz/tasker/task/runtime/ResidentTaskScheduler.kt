/*
 * Copyright (c) 2022 xjunz. All rights reserved.
 */

package top.xjunz.tasker.task.runtime

import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import top.xjunz.shared.trace.logcat
import top.xjunz.tasker.engine.runtime.Event
import top.xjunz.tasker.engine.runtime.TaskRuntime
import top.xjunz.tasker.engine.runtime.TaskRuntime.Companion.obtainTaskRuntime
import top.xjunz.tasker.engine.runtime.ValueRegistry
import top.xjunz.tasker.engine.task.EventDispatcher
import top.xjunz.tasker.engine.task.TaskManager
import top.xjunz.tasker.engine.task.TaskScheduler
import top.xjunz.tasker.engine.task.XTask
import kotlin.coroutines.CoroutineContext

/**
 * @author xjunz 2022/08/05
 */
class ResidentTaskScheduler(private val taskManager: TaskManager<*, *>) : EventDispatcher.Callback,
    TaskScheduler<Array<Event>>() {

    companion object {
        const val MAX_ENABLED_RESIDENT_TASKS = Int.MAX_VALUE
    }

    override val taskType: Int = XTask.TYPE_RESIDENT

    /**
     * 确认放行执行器（fusion：风控确认流程接线点）。
     * 由 [top.xjunz.tasker.task.risk.SignalHub.executionLauncher] 在
     * initEventDispatcher 时赋值指向 [launchConfirmedTask]。
     */
    var executionLauncher: ((task: XTask, events: Array<Event>) -> Unit)? = null

    override val coroutineContext: CoroutineContext =
        Dispatchers.Default + CoroutineName("ResidentTaskScope") + SupervisorJob()

    override fun suppressAll() {
        taskManager.getEnabledResidentTasks().forEach {
            it.halt(false)
        }
    }

    override fun scheduleTasks(
        tasks: List<XTask>,
        arg: Array<Event>,
        listener: XTask.TaskStateListener?
    ) {
        if (isSuppressed) return
        val registry = ValueRegistry()
        val signal = top.xjunz.tasker.task.risk.SignalHub.signalNameOf(arg)
        for (task in tasks) {
            check(task.metadata.taskType == taskType) {
                "Unsupported task type!"
            }
            // fusion：信号路由前的分组风控闸门（冷却/预算/确认），拒绝时内部已审计(risk_deny)并记录信号
            val group = task.metadata.group ?: top.xjunz.tasker.task.risk.SignalHub.GROUP_DEFAULT
            if (!top.xjunz.tasker.task.risk.SignalHub.admit(group, signal, task, arg)) continue
            if (!task.isExecuting || task.isSuspending) {
                val argHash = arg.contentHashCode()
                // Too hot, do not touch it now!
                if (task.isOverheat(argHash)) continue
                launch {
                    task.previousArgumentHash = argHash
                    task.setStateListener(listener)
                    top.xjunz.tasker.task.risk.SignalHub.notifyExecuted(group)
                    task.launch(obtainTaskRuntime(task, registry, arg))
                }
            } else {
                task.getRuntime()?.onNewEvents(arg)
            }
        }
    }

    /**
     * 执行一条已通过用户确认放行的任务（fusion：风控确认流程出口）。
     * 由 [top.xjunz.tasker.task.risk.SignalHub] 在用户点按确认通知后经
     * [top.xjunz.tasker.task.risk.SignalHub.executionLauncher] 调用，不再重复风控检查
     * （放行本身即用户授权），但仍执行冷却计数（notifyExecuted）以维持预算语义。
     */
    fun launchConfirmedTask(task: XTask, arg: Array<Event>) {
        if (isSuppressed) return
        val group = task.metadata.group ?: top.xjunz.tasker.task.risk.SignalHub.GROUP_DEFAULT
        launch {
            task.setStateListener(listener)
            top.xjunz.tasker.task.risk.SignalHub.notifyExecuted(group)
            task.launch(obtainTaskRuntime(task, ValueRegistry(), arg))
        }
    }

    private fun getResidentTasks(): List<XTask> {
        return taskManager.getEnabledResidentTasks()
    }

    override fun onEvents(events: Array<Event>) {
        scheduleTasks(getResidentTasks(), events, listener)
    }

    private val listener = object : XTask.TaskStateListener {
        override fun onTaskStarted(runtime: TaskRuntime) {
            super.onTaskStarted(runtime)
            logcat("\n\n")
            logcat("******** $runtime Started[${Thread.currentThread()}] ********")
        }

        override fun onTaskError(runtime: TaskRuntime, t: Throwable) {
            super.onTaskError(runtime, t)
            logcat(t.stackTraceToString())
            logcat("-------- $runtime Error --------")
        }

        override fun onTaskFailure(runtime: TaskRuntime) {
            super.onTaskFailure(runtime)
            logcat("-------- $runtime Failure --------")
        }

        override fun onTaskSuccess(runtime: TaskRuntime) {
            super.onTaskSuccess(runtime)
            logcat("-------- $runtime Success --------")
        }

        override fun onTaskCancelled(runtime: TaskRuntime) {
            super.onTaskCancelled(runtime)
            logcat("-------- $runtime Cancelled --------")
        }
    }
}