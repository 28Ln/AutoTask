/*
 * Copyright (c) 2026. Fusion project - UiObject parent matches flow.
 */

package top.xjunz.tasker.task.applet.flow

import android.view.accessibility.AccessibilityNodeInfo
import top.xjunz.tasker.engine.applet.base.AppletResult
import top.xjunz.tasker.engine.applet.base.ScopeFlow
import top.xjunz.tasker.engine.runtime.TaskRuntime
import top.xjunz.tasker.task.applet.flow.ref.UiObjectReferent

/**
 * fusion 新增：父控件满足条件（ui_object_parent_matches 语义）。
 *
 * 从引用控件的直接父控件开始沿父链向上遍历，只要存在一个满足子条件
 * （复用 [UiObjectCriterionRegistry] 的控件条件）的祖先控件即命中，并将该祖先控件
 * 作为结果（控件/文字/中心点坐标）暴露给下游规则引用。
 *
 * 取反（不满足）时：父链上不存在任何满足条件的祖先控件才算成功。
 *
 * @author fusion 2026/11/2
 */
class UiObjectParentMatches : ScopeFlow<UiObjectTarget>() {

    override fun initializeTarget(runtime: TaskRuntime): UiObjectTarget {
        return UiObjectTarget()
    }

    override suspend fun applyFlow(runtime: TaskRuntime): AppletResult {
        val start = runtime.getReferenceArgument(this, 0) as? AccessibilityNodeInfo
            ?: return AppletResult.EMPTY_FAILURE
        var matched: AccessibilityNodeInfo? = null
        var node = start.parent
        while (node != null && matched == null) {
            // 父链遍历中节点可能过期，刷新失败视为到达链顶
            if (!runCatching { node.refresh() }.getOrDefault(false)) {
                break
            }
            runtime.target.source = node
            if (super.applyFlow(runtime).isSuccessful) {
                matched = node
            } else {
                node = node.parent
            }
        }
        if (isInverted) {
            return AppletResult.emptyResult(matched == null)
        }
        return if (matched != null) {
            UiObjectReferent(matched).asResult()
        } else {
            AppletResult.EMPTY_FAILURE
        }
    }
}
