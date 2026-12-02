/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.sheet

import android.content.Context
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

/**
 * 平台统一底部弹层。替代默认居中的 MaterialAlertDialog，保证模板包详情、
 * 保留策略、Signal 测试等次要动作与原型使用同一套 surface / 圆角 / 按钮。
 *
 * 只负责展示与回调，不读业务数据；调用方传入最终文案。
 */
object PlatformSheet {

    fun show(
        context: Context,
        title: String,
        body: String,
        primaryLabel: String? = null,
        onPrimary: (() -> Unit)? = null,
        secondaryLabel: String? = null,
        onSecondary: (() -> Unit)? = null,
        risk: Boolean = false
    ): BottomSheetDialog {
        val dialog = BottomSheetDialog(context)
        val pad = dp(context, 20)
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
            setPadding(pad, dp(context, 8), pad, dp(context, 20))
            background = GradientDrawable().apply {
                setColor(ContextCompat.getColor(context, R.color.autotask_surface))
                cornerRadii = floatArrayOf(
                    dp(context, 24).toFloat(), dp(context, 24).toFloat(),
                    dp(context, 24).toFloat(), dp(context, 24).toFloat(),
                    0f, 0f, 0f, 0f
                )
            }
        }

        root.addView(View(context).apply {
            setBackgroundColor(ContextCompat.getColor(context, R.color.autotask_line_strong))
            layoutParams = LinearLayout.LayoutParams(dp(context, 40), dp(context, 4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(context, 18)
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
            setPadding(0, dp(context, 10), 0, dp(context, 18))
        })

        val actions = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        if (secondaryLabel != null) {
            actions.addView(button(context, secondaryLabel, false, accent, accentOn) {
                onSecondary?.invoke()
                dialog.dismiss()
            })
        }
        if (primaryLabel != null) {
            actions.addView(button(context, primaryLabel, true, accent, accentOn) {
                onPrimary?.invoke()
                dialog.dismiss()
            })
        }
        root.addView(actions)

        dialog.setContentView(root)
        dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            ?.setBackgroundColor(Color.TRANSPARENT)
        dialog.window?.setDimAmount(0.6f)
        dialog.show()
        return dialog
    }

    private fun button(
        context: Context,
        label: String,
        primary: Boolean,
        accent: Int,
        accentOn: Int,
        onClick: () -> Unit
    ): MaterialButton = MaterialButton(context).apply {
        text = label
        isAllCaps = false
        textSize = 12f
        minWidth = 0
        minHeight = 0
        insetTop = 0
        insetBottom = 0
        cornerRadius = dp(context, 12)
        setPadding(dp(context, 16), 0, dp(context, 16), 0)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            dp(context, 44)
        ).apply { marginStart = dp(context, 8) }
        if (primary) {
            setTextColor(accentOn)
            backgroundTintList = android.content.res.ColorStateList.valueOf(accent)
        } else {
            setTextColor(ContextCompat.getColor(context, R.color.autotask_text))
            strokeWidth = dp(context, 1)
            strokeColor = android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(context, R.color.autotask_line_strong)
            )
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.TRANSPARENT)
        }
        setOnClickListener { onClick() }
    }

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
