/*
 * Copyright (c) 2026 fusion project - signal criterion.
 */

package top.xjunz.tasker.task.applet.criterion

import top.xjunz.tasker.engine.applet.base.Applet
import top.xjunz.tasker.engine.applet.base.AppletResult
import top.xjunz.tasker.engine.runtime.Event
import top.xjunz.tasker.engine.runtime.TaskRuntime
import top.xjunz.tasker.task.signal.SignalHub

/**
 * 「收到信号时」判定（fusion 新增）：
 *
 * 在 resident 任务的 When/事件过滤流内使用。当 [TaskRuntime.onNewEvents] 注入了
 * [Event.EVENT_SIGNAL_RECEIVED]（由 SignalHub 分发）时命中：
 *
 * - 单值参数 = 期望的信号名（留空 = 任意信号均命中）；
 * - 命中时把完整信号 JSON（含 group/signal/params）作为 withResult 暴露，
 *   供下游规则以引用方式取用。
 *
 * @author fusion 2026/11/2
 */
class SignalReceivedCriterion() : Applet() {

    @Deprecated("Only for compatibility use.")
    override val isValueInnate: Boolean = true

    override var relation: Int = REL_OR

    override suspend fun apply(runtime: TaskRuntime): AppletResult {
        val hit = runtime.events?.find {
            it.type == Event.EVENT_SIGNAL_RECEIVED
        } ?: return AppletResult.EMPTY_FAILURE

        val name = hit.getExtra<String>(Event.EXTRA_SIGNAL_NAME)
        val params = hit.getExtra<String>(Event.EXTRA_SIGNAL_PARAMS)

        // 指定了期望信号名且不匹配 → 不命中
        val expected = singleValue as String?
        if (!expected.isNullOrEmpty() && expected != name) {
            return AppletResult.EMPTY_FAILURE
        }
        return AppletResult.succeeded(params)
    }
}

/**
 * 「最新信号参数」判定（fusion 新增）：
 *
 * 无事件依赖，直接读取 [SignalHub.lastSignalByGroup] 中本任务分组最近一次收到的
 * 信号 JSON（最小参数注入实现）：
 *
 * - 命中条件：缓存中存在本任务分组的信号，且（若指定了单值参数）信号名匹配；
 * - 命中时把 params JSON 字符串（无 params 则整条信号 JSON）作为 withResult 暴露。
 *
 * 该判定使信号链路在 oneshot 启动/常驻注入两种路径下都能取到信号参数。
 *
 * @author fusion 2026/11/2
 */
class LatestSignalCriterion(private val groupOf: (TaskRuntime) -> String?) : Applet() {

    @Deprecated("Only for compatibility use.")
    override val isValueInnate: Boolean = true

    override var relation: Int = REL_OR

    override suspend fun apply(runtime: TaskRuntime): AppletResult {
        val group = groupOf(runtime) ?: return AppletResult.EMPTY_FAILURE
        val fullJson = SignalHub.lastSignalByGroup[group]
            ?: return AppletResult.EMPTY_FAILURE

        val expected = singleValue as String?
        if (!expected.isNullOrEmpty()) {
            // 仅当最近信号名与期望一致时命中（从 JSON 中粗提取 signal 字段）
            val name = extractSignalName(fullJson)
            if (name != expected) return AppletResult.EMPTY_FAILURE
        }
        return AppletResult.succeeded(extractParams(fullJson) ?: fullJson)
    }

    private fun extractSignalName(json: String): String? {
        val match = Regex("\"signal\"\\s*:\\s*\"([^\"]*)\"").find(json) ?: return null
        return match.groupValues[1]
    }

    private fun extractParams(json: String): String? {
        val match = Regex("\"params\"\\s*:\\s*(\\{.*})").find(json) ?: return null
        return match.groupValues[1]
    }
}
