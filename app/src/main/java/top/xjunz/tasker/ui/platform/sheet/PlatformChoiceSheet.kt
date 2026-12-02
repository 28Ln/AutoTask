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
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.google.android.material.bottomsheet.BottomSheetDialog
import top.xjunz.tasker.R

/**
 * G1 AutoTask 下拉/单选底部弹层（AT-1TO1-005）。
 *
 * 替代 Material 默认 popup：与 PlatformSheet 共用 24dp 圆角、32dp handle、
 * surface 背景和 accentSoft 选中态。选项超过一屏时在 sheet 内滚动。
 */
object PlatformChoiceSheet {

    data class Option(val key: String, val label: String)

    fun show(
        context: Context,
        title: String,
        options: List<Option>,
        selectedKey: String?,
        onSelect: (String) -> Unit
    ): BottomSheetDialog {
        val dialog = BottomSheetDialog(context)
        val pad = context.dp(20)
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
                bottomMargin = context.dp(16)
            }
        })
        root.addView(TextView(context).apply {
            setTextAppearance(R.style.AutoTask_Text_H2)
            text = title
            setTextColor(ContextCompat.getColor(context, R.color.autotask_text))
        })

        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, context.dp(10), 0, 0)
        }
        options.forEach { option ->
            val selected = option.key == selectedKey
            list.addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = context.dp(52)
                isClickable = true
                isFocusable = true
                contentDescription = option.label
                setPadding(context.dp(12), 0, context.dp(12), 0)
                background = GradientDrawable().apply {
                    cornerRadius = context.dp(12).toFloat()
                    setColor(
                        if (selected) ContextCompat.getColor(context, R.color.autotask_accent_soft)
                        else Color.TRANSPARENT
                    )
                }
                addView(TextView(context).apply {
                    setTextAppearance(R.style.AutoTask_Text_Body)
                    text = option.label
                    setTextColor(
                        ContextCompat.getColor(
                            context,
                            if (selected) R.color.autotask_accent else R.color.autotask_text
                        )
                    )
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                if (selected) addView(TextView(context).apply {
                    setTextAppearance(R.style.AutoTask_Text_H3)
                    text = "✓"
                    setTextColor(ContextCompat.getColor(context, R.color.autotask_accent))
                })
                setOnClickListener {
                    onSelect(option.key)
                    dialog.dismiss()
                }
            }, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(4) })
        }

        val scroll = ScrollView(context).apply {
            isFillViewport = false
            addView(list)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                context.dp(320)
            )
        }
        root.addView(scroll)
        dialog.setContentView(root)
        dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            ?.setBackgroundColor(Color.TRANSPARENT)
        dialog.window?.setDimAmount(0.55f)
        dialog.show()
        return dialog
    }

    private fun Context.dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
