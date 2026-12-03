/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.xjunz.tasker.BuildConfig
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import top.xjunz.tasker.app
import top.xjunz.tasker.core.diagnostics.DiagnosticsExporter
import top.xjunz.tasker.core.logging.AppLogger
import top.xjunz.tasker.engine.task.XTask
import top.xjunz.tasker.ktx.makeContentUri
import top.xjunz.tasker.service.A11yAutomatorService
import top.xjunz.tasker.service.serviceController
import top.xjunz.tasker.task.inspector.InspectorMode
import top.xjunz.tasker.task.import.ImportConflict
import top.xjunz.tasker.task.import.TaskImporter
import top.xjunz.tasker.task.applet.option.AppletOptionFactory
import top.xjunz.tasker.task.runtime.LocalTaskManager
import top.xjunz.tasker.task.runtime.LocalTaskManager.isEnabled
import top.xjunz.tasker.task.signal.SignalHub
import top.xjunz.tasker.task.storage.TaskStorage
import top.xjunz.tasker.ui.platform.TaskCommandController
import top.xjunz.tasker.ui.platform.TaskRunMode
import top.xjunz.tasker.ui.platform.data.FlowSteps
import top.xjunz.tasker.ui.platform.data.RunItem
import top.xjunz.tasker.ui.platform.data.TaskItem
import top.xjunz.tasker.ui.platform.data.TaskType
import top.xjunz.tasker.ui.platform.navigation.PlatformDeepLinks
import top.xjunz.tasker.ui.platform.navigation.PlatformRoute
import top.xjunz.tasker.ui.platform.sheet.PlatformSheet
import android.app.Activity
import top.xjunz.tasker.ui.platform.pages.InboxPage
import top.xjunz.tasker.ui.platform.pages.LlmPage
import top.xjunz.tasker.ui.platform.pages.LogsPage
import top.xjunz.tasker.ui.platform.pages.PageBound
import top.xjunz.tasker.ui.platform.pages.PermissionsPage
import top.xjunz.tasker.ui.platform.pages.PlatformPageHost
import top.xjunz.tasker.ui.platform.pages.PlatformPageKit
import top.xjunz.tasker.ui.platform.states.ExpandState
import top.xjunz.tasker.ui.platform.states.RunLiveness
import top.xjunz.tasker.ui.platform.pages.RunPage
import top.xjunz.tasker.ui.platform.pages.SettingsPage
import top.xjunz.tasker.ui.platform.pages.SignalPage
import top.xjunz.tasker.ui.design.DesignSystemView
import top.xjunz.tasker.ui.motion.Motion
import top.xjunz.tasker.ui.service.ServiceStarterDialog
import top.xjunz.tasker.ui.task.editor.FlowEditorDialog
import top.xjunz.tasker.ui.task.inspector.FloatingInspectorDialog
import top.xjunz.tasker.ui.EntryRouterActivity
import top.xjunz.tasker.ktx.show
import top.xjunz.tasker.util.ShizukuUtil
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * G1 子页壳：独立 Activity，天然隐藏底部导航并保留系统返回栈。
 *
 * 10 个子页都消费真实状态；详情/编辑器/日志/运行/设置/LLM 的完整交互
 * 归 G2/G3 页面任务，这里只保证路由可达和真实数据可读。
 */
class PlatformSubpageActivity : AppCompatActivity() {

    private lateinit var content: LinearLayout
    private lateinit var scroll: NestedScrollView
    private lateinit var route: PlatformRoute
    private val density get() = resources.displayMetrics.density
    /** 编辑保存后任务 checksum 变化，路由 ID 必须跟着切到新 identifier。 */
    private var routeIdOverride: String? = null
    private val routeId get() = routeIdOverride ?: intent?.getStringExtra(PlatformDeepLinks.EXTRA_ID)

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> handleImport(uri) }

    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri -> handleExport(uri) }

    private val diagnosticsLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            handleDiagnosticsExport(uri)
        }

    /**
     * G3 页面宿主：子页通过本接口取数/导航/执行命令；不直接 new Activity。
     */
    private val pageHost: PlatformPageHost by lazy {
        object : PlatformPageHost {
            override fun hostContext(): Context = this@PlatformSubpageActivity
            override fun pageScope(): CoroutineScope = lifecycleScope
            override fun openSubpage(route: PlatformRoute, id: String?) {
                PlatformSubpageActivity.start(this@PlatformSubpageActivity, route, id)
            }
            override fun openPrimary(route: PlatformRoute) {
                startActivity(
                    Intent(this@PlatformSubpageActivity, PlatformMainActivity::class.java)
                        .putExtra(PlatformDeepLinks.EXTRA_ROUTE, route.key)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                )
            }
            override fun reload() = installShell(scrollY = if (::scroll.isInitialized) scroll.scrollY else 0)
            override fun applyAppearance() {
                // 重新应用主题（DayNight 依 Preferences.nightMode 决定亮/暗），
                // 再重建内容树；Activity 不重建，窗口 id 不变。
                setTheme(R.style.Theme_AutoTask_Platform)
                if (::scroll.isInitialized) {
                    installShell(scrollY = scroll.scrollY)
                }
            }
            override fun toast(message: CharSequence) {
                Toast.makeText(this@PlatformSubpageActivity, message, Toast.LENGTH_SHORT).show()
            }
            override fun importFromFile() = importLauncher.launch(arrayOf("*/*"))
            override fun exportAll() = exportLauncher.launch(
                "autotask-${System.currentTimeMillis()}${TaskStorage.X_TASK_FILE_ARCHIVE_SUFFIX}"
            )
            override fun exportDiagnostics() =
                diagnosticsLauncher.launch(DiagnosticsExporter.defaultName())
            override fun startService() {
                ServiceStarterDialog().show(supportFragmentManager, "service-starter")
            }
            override suspend fun loadState(): PlatformUiState? =
                this@PlatformSubpageActivity.loadPlatformStateForPage()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        routeIdOverride = intent?.getStringExtra(PlatformDeepLinks.EXTRA_ID)
        route = PlatformRoute.from(intent?.getStringExtra(PlatformDeepLinks.EXTRA_ROUTE))
            ?: PlatformRoute.INBOX
        if (route.primary) {
            finish()
            return
        }
        Motion.installSubpageTransitions(this)
        installShell(scrollY = 0)
    }

    /**
     * uiMode 由本 Activity 自己处理：系统亮/暗切换时只重建内容树，不重建 Activity，
     * 因此路由、返回栈和滚动位置都保留。
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!::scroll.isInitialized) return
        installShell(scrollY = scroll.scrollY)
    }

    private fun installShell(scrollY: Int) {
        setTheme(R.style.Theme_AutoTask_Platform)
        app.setAppTheme(theme)
        setContentView(R.layout.activity_autotask_subpage)
        content = findViewById(R.id.autotask_subpage_content)
        scroll = findViewById(R.id.autotask_subpage_scroll)

        findViewById<MaterialToolbar>(R.id.autotask_subpage_toolbar).apply {
            title = getString(route.titleRes)
            setNavigationIcon(R.drawable.ic_autotask_back)
            setNavigationContentDescription(R.string.autotask_subpage_back)
            setNavigationOnClickListener { finish() }
        }
        applySystemBars()

        when (route) {
            PlatformRoute.DETAIL -> renderDetail()
            PlatformRoute.EDITOR -> renderEditor()
            PlatformRoute.INBOX -> renderStateful { InboxPage(pageHost) }
            PlatformRoute.LOGS -> renderStateful { LogsPage(pageHost) }
            PlatformRoute.RUN -> renderStateful { RunPage(pageHost, routeId) }
            PlatformRoute.SETTINGS -> renderStateful { SettingsPage(pageHost) }
            PlatformRoute.PERMISSIONS -> renderSelfContained { content.removeAllViews(); content.addView(PermissionsPage(pageHost).also { it.render() }) }
            PlatformRoute.SIGNAL -> renderStateful { SignalPage(pageHost) }
            PlatformRoute.LLM -> renderStateful { LlmPage(pageHost) }
            PlatformRoute.SYSTEM -> renderSystem()
            else -> finish()
        }
        if (scrollY > 0) {
            scroll.post { scroll.scrollTo(0, scrollY) }
        }
        Motion.pageIn(content)
    }

    private fun applySystemBars() {
        val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        window.statusBarColor = ContextCompat.getColor(this, R.color.autotask_bg)
        window.navigationBarColor = ContextCompat.getColor(this, R.color.autotask_bg)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    private fun renderDetail() {
        reset(R.string.autotask_route_detail, R.string.autotask_subpage_detail_intro)
        val loading = addLoading()
        lifecycleScope.launch {
            val state = loadPlatformStateForPage()
            val task = state?.tasks?.firstOrNull { it.id == routeId }
            content.removeView(loading)
            if (task == null) {
                content.addView(bodyText(R.string.autotask_subpage_detail_missing))
                addButton(R.string.autotask_subpage_detail_back_tasks) { finish() }
                return@launch
            }
            renderDetailBody(task, state)
        }
    }

    /** AT-UI-032：展开/收起后复用同一渲染体，避免重复取 state。 */
    private suspend fun renderDetailBody(task: top.xjunz.tasker.ui.platform.data.TaskItem, state: PlatformUiState) {
        val runs = state.runs.filter { it.taskId == task.id }.sortedByDescending { it.startedAt }
        val xt = withContext(Dispatchers.IO) {
            runCatching {
                TaskStorage.getAllTasks().firstOrNull { it.metadata.identifier == task.id }
            }.getOrNull()
        }
        val steps = xt?.let { FlowSteps.labels(it) }.orEmpty()

        detailHeader(task)
        detailStatus(task, runs)
        detailMeta(task, runs)
        detailTrigger()
        detailFlow(steps)
        detailRecent(runs)
        detailSnapshots(runs)
        detailActions(task, xt)
    }

    private fun sectionTitle(@StringRes titleRes: Int) {
        content.addView(TextView(this).apply {
            setTextAppearance(R.style.AutoTask_Text_H3)
            text = getString(titleRes)
            setPadding(0, 20.dp(), 0, 6.dp())
        })
    }

    private fun chip(label: String, @androidx.annotation.ColorRes bgRes: Int, textColor: Int): TextView {
        return TextView(this).apply {
            text = label
            setTextAppearance(R.style.AutoTask_Text_Micro)
            setTextColor(textColor)
            setBackgroundColor(ContextCompat.getColor(context, bgRes))
            val hp = 8.dp()
            val vp = 3.dp()
            setPadding(hp, vp, hp, vp)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = 6.dp() }
        }
    }

    private fun detailHeader(task: TaskItem) {
        content.addView(card(task.title, meta(task)) {
            val chipRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 8.dp(), 0, 0)
            }
            chipRow.addView(
                chip(
                    typeName(task.type),
                    R.color.autotask_accent_soft,
                    ContextCompat.getColor(context, R.color.autotask_accent)
                )
            )
            val enabled = task.enabled
            chipRow.addView(
                chip(
                    getString(
                        if (enabled) R.string.autotask_detail_enabled_chip
                        else R.string.autotask_detail_disabled_chip
                    ),
                    if (enabled) R.color.autotask_green_soft else R.color.autotask_surface_2,
                    ContextCompat.getColor(
                        context,
                        if (enabled) R.color.autotask_green else R.color.autotask_text_3
                    )
                )
            )
            addView(chipRow)
            if (task.description?.isNotBlank() == true) {
                addView(TextView(context).apply {
                    setTextAppearance(R.style.AutoTask_Text_BodySmall)
                    text = task.description
                    setTextColor(ContextCompat.getColor(context, R.color.autotask_text_2))
                    setPadding(0, 8.dp(), 0, 0)
                })
            }
        }, cardParams())
    }

    private fun detailStatus(task: TaskItem, runs: List<RunItem>) {
        val running = runs.firstOrNull { it.running }
        val completed = runs.filter { !it.running && it.endedAt > 0 }
        val failed = completed.count { !it.successful }
        val avg = if (completed.isEmpty()) null
        else completed.mapNotNull { it.durationMs }.takeIf { it.isNotEmpty() }?.average()?.toLong()
        val statusTitle = when {
            running != null -> getString(R.string.autotask_run_status_running)
            !task.enabled -> getString(R.string.autotask_task_disabled)
            completed.isEmpty() -> getString(R.string.autotask_detail_last_none)
            else -> getString(R.string.autotask_run_status_success)
        }
        content.addView(card(
            getString(R.string.autotask_detail_status_title),
            getString(R.string.autotask_detail_health, completed.size, failed) +
                (avg?.let { " · " + getString(R.string.autotask_detail_avg, formatDuration(it)) } ?: "")
        ) {
            detailLine(R.string.autotask_subpage_detail_state, statusTitle)
            if (running != null && running.totalSteps > 0) {
                addView(TextView(context).apply {
                    setTextAppearance(R.style.AutoTask_Text_Micro)
                    text = getString(
                        R.string.autotask_workbench_running_step,
                        running.completedSteps.coerceIn(0, running.totalSteps),
                        running.totalSteps
                    )
                    setPadding(0, 6.dp(), 0, 0)
                })
            }
        }, cardParams())
    }

    private fun detailMeta(task: TaskItem, runs: List<RunItem>) {
        val last = runs.firstOrNull { !it.running && it.endedAt > 0 } ?: runs.firstOrNull()
        content.addView(card(
            getString(R.string.autotask_detail_meta_title),
            typeName(task.type) + " · " + (task.group ?: getString(R.string.autotask_task_group_unknown))
        ) {
            detailLine(
                R.string.autotask_subpage_detail_state,
                getString(if (task.enabled) R.string.autotask_task_enabled else R.string.autotask_task_disabled)
            )
            detailLine(
                R.string.autotask_detail_meta_last_run,
                last?.let { formatTime(it.startedAt) } ?: getString(R.string.autotask_detail_last_none)
            )
            detailLine(R.string.autotask_detail_meta_version, "v${BuildConfig.VERSION_CODE}")
            detailLine(R.string.autotask_detail_meta_updated, formatTime(task.updatedAt))
        }, cardParams())
    }

    private fun detailTrigger() {
        content.addView(card(
            getString(R.string.autotask_detail_trigger_title),
            getString(R.string.autotask_detail_trigger_body)
        ) {
            addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = getString(R.string.autotask_detail_trigger_privacy)
                setTextColor(ContextCompat.getColor(context, R.color.autotask_text_3))
                setPadding(0, 6.dp(), 0, 0)
            })
        }, cardParams())
    }

    private fun detailFlow(steps: List<String>) {
        if (steps.isEmpty()) {
            content.addView(card(
                getString(R.string.autotask_detail_flow_title),
                getString(R.string.autotask_detail_flow_empty)
            ) { }, cardParams())
            return
        }
        content.addView(card(
            getString(R.string.autotask_detail_flow_title),
            "${steps.size} STEPS"
        ) {
            steps.take(MAX_FLOW_STEPS).forEachIndexed { index, label ->
                addView(TextView(context).apply {
                    setTextAppearance(R.style.AutoTask_Text_BodySmall)
                    text = getString(R.string.autotask_detail_flow_step, index + 1, label)
                    setPadding(0, 5.dp(), 0, 0)
                })
            }
        }, cardParams())
    }

    private val expandState = ExpandState()
    private val expandedRunId: String? get() = expandState.expandedId

    private fun detailRecent(runs: List<RunItem>) {
        if (runs.isEmpty()) {
            content.addView(card(
                getString(R.string.autotask_detail_recent_title),
                getString(R.string.autotask_detail_recent_empty)
            ) { }, cardParams())
            return
        }
        sectionTitle(R.string.autotask_detail_recent_title)
        runs.take(MAX_RECENT_RUNS).forEach { run ->
            val expanded = expandState.isExpanded(run.id)
            // AT-UI-032 展开/收起：整卡点按切换；同一时间只展开一个（expandedRunId 单值）。
            val card = card(run.taskTitle, runStatus(run) + " · " + formatTime(run.startedAt)) {
                detailLine(
                    R.string.autotask_subpage_run_duration,
                    run.durationMs?.let { formatDuration(it) }
                        ?: getString(R.string.autotask_run_duration_running)
                )
                if (expanded) {
                    detailLine(R.string.autotask_subpage_run_started, formatTime(run.startedAt))
                    detailLine(
                        R.string.autotask_run_steps_count,
                        "${run.completedSteps}/${run.totalSteps}"
                    )
                    addButton(R.string.autotask_route_run) {
                        PlatformSubpageActivity.start(this@PlatformSubpageActivity, PlatformRoute.RUN, run.id)
                    }
                } else {
                    addView(TextView(this@PlatformSubpageActivity).apply {
                        setTextAppearance(R.style.AutoTask_Text_BodySmall)
                        text = getString(R.string.autotask_expand_recent)
                        setTextColor(ContextCompat.getColor(this@PlatformSubpageActivity, R.color.autotask_accent))
                        setPadding(0, 8.dp(), 0, 0)
                    })
                }
            }
            card.isClickable = true
            card.isFocusable = true
            card.contentDescription = getString(
                if (expanded) R.string.autotask_collapse_run else R.string.autotask_expand_run
            )
            card.setOnClickListener {
                expandState.toggle(run.id)
                reset(R.string.autotask_route_detail, R.string.autotask_subpage_detail_intro)
                lifecycleScope.launch {
                    val state = loadPlatformStateForPage() ?: return@launch
                    val task = state.tasks.firstOrNull { it.id == routeId } ?: return@launch
                    renderDetailBody(task, state)
                }
            }
            content.addView(card, cardParams())
        }
    }

    private fun detailSnapshots(runs: List<RunItem>) {
        val failed = runs.filter { !it.running && it.endedAt > 0 && !it.successful }
        if (failed.isEmpty()) {
            content.addView(card(
                getString(R.string.autotask_detail_snapshot_title),
                getString(R.string.autotask_detail_snapshot_none)
            ) { }, cardParams())
            return
        }
        sectionTitle(R.string.autotask_detail_snapshot_title)
        failed.take(MAX_SNAPSHOTS).forEach { run ->
            val card = card(run.taskTitle, runStatus(run) + " · " + formatTime(run.startedAt)) {
                addView(TextView(context).apply {
                    setTextAppearance(R.style.AutoTask_Text_Micro)
                    text = getString(R.string.autotask_detail_snapshot_hint)
                    setTextColor(ContextCompat.getColor(context, R.color.autotask_red))
                    setPadding(0, 6.dp(), 0, 0)
                })
            }
            card.strokeColor = ContextCompat.getColor(this, R.color.autotask_red)
            card.isClickable = true
            card.isFocusable = true
            card.contentDescription = getString(R.string.autotask_detail_snapshot_title)
            card.setOnClickListener {
                PlatformSubpageActivity.start(this@PlatformSubpageActivity, PlatformRoute.RUN, run.id)
            }
            content.addView(card, cardParams())
        }
    }

    private fun detailActions(task: TaskItem, xt: XTask?) {
        sectionTitle(R.string.autotask_detail_run_now)
        content.addView(MaterialButton(this).apply {
            text = getString(R.string.autotask_detail_run_now)
            isAllCaps = false
            setTextColor(ContextCompat.getColor(context, R.color.autotask_accent_on))
            backgroundTintList = android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(context, R.color.autotask_accent)
            )
            cornerRadius = 12.dp()
            minHeight = 48.dp()
            isEnabled = xt != null
            setOnClickListener { xt?.let { confirmRun(it) } }
        }, cardParams())
        addButton(R.string.autotask_detail_edit) {
            PlatformSubpageActivity.start(this@PlatformSubpageActivity, PlatformRoute.EDITOR, task.id)
        }
        addButton(R.string.autotask_detail_share) {
            if (xt != null) prepareAndShare(xt)
        }
        if (xt != null && task.type == TaskType.RESIDENT) {
            addButton(
                if (task.enabled) R.string.autotask_detail_toggle_disable
                else R.string.autotask_detail_toggle_enable
            ) {
                TaskCommandController.toggleTask(xt)
                toast(
                    getString(
                        R.string.autotask_tasks_toggle_result,
                        xt.title,
                        getString(
                            if (xt.isEnabled) R.string.autotask_task_enabled
                            else R.string.autotask_task_disabled
                        )
                    )
                )
                installShell(scrollY = scroll.scrollY)
            }
        }
        addButton(R.string.autotask_subpage_detail_back_tasks) { finish() }
    }

    private fun confirmRun(task: XTask) {
        PlatformSheet.show(
            this,
            getString(R.string.autotask_detail_run_confirm_title),
            getString(R.string.autotask_detail_run_confirm_body, task.title),
            primaryLabel = getString(R.string.autotask_detail_run_now),
            onPrimary = { runTask(task) },
            secondaryLabel = getString(R.string.autotask_action_cancel)
        )
    }

    private fun runTask(task: XTask) {
        when (TaskCommandController.resolveRunMode(task)) {
            TaskRunMode.TOGGLE_RESIDENT -> {
                if (!task.isEnabled) {
                    TaskCommandController.toggleTask(task)
                }
                toast(R.string.autotask_detail_run_ok)
            }
            TaskRunMode.ONESHOT_ASSISTANT -> {
                if (!serviceController.isServiceRunning) {
                    toast(R.string.autotask_detail_run_need_service)
                    ServiceStarterDialog().show(supportFragmentManager, "service-starter")
                } else {
                    FlowEditorDialog().initBase(task, true)
                    FloatingInspectorDialog().setMode(InspectorMode.TASK_ASSISTANT)
                        .show(supportFragmentManager, "task-assistant")
                }
            }
            TaskRunMode.UNSUPPORTED -> Unit
        }
    }

    private fun prepareAndShare(task: XTask) {
        runCatching {
            val file = TaskCommandController.prepareShareFile(task)
            startActivity(
                Intent.createChooser(
                    Intent(Intent.ACTION_SEND)
                        .addCategory(Intent.CATEGORY_DEFAULT)
                        .putExtra(Intent.EXTRA_STREAM, file.makeContentUri())
                        .setType("*/*")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                    getString(R.string.autotask_detail_share)
                )
            )
        }.onFailure {
            AppLogger.e("PlatformSubpage", "share task failed", it)
            toast(it.localizedMessage ?: getString(R.string.autotask_subpage_editor_unavailable))
        }
    }

    private fun renderEditor() {
        // 深链/独立子页可能绕过 PlatformUiState 初始化；流程编辑器依赖选项注册表。
        AppletOptionFactory.preloadIfNeeded()
        if (routeId == null) {
            renderNewTaskEditor()
            return
        }
        reset(R.string.autotask_route_editor, R.string.autotask_editor_intro)
        val loading = addLoading()
        lifecycleScope.launch {
            val state = loadPlatformStateForPage()
            val item = state?.tasks?.firstOrNull { it.id == routeId }
            content.removeView(loading)
            if (item == null) {
                content.addView(bodyText(R.string.autotask_editor_missing))
                addButton(R.string.autotask_subpage_detail_back_tasks) { finish() }
                return@launch
            }
            val xt = withContext(Dispatchers.IO) {
                runCatching {
                    TaskStorage.getAllTasks().firstOrNull { it.metadata.identifier == item.id }
                }.getOrNull()
            }
            val steps = xt?.let { FlowSteps.labels(it) }.orEmpty()
            content.addView(card(item.title, getString(R.string.autotask_editor_summary, steps.size, formatTime(item.updatedAt))) {
                steps.take(MAX_FLOW_STEPS).forEachIndexed { index, label ->
                    addView(TextView(context).apply {
                        setTextAppearance(R.style.AutoTask_Text_BodySmall)
                        text = getString(R.string.autotask_detail_flow_step, index + 1, label)
                        setPadding(0, 4.dp(), 0, 0)
                    })
                }
                addView(TextView(context).apply {
                    setTextAppearance(R.style.AutoTask_Text_Micro)
                    text = getString(R.string.autotask_editor_note)
                    setTextColor(ContextCompat.getColor(context, R.color.autotask_text_3))
                    setPadding(0, 8.dp(), 0, 0)
                })
            }, cardParams())

            sectionTitle(R.string.autotask_editor_check_title)
            content.addView(card(
                getString(R.string.autotask_editor_check_title),
                getString(R.string.autotask_editor_check_pass)
            ) { }, cardParams())

            addPrimaryButton(R.string.autotask_editor_open_edit) {
                if (xt != null) openEditor(xt)
            }
            addButton(R.string.autotask_editor_try_run) {
                if (xt != null) openEditor(xt, readonly = true)
            }
            addButton(R.string.autotask_subpage_detail_back_tasks) { finish() }
        }
    }

    /**
     * V03: 平台内新建任务必须先创建真实 [XTask.Metadata]，再进入平台流程编辑器；
     * 不再借用旧版 TaskCreatorDialog 的“编辑任务信息”弹窗。
     */
    private fun renderNewTaskEditor() {
        reset(R.string.autotask_editor_new_title, R.string.autotask_editor_new_intro)
        findViewById<MaterialToolbar>(R.id.autotask_subpage_toolbar).title =
            getString(R.string.autotask_editor_new_title)

        val titleInput = TextInputEditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            setTextAppearance(R.style.AutoTask_Text_Body)
        }
        val titleLayout = formField(R.string.task_name, titleInput)
        content.addView(titleLayout)

        content.addView(TextView(this).apply {
            setTextAppearance(R.style.AutoTask_Text_H3)
            text = getString(R.string.autotask_editor_new_type)
            setPadding(0, 16.dp(), 0, 4.dp())
        })
        val residentId = View.generateViewId()
        val oneshotId = View.generateViewId()
        val typeGroup = MaterialButtonToggleGroup(this).apply {
            isSingleSelection = true
            orientation = LinearLayout.HORIZONTAL
        }
        fun typeButton(id: Int, textRes: Int, endMargin: Int): MaterialButton =
            MaterialButton(this).apply {
                this.id = id
                text = getString(textRes)
                isAllCaps = false
                isCheckable = true
                cornerRadius = 12.dp()
                minHeight = 44.dp()
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    .apply { marginEnd = endMargin.dp() }
            }
        val residentButton = typeButton(residentId, R.string.resident_task, 8)
        val oneshotButton = typeButton(oneshotId, R.string.oneshot_task, 0)
        typeGroup.addView(residentButton)
        typeGroup.addView(oneshotButton)
        fun paintTypeButtons() {
            listOf(residentButton to residentId, oneshotButton to oneshotId).forEach { (button, id) ->
                val checked = typeGroup.checkedButtonId == id
                button.backgroundTintList = android.content.res.ColorStateList.valueOf(
                    ContextCompat.getColor(
                        this,
                        if (checked) R.color.autotask_accent else R.color.autotask_surface
                    )
                )
                button.setTextColor(
                    ContextCompat.getColor(
                        this,
                        if (checked) R.color.autotask_accent_on else R.color.autotask_text_2
                    )
                )
            }
        }
        typeGroup.addOnButtonCheckedListener { _, _, _ -> paintTypeButtons() }
        typeGroup.check(residentId)
        paintTypeButtons()
        content.addView(
            typeGroup,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 8.dp() }
        )

        val descInput = TextInputEditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            gravity = Gravity.TOP
            minLines = 3
            setTextAppearance(R.style.AutoTask_Text_Body)
        }
        content.addView(formField(R.string.task_desc, descInput))

        val groupInput = MaterialAutoCompleteTextView(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            setTextAppearance(R.style.AutoTask_Text_Body)
            val groups = TaskStorage.getAllTasks()
                .mapNotNull { it.metadata.group }
                .distinct()
                .sorted()
            setAdapter(
                ArrayAdapter(
                    this@PlatformSubpageActivity,
                    android.R.layout.simple_list_item_1,
                    groups
                )
            )
            threshold = 1
        }
        content.addView(formField(R.string.task_group, groupInput))

        val signalsInput = TextInputEditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            setTextAppearance(R.style.AutoTask_Text_Body)
        }
        content.addView(formField(R.string.signal_subscribed_signals, signalsInput))

        addPrimaryButton(R.string.autotask_editor_new_action) {
            val title = titleInput.text?.toString()?.trim().orEmpty()
            if (title.isEmpty()) {
                titleLayout.error = getString(R.string.error_empty_input)
                titleInput.requestFocus()
                return@addPrimaryButton
            }
            val type = if (typeGroup.checkedButtonId == oneshotId) {
                XTask.TYPE_ONESHOT
            } else {
                XTask.TYPE_RESIDENT
            }
            val metadata = XTask.Metadata(title, type).apply {
                description = descInput.text?.toString()?.trim()?.ifEmpty { null }
                group = groupInput.text?.toString()?.trim()?.ifEmpty { null }
                signals = signalsInput.text?.toString()?.let { raw ->
                    if (raw.isBlank()) {
                        null
                    } else {
                        raw.split(',', '，').map { it.trim() }.filter { it.isNotEmpty() }
                    }
                }
                version = BuildConfig.VERSION_CODE
                creationTimestamp = System.currentTimeMillis()
            }
            openNewTaskEditor(XTask().apply { this.metadata = metadata })
        }
        addButton(R.string.autotask_action_cancel) { finish() }
    }

    private fun formField(@StringRes hintRes: Int, input: View): TextInputLayout =
        TextInputLayout(this).apply {
            hint = getString(hintRes)
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            addView(
                input,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 8.dp() }
        }

    private fun openNewTaskEditor(task: XTask) {
        runCatching {
            FlowEditorDialog()
                .initBase(task, false)
                .doOnTaskEdited {
                    lifecycleScope.launch {
                        val result = runCatching {
                            withContext(Dispatchers.IO) {
                                TaskCommandController.importTasks(listOf(task))
                            }
                        }
                        result.onFailure {
                            AppLogger.e("PlatformEditor", "persist new task failed", it)
                            toast(
                                getString(
                                    R.string.autotask_editor_create_failed,
                                    it.localizedMessage ?: "?"
                                )
                            )
                            return@launch
                        }
                        val added = result.getOrNull()?.succeeded?.firstOrNull()
                        if (added == null) {
                            toast(R.string.autotask_editor_duplicate)
                            return@launch
                        }
                        routeIdOverride = added.metadata.identifier
                        intent?.putExtra(PlatformDeepLinks.EXTRA_ID, routeIdOverride)
                        route = PlatformRoute.DETAIL
                        intent?.putExtra(PlatformDeepLinks.EXTRA_ROUTE, PlatformRoute.DETAIL.key)
                        toast(R.string.autotask_editor_created)
                        installShell(scrollY = 0)
                    }
                }
                .show(supportFragmentManager, "flow-editor")
        }.onFailure {
            AppLogger.e("PlatformEditor", "open new task editor failed", it)
            toast(
                getString(
                    R.string.autotask_editor_create_failed,
                    it.localizedMessage ?: "?"
                )
            )
        }
    }

    private fun addPrimaryButton(@StringRes textRes: Int, action: () -> Unit) {
        content.addView(MaterialButton(this).apply {
            text = getString(textRes)
            isAllCaps = false
            setTextColor(ContextCompat.getColor(context, R.color.autotask_accent_on))
            backgroundTintList = android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(context, R.color.autotask_accent)
            )
            cornerRadius = 12.dp()
            minHeight = 48.dp()
            setOnClickListener { action() }
        }, cardParams())
    }

    private fun openEditor(task: XTask, readonly: Boolean = false) {
        val previousChecksum = task.metadata.checksum
        runCatching {
            FlowEditorDialog()
                .initBase(task, readonly)
                .doOnTaskEdited {
                    lifecycleScope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching {
                                val updatedChecksum = task.metadata.checksum
                                val identifierChanged = updatedChecksum != previousChecksum
                                // 先落新文件，再按旧 checksum 删旧文件；顺序反过来一旦写失败会丢任务。
                                TaskStorage.persistTask(task)
                                if (identifierChanged) {
                                    task.metadata.checksum = previousChecksum
                                    val removed = runCatching { TaskStorage.removeTask(task) }.isSuccess
                                    task.metadata.checksum = updatedChecksum
                                    if (removed) {
                                        TaskStorage.addTask(task)
                                        runCatching {
                                            LocalTaskManager.updateTask(previousChecksum, task)
                                        }
                                    }
                                }
                                task.metadata.identifier
                            }
                        }
                        result.onFailure {
                            AppLogger.e("PlatformEditor", "persist after edit failed", it)
                            toast(getString(R.string.autotask_editor_save_failed, it.localizedMessage ?: "?"))
                            return@launch
                        }
                        routeIdOverride = result.getOrThrow()
                        intent?.putExtra(PlatformDeepLinks.EXTRA_ID, routeIdOverride)
                        // 编辑保存后回到详情，用户能立即看到新版本与更新时间。
                        route = PlatformRoute.DETAIL
                        intent?.putExtra(PlatformDeepLinks.EXTRA_ROUTE, PlatformRoute.DETAIL.key)
                        toast(R.string.autotask_editor_saved)
                        installShell(scrollY = 0)
                    }
                }
                .show(supportFragmentManager, "flow-editor")
        }.onFailure {
            AppLogger.e("PlatformEditor", "open flow editor failed", it)
            toast(it.localizedMessage ?: getString(R.string.autotask_editor_missing))
        }
    }

    private fun renderSystem() {
        reset(R.string.autotask_route_system, R.string.autotask_subpage_system_intro)
        content.addView(
            DesignSystemView(this),
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
    }

    /**
     * G3 页面渲染：页面挂进滚动区后由壳加载状态并回调 `bind(state?)`。
     * 每个页面自己实现 bind：有状态则渲染，null 则显示错误态。
     */
    private fun <T> renderStateful(factory: () -> T) where T : android.view.View, T : PageBound {
        content.removeAllViews()
        val page = factory()
        content.addView(
            page,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        lifecycleScope.launch {
            val state = loadPlatformStateForPage()
            page.bind(state)
        }
    }

    private fun renderSelfContained(block: () -> Unit) = block()

    private fun handleImport(uri: Uri?) {
        if (uri == null) return
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openInputStream(uri)?.use { stream ->
                        val (tasks, rejected) = TaskImporter.parseStream(stream)
                        TaskImporter.apply(tasks, ImportConflict.KEEP_BOTH).copy(rejected = rejected)
                    }
                }
            }
            result.onFailure {
                toast(getString(R.string.autotask_tpl_install_failed, it.localizedMessage ?: "?"))
            }
            result.onSuccess { outcome ->
                if (outcome == null) return@onSuccess
                toast(
                    getString(
                        R.string.autotask_tpl_install_result,
                        outcome.added.size,
                        outcome.overwritten.size,
                        outcome.skipped.size,
                        outcome.rejected
                    )
                )
                installShell(scrollY = if (::scroll.isInitialized) scroll.scrollY else 0)
            }
        }
    }

    private fun handleExport(uri: Uri?) {
        if (uri == null) return
        lifecycleScope.launch {
            val error = runCatching {
                TaskCommandController.exportArchive(contentResolver, uri)
            }.exceptionOrNull()
            if (error == null) {
                toast(R.string.autotask_shell_export_success)
            } else {
                toast(getString(R.string.autotask_shell_export_failed, error.localizedMessage ?: "?"))
            }
        }
    }

    private fun handleDiagnosticsExport(uri: Uri?) {
        if (uri == null) return
        lifecycleScope.launch {
            val error = runCatching {
                withContext(Dispatchers.IO) {
                    DiagnosticsExporter.export(this@PlatformSubpageActivity, contentResolver, uri)
                }
            }.exceptionOrNull()
            if (error == null) {
                toast(R.string.autotask_diag_export_success)
            } else {
                AppLogger.e("Diagnostics", "export failed", error)
                toast(getString(R.string.autotask_diag_export_failed, error.localizedMessage ?: "?"))
            }
        }
    }

    private suspend fun loadPlatformStateForPage(): PlatformUiState? {
        val result = runCatching {
            withContext(Dispatchers.IO) { PlatformStateRepository().load() }
        }
        result.onFailure {
            AppLogger.e("PlatformSubpage", "load platform state failed", it)
            addError(it)
        }
        return result.getOrNull()
    }

    private fun reset(@StringRes titleRes: Int, @StringRes introRes: Int) {
        content.removeAllViews()
        addHeader(titleRes, introRes)
    }

    private fun addHeader(@StringRes titleRes: Int, @StringRes introRes: Int) {
        content.addView(TextView(this).apply {
            setTextAppearance(R.style.AutoTask_Text_H2)
            text = getString(titleRes)
            gravity = Gravity.START
        })
        content.addView(TextView(this).apply {
            setTextAppearance(R.style.AutoTask_Text_Body)
            text = getString(introRes)
            setTextColor(ContextCompat.getColor(context, R.color.autotask_text_2))
            setPadding(0, 8.dp(), 0, 12.dp())
        })
    }

    private fun addLoading(): View {
        // AT-UI-030: 骨架和“加载中”文案必须作为同一个可移除容器返回；
        // 否则调用方只 remove 文案，骨架会永久留在页面上。
        val loading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            addView(
                PlatformPageKit(this@PlatformSubpageActivity).skeleton(),
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
            addView(TextView(this@PlatformSubpageActivity).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = getString(R.string.autotask_subpage_loading)
                setPadding(0, 12.dp(), 0, 12.dp())
            })
        }
        content.addView(loading)
        return loading
    }

    private fun bodyText(@StringRes textRes: Int): TextView = bodyText(getString(textRes))

    private fun bodyText(textValue: String): TextView {
        return TextView(this).apply {
            setTextAppearance(R.style.AutoTask_Text_Body)
            text = textValue
            setTextColor(ContextCompat.getColor(context, R.color.autotask_text_2))
            setPadding(0, 12.dp(), 0, 12.dp())
        }
    }

    private fun addInfoLine(value: String) {
        content.addView(TextView(this).apply {
            setTextAppearance(R.style.AutoTask_Text_Body)
            text = value
            setPadding(0, 6.dp(), 0, 6.dp())
        })
    }

    private fun detailLine(@StringRes labelRes: Int, value: String) {
        addInfoLine(getString(labelRes, value))
    }

    private fun LinearLayout.detailLine(@StringRes labelRes: Int, value: String) {
        addView(TextView(context).apply {
            setTextAppearance(R.style.AutoTask_Text_BodySmall)
            text = context.getString(labelRes, value)
            setTextColor(ContextCompat.getColor(context, R.color.autotask_text_2))
            setPadding(0, 5.dp(), 0, 0)
        })
    }

    private fun addError(error: Throwable) {
        content.addView(TextView(this).apply {
            setTextAppearance(R.style.AutoTask_Text_Body)
            text = getString(R.string.autotask_subpage_loading) + " " +
                (error.localizedMessage ?: error.javaClass.simpleName)
            setTextColor(ContextCompat.getColor(context, R.color.autotask_red))
            setPadding(0, 12.dp(), 0, 12.dp())
        })
    }

    private fun addButton(@StringRes textRes: Int, action: () -> Unit) {
        content.addView(MaterialButton(this).apply {
            text = getString(textRes)
            isAllCaps = false
            setTextColor(ContextCompat.getColor(context, R.color.autotask_accent))
            backgroundTintList = android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(context, R.color.autotask_accent_soft)
            )
            cornerRadius = 12.dp()
            minHeight = 48.dp()
            setOnClickListener { action() }
        }, cardParams())
    }

    private fun card(title: String, subtitle: String, extra: LinearLayout.() -> Unit): MaterialCardView {
        return MaterialCardView(this).apply {
            radius = 12.dp().toFloat()
            strokeWidth = 1.dp()
            strokeColor = ContextCompat.getColor(context, R.color.autotask_line)
            setCardBackgroundColor(ContextCompat.getColor(context, R.color.autotask_surface))
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(16.dp(), 14.dp(), 16.dp(), 14.dp())
                addView(TextView(context).apply {
                    setTextAppearance(R.style.AutoTask_Text_H3)
                    text = title
                })
                addView(TextView(context).apply {
                    setTextAppearance(R.style.AutoTask_Text_Micro)
                    text = subtitle
                    setTextColor(ContextCompat.getColor(context, R.color.autotask_text_3))
                    setPadding(0, 4.dp(), 0, 0)
                })
                extra()
            })
        }
    }

    private fun meta(item: TaskItem): String {
        val type = typeName(item.type)
        return getString(
            R.string.autotask_task_meta_type_state,
            type,
            getString(if (item.enabled) R.string.autotask_task_enabled else R.string.autotask_task_disabled)
        )
    }

    private fun typeName(type: TaskType): String = getString(
        when (type) {
            TaskType.RESIDENT -> R.string.autotask_task_meta_resident
            TaskType.ONESHOT -> R.string.autotask_task_meta_oneshot
            TaskType.UNKNOWN -> R.string.autotask_task_meta_unknown
        }
    ).substringBefore(' ')

    private fun runStatus(item: RunItem): String = getString(
        when (RunLiveness.classify(item.running, item.successful, item.startedAt, item.endedAt, System.currentTimeMillis())) {
            RunLiveness.State.ACTIVE -> R.string.autotask_run_status_running
            RunLiveness.State.INTERRUPTED -> R.string.autotask_run_status_interrupted
            RunLiveness.State.DONE_OK -> R.string.autotask_run_status_success
            RunLiveness.State.DONE_FAIL -> R.string.autotask_run_status_failed
        }
    )

    private fun formatTime(timestamp: Long): String {
        if (timestamp <= 0) return "—"
        return SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(timestamp))
    }

    private fun formatDuration(durationMs: Long): String {
        return if (durationMs < 1000) "${durationMs}ms"
        else String.format(Locale.getDefault(), "%.1fs", durationMs / 1000.0)
    }

    private fun toast(@StringRes textRes: Int) {
        Toast.makeText(this, textRes, Toast.LENGTH_SHORT).show()
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun cardParams() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = 10.dp() }

    private fun Int.dp() = (this * density).toInt()

    companion object {
        private const val MAX_RUN_ROWS = 50
        private const val MAX_FLOW_STEPS = 12
        private const val MAX_RECENT_RUNS = 5
        private const val MAX_SNAPSHOTS = 3

        fun start(context: Context, route: PlatformRoute, id: String? = null) {
            require(route.isSubpage) { "start() only accepts subpage routes" }
            context.startActivity(
                Intent(context, PlatformSubpageActivity::class.java)
                    .putExtra(PlatformDeepLinks.EXTRA_ROUTE, route.key)
                    .putExtra(PlatformDeepLinks.EXTRA_ID, id)
            )
            // AT-UI-019 reduced-motion: 系统动画关闭时取消页面过渡，避免位移闪烁。
            if (context is PlatformSubpageActivity || context is Activity) {
                if (!top.xjunz.tasker.ui.motion.Motion.enabled(context)) {
                    (context as Activity).overridePendingTransition(0, 0)
                }
            }
        }
    }
}
