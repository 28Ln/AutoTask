/*
 * Copyright (c) 2026. Fusion project - Click Nth child flow.
 */

package top.xjunz.tasker.task.applet.flow

import android.view.accessibility.AccessibilityNodeInfo
import top.xjunz.tasker.engine.applet.base.AppletResult
import top.xjunz.tasker.engine.applet.base.ScopeFlow
import top.xjunz.tasker.engine.runtime.TaskRuntime
import top.xjunz.tasker.isPrivilegedProcess
import top.xjunz.tasker.ktx.ensureRefresh
import top.xjunz.tasker.ktx.findFirst
import top.xjunz.tasker.service.uiAutomation
import top.xjunz.tasker.service.uiDevice
import top.xjunz.tasker.task.applet.flow.ref.UiObjectReferent

/**
 * fusion 新增：点击第 N 个子控件（索引定位，交易场景中"点击列表第 N 项"的刚需）。
 *
 * 执行流程：
 * 1. 在当前活动窗口中查找第一个满足子条件（复用 [UiObjectCriterionRegistry] 的控件条件）的控件，
 *    将其视为父控件；
 * 2. 取父控件的第 N 个子控件（N 为 1 起的正数；负数表示从末尾倒数，-1 即最后一个子控件）；
 * 3. 点击该子控件，并将其作为结果（控件/文字/中心点坐标）暴露给下游规则引用。
 *
 * @author fusion 2026/11/2
 */
class ClickNthChild : ScopeFlow<UiObjectTarget>() {

    override fun initializeTarget(runtime: TaskRuntime): UiObjectTarget {
        return UiObjectTarget()
    }

    override suspend fun applyFlow(runtime: TaskRuntime): AppletResult {
        val root = uiAutomation.rootInActiveWindow ?: return AppletResult.EMPTY_FAILURE
        root.ensureRefresh()
        // 先按子条件定位父控件（与 ScrollIntoUiObject 相同的条件求值方式）
        val parent = root.findFirst(false) {
            runtime.target.source = it
            super.applyFlow(runtime).isSuccessful
        } ?: return AppletResult.EMPTY_FAILURE
        parent.ensureRefresh()
        val count = parent.childCount
        if (count == 0) {
            return AppletResult.EMPTY_FAILURE
        }
        // 序号缺省视为第 1 个；负数从末尾倒数（-1 -> 最后一个）
        val nth = (singleValue as? Int) ?: 1
        val childIndex = if (nth > 0) nth - 1 else count + nth
        if (childIndex < 0 || childIndex >= count) {
            return AppletResult.EMPTY_FAILURE
        }
        val child = parent.getChild(childIndex) ?: return AppletResult.EMPTY_FAILURE
        if (child.isClickable) {
            child.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        } else {
            // 与 UiObjectActionRegistry.click 的兼容策略一致：
            // 无障碍模式下 StrokeDuration 必须为正数
            if (isPrivilegedProcess) {
                uiDevice.wrapUiObject(child).click()
            } else {
                uiDevice.wrapUiObject(child).click(5)
            }
        }
        return UiObjectReferent(child).asResult()
    }
}
