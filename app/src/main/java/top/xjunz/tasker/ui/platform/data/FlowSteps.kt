/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.data

import top.xjunz.tasker.engine.applet.base.Applet
import top.xjunz.tasker.engine.applet.base.Flow
import top.xjunz.tasker.engine.task.XTask

/**
 * 把真实任务流程摊平成可读步骤列表；只读，不修改流程树。
 *
 * 步骤标签优先取 applet 的 comment，缺省回退到 applet 自身描述，
 * 与 [RunRepository] 的运行步骤命名保持一致，避免详情页与运行页出现两套叫法。
 */
object FlowSteps {

    fun labels(task: XTask): List<String> {
        val flow = task.flow ?: return emptyList()
        return flatten(flow).map { stepLabel(it) }
    }

    fun stepLabel(applet: Applet): String {
        return applet.comment?.takeIf { it.isNotBlank() } ?: applet.toString()
    }

    private fun flatten(flow: Flow): List<Applet> {
        return flow.flatMap { applet ->
            if (applet is Flow) flatten(applet) else listOf(applet)
        }
    }
}
