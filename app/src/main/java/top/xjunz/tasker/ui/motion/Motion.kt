/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.motion

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.transition.platform.MaterialContainerTransform
import com.google.android.material.transition.platform.MaterialElevationScale
import com.google.android.material.transition.platform.MaterialFadeThrough
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import kotlin.math.abs
import kotlin.math.min

/**
 * AT-UI-019 / AT-1TO1-006 动效统一入口。
 *
 * 规则（UI_SPEC §8）：
 * - 页面 300ms / sheet 340ms / press 120ms / pulse 1.8s，取自 `@integer/autotask_motion_*`；
 * - 子页用 Container Transform（跨 Activity 共享视图）；
 * - 一级 tab 切换用 Fade Through / Shared Axis 等效位移；
 * - 列表行入场使用 rowIn + stagger，骨架使用 pulse；
 * - 系统 `animator_duration_scale=0` 或平台 `uiMotionEnabled=false` 时全部关闭，直接落到最终态。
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

    fun durationMs(context: Context, res: Int): Long =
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
            duration = durationMs(context, R.integer.autotask_motion_sheet)
            if (sharedName != null) {
                setAllContainerColors(
                    androidx.core.content.ContextCompat.getColor(context, R.color.autotask_surface)
                )
            }
        }
    }

    /** 一级 tab 切换：Fade Through（保持页面结构感且不闪白）。 */
    fun tabTransition(context: Context): MaterialFadeThrough? {
        if (!enabled(context)) return null
        return MaterialFadeThrough().apply {
            duration = durationMs(context, R.integer.autotask_motion_page)
        }
    }

    /** 弹出的次要动作（如 sheet）：Elevation Scale。 */
    fun sheetTransition(context: Context): MaterialElevationScale? {
        if (!enabled(context)) return null
        return MaterialElevationScale(true).apply {
            duration = durationMs(context, R.integer.autotask_motion_sheet)
        }
    }

    /** 子页 open 时统一调用：reduced-motion 直接 finish 无动画，否则保留系统过渡。 */
    fun applySubpageTransition(activity: Activity, context: Context) {
        if (!enabled(context)) {
            activity.overridePendingTransition(0, 0)
        }
    }

    /** 给子页窗口安装进入/返回过渡；reduced-motion 时不安装。 */
    fun installSubpageTransitions(activity: Activity) {
        if (!enabled(activity)) return
        activity.window.sharedElementEnterTransition =
            detailEnterTransition(activity) ?: return
        activity.window.sharedElementReturnTransition =
            MaterialContainerTransform(activity, false).apply {
                drawingViewId = android.R.id.content
                duration = durationMs(activity, R.integer.autotask_motion_sheet)
            }
    }

    /** 子页内容首帧：淡入 + 8dp 上移；关闭动效时立即落到最终态。 */
    fun pageIn(view: View) {
        if (!enabled(view.context)) {
            view.alpha = 1f
            view.translationY = 0f
            return
        }
        view.alpha = 0f
        view.translationY = view.context.dp(8).toFloat()
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(durationMs(view.context, R.integer.autotask_motion_page))
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    /**
     * 列表行入场：最多 8 行 stagger，避免长列表整体延迟。
     * 回收复用时重置终态，动画结束后也强制回到终态，防止复用残影。
     */
    fun rowIn(view: View, position: Int = 0) {
        val context = view.context
        if (!enabled(context)) {
            view.alpha = 1f
            view.translationY = 0f
            return
        }
        val maxItems = context.resources.getInteger(R.integer.autotask_motion_stagger_max_items)
        val stagger = durationMs(context, R.integer.autotask_motion_stagger)
        val delay = min(position, maxItems) * stagger
        view.alpha = 0f
        view.translationY = context.dp(8).toFloat()
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(delay)
            .setDuration(durationMs(context, R.integer.autotask_motion_fast))
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                view.alpha = 1f
                view.translationY = 0f
            }
            .start()
    }

    /** 按压反馈：120ms 缩放到 0.97；不改变点击语义。 */
    fun press(view: View) {
        if (!enabled(view.context)) return
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.animate()
                    .scaleX(0.97f).scaleY(0.97f)
                    .setDuration(durationMs(v.context, R.integer.autotask_motion_press))
                    .start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate()
                    .scaleX(1f).scaleY(1f)
                    .setDuration(durationMs(v.context, R.integer.autotask_motion_press))
                    .start()
            }
            false
        }
    }

    /** 运行态脉冲：live bar / RUN 状态点使用；reduced-motion 时保持静态。 */
    fun livePulse(view: View) {
        val context = view.context
        if (!enabled(context)) {
            view.alpha = 1f
            return
        }
        if (view.getTag(R.id.autotask_pulse_tag) == true) return
        view.setTag(R.id.autotask_pulse_tag, true)
        ObjectAnimator.ofFloat(view, View.ALPHA, 1f, 0.45f, 1f).apply {
            duration = durationMs(context, R.integer.autotask_motion_pulse)
            repeatCount = ValueAnimator.INFINITE
            start()
        }
    }

    /** 一级 tab 的轻量 page transformer；系统关闭动效时恢复无位移。 */
    fun tabPageTransformer(context: Context): ViewPager2.PageTransformer =
        ViewPager2.PageTransformer { page, position ->
            if (!enabled(context)) {
                page.alpha = 1f
                page.translationX = 0f
                return@PageTransformer
            }
            page.alpha = 1f - abs(position) * 0.12f
            page.translationX = -position * page.width * 0.06f
        }

    /** BottomSheet 内容入场：透明 + 12dp 上移，时长走 sheet token。 */
    fun sheetIn(view: View, durationOverride: Long? = null) {
        if (!enabled(view.context)) {
            view.alpha = 1f
            view.translationY = 0f
            return
        }
        view.alpha = 0f
        view.translationY = view.context.dp(12).toFloat()
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(
                durationOverride ?: durationMs(view.context, R.integer.autotask_motion_sheet)
            )
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    fun onCreateOptions(@Suppress("UNUSED_PARAMETER") savedInstanceState: Bundle?) = Unit

    private fun Context.dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
