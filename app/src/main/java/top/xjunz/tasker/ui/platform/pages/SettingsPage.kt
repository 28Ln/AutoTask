/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.pages

import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import top.xjunz.tasker.BuildConfig
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import top.xjunz.tasker.service.StandbyForegroundService
import top.xjunz.tasker.ui.platform.PlatformUiState
import top.xjunz.tasker.ui.platform.navigation.PlatformRoute
import top.xjunz.tasker.ui.platform.sheet.PlatformChoiceSheet

/**
 * AT-UI-013 平台设置：主题三态 / 列表密度 / 动效即时生效；运行与服务、
 * 数据与记录、关于三组；导入/导出走 SAF；设置项一行一个决策。
 */
class SettingsPage(
    private val host: PlatformPageHost,
    private val kit: PlatformPageKit = PlatformPageKit(host.hostContext())
) : LinearLayout(host.hostContext()), PageBound {

    init {
        orientation = VERTICAL
    }


    private var state: PlatformUiState? = null

    fun render(s: PlatformUiState) {
        state = s
        rebuild()
    }

    override fun bind(state: PlatformUiState?) {
        if (state == null) renderError { host.reload() } else render(state)
    }

    fun renderError(retry: () -> Unit) {
        removeAllViews()
        addView(kit.header(R.string.autotask_route_settings, R.string.autotask_subpage_settings_intro))
        addView(kit.errorState(
            host.hostContext().getString(R.string.autotask_workbench_error_title),
            host.hostContext().getString(R.string.autotask_workbench_error_body),
            retry
        ))
    }

    private fun rebuild() {
        removeAllViews()
        val ctx = host.hostContext()
        val s = state
        addView(kit.header(R.string.autotask_route_settings, R.string.autotask_subpage_settings_intro))

        // ===== 外观 =====
        addView(kit.sectionTitle(R.string.autotask_set_appearance, ctx.getString(R.string.autotask_set_immediate)), kit.cardParams(4))
        addView(kit.card(ctx.getString(R.string.autotask_set_theme), ctx.getString(R.string.autotask_set_theme_desc)) {
            addView(themeSegmented())
            addView(kit.divider())
            addView(densityRow())
            addView(kit.divider())
            addView(kit.switchRow(
                ctx.getString(R.string.autotask_set_motion),
                ctx.getString(R.string.autotask_set_motion_desc),
                Preferences.uiMotionEnabled
            ) { value ->
                Preferences.uiMotionEnabled = value
                host.toast(ctx.getString(R.string.autotask_set_no_restart))
                rebuild()
            })
        }, kit.cardParams(4))
        addView(kit.note(ctx.getString(R.string.autotask_set_note)), kit.cardParams(2))

        // ===== 运行与服务 =====
        addView(kit.sectionTitle(R.string.autotask_set_run_services, "RUNTIME"), kit.cardParams(4))
        addView(routeRow(R.string.autotask_route_permissions, R.string.autotask_tools_permissions_desc, PlatformRoute.PERMISSIONS), kit.cardParams(2))
        addView(routeRow(
            R.string.autotask_route_signal,
            R.string.autotask_tools_signal_desc,
            PlatformRoute.SIGNAL,
            if (s?.signal?.running == true) "RUNNING" else "STOPPED",
            s?.signal?.running == true
        ), kit.cardParams(2))
        addView(routeRow(
            R.string.autotask_route_llm,
            R.string.autotask_tools_llm_desc,
            PlatformRoute.LLM,
            if (s?.llm?.configured == true) "READY" else "未配置",
            s?.llm?.configured == true
        ), kit.cardParams(2))
        addView(kit.switchRow(
            ctx.getString(R.string.autotask_set_foreground),
            ctx.getString(R.string.autotask_set_foreground_desc),
            Preferences.standbyServiceEnabled
        ) { value ->
            Preferences.standbyServiceEnabled = value
            if (value) {
                StandbyForegroundService.start(ctx)
                host.toast(ctx.getString(R.string.autotask_set_foreground_on))
            } else {
                StandbyForegroundService.stop(ctx)
                host.toast(ctx.getString(R.string.autotask_set_foreground_off))
            }
            rebuild()
        }, kit.cardParams(2))

        // ===== 数据与记录 =====
        addView(kit.sectionTitle(R.string.autotask_set_data, "DATA"), kit.cardParams(4))
        addView(retentionRow(R.string.autotask_set_log_retention, R.string.autotask_set_log_retention_desc, Preferences.logRetentionDays) { v ->
            Preferences.logRetentionDays = v
            rebuild()
        }, kit.cardParams(2))
        addView(retentionRow(R.string.autotask_set_snapshot_retention, R.string.autotask_set_snapshot_retention_desc, Preferences.snapshotRetentionDays) { v ->
            Preferences.snapshotRetentionDays = v
            rebuild()
        }, kit.cardParams(2))
        addView(kit.clickableRow(
            ctx.getString(R.string.autotask_set_export_all),
            ctx.getString(R.string.autotask_set_export_desc),
            "EXPORT →"
        ) { host.exportAll() }, kit.cardParams(2))
        addView(kit.clickableRow(
            ctx.getString(R.string.autotask_set_import),
            ctx.getString(R.string.autotask_set_import_desc),
            "IMPORT →"
        ) { host.importFromFile() }, kit.cardParams(2))

        // ===== 关于 =====
        addView(kit.sectionTitle(R.string.autotask_set_about, "ABOUT"), kit.cardParams(4))
        addView(kit.clickableRow(
            ctx.getString(R.string.autotask_route_system),
            "色彩 · 字体 · 组件 · 动效 · 状态",
            "OPEN →"
        ) { host.openSubpage(PlatformRoute.SYSTEM) }, kit.cardParams(2))
        addView(kit.clickableRow(
            ctx.getString(R.string.autotask_set_version),
            ctx.getString(R.string.autotask_set_version_desc, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
            "ARM64"
        ) { host.toast(BuildConfig.VERSION_NAME) }, kit.cardParams(2))
        addView(kit.switchRow(
            ctx.getString(R.string.autotask_shell_rollback),
            "旧 5 tab 回滚路径",
            false
        ) {
            Preferences.uiPlatformV2 = false
            host.toast(ctx.getString(R.string.autotask_shell_rollback_done))
            host.openPrimary(PlatformRoute.HOME)
        }, kit.cardParams(2))
    }

    private fun themeSegmented(): LinearLayout {
        val ctx = host.hostContext()
        val current = when (Preferences.nightMode) {
            AppCompatDelegate.MODE_NIGHT_NO -> ctx.getString(R.string.autotask_set_theme_light)
            AppCompatDelegate.MODE_NIGHT_YES -> ctx.getString(R.string.autotask_set_theme_dark)
            else -> ctx.getString(R.string.autotask_set_theme_system)
        }
        return kit.segmented(
            listOf(
                ctx.getString(R.string.autotask_set_theme_system),
                ctx.getString(R.string.autotask_set_theme_light),
                ctx.getString(R.string.autotask_set_theme_dark)
            ),
            current
        ) { label ->
            val mode = when (label) {
                ctx.getString(R.string.autotask_set_theme_light) -> AppCompatDelegate.MODE_NIGHT_NO
                ctx.getString(R.string.autotask_set_theme_dark) -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
            Preferences.nightMode = mode
            AppCompatDelegate.setDefaultNightMode(mode)
            // 子页自行处理 uiMode，setDefaultNightMode 不会触发重建；这里主动重建内容树，
            // 保证主题即时生效且不重建 Activity（窗口 id 不变）。
            host.applyAppearance()
            rebuild()
        }
    }

    private fun densityRow(): LinearLayout {
        val ctx = host.hostContext()
        val compact = Preferences.uiDensityCompact
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, kit.dp(8), 0, 0)
        }
        row.addView(TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_H3)
            text = ctx.getString(R.string.autotask_set_density)
        })
        row.addView(TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_BodySmall)
            text = ctx.getString(R.string.autotask_set_density_desc)
            setTextColor(kit.color(R.color.autotask_text_2))
            setPadding(0, kit.dp(2), 0, kit.dp(6))
        })
        row.addView(kit.segmented(
            listOf(
                ctx.getString(R.string.autotask_set_density_comfortable),
                ctx.getString(R.string.autotask_set_density_compact)
            ),
            if (compact) ctx.getString(R.string.autotask_set_density_compact) else ctx.getString(R.string.autotask_set_density_comfortable)
        ) { label ->
            Preferences.uiDensityCompact = label == ctx.getString(R.string.autotask_set_density_compact)
            host.relocateKeepScroll()
            rebuild()
        })
        return row
    }

    private fun retentionRow(titleRes: Int, descRes: Int, current: Int, onPick: (Int) -> Unit): LinearLayout {
        val ctx = host.hostContext()
        return kit.clickableRow(
            ctx.getString(titleRes),
            ctx.getString(descRes),
            ctx.getString(R.string.autotask_set_log_value, current)
        ) {
            val options = intArrayOf(3, 7, 14, 30)
            PlatformChoiceSheet.show(
                ctx,
                ctx.getString(titleRes),
                options.map {
                    PlatformChoiceSheet.Option(
                        it.toString(),
                        ctx.getString(R.string.autotask_set_log_value, it)
                    )
                },
                current.toString()
            ) { key ->
                key.toIntOrNull()?.let(onPick)
            }
        }
    }

    private fun routeRow(
        titleRes: Int,
        descRes: Int,
        route: PlatformRoute,
        right: String? = "→",
        ok: Boolean = true
    ): LinearLayout {
        val ctx = host.hostContext()
        return kit.clickableRow(
            ctx.getString(titleRes),
            ctx.getString(descRes),
            right,
            if (ok) kit.color(R.color.autotask_green) else kit.color(R.color.autotask_text_3)
        ) { host.openSubpage(route) }
    }
}