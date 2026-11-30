/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.pages

import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationManagerCompat
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.xjunz.tasker.R
import top.xjunz.tasker.service.A11yAutomatorService
import top.xjunz.tasker.core.logging.AppLogger
import top.xjunz.tasker.util.ShizukuUtil

/**
 * AT-UI-014 权限与自启动：无障碍 / 通知 / 电池 / Shizuku 四项，
 * 每项「用途 / 拒绝影响 / 操作」，顶部只提示一个最影响当前使用的待处理项，
 * 重新检测有进度与结果 toast；文案不责备用户。
 */
class PermissionsPage(
    private val host: PlatformPageHost,
    private val kit: PlatformPageKit = PlatformPageKit(host.hostContext())
) : LinearLayout(host.hostContext()) {

    init {
        orientation = VERTICAL
    }

    fun render() {
        removeAllViews()
        val ctx = host.hostContext()
        val checks = collect()
        addView(kit.header(R.string.autotask_route_permissions, R.string.autotask_subpage_permissions_intro))
        addView(TextView(ctx).apply {
            setTextAppearance(R.style.AutoTask_Text_H2)
            text = ctx.getString(R.string.autotask_perm_intro2)
        })
        addView(kit.body(ctx.getString(R.string.autotask_perm_intro_desc)), kit.cardParams(2))

        // 顶部只显示 1 个最影响当前使用的待处理项。
        val firstPending = checks.firstOrNull { !it.ok && !it.optional }
        if (firstPending != null) {
            addView(pendingBanner(firstPending), kit.cardParams(10))
        }

        checks.forEach { addView(permissionCard(it), kit.cardParams(10)) }

        addView(kit.card("", null) {
            addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = ctx.getString(R.string.autotask_perm_why)
                setTextColor(kit.color(R.color.autotask_text_2))
            })
        }, kit.cardParams(14))

        addView(kit.button(R.string.autotask_perm_recheck, primary = false) {
            recheck()
        }, kit.cardParams(10))
    }

    fun renderCheckFailed() {
        removeAllViews()
        val ctx = host.hostContext()
        addView(kit.header(R.string.autotask_route_permissions, R.string.autotask_subpage_permissions_intro))
        addView(kit.errorState(
            ctx.getString(R.string.autotask_perm_check_failed_title),
            ctx.getString(R.string.autotask_perm_check_failed_body),
        ) { recheck() })
    }

    private fun collect(): List<Check> {
        val ctx = host.hostContext()
        val power = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
        val a11y = A11yAutomatorService.get() != null
        val notify = NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        val battery = power.isIgnoringBatteryOptimizations(ctx.packageName)
        val shizuku = runCatching { ShizukuUtil.isShizukuAvailable }.getOrDefault(false)
        return listOf(
            Check(
                R.string.autotask_perm_a11y, R.string.autotask_perm_a11y_use, R.string.autotask_perm_a11y_deny, a11y,
                action = { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            ),
            Check(
                R.string.autotask_perm_notify, R.string.autotask_perm_notify_use, R.string.autotask_perm_notify_deny, notify,
                action = {
                    ctx.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                    )
                }
            ),
            Check(
                R.string.autotask_perm_battery, R.string.autotask_perm_battery_use, R.string.autotask_perm_battery_deny, battery,
                action = { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            ),
            Check(
                R.string.autotask_perm_shizuku, R.string.autotask_perm_shizuku_use, R.string.autotask_perm_shizuku_deny, shizuku,
                optional = true,
                action = { ShizukuUtil.launchShizukuManager() }
            )
        )
    }

    private fun pendingBanner(check: Check): MaterialCardView {
        val ctx = host.hostContext()
        return kit.card(
            ctx.getString(R.string.autotask_workbench_permission_title),
            null,
            stroke = R.color.autotask_amber_line,
            fill = R.color.autotask_amber_soft
        ) {
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = ctx.getString(R.string.autotask_workbench_permission_body)
                setTextColor(kit.color(R.color.autotask_amber))
            })
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = ctx.getString(R.string.autotask_workbench_permission_action)
                setTextColor(kit.color(R.color.autotask_amber))
                setPadding(0, kit.dp(6), 0, 0)
                isClickable = true
                setOnClickListener { check.action() }
            })
        }
    }

    private fun permissionCard(check: Check): MaterialCardView {
        val ctx = host.hostContext()
        val stateRes = when {
            check.ok -> R.string.autotask_perm_state_ok
            check.optional -> R.string.autotask_perm_state_optional
            else -> R.string.autotask_perm_state_pending
        }
        val stateColor = when {
            check.ok -> kit.color(R.color.autotask_green)
            check.optional -> kit.color(R.color.autotask_text_3)
            else -> kit.color(R.color.autotask_amber)
        }
        return kit.card("", null, stroke = if (!check.ok && !check.optional) R.color.autotask_amber_line else R.color.autotask_line) {
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(TextView(ctx).apply {
                    setTextAppearance(R.style.AutoTask_Text_H3)
                    text = ctx.getString(check.titleRes)
                    layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(TextView(ctx).apply {
                    setTextAppearance(R.style.AutoTask_Text_Micro)
                    text = ctx.getString(stateRes)
                    setTextColor(stateColor)
                })
            })
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = ctx.getString(R.string.autotask_perm_use, ctx.getString(check.useRes))
                setTextColor(kit.color(R.color.autotask_text_2))
                setPadding(0, kit.dp(6), 0, 0)
            })
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = ctx.getString(R.string.autotask_perm_deny, ctx.getString(check.denyRes))
                setTextColor(kit.color(R.color.autotask_text_3))
                setPadding(0, kit.dp(3), 0, 0)
            })
            addView(kit.outlineButton(
                if (check.ok) R.string.autotask_subpage_permission_open else R.string.autotask_subpage_permission_open
            ) { check.action() })
        }
    }

    private fun recheck() {
        val ctx = host.hostContext()
        val scope = host.pageScope()
        scope.launch {
            host.toast(ctx.getString(R.string.autotask_perm_rechecking))
            withContext(Dispatchers.Main) { delay(600) }
            try {
                render()
                val pending = collect().count { !it.ok && !it.optional }
                host.toast(ctx.getString(R.string.autotask_perm_rechecked, pending))
            } catch (t: Throwable) {
                // AT-UI-030: 检测失败要有可行动错误态，而不是静默或误报“全部通过”。
                AppLogger.e("PermissionsPage", "recheck failed", t)
                renderCheckFailed()
            }
        }
    }

    private data class Check(
        val titleRes: Int,
        val useRes: Int,
        val denyRes: Int,
        val ok: Boolean,
        val optional: Boolean = false,
        val action: () -> Unit
    )
}