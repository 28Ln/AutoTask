/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.sheet

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import top.xjunz.tasker.R
import top.xjunz.tasker.ui.motion.Motion

/**
 * 平台统一底部弹层。替代默认居中的 MaterialAlertDialog，保证模板包详情、
 * 保留策略、Signal 测试、任务更多等次要动作与原型使用同一套 surface / 圆角 / 按钮。
 *
 * 只负责展示与回调，不读业务数据；调用方传入最终文案。
 */
object PlatformSheet {

    /** 一个 sheet 动作；`primary` 用 accent 实心，`risk` 对危险动作使用红色。 */
    data class Action(
        val label: String,
        val primary: Boolean = false,
        val risk: Boolean = false,
        val onClick: () -> Unit
    )

    fun show(
        context: Context,
        title: String,
        body: String,
        primaryLabel: String? = null,
        onPrimary: (() -> Unit)? = null,
        secondaryLabel: String? = null,
        onSecondary: (() -> Unit)? = null,
        risk: Boolean = false,
        onDismiss: (() -> Unit)? = null
    ): BottomSheetDialog {
        val actions = buildList {
            if (secondaryLabel != null) {
                add(Action(secondaryLabel, risk = risk, onClick = { onSecondary?.invoke() }))
            }
            if (primaryLabel != null) {
                add(Action(primaryLabel, primary = true, risk = risk, onClick = { onPrimary?.invoke() }))
            }
        }
        return showActions(context, title, body, actions, risk = risk, onDismiss = onDismiss)
    }

    /**
     * 多动作版本：任务行“更多”这类需要 3 个以上动作的入口使用。
     * [content] 用于 Signal 测试等需要在 sheet 内输入一个值的场景。
     */
    fun showActions(
        context: Context,
        title: String,
        body: String,
        actions: List<Action>,
        content: View? = null,
        risk: Boolean = false,
        onDismiss: (() -> Unit)? = null
    ): BottomSheetDialog {
        val dialog = BottomSheetDialog(context)
        val pad = context.dp(20)
        val accent = ContextCompat.getColor(
            context,
            if (risk) R.color.autotask_red else R.color.autotask_accent
        )
        val accentOn = ContextCompat.getColor(
            context,
            if (risk) R.color.autotask_red_on else R.color.autotask_accent_on
        )

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, context.dp(8), pad, context.dp(20))
            background = GradientDrawable().apply {
                setColor(ContextCompat.getColor(context, R.color.autotask_surface))
                cornerRadii = floatArrayOf(
                    context.dp(24).toFloat(), context.dp(24).toFloat(),
                    context.dp(24).toFloat(), context.dp(24).toFloat(),
                    0f, 0f, 0f, 0f
                )
            }
        }

        root.addView(View(context).apply {
            setBackgroundColor(ContextCompat.getColor(context, R.color.autotask_line_strong))
            layoutParams = LinearLayout.LayoutParams(context.dp(32), context.dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = context.dp(18)
            }
        })

        root.addView(TextView(context).apply {
            setTextAppearance(R.style.AutoTask_Text_H2)
            text = title
            setTextColor(ContextCompat.getColor(context, R.color.autotask_text))
        })

        root.addView(TextView(context).apply {
            setTextAppearance(R.style.AutoTask_Text_Body)
            text = body
            setTextColor(ContextCompat.getColor(context, R.color.autotask_text_2))
            setPadding(0, context.dp(10), 0, context.dp(if (content == null) 18 else 12))
        })

        if (content != null) {
            root.addView(
                content,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = context.dp(14) }
            )
        }

        if (actions.isNotEmpty()) {
            val vertical = actions.size > 2
            val actionRow = LinearLayout(context).apply {
                orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
                gravity = if (vertical) Gravity.NO_GRAVITY else Gravity.END
            }
            actions.forEachIndexed { index, action ->
                actionRow.addView(
                    button(context, action, accent, accentOn, vertical, index) {
                        action.onClick()
                        dialog.dismiss()
                    }
                )
            }
            root.addView(actionRow)
        }

        dialog.setContentView(root)
        dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            ?.setBackgroundColor(Color.TRANSPARENT)
        dialog.window?.setDimAmount(0.55f)
        dialog.setOnDismissListener { onDismiss?.invoke() }
        val sheetTransition = Motion.sheetTransition(context)
        dialog.setOnShowListener {
            Motion.sheetIn(root, sheetTransition?.duration)
        }
        dialog.show()
        return dialog
    }

    private fun button(
        context: Context,
        action: Action,
        accent: Int,
        accentOn: Int,
        vertical: Boolean,
        index: Int,
        onClick: () -> Unit
    ): MaterialButton = MaterialButton(context).apply {
        text = action.label
        isAllCaps = false
        textSize = 12f
        minWidth = 0
        minHeight = 0
        insetTop = 0
        insetBottom = 0
        cornerRadius = context.dp(12)
        setPadding(context.dp(16), 0, context.dp(16), 0)
        layoutParams = if (vertical) {
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                context.dp(44)
            ).apply { topMargin = if (index == 0) 0 else context.dp(8) }
        } else {
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                context.dp(44)
            ).apply { marginStart = if (index == 0) 0 else context.dp(8) }
        }
        when {
            action.risk -> {
                setTextColor(ContextCompat.getColor(context, R.color.autotask_red))
                backgroundTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(context, R.color.autotask_red_soft)
                )
                strokeWidth = context.dp(1)
                strokeColor = ColorStateList.valueOf(
                    ContextCompat.getColor(context, R.color.autotask_red_line)
                )
            }
            action.primary -> {
                setTextColor(accentOn)
                backgroundTintList = ColorStateList.valueOf(accent)
            }
            else -> {
                setTextColor(ContextCompat.getColor(context, R.color.autotask_text))
                strokeWidth = context.dp(1)
                strokeColor = ColorStateList.valueOf(
                    ContextCompat.getColor(context, R.color.autotask_line_strong)
                )
                backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
            }
        }
        setOnClickListener { onClick() }
    }

    private fun Context.dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
