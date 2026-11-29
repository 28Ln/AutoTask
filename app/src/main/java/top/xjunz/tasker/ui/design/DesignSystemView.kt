/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.design

import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.graphics.Color
import android.provider.Settings
import android.util.AttributeSet
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import top.xjunz.tasker.R
import java.util.Locale

/**
 * AT-UI-017 设计规范页。
 *
 * 六块 token（色板 / 字体 / 间距 / 圆角 / 组件状态 / 动效）都直接读 Android 资源；
 * 状态卡与动效示例可交互，且不依赖真实仓库数据。
 */
class DesignSystemView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private enum class PreviewState { LOADING, EMPTY, ERROR }

    private val motionPulseMs: Long
        get() = resources.getInteger(R.integer.autotask_motion_pulse).toLong()

    private lateinit var stateCard: MaterialCardView
    private lateinit var stateTitle: TextView
    private lateinit var stateBody: TextView
    private lateinit var skeleton: View
    private lateinit var stateAction: MaterialButton
    private lateinit var stateLoading: MaterialButton
    private lateinit var stateEmpty: MaterialButton
    private lateinit var stateError: MaterialButton
    private lateinit var motionDot: View
    private lateinit var motionValue: TextView

    init {
        orientation = VERTICAL
        LayoutInflater.from(context).inflate(R.layout.fragment_design_system, this, true)
        bindColors()
        bindTypography()
        bindSpacing()
        bindRadius()
        bindStates()
        bindMotion()
    }

    private fun bindColors() {
        val list = findViewById<LinearLayout>(R.id.design_color_list)
        val tokens = listOf(
            R.color.autotask_bg to "autotask_bg",
            R.color.autotask_surface to "autotask_surface",
            R.color.autotask_surface_2 to "autotask_surface_2",
            R.color.autotask_surface_3 to "autotask_surface_3",
            R.color.autotask_line to "autotask_line",
            R.color.autotask_line_strong to "autotask_line_strong",
            R.color.autotask_text to "autotask_text",
            R.color.autotask_text_2 to "autotask_text_2",
            R.color.autotask_text_3 to "autotask_text_3",
            R.color.autotask_accent to "autotask_accent",
            R.color.autotask_accent_soft to "autotask_accent_soft",
            R.color.autotask_accent_line to "autotask_accent_line",
            R.color.autotask_accent_on to "autotask_accent_on",
            R.color.autotask_amber to "autotask_amber",
            R.color.autotask_amber_soft to "autotask_amber_soft",
            R.color.autotask_amber_line to "autotask_amber_line",
            R.color.autotask_amber_on to "autotask_amber_on",
            R.color.autotask_red to "autotask_red",
            R.color.autotask_red_soft to "autotask_red_soft",
            R.color.autotask_red_line to "autotask_red_line",
            R.color.autotask_red_on to "autotask_red_on",
            R.color.autotask_green to "autotask_green",
            R.color.autotask_green_soft to "autotask_green_soft",
            R.color.autotask_green_line to "autotask_green_line",
            R.color.autotask_green_on to "autotask_green_on",
            R.color.autotask_violet to "autotask_violet",
            R.color.autotask_violet_soft to "autotask_violet_soft",
            R.color.autotask_scrim to "autotask_scrim",
            R.color.autotask_shadow to "autotask_shadow"
        )
        tokens.forEach { (res, name) ->
            val color = ContextCompat.getColor(context, res)
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, 4.dp(), 0, 4.dp())
            }
            row.addView(View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 4.dp().toFloat()
                    setColor(color)
                    setStroke(1.dp(), ContextCompat.getColor(context, R.color.autotask_line))
                }
                layoutParams = LinearLayout.LayoutParams(20.dp(), 20.dp())
            })
            row.addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                val hex = if (Color.alpha(color) == 255) {
                    String.format(Locale.US, "#%06X", 0xFFFFFF and color)
                } else {
                    String.format(Locale.US, "#%08X", color)
                }
                text = "@color/$name · $hex"
                setPadding(12.dp(), 0, 0, 0)
            })
            list.addView(row)
        }
    }

    private fun bindTypography() {
        val list = findViewById<LinearLayout>(R.id.design_type_list)
        val tokens = listOf(
            TypeToken(R.style.AutoTask_Text_Display, "AutoTask.Text.Display", "30sp"),
            TypeToken(R.style.AutoTask_Text_H1, "AutoTask.Text.H1", "24sp"),
            TypeToken(R.style.AutoTask_Text_H2, "AutoTask.Text.H2", "18sp"),
            TypeToken(R.style.AutoTask_Text_H3, "AutoTask.Text.H3", "16sp"),
            TypeToken(R.style.AutoTask_Text_Body, "AutoTask.Text.Body", "14sp"),
            TypeToken(R.style.AutoTask_Text_BodySmall, "AutoTask.Text.BodySmall", "12sp"),
            TypeToken(R.style.AutoTask_Text_Label, "AutoTask.Text.Label", "12sp"),
            TypeToken(R.style.AutoTask_Text_Mono, "AutoTask.Text.Mono", "12sp"),
            TypeToken(R.style.AutoTask_Text_Micro, "AutoTask.Text.Micro", "10sp")
        )
        tokens.forEach { token ->
            val row = LinearLayout(context).apply {
                orientation = VERTICAL
                setPadding(0, 4.dp(), 0, 4.dp())
            }
            row.addView(TextView(context).apply {
                setTextAppearance(token.style)
                text = "Aa 工作台"
                maxLines = 1
            })
            row.addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = "${token.name} · ${token.size}"
                setPadding(0, 2.dp(), 0, 0)
            })
            list.addView(row)
        }
    }

    private fun bindSpacing() {
        val list = findViewById<LinearLayout>(R.id.design_space_list)
        val tokens = listOf(2, 4, 6, 8, 10, 12, 16, 20, 24, 28, 32)
        tokens.forEach { value ->
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, 4.dp(), 0, 4.dp())
            }
            val bar = View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 2.dp().toFloat()
                    setColor(ContextCompat.getColor(context, R.color.autotask_accent_soft))
                }
                layoutParams = android.widget.FrameLayout.LayoutParams(value.dp(), 8.dp()).apply {
                    gravity = android.view.Gravity.CENTER_VERTICAL
                }
            }
            row.addView(android.widget.FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(48.dp(), 24.dp())
                addView(bar)
            })
            row.addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = "@dimen/autotask_space_$value · ${value}dp"
                setPadding(12.dp(), 0, 0, 0)
            })
            list.addView(row)
        }
    }

    private fun bindRadius() {
        val list = findViewById<LinearLayout>(R.id.design_radius_list)
        val tokens = listOf(
            RadiusToken("xs", 4),
            RadiusToken("sm", 6),
            RadiusToken("md", 8),
            RadiusToken("lg", 12),
            RadiusToken("xl", 14),
            RadiusToken("card", 18),
            RadiusToken("sheet", 24),
            RadiusToken("pill", 999)
        )
        tokens.forEach { token ->
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, 4.dp(), 0, 4.dp())
            }
            row.addView(View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = token.value.dp().toFloat()
                    setColor(ContextCompat.getColor(context, R.color.autotask_surface_2))
                    setStroke(1.dp(), ContextCompat.getColor(context, R.color.autotask_line))
                }
                layoutParams = LinearLayout.LayoutParams(
                    if (token.name == "pill") 64.dp() else 48.dp(),
                    if (token.name == "pill") 24.dp() else 48.dp()
                )
            })
            row.addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = "@dimen/autotask_radius_${token.name} · ${token.value}dp"
                setPadding(12.dp(), 0, 0, 0)
            })
            list.addView(row)
        }
    }

    private fun bindStates() {
        stateCard = findViewById(R.id.design_state_card)
        stateTitle = findViewById(R.id.design_state_title)
        stateBody = findViewById(R.id.design_state_body)
        skeleton = findViewById(R.id.design_state_skeleton)
        stateAction = findViewById(R.id.design_state_action)
        stateLoading = findViewById(R.id.design_state_loading)
        stateEmpty = findViewById(R.id.design_state_empty)
        stateError = findViewById(R.id.design_state_error)

        stateLoading.setOnClickListener { setState(PreviewState.LOADING) }
        stateEmpty.setOnClickListener { setState(PreviewState.EMPTY) }
        stateError.setOnClickListener { setState(PreviewState.ERROR) }
        setState(PreviewState.LOADING)
    }

    private fun setState(state: PreviewState) {
        skeleton.visibility = if (state == PreviewState.LOADING) View.VISIBLE else View.GONE
        stateAction.visibility = if (state == PreviewState.LOADING) View.GONE else View.VISIBLE
        val color = when (state) {
            PreviewState.LOADING -> R.color.autotask_line
            PreviewState.EMPTY -> R.color.autotask_line_strong
            PreviewState.ERROR -> R.color.autotask_red_line
        }
        stateCard.setStrokeColor(ContextCompat.getColor(context, color))
        when (state) {
            PreviewState.LOADING -> {
                stateTitle.setText(R.string.autotask_design_state_loading_title)
                stateBody.setText(R.string.autotask_design_state_loading_body)
                stateAction.setOnClickListener(null)
            }
            PreviewState.EMPTY -> {
                stateTitle.setText(R.string.autotask_design_state_empty_title)
                stateBody.setText(R.string.autotask_design_state_empty_body)
                stateAction.setText(R.string.autotask_design_state_empty_action)
                stateAction.setOnClickListener {
                    Toast.makeText(context, "示例动作：去任务页运行一次", Toast.LENGTH_SHORT).show()
                }
            }
            PreviewState.ERROR -> {
                stateTitle.setText(R.string.autotask_design_state_error_title)
                stateBody.setText(R.string.autotask_design_state_error_body)
                stateAction.setText(R.string.autotask_design_state_error_action)
                stateAction.setOnClickListener {
                    setState(PreviewState.LOADING)
                    stateAction.postDelayed({ setState(PreviewState.ERROR) }, 900)
                }
            }
        }
        stateLoading.alpha = if (state == PreviewState.LOADING) 1f else 0.62f
        stateEmpty.alpha = if (state == PreviewState.EMPTY) 1f else 0.62f
        stateError.alpha = if (state == PreviewState.ERROR) 1f else 0.62f
    }

    private fun bindMotion() {
        motionDot = findViewById(R.id.design_motion_dot)
        motionValue = findViewById(R.id.design_motion_value)
        val list = findViewById<LinearLayout>(R.id.design_motion_list)
        val tokens = listOf(
            MotionToken(R.integer.autotask_motion_press, "autotask_motion_press", "ms"),
            MotionToken(R.integer.autotask_motion_fast, "autotask_motion_fast", "ms"),
            MotionToken(R.integer.autotask_motion_page, "autotask_motion_page", "ms"),
            MotionToken(R.integer.autotask_motion_sheet, "autotask_motion_sheet", "ms"),
            MotionToken(R.integer.autotask_motion_slow, "autotask_motion_slow", "ms"),
            MotionToken(R.integer.autotask_motion_stagger, "autotask_motion_stagger", "ms"),
            MotionToken(R.integer.autotask_motion_stagger_max_items, "autotask_motion_stagger_max_items", "items"),
            MotionToken(R.integer.autotask_motion_pulse, "autotask_motion_pulse", "ms")
        )
        tokens.forEach { token ->
            list.addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = "@integer/${token.name} · ${resources.getInteger(token.res)} ${token.unit}"
                setPadding(0, 2.dp(), 0, 2.dp())
            })
        }
        val button = findViewById<MaterialButton>(R.id.design_motion_play)
        motionDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(ContextCompat.getColor(context, R.color.autotask_accent))
        }
        button.setOnClickListener { playPulse() }
    }

    private fun playPulse() {
        if (!animationsEnabled()) {
            motionValue.setText(R.string.autotask_design_motion_disabled)
            motionDot.alpha = 1f
            motionDot.scaleX = 1f
            motionDot.scaleY = 1f
            return
        }
        motionValue.setText(R.string.autotask_design_motion_playing)
        val alpha = ObjectAnimator.ofFloat(motionDot, View.ALPHA, 1f, 0.25f, 1f)
        val scaleX = ObjectAnimator.ofFloat(motionDot, View.SCALE_X, 1f, 1.25f, 1f)
        val scaleY = ObjectAnimator.ofFloat(motionDot, View.SCALE_Y, 1f, 1.25f, 1f)
        alpha.duration = motionPulseMs
        scaleX.duration = motionPulseMs
        scaleY.duration = motionPulseMs
        AnimatorSet().apply {
            playTogether(alpha, scaleX, scaleY)
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    motionValue.setText(R.string.autotask_design_motion_ready)
                }
            })
            start()
        }
    }

    private fun animationsEnabled(): Boolean {
        return try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) > 0f
        } catch (_: Throwable) {
            true
        }
    }

    private fun Int.dp(): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, toFloat(), resources.displayMetrics).toInt()

    private data class TypeToken(val style: Int, val name: String, val size: String)
    private data class RadiusToken(val name: String, val value: Int)
    private data class MotionToken(val res: Int, val name: String, val unit: String)
}
