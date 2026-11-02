/*
 * Copyright (c) 2026. Fusion project - Window visible criterion.
 */

package top.xjunz.tasker.task.applet.criterion

import top.xjunz.tasker.engine.applet.base.Applet
import top.xjunz.tasker.engine.applet.base.AppletResult
import top.xjunz.tasker.engine.runtime.TaskRuntime
import top.xjunz.tasker.service.uiAutomation

/**
 * fusion 新增：指定包名的窗口当前可见（format_is_window_visible 语义）。
 *
 * 交易场景刚需：如"微信支付弹窗可见"、"收款码页面在前台"等。判定依据是
 * 无障碍可见窗口列表中存在指定包名且处于活动状态的窗口；同一包名的多个窗口
 * （如应用主窗口与系统弹窗）任一可见即命中。
 *
 * 直接继承 [Applet]（与 [EventFilter] 相同的写法）：本条件的目标来自系统窗口列表，
 * 并非引用参数，因此不能走 [top.xjunz.tasker.engine.applet.criterion.Criterion] 的
 * 引用目标解析。支持取反（invertible）：取反时要求该包名的窗口全部不可见。
 *
 * @author fusion 2026/11/2
 */
class WindowVisibleCriterion : Applet() {

    /**
     * 指定包名缺省时回退为当前活动窗口的包名。
     */
    private fun resolvePackageName(): String? {
        (singleValue as? String)?.let {
            return it
        }
        return runCatching { uiAutomation.rootInActiveWindow?.packageName?.toString() }
            .getOrNull()
    }

    override suspend fun apply(runtime: TaskRuntime): AppletResult {
        val pkg = resolvePackageName()
        if (pkg == null) {
            // 包名未知时视为"无法确认可见"，取反返回成功，正向返回失败
            return AppletResult.emptyResult(isInverted)
        }
        val visible = runCatching {
            uiAutomation.windows.any { window ->
                // AccessibilityWindowInfo 没有公开的 isVisibleToUser，
                // 以"活动窗口 + 根节点可见"判定窗口可见
                window.isActive && window.root?.isVisibleToUser == true
                        && window.root?.packageName?.toString() == pkg
            }
        }.getOrDefault(false)
        return AppletResult.emptyResult(visible != isInverted)
    }
}
