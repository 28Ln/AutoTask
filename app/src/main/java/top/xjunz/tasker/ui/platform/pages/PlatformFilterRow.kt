/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.pages

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.Gravity
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import top.xjunz.tasker.R

/**
 * G1 统一筛选 chips（AT-1TO1-005）。
 *
 * 任务、模板、日志三处不再各写一套 MaterialButton：高度 48dp（触控下限）、圆角 18dp、
 * 选中 accentSoft + accent 描边，未选中透明 + line 描边。横向滚动容器保证
 * 360dp 下不裁切；count 只作为文案的一部分，不改变点击语义。
 */
class PlatformFilterRow(
    context: Context,
    private val onSelect: (String) -> Unit
) : HorizontalScrollView(context) {

    data class Option(val key: String, val label: String, val count: Int? = null)

    private val row = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, 0.dp(), 0, 0.dp())
    }

    init {
        isHorizontalScrollBarEnabled = false
        clipToPadding = false
        addView(row)
    }

    fun render(options: List<Option>, selectedKey: String) {
        row.removeAllViews()
        options.forEach { option ->
            val selected = option.key == selectedKey
            val label = if (option.count == null) option.label else "${option.label} ${option.count}"
            row.addView(MaterialButton(context).apply {
                text = label
                isAllCaps = false
                textSize = 12f
                isSingleLine = true
                minWidth = 0
                minHeight = 0
                insetTop = 0
                insetBottom = 0
                cornerRadius = 18.dp()
                strokeWidth = 1.dp()
                setPadding(14.dp(), 0, 14.dp(), 0)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    48.dp()
                ).apply { marginEnd = 8.dp() }
                contentDescription = label
                setTextColor(
                    ContextCompat.getColor(
                        context,
                        if (selected) R.color.autotask_accent else R.color.autotask_text_2
                    )
                )
                strokeColor = ColorStateList.valueOf(
                    ContextCompat.getColor(
                        context,
                        if (selected) R.color.autotask_accent else R.color.autotask_line
                    )
                )
                backgroundTintList = ColorStateList.valueOf(
                    if (selected) ContextCompat.getColor(context, R.color.autotask_accent_soft)
                    else Color.TRANSPARENT
                )
                stateListAnimator = null
                setOnClickListener {
                    if (!selected) onSelect(option.key)
                }
            })
        }
    }

    private fun Int.dp(): Int = (this * resources.displayMetrics.density).toInt()
}
