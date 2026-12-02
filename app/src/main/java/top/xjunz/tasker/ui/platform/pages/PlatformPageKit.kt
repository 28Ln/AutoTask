/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.pages

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.materialswitch.MaterialSwitch
import top.xjunz.tasker.R
import top.xjunz.tasker.ui.motion.Motion
import top.xjunz.tasker.ui.platform.sheet.PlatformChoiceSheet
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * G3 平台子页共用组件：卡片、行、分段、开关、状态 chip 与时间格式。
 *
 * 所有颜色走 `@color/autotask_*` 语义 token，不硬编码 hex；页面只组合这些原语。
 */
class PlatformPageKit(private val ctx: Context) {

    val density get() = ctx.resources.displayMetrics.density

    fun dp(v: Int): Int = (v * density).toInt()

    fun color(@ColorRes res: Int): Int = ContextCompat.getColor(ctx, res)

    fun contentDescription(@StringRes res: Int): String = ctx.getString(res)

    /** 页面级标题区：小字 kicker + 大标题 + 副标题。 */
    fun header(titleRes: Int, introRes: Int): LinearLayout = header(ctx.getString(titleRes), ctx.getString(introRes))

    fun header(title: String, intro: String): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        addView(TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_H2)
            text = title
        })
        addView(TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_Body)
            text = intro
            setTextColor(color(R.color.autotask_text_2))
            setPadding(0, dp(8), 0, dp(4))
        })
    }

    /** 区块标题 + 右侧小字。 */
    fun sectionTitle(titleRes: Int, right: String? = null): LinearLayout = sectionTitle(ctx.getString(titleRes), right)

    fun sectionTitle(title: String, right: String? = null): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(18), 0, dp(6))
        addView(TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_H3)
            text = title
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (!right.isNullOrBlank()) {
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = right
                setTextColor(color(R.color.autotask_text_3))
            })
        }
    }

    /** 卡片：标题 + 可选副标题 + 内容块。 */
    fun card(
        title: CharSequence,
        subtitle: String? = null,
        @ColorRes stroke: Int = R.color.autotask_line,
        @ColorRes fill: Int = R.color.autotask_surface,
        content: LinearLayout.() -> Unit = {}
    ): MaterialCardView = MaterialCardView(ctx).apply {
        radius = dp(12).toFloat()
        strokeWidth = dp(1)
        strokeColor = color(stroke)
        setCardBackgroundColor(color(fill))
        cardElevation = 0f
        addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            if (title.isNotBlank()) {
                addView(TextView(ctx).apply {
                    setTextAppearance(R.style.AutoTask_Text_H3)
                    text = title
                })
            }
            if (!subtitle.isNullOrBlank()) {
                addView(TextView(ctx).apply {
                    setTextAppearance(R.style.AutoTask_Text_Micro)
                    text = subtitle
                    setTextColor(color(R.color.autotask_text_3))
                    setPadding(0, dp(4), 0, 0)
                })
            }
            content()
        })
    }

    fun cardParams(topMargin: Int = 10): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { this.topMargin = dp(topMargin) }

    /** 键值行：左侧 key（mono 小字），右侧 value。 */
    fun keyValueRow(label: String, value: CharSequence, valueColor: Int? = null): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(5), 0, 0)
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = label
                setTextColor(color(R.color.autotask_text_3))
                minWidth = dp(84)
            })
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = value
                setTextColor(valueColor ?: color(R.color.autotask_text))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
        }

    /** 可点击行：标题 + 副标题 + 右侧文字。 */
    fun clickableRow(
        title: String,
        subtitle: String,
        right: String? = null,
        rightColor: Int? = null,
        onClick: () -> Unit
    ): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(56)
        isClickable = true
        isFocusable = true
        setPadding(dp(10), dp(8), dp(10), dp(8))
        background = ContextCompat.getDrawable(ctx, R.drawable.bg_autotask_task_row)
        contentDescription = "$title $subtitle"
        addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_H3)
                text = title
            })
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = subtitle
                setTextColor(color(R.color.autotask_text_2))
            })
        })
        if (!right.isNullOrBlank()) {
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = right
                setTextColor(rightColor ?: color(R.color.autotask_text_3))
                setPadding(dp(8), 0, 0, 0)
            })
        }
        addView(TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_Micro)
            text = "›"
            setTextColor(color(R.color.autotask_text_3))
            setPadding(dp(6), 0, 0, 0)
        })
        setOnClickListener { onClick() }
    }

    /** 状态 chip。 */
    fun chip(label: String, @ColorRes fill: Int, textColor: Int): TextView = TextView(ctx).apply {
        text = label
        setTextAppearance(R.style.AutoTask_Text_Micro)
        setTextColor(textColor)
        setBackgroundColor(color(fill))
        setPadding(dp(8), dp(3), dp(8), dp(3))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = dp(6) }
    }

    fun chipRow(vararg chips: View): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(8), 0, 0)
        chips.forEach { addView(it) }
    }

    /** 分段单选：用于主题/密度/筛选等。返回整行，切换后回调。 */
    fun segmented(
        options: List<String>,
        selected: String,
        onSelect: (String) -> Unit
    ): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(2), dp(2), dp(2), dp(2))
            background = ContextCompat.getDrawable(ctx, R.drawable.bg_autotask_task_row)
        }
        options.forEach { label ->
            val on = label == selected
            row.addView(MaterialButton(ctx).apply {
                text = label
                isAllCaps = false
                textSize = 12f
                minWidth = 0
                minHeight = 0
                insetTop = 0
                insetBottom = 0
                cornerRadius = dp(8)
                setPadding(dp(10), 0, dp(10), 0)
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
                setTextColor(if (on) color(R.color.autotask_accent) else color(R.color.autotask_text_2))
                strokeWidth = if (on) dp(1) else 0
                strokeColor = ColorStateList.valueOf(color(R.color.autotask_accent))
                backgroundTintList = ColorStateList.valueOf(
                    if (on) color(R.color.autotask_accent_soft) else Color.TRANSPARENT
                )
                setOnClickListener { if (!on) onSelect(label) }
            })
        }
        return row
    }

    /** 带说明的开关行。 */
    fun switchRow(
        title: String,
        subtitle: String,
        checked: Boolean,
        onToggle: (Boolean) -> Unit
    ): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(56)
        setPadding(dp(10), dp(6), dp(6), dp(6))
        addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_H3)
                text = title
            })
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = subtitle
                setTextColor(color(R.color.autotask_text_2))
            })
        })
        addView(MaterialSwitch(ctx).apply {
            isChecked = checked
            contentDescription = title
            setOnCheckedChangeListener { _, value -> onToggle(value) }
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(44))
        })
    }

    fun button(@StringRes textRes: Int, primary: Boolean = false, onClick: () -> Unit): MaterialButton =
        MaterialButton(ctx).apply {
            text = ctx.getString(textRes)
            isAllCaps = false
            cornerRadius = dp(12)
            minHeight = dp(48)
            minWidth = 0
            if (primary) {
                setTextColor(color(R.color.autotask_accent_on))
                backgroundTintList = ColorStateList.valueOf(color(R.color.autotask_accent))
            } else {
                setTextColor(color(R.color.autotask_accent))
                backgroundTintList = ColorStateList.valueOf(color(R.color.autotask_accent_soft))
            }
            setOnClickListener { onClick() }
        }

    fun outlineButton(@StringRes textRes: Int, onClick: () -> Unit): MaterialButton =
        MaterialButton(ctx).apply {
            text = ctx.getString(textRes)
            isAllCaps = false
            setTextColor(color(R.color.autotask_accent))
            textSize = 12f
            backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
            strokeColor = ColorStateList.valueOf(color(R.color.autotask_line))
            strokeWidth = dp(1)
            cornerRadius = dp(12)
            minWidth = 0
            minHeight = dp(40)
            insetTop = 0
            insetBottom = 0
            setPadding(dp(14), 0, dp(14), 0)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(40)
            ).apply { topMargin = dp(4) }
            setOnClickListener { onClick() }
        }

    /**
     * AT-1TO1-005：AutoTask 下拉选择。点击打开统一 choice sheet，
     * 不使用 Material 默认 popup；[options] 为 key → 展示文案。
     */
    fun dropdown(
        label: String,
        options: List<Pair<String, String>>,
        selectedKey: String?,
        onSelect: (String) -> Unit
    ): MaterialButton = MaterialButton(ctx).apply {
        text = options.firstOrNull { it.first == selectedKey }?.second ?: label
        isAllCaps = false
        textSize = 12f
        minWidth = 0
        minHeight = 0
        insetTop = 0
        insetBottom = 0
        cornerRadius = dp(12)
        setPadding(dp(14), 0, dp(14), 0)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            dp(40)
        )
        setTextColor(color(R.color.autotask_text))
        strokeWidth = dp(1)
        strokeColor = ColorStateList.valueOf(color(R.color.autotask_line))
        backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
        stateListAnimator = null
        contentDescription = label
        setOnClickListener {
            PlatformChoiceSheet.show(
                ctx,
                label,
                options.map { PlatformChoiceSheet.Option(it.first, it.second) },
                selectedKey,
                onSelect
            )
        }
    }

    /**
     * AT-1TO1-007：统一图标入口。尺寸只允许 16/20/24dp 三档，
     * 颜色默认走次级文字 token，由调用方传 contentDescription。
     */
    fun icon(
        @DrawableRes res: Int,
        sizeDp: Int = 20,
        tint: Int? = null
    ): ImageView = ImageView(ctx).apply {
        val safeSize = when {
            sizeDp <= 16 -> 16
            sizeDp <= 20 -> 20
            else -> 24
        }
        setImageResource(res)
        scaleType = ImageView.ScaleType.FIT_CENTER
        imageTintList = ColorStateList.valueOf(tint ?: color(R.color.autotask_text_2))
        layoutParams = LinearLayout.LayoutParams(dp(safeSize), dp(safeSize))
    }

    fun body(text: CharSequence, secondary: Boolean = true): TextView = TextView(ctx).apply {
        setTextAppearance(R.style.AutoTask_Text_Body)
        this.text = text
        if (secondary) setTextColor(color(R.color.autotask_text_2))
        setPadding(0, dp(6), 0, dp(6))
    }

    fun note(text: CharSequence): TextView = TextView(ctx).apply {
        setTextAppearance(R.style.AutoTask_Text_Micro)
        this.text = text
        setTextColor(color(R.color.autotask_text_3))
        setPadding(0, dp(8), 0, dp(8))
    }

    /** 卡片内的“标签：值”小行（BodySmall + 次级色）。 */
    fun detailLineCompat(@StringRes labelRes: Int, value: CharSequence): TextView = TextView(ctx).apply {
        setTextAppearance(R.style.AutoTask_Text_BodySmall)
        text = ctx.getString(labelRes) + "：" + value
        setTextColor(color(R.color.autotask_text_2))
        setPadding(0, dp(6), 0, 0)
    }

    fun divider(): View = View(ctx).apply {
        setBackgroundColor(color(R.color.autotask_line))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)).apply {
            topMargin = dp(6)
            bottomMargin = dp(6)
        }
    }

    fun emptyState(title: String, body: String, actionRes: Int? = null, action: (() -> Unit)? = null): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(16), 0, dp(8))
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_H3)
                text = title
            })
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_Body)
                text = body
                setTextColor(color(R.color.autotask_text_2))
                setPadding(0, dp(4), 0, dp(8))
            })
            if (actionRes != null && action != null) addView(button(actionRes, primary = true, onClick = action))
        }

    fun errorState(title: String, body: String, retry: () -> Unit): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(16), 0, dp(8))
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_H3)
                text = title
                setTextColor(color(R.color.autotask_red))
            })
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_Body)
                text = body
                setTextColor(color(R.color.autotask_text_2))
                setPadding(0, dp(4), 0, dp(8))
            })
            addView(outlineButton(R.string.autotask_action_retry, retry))
        }

    /**
     * 骨架屏（AT-UI-030）：替代纯文字加载。
     *
     * 用 [autotask_surface_3] 圆角块模拟“标题 / 副标题 / 若干卡片”，首屏不再空白；
     * 当系统动画被关闭（`animator_duration_scale=0` 或平台 `uiMotionEnabled=false`）时
     * 不播放透明度脉冲，直接显示最终态（AT-UI-019 规则）。
     */
    fun skeleton(vararg placeholderHeightsDp: Int): LinearLayout {
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, dp(8))
            contentDescription = ctx.getString(R.string.autotask_state_loading)
        }
        val heights = if (placeholderHeightsDp.isEmpty()) intArrayOf(20, 14, 72, 72, 72) else placeholderHeightsDp
        val pulseOn = Motion.enabled(ctx)
        heights.forEachIndexed { i, h ->
            val line = View(ctx).apply {
                background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = dp(if (h >= 48) 16 else 7).toFloat()
                    setColor(color(R.color.autotask_surface_3))
                }
                layoutParams = LinearLayout.LayoutParams(
                    if (i == 1) (dp(220)) else ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(h)
                ).apply { topMargin = dp(if (i == 0) 0 else 10) }
            }
            container.addView(line)
            if (pulseOn) animatePulse(line)
        }
        return container
    }

    private fun animatePulse(v: View) {
        val anim = android.animation.ObjectAnimator.ofFloat(v, View.ALPHA, 0.45f, 1f).apply {
            duration = Motion.durationMs(ctx, R.integer.autotask_motion_pulse)
            repeatCount = android.animation.ValueAnimator.INFINITE
            repeatMode = android.animation.ValueAnimator.REVERSE
        }
        anim.start()
    }

    fun formatTime(ts: Long, pattern: String = "MM-dd HH:mm:ss"): String {
        if (ts <= 0) return "—"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(ts))
    }

    fun formatDuration(ms: Long): String = when {
        ms < 1_000 -> "${ms}ms"
        ms < 60_000 -> String.format(Locale.US, "%.1fs", ms / 1_000.0)
        ms < 3_600_000 -> {
            val m = ms / 60_000
            val s = (ms % 60_000) / 1_000
            String.format(Locale.US, "%dm %02ds", m, s)
        }
        else -> {
            val h = ms / 3_600_000
            val m = (ms % 3_600_000) / 60_000
            String.format(Locale.US, "%dh %02dm", h, m)
        }
    }

    fun toast(text: CharSequence) {
        android.widget.Toast.makeText(ctx, text, android.widget.Toast.LENGTH_SHORT).show()
    }
}