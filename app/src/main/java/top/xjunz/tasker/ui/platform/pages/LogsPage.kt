/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.pages

import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.card.MaterialCardView
import top.xjunz.tasker.R
import top.xjunz.tasker.ui.platform.PlatformUiState
import top.xjunz.tasker.ui.platform.data.RunItem
import top.xjunz.tasker.ui.platform.data.TaskType
import top.xjunz.tasker.ui.platform.navigation.PlatformRoute

/**
 * AT-UI-011 运行日志：48 条首屏 ≤14 行、筛选全部/失败/常驻/一次性/慢运行、
 * 加载更多、7 天 / 2,000 条保留说明、空/错态主动作。
 *
 * 日志来自真实 `PlatformUiState.runs`；不伪造行。
 */
class LogsPage(
    private val host: PlatformPageHost,
    private val kit: PlatformPageKit = PlatformPageKit(host.hostContext())
) : LinearLayout(host.hostContext()), PageBound {

    init {
        orientation = VERTICAL
    }


    private enum class Filter(val labelRes: Int, val match: (RunItem, PlatformUiState) -> Boolean) {
        ALL(R.string.autotask_logs_filter_all, { _, _ -> true }),
        FAILED(R.string.autotask_logs_filter_failed, { run, _ -> !run.running && !run.successful }),
        RESIDENT(R.string.autotask_logs_filter_resident, { run, s -> typeOf(run, s) == TaskType.RESIDENT }),
        ONESHOT(R.string.autotask_logs_filter_oneshot, { run, s -> typeOf(run, s) == TaskType.ONESHOT }),
        SLOW(R.string.autotask_logs_filter_slow, { run, _ -> (run.durationMs ?: 0) >= SLOW_MS })
    }

    private var state: PlatformUiState? = null
    private var filter = Filter.ALL
    private var visibleCount = FIRST_PAGE

    fun render(s: PlatformUiState) {
        state = s
        rebuild()
    }

    override fun bind(state: PlatformUiState?) {
        if (state == null) renderError { host.reload() } else render(state)
    }

    fun renderError(retry: () -> Unit) {
        removeAllViews()
        state = null
        addView(kit.header(R.string.autotask_logs_title2, R.string.autotask_subpage_logs_intro))
        addView(kit.errorState(
            host.hostContext().getString(R.string.autotask_logs_error_title),
            host.hostContext().getString(R.string.autotask_logs_error_body),
            retry
        ))
    }

    private fun rebuild() {
        removeAllViews()
        val s = state ?: return
        val ctx = host.hostContext()
        val runs = s.runs.sortedByDescending { it.startedAt }

        // 页头：标题 + 计数。
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val block = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        block.addView(TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_H1)
            text = ctx.getString(R.string.autotask_logs_title2)
        })
        block.addView(TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_Micro)
            text = ctx.getString(R.string.autotask_logs_shown, runs.size, runs.count { it.startedAt >= System.currentTimeMillis() - 86_400_000L })
            setPadding(0, kit.dp(4), 0, 0)
        })
        header.addView(block)
        addView(header)

        // 保留说明。
        addView(kit.card(
            ctx.getString(R.string.autotask_logs_retention_title),
            null,
            stroke = R.color.autotask_accent_line,
            fill = R.color.autotask_accent_soft
        ) {
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = ctx.getString(R.string.autotask_logs_retention_body)
            })
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = ctx.getString(R.string.autotask_logs_retention_action)
                setTextColor(kit.color(R.color.autotask_accent))
                setPadding(0, kit.dp(6), 0, 0)
                isClickable = true
                setOnClickListener { host.openSubpage(PlatformRoute.SETTINGS) }
            })
        }, kit.cardParams(10))

        // 筛选（带计数）：AT-1TO1-005 统一 chips。
        val filterRow = PlatformFilterRow(ctx) { key ->
            filter = runCatching { Filter.valueOf(key) }.getOrDefault(Filter.ALL)
            visibleCount = FIRST_PAGE
            rebuild()
        }
        filterRow.render(
            Filter.values().map { item ->
                val count = runs.count { r -> item.match(r, s) }
                PlatformFilterRow.Option(
                    item.name,
                    ctx.getString(item.labelRes, count).substringBefore(' '),
                    count
                )
            },
            filter.name
        )
        addView(filterRow, kit.cardParams(10))

        val filtered = runs.filter { filter.match(it, s) }
        if (filtered.isEmpty()) {
            addView(kit.emptyState(
                ctx.getString(R.string.autotask_logs_empty_title),
                ctx.getString(R.string.autotask_logs_empty_body),
                R.string.autotask_logs_empty_action
            ) { host.openPrimary(PlatformRoute.TASKS) }, kit.cardParams(10))
            return
        }

        addView(kit.note(ctx.getString(R.string.autotask_logs_first_limit, FIRST_PAGE)), kit.cardParams(2))
        filtered.take(visibleCount).forEach { addView(logRow(it, s), kit.cardParams(6)) }
        if (filtered.size > visibleCount) {
            val remaining = filtered.size - visibleCount
            val more = kit.outlineButton(R.string.autotask_logs_load_more) {
                visibleCount += FIRST_PAGE
                rebuild()
            }
            more.text = host.hostContext().getString(R.string.autotask_logs_load_more, remaining)
            addView(more, kit.cardParams(8))
        }
    }

    private fun logRow(run: RunItem, s: PlatformUiState): MaterialCardView {
        val ctx = host.hostContext()
        val (statusText, statusColor) = when {
            run.running -> ctx.getString(R.string.autotask_run_status_running) to kit.color(R.color.autotask_accent)
            run.successful -> ctx.getString(R.string.autotask_run_status_success) to kit.color(R.color.autotask_green)
            else -> ctx.getString(R.string.autotask_run_status_failed) to kit.color(R.color.autotask_red)
        }
        val card = kit.card("", null, content = {
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(TextView(ctx).apply {
                    setTextAppearance(R.style.AutoTask_Text_Micro)
                    text = kit.formatTime(run.startedAt, "HH:mm")
                    setTextColor(kit.color(R.color.autotask_text_3))
                    setPadding(0, 0, kit.dp(10), 0)
                })
                addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    addView(TextView(ctx).apply {
                        setTextAppearance(R.style.AutoTask_Text_H3)
                        text = run.taskTitle
                        maxLines = 1
                    })
                    addView(TextView(ctx).apply {
                        setTextAppearance(R.style.AutoTask_Text_Micro)
                        val steps = if (run.totalSteps > 0) "${run.completedSteps}/${run.totalSteps} 步" else ""
                        val dur = run.durationMs?.let { kit.formatDuration(it) } ?: ctx.getString(R.string.autotask_run_duration_running)
                        text = listOf(typeLabel(run, s), steps, dur).filter { it.isNotBlank() }.joinToString(" · ")
                        setTextColor(kit.color(R.color.autotask_text_2))
                    })
                })
                addView(TextView(ctx).apply {
                    setTextAppearance(R.style.AutoTask_Text_Micro)
                    text = statusText
                    setTextColor(statusColor)
                })
            })
        })
        card.isClickable = true
        card.isFocusable = true
        card.contentDescription = run.taskTitle + " " + statusText
        card.setOnClickListener { host.openSubpage(PlatformRoute.RUN, run.id) }
        return card
    }

    private fun typeLabel(run: RunItem, s: PlatformUiState): String {
        val t = s.tasks.firstOrNull { it.id == run.taskId }?.type ?: return ""
        return when (t) {
            TaskType.RESIDENT -> host.hostContext().getString(R.string.autotask_tasks_type_resident)
            TaskType.ONESHOT -> host.hostContext().getString(R.string.autotask_tasks_type_oneshot)
            TaskType.UNKNOWN -> ""
        }
    }

    private fun isResident(run: RunItem, s: PlatformUiState) =
        s.tasks.firstOrNull { it.id == run.taskId }?.type == TaskType.RESIDENT

    private fun isOneshot(run: RunItem, s: PlatformUiState) =
        s.tasks.firstOrNull { it.id == run.taskId }?.type == TaskType.ONESHOT

    private companion object {
        fun typeOf(run: RunItem, s: PlatformUiState) =
            s.tasks.firstOrNull { it.id == run.taskId }?.type

        const val FIRST_PAGE = 14
        const val SLOW_MS = 5_000L
    }
}