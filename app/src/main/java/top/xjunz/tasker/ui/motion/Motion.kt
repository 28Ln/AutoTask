/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.motion

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.provider.Settings
import com.google.android.material.transition.platform.MaterialContainerTransform
import com.google.android.material.transition.platform.MaterialElevationScale
import com.google.android.material.transition.platform.MaterialFadeThrough
import top.xjunz.tasker.Preferences

/**
 * AT-UI-019 动效统一入口。
 *
 * 规则（UI_SPEC §8）：
 * - 页面 300ms / sheet 340ms / press 120ms / pulse 1.8s，取自 `@integer/autotask_motion_*`；
 * - 子页用 Container Transform（跨 Activity 共享视图）；
 * - 一级 tab 切换用 Shared Axis X / Fade Through；
 * - 系统 `animator_duration_scale=0` 或平台 `uiMotionEnabled=false` 时全部关闭，直接落到最终态。
 *
 * Activity 过渡走 `@style/AutoTask.WindowAnimation`（`app/src/main/res/values/styles_autotask.xml`
 * 的 `android:windowAnimationStyle` 取消默认动画），确保 reduced-motion 下无页面位移。
 */
object Motion {

    /** 平台 + 系统双重动效开关。 */
    fun enabled(context: Context): Boolean {
        val systemScale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
            )
        }.getOrDefault(1f)
        val platform = runCatching { Preferences.uiMotionEnabled }.getOrDefault(true)
        return platform && systemScale > 0f
    }

    private fun durationMs(context: Context, res: Int): Long =
        context.resources.getInteger(res).toLong()

    /**
     * 子页入场过渡（Container Transform）。调用方在 `startActivity` 前把点击的卡片
     * `transitionName` 设为 [sharedName]，进场的 `PlatformSubpageActivity` 给目标容器
     * 设置同一个名字即可共享。reduced-motion 时返回 null（不设置过渡）。
     */
    fun detailEnterTransition(context: Context, sharedName: String? = null): MaterialContainerTransform? {
        if (!enabled(context)) return null
        return MaterialContainerTransform(context, true).apply {
            drawingViewId = android.R.id.content
            duration = durationMs(context, top.xjunz.tasker.R.integer.autotask_motion_sheet)
            if (sharedName != null) setAllContainerColors(androidx.core.content.ContextCompat.getColor(context, top.xjunz.tasker.R.color.autotask_surface))
        }
    }

    /** 一级 tab 切换：Shared Axis X 等效的 Fade Through（保持页面结构感且不闪白）。 */
    fun tabTransition(context: Context): MaterialFadeThrough? {
        if (!enabled(context)) return null
        return MaterialFadeThrough().apply {
            duration = durationMs(context, top.xjunz.tasker.R.integer.autotask_motion_page)
        }
    }

    /** 弹出的次要动作（如 sheet）：Elevation Scale。 */
    fun sheetTransition(context: Context): MaterialElevationScale? {
        if (!enabled(context)) return null
        return MaterialElevationScale(true).apply {
            duration = durationMs(context, top.xjunz.tasker.R.integer.autotask_motion_sheet)
        }
    }

    /** 子页 open 时统一调用：reduced-motion 直接 finish 无动画，否则保留系统过渡。 */
    fun applySubpageTransition(activity: Activity, context: Context) {
        if (!enabled(context)) {
            activity.overridePendingTransition(0, 0)
        }
    }

    fun onCreateOptions(@Suppress("UNUSED_PARAMETER") savedInstanceState: Bundle?) = Unit
}