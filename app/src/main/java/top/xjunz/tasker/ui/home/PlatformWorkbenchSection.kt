/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.home

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Chronometer
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.fragment.app.Fragment
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import top.xjunz.tasker.BuildConfig
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import top.xjunz.tasker.service.A11yAutomatorService
import top.xjunz.tasker.ui.platform.PlatformSubpageActivity
import top.xjunz.tasker.ui.platform.PlatformUiState
import top.xjunz.tasker.ui.platform.data.RunItem
import top.xjunz.tasker.ui.platform.data.TaskItem
import top.xjunz.tasker.ui.platform.data.TaskType
import top.xjunz.tasker.ui.platform.navigation.PlatformRoute
import top.xjunz.tasker.util.ShizukuUtil
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * AT-UI-004 工作台：只消费 [PlatformUiState] 与系统权限状态。
 *
 * 正在执行卡不制造步骤/进度：只有真实运行快照带步骤时才显示 x/y；
 * 没有运行时显示空态，服务未启动时显示引擎未运行卡。
 */
class PlatformWorkbenchSection(
    private val fragment: Fragment,
    private val onOpenSubpage: (PlatformRoute, String?) -> Unit,
    private val onOpenPrimary: (PlatformRoute) -> Unit,
    private val onImport: () -> Unit,
    private val onQuickCreate: (Int) -> Unit,
    private val onStartService: () -> Unit,
    private val onRetry: () -> Unit
) : LinearLayout(fragment.requireContext()) {

    private val ctx get() = fragment.requireContext()
    private val density get() = resources.displayMetrics.density
    private val accent get() = color(R.color.autotask_accent)
    private val textPrimary get() = color(R.color.autotask_text)
    private val textSecondary get() = color(R.color.autotask_text_2)
    private val textTertiary get() = color(R.color.autotask_text_3)
    private val green get() = color(R.color.autotask_green)
    private val amber get() = color(R.color.autotask_amber)
    private val red get() = color(R.color.autotask_red)

    private val brandPlatform: TextView
    private val kicker: TextView
    private val hero: TextView
    private val heroDesc: TextView
    private val metricToday: TextView
    private val metricSuccess: TextView
    private val metricInbox: TextView
    private val metricResident: TextView
    private val metricTodayNote: TextView
    private val metricSuccessNote: TextView
    private val metricInboxNote: TextView
    private val metricResidentNote: TextView
    private val notificationBanner: View
    private val notificationAction: TextView
    private val notificationDismiss: TextView
    private val emptyCard: View
    private val runningHeader: View
    private val runningDetail: TextView
    private val runningCard: View
    private val quickHeader: View
    private val quickGrid: View
    private val inboxCard: View
    private val recentHeader: View
    private val checksHeader: View
    private val runningTitle: TextView
    private val runningChipCard: MaterialCardView
    private val runningChip: TextView
    private val runningTimer: Chronometer
    private val runningMeta: TextView
    private val runningProgress: ProgressBar
    private val runningStep: TextView
    private val runningState: TextView
    private val runningHint: TextView
    private val runningActions: LinearLayout
    private val inboxCount: TextView
    private val inboxBody: TextView
    private val recentContainer: LinearLayout
    private val checksContainer: LinearLayout
    private val errorCard: View
    private val errorRetry: MaterialButton

    private var bannerDismissed = false

    init {
        orientation = VERTICAL
        layoutParams = LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        LayoutInflater.from(ctx).inflate(R.layout.fragment_workbench, this, true)
        setPadding(0, dp(4), 0, dp(10))

        brandPlatform = findViewById(R.id.workbench_brand_platform)
        kicker = findViewById(R.id.workbench_kicker)
        hero = findViewById(R.id.workbench_hero)
        heroDesc = findViewById(R.id.workbench_hero_desc)
        metricToday = findViewById(R.id.workbench_metric_today_value)
        metricSuccess = findViewById(R.id.workbench_metric_success_value)
        metricInbox = findViewById(R.id.workbench_metric_inbox_value)
        metricResident = findViewById(R.id.workbench_metric_resident_value)
        metricTodayNote = findViewById(R.id.workbench_metric_today_note)
        metricSuccessNote = findViewById(R.id.workbench_metric_success_note)
        metricInboxNote = findViewById(R.id.workbench_metric_inbox_note)
        metricResidentNote = findViewById(R.id.workbench_metric_resident_note)
        notificationBanner = findViewById(R.id.workbench_notification_banner)
        notificationAction = findViewById(R.id.workbench_notification_action)
        notificationDismiss = findViewById(R.id.workbench_notification_dismiss)
        emptyCard = findViewById(R.id.workbench_empty_card)
        runningHeader = findViewById(R.id.workbench_running_header)
        runningDetail = findViewById(R.id.workbench_running_detail)
        runningCard = findViewById(R.id.workbench_running_card)
        quickHeader = findViewById(R.id.workbench_quick_header)
        quickGrid = findViewById(R.id.workbench_quick_grid)
        inboxCard = findViewById(R.id.workbench_inbox_card)
        recentHeader = findViewById(R.id.workbench_recent_header)
        checksHeader = findViewById(R.id.workbench_checks_header)
        runningTitle = findViewById(R.id.workbench_running_title)
        runningChipCard = findViewById(R.id.workbench_running_chip_card)
        runningChip = findViewById(R.id.workbench_running_chip)
        runningTimer = findViewById(R.id.workbench_running_timer)
        runningMeta = findViewById(R.id.workbench_running_meta)
        runningProgress = findViewById(R.id.workbench_running_progress)
        runningStep = findViewById(R.id.workbench_running_step)
        runningState = findViewById(R.id.workbench_running_state)
        runningHint = findViewById(R.id.workbench_running_hint)
        runningActions = findViewById(R.id.workbench_running_actions)
        inboxCount = findViewById(R.id.workbench_inbox_count)
        inboxBody = findViewById(R.id.workbench_inbox_body)
        recentContainer = findViewById(R.id.workbench_recent_container)
        checksContainer = findViewById(R.id.workbench_checks_container)
        errorCard = findViewById(R.id.workbench_error_card)
        errorRetry = findViewById(R.id.workbench_error_retry)

        brandPlatform.text = ctx.getString(
            R.string.autotask_workbench_brand_platform,
            BuildConfig.VERSION_NAME.substringBefore('-')
        )
        kicker.text = ctx.getString(
            R.string.autotask_workbench_kicker,
            SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date())
        )
        bindHero()
        bindMetricClicks()
        bindQuickActions()
        bindNotification()
        bindChromeActions()
        renderLoading()
    }

    fun render(state: PlatformUiState) {
        val empty = state.tasks.isEmpty()
        errorCard.visibility = GONE
        emptyCard.visibility = if (empty) VISIBLE else GONE
        setContentSectionsVisible(!empty)
        bindHeroDesc(state)
        bindMetrics(state)
        bindNotification()
        if (!empty) {
            bindRunning(state)
            bindInbox(state)
            bindRecent(state.runs)
            bindChecks()
        }
    }

    private fun setContentSectionsVisible(visible: Boolean) {
        val visibility = if (visible) VISIBLE else GONE
        runningHeader.visibility = visibility
        runningCard.visibility = visibility
        quickHeader.visibility = visibility
        quickGrid.visibility = visibility
        inboxCard.visibility = visibility
        recentHeader.visibility = visibility
        recentContainer.visibility = visibility
        checksHeader.visibility = visibility
        checksContainer.visibility = visibility
    }

    fun renderLoading() {
        errorCard.visibility = GONE
        setContentSectionsVisible(false)
        runningHeader.visibility = VISIBLE
        runningCard.visibility = VISIBLE
        emptyCard.visibility = GONE
        metricToday.text = ctx.getString(R.string.autotask_workbench_metric_unknown)
        metricSuccess.text = ctx.getString(R.string.autotask_workbench_metric_unknown)
        metricInbox.text = ctx.getString(R.string.autotask_workbench_metric_unknown)
        metricResident.text = ctx.getString(R.string.autotask_workbench_metric_unknown)
        metricTodayNote.text = ""
        metricSuccessNote.text = ""
        metricInboxNote.text = ""
        metricResidentNote.text = ""
        heroDesc.text = ctx.getString(R.string.autotask_workbench_loading)
        runningTitle.text = ctx.getString(R.string.autotask_workbench_loading)
        runningChipCard.visibility = GONE
        runningTimer.visibility = GONE
        runningProgress.visibility = GONE
        runningMeta.visibility = GONE
        runningStep.visibility = GONE
        runningState.visibility = GONE
        runningHint.visibility = GONE
        runningActions.visibility = GONE
        runningDetail.visibility = GONE
        recentContainer.removeAllViews()
        checksContainer.removeAllViews()
    }

    fun renderError() {
        runningTimer.stop()
        errorCard.visibility = VISIBLE
        setContentSectionsVisible(false)
        runningCard.visibility = GONE
        emptyCard.visibility = GONE
        runningDetail.visibility = GONE
        heroDesc.text = ctx.getString(R.string.autotask_workbench_error_body)
        metricToday.text = ctx.getString(R.string.autotask_workbench_metric_unknown)
        metricSuccess.text = ctx.getString(R.string.autotask_workbench_metric_unknown)
        metricInbox.text = ctx.getString(R.string.autotask_workbench_metric_unknown)
        metricResident.text = ctx.getString(R.string.autotask_workbench_metric_unknown)
    }

    private fun bindHero() {
        val line1 = ctx.getString(R.string.autotask_workbench_hero_line1)
        val line2 = ctx.getString(R.string.autotask_workbench_hero_line2)
        val text = "$line1\n$line2"
        hero.text = android.text.SpannableString(text).apply {
            setSpan(
                android.text.style.ForegroundColorSpan(accent),
                line1.length + 1,
                text.length,
                android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
    }

    private fun bindHeroDesc(state: PlatformUiState) {
        heroDesc.text = ctx.getString(
            R.string.autotask_workbench_hero_desc,
            state.tasks.size,
            state.residentTaskCount,
            todayRuns(state).size
        )
    }

    private fun bindMetrics(state: PlatformUiState) {
        val runs = todayRuns(state)
        val completed = runs.filter { !it.running }
        val succeeded = completed.count { it.successful }
        val failed = completed.size - succeeded
        val rate = if (completed.isEmpty()) null else succeeded * 100 / completed.size

        metricToday.text = runs.size.toString()
        metricTodayNote.text = ctx.getString(R.string.autotask_workbench_footnote_today, completed.size)

        metricSuccess.text = rate?.let {
            ctx.getString(R.string.autotask_workbench_metric_percent, it)
        } ?: ctx.getString(R.string.autotask_workbench_metric_unknown)
        metricSuccessNote.text = ctx.getString(
            R.string.autotask_workbench_footnote_success, succeeded, failed
        )

        metricInbox.text = state.inboxCount.toString()
        metricInboxNote.text = ctx.getString(
            R.string.autotask_workbench_footnote_inbox, state.inboxCount
        )

        val residentGroups = state.tasks
            .filter { it.enabled && it.type == TaskType.RESIDENT }
            .map { it.group ?: ctx.getString(R.string.autotask_task_group_unknown) }
            .distinct()
            .size
        metricResident.text = state.residentTaskCount.toString()
        metricResidentNote.text = ctx.getString(
            R.string.autotask_workbench_footnote_resident, residentGroups
        )
    }

    private fun bindMetricClicks() {
        findViewById<View>(R.id.workbench_metric_today_card).setOnClickListener {
            onOpenSubpage(PlatformRoute.LOGS, null)
        }
        findViewById<View>(R.id.workbench_metric_success_card).setOnClickListener {
            onOpenSubpage(PlatformRoute.LOGS, null)
        }
        findViewById<View>(R.id.workbench_metric_inbox_card).setOnClickListener {
            onOpenSubpage(PlatformRoute.INBOX, null)
        }
        findViewById<View>(R.id.workbench_metric_resident_card).setOnClickListener {
            onOpenPrimary(PlatformRoute.TASKS)
        }
    }

    private fun bindChromeActions() {
        findViewById<ImageButton>(R.id.workbench_theme_button).setOnClickListener {
            val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val mode = if (dark) {
                AppCompatDelegate.MODE_NIGHT_NO
            } else {
                AppCompatDelegate.MODE_NIGHT_YES
            }
            Preferences.nightMode = mode
            AppCompatDelegate.setDefaultNightMode(mode)
        }
        findViewById<ImageButton>(R.id.workbench_notification_button).setOnClickListener {
            onOpenSubpage(PlatformRoute.INBOX, null)
        }
        findViewById<View>(R.id.workbench_empty_templates).setOnClickListener {
            onOpenPrimary(PlatformRoute.TEMPLATES)
        }
        findViewById<View>(R.id.workbench_empty_new_task).setOnClickListener {
            onQuickCreate(QUICK_NEW)
        }
        errorRetry.setOnClickListener { onRetry() }
    }

    private fun bindQuickActions() {
        findViewById<View>(R.id.workbench_quick_new).setOnClickListener {
            onQuickCreate(QUICK_NEW)
        }
        findViewById<View>(R.id.workbench_quick_gesture).setOnClickListener {
            onQuickCreate(QUICK_GESTURE)
        }
        findViewById<View>(R.id.workbench_quick_click).setOnClickListener {
            onQuickCreate(QUICK_CLICK)
        }
        findViewById<View>(R.id.workbench_quick_import).setOnClickListener {
            onImport()
        }
    }

    private fun bindNotification() {
        val enabled = NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        notificationBanner.visibility = if (enabled || bannerDismissed) GONE else VISIBLE
        notificationAction.setOnClickListener {
            ctx.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            )
        }
        notificationDismiss.setOnClickListener {
            bannerDismissed = true
            notificationBanner.visibility = GONE
        }
    }

    private fun bindRunning(state: PlatformUiState) {
        runningActions.removeAllViews()
        runningTimer.stop()
        runningProgress.visibility = GONE
        runningTimer.visibility = GONE
        runningChipCard.visibility = VISIBLE
        runningMeta.visibility = VISIBLE
        runningStep.visibility = VISIBLE
        runningState.visibility = VISIBLE
        runningHint.visibility = VISIBLE
        runningActions.visibility = VISIBLE
        runningDetail.visibility = VISIBLE

        val run = state.runs.firstOrNull { it.running }
        when {
            run != null -> bindActiveRun(run, state.tasks.firstOrNull { it.id == run.taskId })
            !state.service.running -> bindEngineStopped()
            else -> bindIdle()
        }
    }

    private fun bindActiveRun(run: RunItem, task: TaskItem?) {
        runningTitle.text = run.taskTitle
        setChip("RUNNING", R.color.autotask_green_soft, green)
        runningMeta.text = ctx.getString(
            R.string.autotask_workbench_running_meta,
            task?.group ?: ctx.getString(R.string.autotask_task_group_unknown),
            ctx.getString(
                when (task?.type) {
                    TaskType.RESIDENT -> R.string.autotask_workbench_type_resident
                    TaskType.ONESHOT -> R.string.autotask_workbench_type_oneshot
                    else -> R.string.autotask_workbench_type_unknown
                }
            )
        )
        runningTimer.visibility = VISIBLE
        runningTimer.base = SystemClock.elapsedRealtime() -
            (System.currentTimeMillis() - run.startedAt)
        runningTimer.start()

        if (run.totalSteps > 0) {
            val completed = run.completedSteps.coerceIn(0, run.totalSteps)
            runningProgress.visibility = VISIBLE
            runningProgress.max = run.totalSteps
            runningProgress.progress = completed
            runningStep.text = ctx.getString(
                R.string.autotask_workbench_running_step, completed, run.totalSteps
            )
        } else {
            runningStep.text = ctx.getString(R.string.autotask_workbench_running_step_unknown)
        }
        runningState.text = run.currentStep?.let {
            ctx.getString(R.string.autotask_workbench_running_current, it)
        } ?: ctx.getString(R.string.autotask_workbench_running_current_unknown)
        runningHint.visibility = VISIBLE
        runningHint.text = ctx.getString(R.string.autotask_workbench_running_hint)
        addRunningAction(R.string.autotask_workbench_action_view) {
            onOpenSubpage(PlatformRoute.DETAIL, run.taskId)
        }
        addRunningAction(R.string.autotask_workbench_action_flow) {
            onOpenSubpage(PlatformRoute.EDITOR, run.taskId)
        }
        runningDetail.setOnClickListener {
            onOpenSubpage(PlatformRoute.DETAIL, run.taskId)
        }
    }

    private fun bindIdle() {
        runningTitle.text = ctx.getString(R.string.autotask_workbench_running_empty_title)
        setChip("IDLE", R.color.autotask_surface_2, textSecondary)
        runningMeta.text = ctx.getString(R.string.autotask_workbench_running_empty_body)
        runningStep.visibility = GONE
        runningState.visibility = GONE
        runningHint.visibility = GONE
        runningActions.visibility = GONE
        runningDetail.setOnClickListener {
            onOpenSubpage(PlatformRoute.LOGS, null)
        }
    }

    private fun bindEngineStopped() {
        runningTitle.text = ctx.getString(R.string.autotask_workbench_engine_title)
        setChip("STOPPED", R.color.autotask_red_soft, red)
        runningMeta.text = ctx.getString(R.string.autotask_workbench_engine_body)
        runningMeta.visibility = VISIBLE
        runningStep.visibility = GONE
        runningState.visibility = GONE
        runningHint.visibility = GONE
        runningActions.visibility = VISIBLE
        addRunningAction(R.string.autotask_workbench_engine_start) {
            onStartService()
        }
        addRunningAction(R.string.autotask_workbench_engine_logs) {
            onOpenSubpage(PlatformRoute.LOGS, null)
        }
        runningDetail.setOnClickListener {
            onOpenSubpage(PlatformRoute.LOGS, null)
        }
    }

    private fun addRunningAction(textRes: Int, action: () -> Unit) {
        runningActions.addView(MaterialButton(ctx).apply {
            isAllCaps = false
            text = ctx.getString(textRes)
            setTextColor(accent)
            backgroundTintList = ColorStateList.valueOf(android.graphics.Color.TRANSPARENT)
            strokeColor = ColorStateList.valueOf(color(R.color.autotask_line_strong))
            strokeWidth = dp(1)
            cornerRadius = dp(12)
            minHeight = dp(48)
            minWidth = 0
            setPadding(dp(14), 0, dp(14), 0)
            layoutParams = LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(48)
            ).apply { marginStart = dp(8) }
            setOnClickListener { action() }
        })
    }

    private fun bindInbox(state: PlatformUiState) {
        val items = state.inbox
        inboxCount.text = items.size.toString()
        val eventCount = items.count { it.group.contains("合约") || it.group.contains("事件") }
        val sensitiveCount = items.size - eventCount
        inboxBody.text = if (items.isEmpty()) {
            ctx.getString(R.string.autotask_workbench_inbox_empty)
        } else {
            ctx.getString(R.string.autotask_workbench_inbox_body, eventCount, sensitiveCount)
        }
        findViewById<View>(R.id.workbench_inbox_card).setOnClickListener {
            onOpenSubpage(PlatformRoute.INBOX, null)
        }
    }

    private fun bindRecent(runs: List<RunItem>) {
        recentContainer.removeAllViews()
        val recent = runs.take(3)
        if (recent.isEmpty()) {
            recentContainer.addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = ctx.getString(R.string.autotask_workbench_recent_empty)
                setPadding(dp(2), dp(12), dp(2), dp(12))
            })
            return
        }
        recent.forEach { run ->
            val row = LayoutInflater.from(ctx)
                .inflate(R.layout.item_recent_run, recentContainer, false)
            val statusColor = when {
                run.running -> accent
                run.successful -> green
                else -> red
            }
            ViewCompat.setBackgroundTintList(
                row.findViewById<View>(R.id.recent_status_dot),
                ColorStateList.valueOf(statusColor)
            )
            row.findViewById<TextView>(R.id.recent_title).text = run.taskTitle
            row.findViewById<TextView>(R.id.recent_meta).text = if (run.running) {
                ctx.getString(R.string.autotask_run_duration_running)
            } else {
                ctx.getString(
                    R.string.autotask_subpage_run_duration,
                    formatDuration(run.durationMs)
                )
            }
            val status = row.findViewById<TextView>(R.id.recent_status)
            status.text = ctx.getString(
                when {
                    run.running -> R.string.autotask_run_status_running
                    run.successful -> R.string.autotask_run_status_success
                    else -> R.string.autotask_run_status_failed
                }
            )
            status.setTextColor(statusColor)
            row.findViewById<TextView>(R.id.recent_time).text =
                SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(run.startedAt))
            row.setOnClickListener {
                onOpenSubpage(PlatformRoute.RUN, run.id)
            }
            recentContainer.addView(row)
        }
    }

    private fun bindChecks() {
        checksContainer.removeAllViews()
        val power = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
        val checks = listOf(
            Check(
                ctx.getString(R.string.autotask_workbench_check_a11y),
                A11yAutomatorService.get() != null
            ),
            Check(
                ctx.getString(R.string.autotask_workbench_check_notify),
                NotificationManagerCompat.from(ctx).areNotificationsEnabled()
            ),
            Check(
                ctx.getString(R.string.autotask_workbench_check_battery),
                power.isIgnoringBatteryOptimizations(ctx.packageName)
            ),
            Check(
                ctx.getString(R.string.autotask_workbench_check_shizuku),
                runCatching { ShizukuUtil.isShizukuAvailable }.getOrDefault(false)
            )
        ).sortedBy { it.on }

        checks.forEachIndexed { index, check ->
            if (index > 0) {
                checksContainer.addView(View(ctx).apply {
                    setBackgroundColor(color(R.color.autotask_line))
                    layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
                        .apply { marginStart = dp(10); marginEnd = dp(10) }
                })
            }
            checksContainer.addView(LinearLayout(ctx).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(48)
                setPadding(dp(10), 0, dp(10), 0)
                isClickable = true
                isFocusable = true
                background = ContextCompat.getDrawable(ctx, R.drawable.bg_autotask_task_row)
                addView(TextView(ctx).apply {
                    text = if (check.on) "✓" else "!"
                    textSize = 14f
                    setTextColor(if (check.on) green else amber)
                    gravity = Gravity.CENTER
                    layoutParams = LayoutParams(dp(20), LayoutParams.WRAP_CONTENT)
                })
                addView(TextView(ctx).apply {
                    setTextAppearance(R.style.AutoTask_Text_BodySmall)
                    text = check.title
                    setTextColor(textPrimary)
                    layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
                        .apply { marginStart = dp(8) }
                })
                addView(TextView(ctx).apply {
                    setTextAppearance(R.style.AutoTask_Text_Micro)
                    text = ctx.getString(
                        if (check.on) R.string.autotask_workbench_check_on
                        else R.string.autotask_workbench_check_off
                    )
                    setTextColor(if (check.on) green else amber)
                })
                addView(TextView(ctx).apply {
                    setTextAppearance(R.style.AutoTask_Text_Micro)
                    text = "›"
                    setTextColor(textTertiary)
                    setPadding(dp(8), 0, 0, 0)
                })
                setOnClickListener {
                    onOpenSubpage(PlatformRoute.PERMISSIONS, null)
                }
            })
        }
    }

    private fun todayRuns(state: PlatformUiState): List<RunItem> {
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return state.runs.filter { it.startedAt >= start }
    }

    private fun formatDuration(durationMs: Long?): String {
        if (durationMs == null) return ctx.getString(R.string.autotask_run_duration_running)
        val seconds = durationMs / 1000f
        return if (seconds < 60f) {
            String.format(Locale.US, "%.1fs", seconds)
        } else {
            val minutes = (seconds / 60).toInt()
            val rest = (seconds % 60).toInt()
            String.format(Locale.US, "%dm %02ds", minutes, rest)
        }
    }

    private fun setChip(label: String, @androidx.annotation.ColorRes background: Int, textColor: Int) {
        runningChip.text = label
        runningChip.setTextColor(textColor)
        runningChipCard.setCardBackgroundColor(color(background))
        runningChipCard.visibility = VISIBLE
    }

    private fun color(res: Int): Int = ContextCompat.getColor(ctx, res)

    private fun dp(value: Int): Int = (value * density).toInt()

    override fun onDetachedFromWindow() {
        runningTimer.stop()
        super.onDetachedFromWindow()
    }

    private data class Check(val title: String, val on: Boolean)

    companion object {
        const val QUICK_NEW = -1
        const val QUICK_GESTURE = 2
        const val QUICK_CLICK = 1
    }
}
