/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.templates

import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.card.MaterialCardView
import top.xjunz.tasker.R
import top.xjunz.tasker.ui.platform.PlatformUiState
import top.xjunz.tasker.ui.platform.data.TemplatePackageItem
import top.xjunz.tasker.ui.platform.data.TemplateRisk
/**
 * 新壳模板页：只读展示真实模板包，安装/编辑在 G1 展开。
 */
class PlatformTemplateListSection(
    fragment: Fragment
) : LinearLayout(fragment.requireContext()) {

    private val density = resources.displayMetrics.density

    init {
        orientation = VERTICAL
        gravity = Gravity.START
    }

    fun render(state: PlatformUiState) {
        removeAllViews()
        addView(TextView(context).apply {
            setTextAppearance(R.style.AutoTask_Text_Micro)
            text = context.getString(R.string.autotask_template_count, state.templates.size)
            setPadding(0, 18.dp(), 0, 8.dp())
        })
        if (state.templates.isEmpty()) {
            addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_Body)
                text = context.getString(R.string.autotask_template_empty)
                setPadding(0, 8.dp(), 0, 8.dp())
            })
            return
        }
        state.templates.forEach { addView(packageCard(it), rowParams()) }
    }

    private fun packageCard(item: TemplatePackageItem) = MaterialCardView(context).apply {
        radius = 12.dp().toFloat()
        strokeWidth = 1.dp()
        strokeColor = ContextCompat.getColor(context, R.color.autotask_line)
        setCardBackgroundColor(ContextCompat.getColor(context, R.color.autotask_surface))
        addView(LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(16.dp(), 14.dp(), 16.dp(), 14.dp())
            addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_H3)
                text = item.title
            })
            addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = context.getString(
                    R.string.autotask_template_meta,
                    item.source,
                    item.taskCount,
                    riskLabel(item.risk)
                )
                setPadding(0, 6.dp(), 0, 0)
            })
        })
    }

    private fun riskLabel(risk: TemplateRisk): String = when (risk) {
        TemplateRisk.LOW -> context.getString(R.string.autotask_risk_low)
        TemplateRisk.MEDIUM -> context.getString(R.string.autotask_risk_medium)
        TemplateRisk.HIGH -> context.getString(R.string.autotask_risk_high)
    }

    private fun rowParams() = LayoutParams(
        LayoutParams.MATCH_PARENT,
        LayoutParams.WRAP_CONTENT
    ).apply { topMargin = 8.dp() }

    private fun Int.dp() = (this * density).toInt()
}
