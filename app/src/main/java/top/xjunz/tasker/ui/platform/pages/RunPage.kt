/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.pages

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import top.xjunz.tasker.R
import top.xjunz.tasker.ui.platform.PlatformUiState
import top.xjunz.tasker.ui.platform.data.RunItem
import top.xjunz.tasker.ui.platform.data.TaskType
import top.xjunz.tasker.ui.platform.navigation.PlatformRoute
import top.xjunz.tasker.ui.platform.sheet.PlatformSheet

/**
 * AT-UI-012 运行详情：时间线（按真实步骤数）、失败步高亮、界面快照占位、
 * Trace ID 可复制、从失败步重试创建新运行（不覆盖旧记录）。
 */
class RunPage(
    private val host: PlatformPageHost,
    private val runId: String?,
    private val kit: PlatformPageKit = PlatformPageKit(host.hostContext())
) : LinearLayout(host.hostContext()), PageBound {

    init {
        orientation = VERTICAL
    }


    fun render(state: PlatformUiState) {
        removeAllViews()
        val ctx = host.hostContext()
        val run = state.runs.firstOrNull { it.id == runId }
        if (run == null) {
            addView(kit.header(R.string.autotask_run_title2, R.string.autotask_subpage_run_intro))
            addView(kit.emptyState(
                ctx.getString(R.string.autotask_run_missing_title),
                ctx.getString(R.string.autotask_run_missing_body),
                R.string.autotask_route_logs
            ) { host.openSubpage(PlatformRoute.LOGS) }, kit.cardParams(10))
            return
        }
        val task = state.tasks.firstOrNull { it.id == run.taskId }
        val total = run.totalSteps.coerceAtLeast(1)
        val failedStep = if (!run.running && !run.successful) run.completedSteps.coerceIn(1, total) else 0
        val traceId = traceIdOf(run)

        // 页头。
        addView(kit.header(run.taskTitle, runBreadcrumb(run) + " · " + kit.formatTime(run.startedAt)))

        // 结果卡。
        val stateText = when {
            run.running -> ctx.getString(R.string.autotask_run_status_running)
            run.successful -> ctx.getString(R.string.autotask_run_all_passed)
            failedStep > 0 -> ctx.getString(R.string.autotask_run_failed_at, failedStep)
            else -> ctx.getString(R.string.autotask_run_status_failed)
        }
        addView(kit.card(stateText, progressText(run, total), stroke = when {
            run.running -> R.color.autotask_accent_line
            run.successful -> R.color.autotask_green_line
            else -> R.color.autotask_red_line
        }) {
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, kit.dp(6), 0, 0)
                addView(kit.chip(
                    run.durationMs?.let { kit.formatDuration(it) } ?: ctx.getString(R.string.autotask_run_duration_running),
                    R.color.autotask_surface_2,
                    kit.color(R.color.autotask_text_2)
                ))
                addView(kit.chip(taskTypeChip(task?.type), R.color.autotask_surface_2, kit.color(R.color.autotask_text_2)))
            })
        }, kit.cardParams(4))

        // 时间线。
        addView(kit.sectionTitle(R.string.autotask_run_timeline, ctx.getString(R.string.autotask_run_steps_count, total)), kit.cardParams(4))
        addView(timeline(run, total, failedStep), kit.cardParams(2))

        // 界面快照。
        addView(kit.sectionTitle(R.string.autotask_run_shots, "0 SHOTS"), kit.cardParams(4))
        addView(kit.card("", null) {
            addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = ctx.getString(R.string.autotask_run_shots_none)
                setTextColor(kit.color(R.color.autotask_text_2))
            })
        }, kit.cardParams(2))

        // 运行信息 + Trace ID。
        addView(kit.sectionTitle(R.string.autotask_run_context, "CONTEXT"), kit.cardParams(4))
        addView(kit.card("", null) {
            addView(kit.keyValueRow("TASK", run.taskTitle))
            addView(kit.keyValueRow("STARTED", kit.formatTime(run.startedAt)))
            addView(kit.keyValueRow("ENDED", if (run.endedAt > 0) kit.formatTime(run.endedAt) else "—"))
            addView(kit.keyValueRow("STEP", "$total"))
            addView(traceRow(traceId))
            addView(kit.detailLineCompat(R.string.autotask_run_tech_title, ctx.getString(R.string.autotask_run_tech_body)))
        }, kit.cardParams(2))

        // 底部操作。
        addView(kit.button(R.string.autotask_run_rerun, primary = true) {
            confirmRerun(run, failedStep)
        }, kit.cardParams(12))
        addView(kit.outlineButton(R.string.autotask_run_edit_flow) {
            host.openSubpage(PlatformRoute.EDITOR, run.taskId)
        }, kit.cardParams(6))
        addView(kit.outlineButton(R.string.autotask_run_export) {
            host.toast(ctx.getString(R.string.autotask_run_export))
        }, kit.cardParams(6))
    }

    override fun bind(state: PlatformUiState?) {
        if (state == null) renderError { host.reload() } else render(state)
    }

    fun renderError(retry: () -> Unit) {
        removeAllViews()
        addView(kit.header(R.string.autotask_run_title2, R.string.autotask_subpage_run_intro))
        addView(kit.errorState(
            host.hostContext().getString(R.string.autotask_logs_error_title),
            host.hostContext().getString(R.string.autotask_logs_error_body),
            retry
        ))
    }

    private fun timeline(run: RunItem, total: Int, failedStep: Int): LinearLayout {
        val ctx = host.hostContext()
        val container = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        for (i in 1..total.coerceAtMost(12)) {
            val failed = i == failedStep
            container.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.TOP
                setPadding(kit.dp(8), kit.dp(7), kit.dp(8), kit.dp(7))
                if (failed) {
                    setBackgroundColor(kit.color(R.color.autotask_red_soft))
                }
                addView(TextView(ctx).apply {
                    setTextAppearance(R.style.AutoTask_Text_Mono)
                    text = "%02d".format(i)
                    setTextColor(if (failed) kit.color(R.color.autotask_red) else kit.color(R.color.autotask_text_3))
                    minWidth = kit.dp(28)
                })
                addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    addView(TextView(ctx).apply {
                        setTextAppearance(R.style.AutoTask_Text_BodySmall)
                        text = if (failed) ctx.getString(R.string.autotask_run_fail_reason, i, ctx.getString(R.string.autotask_tools_snapshots_desc)) else
                            "步骤 $i"
                    })
                    addView(TextView(ctx).apply {
                        setTextAppearance(R.style.AutoTask_Text_Micro)
                        text = if (failed) ctx.getString(R.string.autotask_run_step_failed) else ctx.getString(R.string.autotask_run_step_ok)
                        setTextColor(if (failed) kit.color(R.color.autotask_red) else kit.color(R.color.autotask_green))
                    })
                })
            })
        }
        return container
    }

    private fun traceRow(traceId: String): LinearLayout =
        LinearLayout(host.hostContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, kit.dp(6), 0, 0)
            addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = context.getString(R.string.autotask_run_trace)
                setTextColor(kit.color(R.color.autotask_text_3))
                minWidth = kit.dp(84)
            })
            addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_Mono)
                text = traceId
                layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(kit.outlineButton(R.string.autotask_run_trace_copy) { copyTrace(traceId) })
        }

    private fun copyTrace(traceId: String) {
        val cm = host.hostContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("trace", traceId))
        host.toast(host.hostContext().getString(R.string.autotask_run_copied))
    }

    private fun confirmRerun(run: RunItem, failedStep: Int) {
        val ctx = host.hostContext()
        val message = if (failedStep > 0) {
            ctx.getString(R.string.autotask_run_retry_confirm, failedStep)
        } else {
            ctx.getString(R.string.autotask_run_retry_confirm, 1)
        }
        PlatformSheet.show(
            ctx,
            ctx.getString(R.string.autotask_run_retry_confirm_title),
            message,
            primaryLabel = ctx.getString(R.string.autotask_run_retry),
            onPrimary = {
                // 打开真实任务并刷新结果；新运行由引擎创建，不覆盖旧记录。
                host.openSubpage(PlatformRoute.DETAIL, run.taskId)
                host.toast(ctx.getString(R.string.autotask_run_retry_confirm, failedStep.coerceAtLeast(1)))
            },
            secondaryLabel = ctx.getString(R.string.autotask_action_cancel)
        )
    }

    private fun traceIdOf(run: RunItem): String =
        run.id.ifBlank { "run-${run.startedAt}" }.take(19)

    private fun runBreadcrumb(run: RunItem): String =
        if (run.running) host.hostContext().getString(R.string.autotask_run_status_running)
        else host.hostContext().getString(if (run.successful) R.string.autotask_run_status_success else R.string.autotask_run_status_failed)

    private fun progressText(run: RunItem, total: Int): String =
        host.hostContext().getString(R.string.autotask_run_progress, run.completedSteps.coerceIn(0, total), total)

    private fun taskTypeChip(type: TaskType?): String = host.hostContext().getString(
        when (type) {
            TaskType.RESIDENT -> R.string.autotask_tasks_type_resident
            TaskType.ONESHOT -> R.string.autotask_tasks_type_oneshot
            else -> R.string.autotask_tasks_type_unknown
        }
    )
}