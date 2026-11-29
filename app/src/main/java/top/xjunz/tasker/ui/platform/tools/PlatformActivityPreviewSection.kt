/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.tools

import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.card.MaterialCardView
import top.xjunz.tasker.R
import top.xjunz.tasker.ui.platform.PlatformUiState
import top.xjunz.tasker.ui.platform.data.InboxItem
import top.xjunz.tasker.ui.platform.data.RunItem
import java.util.Locale

/**
 * 工具页的真实状态预览：收件箱待确认与最近运行。
 * 只读展示，确认/取消与运行详情在 G1 页面实现。
 */
class PlatformActivityPreviewSection(
    fragment: Fragment
) : LinearLayout(fragment.requireContext()) {

    private val density = resources.displayMetrics.density

    init {
        orientation = VERTICAL
        gravity = Gravity.START
    }

    fun render(state: PlatformUiState) {
        removeAllViews()
        addHeader(R.string.autotask_preview_inbox_title, state.inbox.size)
        if (state.inbox.isEmpty()) {
            addEmpty(R.string.autotask_preview_inbox_empty)
        } else {
            state.inbox.take(MAX_ROWS).forEach { addInboxRow(it) }
        }

        addHeader(R.string.autotask_preview_runs_title, state.runs.size)
        if (state.runs.isEmpty()) {
            addEmpty(R.string.autotask_preview_runs_empty)
        } else {
            state.runs.take(MAX_ROWS).forEach { addRunRow(it) }
        }
    }

    private fun addHeader(titleRes: Int, count: Int) {
        addView(TextView(context).apply {
            setTextAppearance(R.style.AutoTask_Text_Micro)
            text = context.getString(titleRes) + " · " + count
            setPadding(0, 18.dp(), 0, 8.dp())
        })
    }

    private fun addEmpty(textRes: Int) {
        addView(TextView(context).apply {
            setTextAppearance(R.style.AutoTask_Text_Body)
            text = context.getString(textRes)
            setPadding(0, 6.dp(), 0, 6.dp())
        })
    }

    private fun addInboxRow(item: InboxItem) {
        addView(card(item.taskTitle, inboxMeta(item)), rowParams())
    }

    private fun inboxMeta(item: InboxItem): String {
        val amount = item.amount ?: context.getString(R.string.autotask_preview_amount_unknown)
        return context.getString(
            R.string.autotask_preview_inbox_meta,
            item.group,
            item.signal,
            amount
        ) + " · " + expiryLabel(item)
    }

    private fun expiryLabel(item: InboxItem): String {
        val remaining = item.remainingMs()
        if (remaining <= 0) return context.getString(R.string.autotask_preview_expired)
        val minutes = remaining / 60_000
        if (minutes < 1) return context.getString(R.string.autotask_preview_expires_short)
        return context.getString(R.string.autotask_preview_expires, minutes)
    }

    private fun addRunRow(item: RunItem) {
        addView(card(item.taskTitle, runMeta(item)), rowParams())
    }

    private fun runMeta(item: RunItem): String {
        val status = when {
            item.running -> context.getString(R.string.autotask_run_status_running)
            item.successful -> context.getString(R.string.autotask_run_status_success)
            else -> context.getString(R.string.autotask_run_status_failed)
        }
        val duration = item.durationMs?.let(::formatDuration)
            ?: context.getString(R.string.autotask_run_duration_running)
        return context.getString(R.string.autotask_preview_run_meta, status, duration)
    }

    private fun formatDuration(ms: Long): String = when {
        ms < 1_000 -> "${ms}ms"
        ms < 60_000 -> String.format(Locale.US, "%.1fs", ms / 1_000.0)
        else -> String.format(Locale.US, "%.1fm", ms / 60_000.0)
    }

    private fun card(title: String, meta: String) = MaterialCardView(context).apply {
        radius = 12.dp().toFloat()
        strokeWidth = 1.dp()
        strokeColor = ContextCompat.getColor(context, R.color.autotask_line)
        setCardBackgroundColor(ContextCompat.getColor(context, R.color.autotask_surface))
        addView(LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(16.dp(), 12.dp(), 16.dp(), 12.dp())
            addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_H3)
                text = title
            })
            addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = meta
                setPadding(0, 6.dp(), 0, 0)
            })
        })
    }

    private fun rowParams() = LayoutParams(
        LayoutParams.MATCH_PARENT,
        LayoutParams.WRAP_CONTENT
    ).apply { topMargin = 8.dp() }

    private fun Int.dp() = (this * density).toInt()

    private companion object {
        const val MAX_ROWS = 5
    }
}
