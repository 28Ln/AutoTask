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
        private const val TAG = "ResidentTaskScheduler"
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
        dispatch(tasks, arg, listener)
    }
    /**
     * 一次派发的完整结果。调用方（HTTP 接口）需要区分「真的执行了」与
     * 「进了确认队列 / 被风控拒 / 因任务忙碌被丢弃」——四者都返回 200 但语义完全不同。
     * 审计 N4：此前只返回一个 int，开启「执行前确认」时接口报 `dispatched:0`，
     * 与「没命中任何任务」无法区分。
     */
    class DispatchResult(
        /** 真正启动了运行时（或成功向 WaitFor 注入了事件）的任务数 */
        val admitted: Int,
        /** 进入待用户确认队列的任务数 */
        val queuedForConfirm: Int,
        /** 被冷却/预算拒绝的任务数 */
        val denied: Int,
        /** 因任务正在执行且无 WaitFor 可注入而被丢弃的任务数（审计 N1） */
        val droppedBusy: Int,
        /** 同组同信号被幂等闸门拦截的任务数（审计 D05） */
        val deduped: Int = 0,
    ) {
        val total get() = admitted + queuedForConfirm + denied + droppedBusy + deduped
    }

    /** D05：同组同信号只允许一次派发；跨批短窗口也拦截。 */
    private val dispatchGate = top.xjunz.tasker.task.signal.GroupSignalGate()

    /**
     * 事件驱动的常驻任务派发。
     *
     * fusion：这是全系统唯一的任务执行入口。系统事件（[onEvents]）与平台信号
     * （[top.xjunz.tasker.task.signal.SignalHub]）都必须经过这里，否则
     * [top.xjunz.tasker.task.risk.SignalHub.admit] 的风控闸门（冷却/预算/人工确认）
     * 会被旁路——这正是审计 P0-3 的成因。
     */
    fun dispatch(
        tasks: List<XTask>,
        arg: Array<Event>,
        listener: XTask.TaskStateListener? = this.listener
    ): DispatchResult {
        if (isSuppressed) return DispatchResult(0, 0, 0, 0)
        val registry = ValueRegistry()
        val signal = top.xjunz.tasker.task.risk.SignalHub.signalNameOf(arg)
        val isSignalDispatch = arg.any { it.type == Event.EVENT_SIGNAL_RECEIVED }
        var admitted = 0
        var queued = 0
        var denied = 0
        var droppedBusy = 0
        var deduped = 0
        for (task in tasks) {
            // 跳过类型不符的任务，而不是抛异常中断整批派发：
            // 一个混入的一次性任务不应让同批的常驻任务全部丢失（审计 P0-2）。
            if (task.metadata.taskType != taskType) {
                logcat("$TAG skip non-resident task ${task.title}")
                continue
            }
            val group = task.metadata.group ?: top.xjunz.tasker.task.risk.SignalHub.GROUP_DEFAULT

            // 忙碌判定必须**先于** admit：admit 会记录信号命中（hit=true）并可能
            // 排队等待确认。若先 admit 再发现任务根本收不到事件，风控账本就会把
            // 一次从未发生的执行记成「命中」，冷却与预算被白白消耗。（审计 N1）
            if (task.isExecuting && !task.isSuspending) {
                // 只有在 WaitFor 上挂起的运行时才能真正接收新事件；
                // TaskRuntime.onNewEvents 在 waitingFor == null 时是空操作。
                // BN 下单任务结构为 rootFlow[preload, when, do]，没有 WaitFor，
                // 所以这里以前「调用 onNewEvents + admitted++」等于谎报成功。
                if (task.getRuntime()?.waitingFor != null) {
                    task.getRuntime()?.onNewEvents(arg)
                    admitted++
                } else {
                    logcat("$TAG drop signal for busy task ${task.title} (no WaitFor pending)")
                    droppedBusy++
                }
                continue
            }

            // D05：同组同信号只放行一次。必须在 admit 之前拦截，否则第二条
            // 信号会把冷却/预算账本再消耗一次，且后续任务仍会 launch。
            if (isSignalDispatch && !dispatchGate.tryAcquire(group, signal)) {
                logcat("$TAG dedupe signal $signal for group $group (${task.title})")
                deduped++
                continue
            }

            // fusion：信号路由前的分组风控闸门（冷却/预算/确认），拒绝时内部已审计(risk_deny)并记录信号
            when (top.xjunz.tasker.task.risk.SignalHub.admit(group, signal, task, arg)) {
                top.xjunz.tasker.task.risk.SignalHub.AdmitResult.DENY -> {
                    denied++
                    continue
                }
                top.xjunz.tasker.task.risk.SignalHub.AdmitResult.QUEUED_CONFIRM -> {
                    queued++
                    continue
                }
                top.xjunz.tasker.task.risk.SignalHub.AdmitResult.ALLOW -> Unit
            }
            val argHash = arg.contentHashCode()
            // Too hot, do not touch it now!
            if (task.isOverheat(argHash)) {
                logcat("$TAG skip overheated task ${task.title}")
                continue
            }
            admitted++
            // D05：同步记账后再异步 launch；原实现把 notifyExecuted 放在 launch
            // 内，同批第二个任务在记账前就通过了 admit。
            top.xjunz.tasker.task.risk.SignalHub.notifyExecuted(group)
            launch {
                task.previousArgumentHash = argHash
                task.setStateListener(listener)
                task.launch(obtainTaskRuntime(task, registry, arg))
            }
        }
        return DispatchResult(admitted, queued, denied, droppedBusy, deduped)
    }

    /**
     * 执行一条已通过用户确认放行的任务（fusion：风控确认流程出口）。
     * 由 [top.xjunz.tasker.task.risk.SignalHub] 在用户点按确认通知后经
     * [top.xjunz.tasker.task.risk.SignalHub.executionLauncher] 调用，不再重复风控检查
     * （放行本身即用户授权），但仍执行冷却计数（notifyExecuted）以维持预算语义。
     *
     * 审计 P1-8：补上类型校验与执行态去重——确认队列可能积压多条，若任务已在执行，
     * 直接注入事件而不是再起一个 runtime。
     */
    fun launchConfirmedTask(task: XTask, arg: Array<Event>) {
        if (isSuppressed) return
        if (task.metadata.taskType != taskType) {
            logcat("$TAG skip confirmed non-resident task ${task.title}")
            return
        }
        // notifyExecuted 已由 risk.SignalHub.onUserConfirmed 调用，此处不再重复计数
        if (task.isExecuting && !task.isSuspending) {
            // 与 dispatch 同理：只有 WaitFor 挂起中的运行时才能接收新事件（审计 N1）
            if (task.getRuntime()?.waitingFor != null) {
                task.getRuntime()?.onNewEvents(arg)
            } else {
                logcat("$TAG drop confirmed signal for busy task ${task.title} (no WaitFor pending)")
            }
            return
        }
        launch {
            task.setStateListener(listener)
            task.launch(obtainTaskRuntime(task, ValueRegistry(), arg))
        }
    }

    private fun getResidentTasks(): List<XTask> {
        return taskManager.getEnabledResidentTasks()
    }

    override fun onEvents(events: Array<Event>) {
        // 系统事件的返回值无人消费，丢弃 DispatchResult 即可。
        dispatch(getResidentTasks(), events, listener)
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