/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.pages

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationManagerCompat
import com.google.android.material.card.MaterialCardView
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import top.xjunz.tasker.service.A11yAutomatorService
import top.xjunz.tasker.service.serviceController
import top.xjunz.tasker.ui.platform.PlatformUiState
import top.xjunz.tasker.ui.platform.navigation.PlatformRoute
import top.xjunz.tasker.ui.platform.sheet.PlatformSheet

/**
 * AT-UI-009 工具页：服务卡（UPTIME/QUEUE/TODAY、RUNNING/DEGRADED/STOPPED）、
 * 6 个调试工具、4 个平台服务、设计资源入口与重启确认。
 *
 * 服务状态与队列计数来自真实 `PlatformUiState`；重启确认只切真实服务开关。
 */
class ToolsPage(
    private val host: PlatformPageHost,
    private val kit: PlatformPageKit = PlatformPageKit(host.hostContext())
) : LinearLayout(host.hostContext()) {

    init {
        orientation = VERTICAL
    }

    fun renderError(retry: () -> Unit) {
        removeAllViews()
        addView(kit.header(R.string.autotask_tools_title2, R.string.autotask_shell_tools_desc))
        addView(kit.errorState(
            host.hostContext().getString(R.string.autotask_workbench_error_title),
            host.hostContext().getString(R.string.autotask_workbench_error_body),
            retry
        ))
    }

    fun render(state: PlatformUiState) {
        removeAllViews()
        val ctx = host.hostContext()
        addView(kit.header(R.string.autotask_tools_title2, R.string.autotask_shell_tools_desc))

        addView(serviceCard(state), kit.cardParams(10))
        addView(longRunBanner(), kit.cardParams(8))

        // 调试与检视。
        addView(kit.sectionTitle(R.string.autotask_tools_debug_title, ctx.getString(R.string.autotask_tools_debug_count)), kit.cardParams(4))
        addView(toolsGrid(state), kit.cardParams(2))

        // 平台服务。
        addView(kit.sectionTitle(R.string.autotask_tools_services_title, ctx.getString(R.string.autotask_tools_services_count)), kit.cardParams(4))
        addView(serviceRow(
            R.string.autotask_route_signal,
            R.string.autotask_tools_signal_desc,
            if (state.signal.running) ctx.getString(R.string.autotask_sig_running) else ctx.getString(R.string.autotask_sig_stopped),
            state.signal.running
        ) { host.openSubpage(PlatformRoute.SIGNAL) })
        addView(serviceRow(
            R.string.autotask_route_llm,
            R.string.autotask_tools_llm_desc,
            if (state.llm.configured) "READY" else "未配置",
            state.llm.configured
        ) { host.openSubpage(PlatformRoute.LLM) })
        val pendingPerms = permissionPendingCount()
        addView(serviceRow(
            R.string.autotask_route_permissions,
            R.string.autotask_tools_permissions_desc,
            if (pendingPerms > 0) ctx.getString(R.string.autotask_tools_pending_one, pendingPerms) else "OK",
            pendingPerms == 0
        ) { host.openSubpage(PlatformRoute.PERMISSIONS) })
        addView(serviceRow(
            R.string.autotask_route_settings,
            R.string.autotask_tools_settings_desc,
            null,
            true
        ) { host.openSubpage(PlatformRoute.SETTINGS) })

        // 设计资源。
        addView(kit.sectionTitle(R.string.autotask_tools_design_title, "HANDOFF"), kit.cardParams(4))
        addView(kit.clickableRow(
            ctx.getString(R.string.autotask_route_system),
            "色彩 · 字体 · 组件 · 动效 · 状态",
            ctx.getString(R.string.autotask_tools_design_open)
        ) { host.openSubpage(PlatformRoute.SYSTEM) }, kit.cardParams(4))

        // 数据运维。
        addView(kit.sectionTitle("数据与运维", "DATA"), kit.cardParams(4))
        addView(kit.clickableRow(
            ctx.getString(R.string.autotask_set_export_all),
            ctx.getString(R.string.autotask_set_export_desc)
        ) { host.exportAll() }, kit.cardParams(4))
        addView(kit.clickableRow(
            ctx.getString(R.string.autotask_diag_title),
            ctx.getString(R.string.autotask_diag_desc),
            "ZIP →"
        ) { host.exportDiagnostics() }, kit.cardParams(4))
        addView(kit.clickableRow(
            ctx.getString(R.string.autotask_set_import),
            ctx.getString(R.string.autotask_set_import_desc)
        ) { host.importFromFile() }, kit.cardParams(4))
        addView(kit.outlineButton(R.string.autotask_shell_rollback) {
            Preferences.uiPlatformV2 = false
            host.toast(ctx.getString(R.string.autotask_shell_rollback_done))
            host.openPrimary(PlatformRoute.HOME)
        }, kit.cardParams(10))
    }

    private fun serviceCard(state: PlatformUiState): MaterialCardView {
        val ctx = host.hostContext()
        val a11y = A11yAutomatorService.get() != null
        val notify = NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        val stopped = !state.service.running
        val degraded = !stopped && (!a11y || !notify)
        val stateLabel = when {
            stopped -> R.string.autotask_tools_state_stopped to R.color.autotask_red
            degraded -> R.string.autotask_tools_state_degraded to R.color.autotask_amber
            else -> R.string.autotask_tools_state_running to R.color.autotask_green
        }
        val uptime = state.service.uptimeMs()
        val today = todayRunCount(state)
        return kit.card(
            ctx.getString(R.string.autotask_tools_service_title),
            ctx.getString(R.string.autotask_tools_service_sub),
            stroke = if (stopped) R.color.autotask_red_line else R.color.autotask_line
        ) {
            // 状态 chip。
            addView(LinearLayout(ctx).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, kit.dp(6), 0, 0)
                addView(kit.chip(
                    ctx.getString(stateLabel.first),
                    if (stopped) R.color.autotask_red_soft else R.color.autotask_surface_2,
                    kit.color(stateLabel.second)
                ))
                if (degraded) {
                    addView(kit.chip(
                        ctx.getString(R.string.autotask_tools_state_degraded),
                        R.color.autotask_amber_soft,
                        kit.color(R.color.autotask_amber)
                    ))
                }
            })
            // 三项指标。
            addView(LinearLayout(ctx).apply {
                orientation = HORIZONTAL
                setPadding(0, kit.dp(10), 0, 0)
                addMetric(R.string.autotask_tools_uptime, if (stopped) "—" else kit.formatDuration(uptime))
                addMetric(R.string.autotask_tools_queue, state.inboxCount.toString())
                addMetric(R.string.autotask_tools_today, today.toString())
            })
            if (degraded) {
                addView(kit.note(ctx.getString(R.string.autotask_tools_degraded_body)))
            }
            if (stopped) {
                addView(kit.note(ctx.getString(R.string.autotask_tools_stopped_body)))
            }
            // 操作。
            addView(LinearLayout(ctx).apply {
                orientation = HORIZONTAL
                gravity = Gravity.END
                setPadding(0, kit.dp(10), 0, 0)
                if (stopped) {
                    addView(kit.button(R.string.autotask_tools_start_service, primary = true) {
                        host.startService()
                        host.reload()
                    })
                } else {
                    addView(kit.button(R.string.autotask_route_logs) { host.openSubpage(PlatformRoute.LOGS) })
                    addView(kit.outlineButton(R.string.autotask_tools_restart_service) {
                        confirmRestart()
                    })
                }
            })
        }
    }

    private fun LinearLayout.addMetric(titleRes: Int, value: String) {
        addView(LinearLayout(context).apply {
            orientation = VERTICAL
            layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = context.getString(titleRes)
                setTextColor(kit.color(R.color.autotask_text_3))
            })
            addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_H2)
                text = value
            })
        })
    }

    private fun longRunBanner(): MaterialCardView {
        val ctx = host.hostContext()
        return kit.card(
            ctx.getString(R.string.autotask_tools_long_run_hint),
            null,
            stroke = R.color.autotask_accent_line,
            fill = R.color.autotask_accent_soft
        ) { }
    }

    private fun toolsGrid(state: PlatformUiState): LinearLayout {
        val ctx = host.hostContext()
        // 6 个调试工具：悬浮检视器 / 控件树导出 / 手势录制 / 点击自动化 / 运行日志 / 快照回放。
        val items = listOf(
            Triple(R.string.autotask_tools_inspector, R.string.autotask_tools_inspector_desc, ToolsAction.INSPECTOR),
            Triple(R.string.autotask_tools_dump_tree, R.string.autotask_tools_dump_tree_desc, ToolsAction.DUMP_TREE),
            Triple(R.string.autotask_tools_gesture, R.string.autotask_tools_gesture_desc, ToolsAction.GESTURE),
            Triple(R.string.autotask_tools_click, R.string.autotask_tools_click_desc, ToolsAction.CLICK),
            Triple(R.string.autotask_tools_logs, R.string.autotask_tools_logs_desc, ToolsAction.LOGS),
            Triple(R.string.autotask_tools_snapshots, R.string.autotask_tools_snapshots_desc, ToolsAction.SNAPSHOTS)
        )
        val grid = LinearLayout(ctx).apply { orientation = VERTICAL }
        items.chunked(2).forEach { row ->
            grid.addView(LinearLayout(ctx).apply {
                orientation = HORIZONTAL
                row.forEach { (title, desc, action) ->
                    addView(toolTile(title, desc) { onTool(action, state) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = kit.dp(6)
                        topMargin = kit.dp(6)
                    })
                }
                if (row.size == 1) addView(android.view.View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
            })
        }
        return grid
    }

    private fun toolTile(titleRes: Int, descRes: Int, onClick: () -> Unit): MaterialCardView {
        val ctx = host.hostContext()
        val card = kit.card("", null, content = {
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_H3)
                text = ctx.getString(titleRes)
                maxLines = 1
            })
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = ctx.getString(descRes)
                setTextColor(kit.color(R.color.autotask_text_2))
                setPadding(0, kit.dp(3), 0, 0)
            })
        })
        card.minimumHeight = kit.dp(62)
        card.isClickable = true
        card.isFocusable = true
        card.contentDescription = ctx.getString(titleRes) + " " + ctx.getString(descRes)
        card.setOnClickListener { onClick() }
        return card
    }

    private fun serviceRow(
        titleRes: Int,
        descRes: Int,
        right: String?,
        ok: Boolean,
        onClick: () -> Unit
    ): LinearLayout {
        val ctx = host.hostContext()
        return kit.clickableRow(
            ctx.getString(titleRes),
            ctx.getString(descRes),
            right,
            if (ok) kit.color(R.color.autotask_green) else kit.color(R.color.autotask_amber)
        ) { onClick() }
    }

    private fun onTool(action: ToolsAction, state: PlatformUiState) {
        val ctx = host.hostContext()
        when (action) {
            ToolsAction.LOGS -> host.openSubpage(PlatformRoute.LOGS)
            ToolsAction.SNAPSHOTS -> host.openSubpage(PlatformRoute.RUN, state.runs.firstOrNull()?.id)
            ToolsAction.INSPECTOR, ToolsAction.DUMP_TREE, ToolsAction.GESTURE, ToolsAction.CLICK -> {
                // 复用旧壳调试能力：从任务库/新建入口进入真实手势/控件拾取流程，不伪造工具页。
                host.openPrimary(PlatformRoute.TASKS)
                kit.toast(ctx.getString(R.string.autotask_workbench_quick_click_desc))
            }
        }
    }

    private fun confirmRestart() {
        val ctx = host.hostContext()
        PlatformSheet.show(
            ctx,
            ctx.getString(R.string.autotask_tools_restart_service),
            ctx.getString(R.string.autotask_tools_restart_confirm),
            primaryLabel = ctx.getString(R.string.autotask_action_confirm),
            onPrimary = {
                // 停止后由用户从服务面板重新启动；不自动重启以避免与真实执行竞争。
                runCatching { serviceController.stopService() }
                host.toast(ctx.getString(R.string.autotask_tools_restart_confirm))
                host.reload()
            },
            secondaryLabel = ctx.getString(R.string.autotask_action_cancel),
            risk = true
        )
    }

    private fun permissionPendingCount(): Int {
        val notify = NotificationManagerCompat.from(host.hostContext()).areNotificationsEnabled()
        val a11y = A11yAutomatorService.get() != null
        return listOf(a11y, notify).count { !it }
    }

    private fun todayRunCount(state: PlatformUiState): Int {
        val start = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        return state.runs.count { it.startedAt >= start }
    }

    private enum class ToolsAction { INSPECTOR, DUMP_TREE, GESTURE, CLICK, LOGS, SNAPSHOTS }
}