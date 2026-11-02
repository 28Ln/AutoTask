/*
 * Copyright (c) 2026 fusion project - signal criterion registry.
 */

package top.xjunz.tasker.task.applet.option.registry

import top.xjunz.tasker.R
import top.xjunz.tasker.engine.runtime.TaskRuntime
import top.xjunz.tasker.task.applet.anno.AppletOrdinal
import top.xjunz.tasker.task.applet.criterion.LatestSignalCriterion
import top.xjunz.tasker.task.applet.criterion.SignalReceivedCriterion
import top.xjunz.tasker.task.signal.SignalHub

/**
 * 平台信号判定注册表（fusion 新增，ID 0x5B）：
 * - [signalReceived]：「收到信号时」，对应 [SignalHub] 注入的
 *   [top.xjunz.tasker.engine.runtime.Event.EVENT_SIGNAL_RECEIVED] 事件；
 * - [latestSignalParams]：「最新信号参数」，读取分组最近一次信号的 params JSON。
 *
 * @author fusion 2026/11/2
 */
class SignalCriterionRegistry(id: Int) : AppletOptionRegistry(id) {

    @AppletOrdinal(0x0000)
    val signalReceived = appletOption(R.string.on_signal_received) {
        SignalReceivedCriterion()
    }.withValueArgument<String>(R.string.signal_name_expected)
        .withHelperText(R.string.tip_on_signal_received)
        .withResult<String>(R.string.signal_params_json)
        .hasCompositeTitle()

    @AppletOrdinal(0x0001)
    val latestSignalParams = appletOption(R.string.latest_signal_params) {
        LatestSignalCriterion { runtime -> groupOfRuntime(runtime) }
    }.withValueArgument<String>(R.string.signal_name_expected)
        .withHelperText(R.string.tip_latest_signal_params)
        .withResult<String>(R.string.signal_params_json)
        .hasCompositeTitle()

    companion object {
        /**
         * 取当前运行时任务所属的分组。信号参数注入按分组缓存，
         * 任务未声明分组时返回 null（判定不命中）。
         */
        fun groupOfRuntime(runtime: TaskRuntime): String? {
            return runtime.attachingTask.metadata.group
                ?: SignalHub.lastSignalByGroup.keys.firstOrNull()
        }
    }
}
