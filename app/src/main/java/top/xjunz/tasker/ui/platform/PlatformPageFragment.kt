/*
 * Copyright (c) 2022 xjunz. All rights reserved.
 */

package top.xjunz.tasker.ui.platform

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.xjunz.tasker.BuildConfig
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import top.xjunz.tasker.core.diagnostics.DiagnosticsExporter
import top.xjunz.tasker.core.logging.AppLogger
import top.xjunz.tasker.engine.task.XTask
import top.xjunz.tasker.task.storage.TaskStorage
import top.xjunz.tasker.ui.EntryRouterActivity
import top.xjunz.tasker.ui.home.PlatformWorkbenchSection
import top.xjunz.tasker.ui.platform.navigation.PlatformDeepLinks
import top.xjunz.tasker.ui.platform.navigation.PlatformRoute
import top.xjunz.tasker.ui.platform.pages.PlatformPageHost
import top.xjunz.tasker.ui.platform.pages.TemplatesPage
import top.xjunz.tasker.ui.platform.pages.ToolsPage
import top.xjunz.tasker.ui.platform.tasks.PlatformTaskListSection
import top.xjunz.tasker.ui.service.ServiceStarterDialog
import top.xjunz.tasker.ui.task.editor.FlowEditorDialog
import top.xjunz.tasker.ui.task.showcase.TaskCreatorDialog
import top.xjunz.tasker.ui.task.showcase.TaskShowcaseViewModel

/**
 * G1 平台壳页面：一级入口按真实数据展示；子页由 PlatformSubpageActivity 承接。
 */
class PlatformPageFragment : Fragment() {

    private var taskSection: PlatformTaskListSection? = null
    private var templatesPage: TemplatesPage? = null
    private var toolsPage: ToolsPage? = null
    private var workbench: PlatformWorkbenchSection? = null
    private var pendingScrollY = 0
    private var lastKnownScrollY = 0

    /**
     * G3 页面宿主：模板/工具页通过本接口取数、导航与执行命令，不直接持有 Activity。
     */
    private val pageHost: PlatformPageHost by lazy {
        object : PlatformPageHost {
            override fun hostContext() = requireContext()
            override fun pageScope() = lifecycleScope
            override fun openSubpage(route: PlatformRoute, id: String?) {
                PlatformSubpageActivity.start(requireContext(), route, id)
            }
            override fun openPrimary(route: PlatformRoute) = openPrimaryInternal(route)
            override fun reload() = reloadCurrentPage()
            override fun toast(message: CharSequence) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
            }
            override fun importFromFile() = importLauncher.launch(arrayOf("*/*"))
            override fun exportAll() = exportLauncher.launch(
                "autotask-${System.currentTimeMillis()}${TaskStorage.X_TASK_FILE_ARCHIVE_SUFFIX}"
            )
            override fun exportDiagnostics() =
                diagnosticsLauncher.launch(DiagnosticsExporter.defaultName())
            override fun startService() {
                ServiceStarterDialog().show(parentFragmentManager, "service-starter")
            }
            override suspend fun loadState() = loadPlatformState()
        }
    }

    private val taskShowcaseViewModel by activityViewModels<TaskShowcaseViewModel>()

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            handleImport(uri)
        }

    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
            handleExport(uri)
        }

    private val diagnosticsLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            handleDiagnosticsExport(uri)
        }

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val position = requireArguments().getInt(ARG_POSITION)
        val context = requireContext()
        val density = resources.displayMetrics.density

        fun Int.dp() = (this * density).toInt()

        val (title, description) = when (position) {
            0 -> R.string.autotask_shell_home_title to R.string.autotask_shell_home_desc
            1 -> R.string.autotask_shell_tasks_title to R.string.autotask_shell_tasks_desc
            2 -> R.string.autotask_shell_templates_title to R.string.autotask_shell_templates_desc
            else -> R.string.autotask_shell_tools_title to R.string.autotask_shell_tools_desc
        }

        val section = if (position == 1) {
            PlatformTaskListSection(
                this,
                { reloadTaskList() },
                { openPrimaryInternal(PlatformRoute.TEMPLATES) },
                { scrollY -> (activity as? PlatformMainActivity)?.onPageScrollChanged(1, scrollY) }
            ).also { taskSection = it }
        } else null

        val templates = if (position == 2) {
            TemplatesPage(pageHost).also { templatesPage = it }
        } else null

        val preview = if (position == 3) {
            ToolsPage(pageHost).also { toolsPage = it }
        } else null

        val workbenchSection = if (position == 0) {
            PlatformWorkbenchSection(
                fragment = this,
                onOpenSubpage = { route, id ->
                    PlatformSubpageActivity.start(requireContext(), route, id)
                },
                onOpenPrimary = { route -> openPrimaryInternal(route) },
                onImport = { importLauncher.launch(arrayOf("*/*")) },
                onQuickCreate = { mode -> openQuickCreator(mode) },
                onStartService = {
                    ServiceStarterDialog().show(parentFragmentManager, "service-starter")
                },
                onRetry = { reloadWorkbench() }
            ).also { workbench = it }
        } else null

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            // 模板/工具页自带页头与左右留白，这里不再套统一的居中标题。
            val horizontal = if (position == 2 || position == 3) 16.dp() else if (position == 0) 16.dp() else 20.dp()
            val top = if (position == 2 || position == 3) 12.dp() else if (position == 0) 6.dp() else 20.dp()
            setPadding(horizontal, top, horizontal, 24.dp())
            setBackgroundColor(ContextCompat.getColor(context, R.color.autotask_bg))

            if (position != 0 && position != 1 && position != 2 && position != 3) {
                addView(TextView(context).apply {
                    setTextAppearance(R.style.AutoTask_Text_Micro)
                    this.text = getString(R.string.autotask_shell_kicker)
                    gravity = Gravity.CENTER
                })

                addView(TextView(context).apply {
                    setTextAppearance(R.style.AutoTask_Text_H1)
                    this.text = getString(title)
                    gravity = Gravity.CENTER
                    setPadding(0, 18.dp(), 0, 0)
                })

                addView(TextView(context).apply {
                    setTextAppearance(R.style.AutoTask_Text_Body)
                    this.text = getString(description)
                    gravity = Gravity.CENTER
                    setPadding(0, 10.dp(), 0, 0)
                })
            }

            if (position == 0 && workbenchSection != null) {
                addView(workbenchSection)
                reloadWorkbench()
            }

            if (position == 2 && templates != null) {
                addView(templates)
            }

            if (position == 3 && preview != null) {
                addView(preview)
            }
        }

        // 任务页用 RecyclerView 承接 Paging3：列表自己滚动，页面不再套 ScrollView。
        if (position == 1 && section != null) {
            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(ContextCompat.getColor(context, R.color.autotask_bg))
                // TASK-0004: 16dp page inset matches the tasks contract and the home slice.
                setPadding(16.dp(), 20.dp(), 16.dp(), 0)
            }
            root.addView(
                section,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            )
            reloadTaskList()
            return root
        }

        content.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        if (position == 2 && templates != null) {
            reloadTemplateList()
        }
        return ScrollView(context).apply {
            isFillViewport = true
            addView(content)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        pendingScrollY = arguments?.getInt(ARG_SCROLL_Y, 0) ?: 0
        (view as? ScrollView)?.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            lastKnownScrollY = scrollY
            (activity as? PlatformMainActivity)?.onPageScrollChanged(pagePosition(), scrollY)
        }
        if (pendingScrollY > 0) view.post { restorePendingScroll() }
        if (pagePosition() == 0) {
            taskShowcaseViewModel.requestAddNewTasks.observe(viewLifecycleOwner) { tasks ->
                if (!tasks.isNullOrEmpty()) taskShowcaseViewModel.addRequestedTasks()
            }
            taskShowcaseViewModel.onNewTaskAdded.observe(viewLifecycleOwner) {
                reloadWorkbench()
                reloadTaskList()
            }
        }
    }

    fun pagePosition(): Int = arguments?.getInt(ARG_POSITION, 0) ?: 0

    fun currentScrollY(): Int {
        taskSection?.let { return it.currentScrollY() }
        val current = (view as? ScrollView)?.scrollY ?: 0
        return if (current > 0) current else lastKnownScrollY
    }

    private fun restorePendingScroll() {
        val target = pendingScrollY
        if (target <= 0) return
        taskSection?.let {
            it.scrollToY(target)
            pendingScrollY = 0
            return
        }
        val root = view as? ScrollView ?: return
        root.scrollTo(0, target)
        // 数据仍在大厅加载时高度不足，先保留目标值，等数据到达后再补一次。
        if (root.scrollY == target) pendingScrollY = 0
    }

    private fun reloadTaskList() {
        if (!isAdded) return
        lifecycleScope.launch {
            val state = loadPlatformState()
            if (!isAdded) return@launch
            if (state == null) taskSection?.renderError() else taskSection?.render(state)
            restorePendingScroll()
        }
    }

    private fun reloadTemplateList() {
        if (!isAdded) return
        lifecycleScope.launch {
            val state = loadPlatformState()
            if (!isAdded) return@launch
            if (state == null) templatesPage?.renderError { reloadTemplateList() }
            else templatesPage?.render(state.templates)
            restorePendingScroll()
        }
    }

    private fun reloadWorkbench() {
        val section = workbench ?: return
        if (!isAdded) return
        lifecycleScope.launch {
            val state = loadPlatformState()
            if (!isAdded) return@launch
            if (state == null) section.renderError() else section.render(state)
            restorePendingScroll()
        }
    }

    private fun reloadToolsSummary() {
        val page = toolsPage ?: return
        if (!isAdded) return
        lifecycleScope.launch {
            val state = loadPlatformState()
            if (!isAdded) return@launch
            if (state == null) page.renderError { reloadToolsSummary() } else page.render(state)
            restorePendingScroll()
        }
    }

    private fun reloadCurrentPage() {
        when (pagePosition()) {
            2 -> reloadTemplateList()
            3 -> reloadToolsSummary()
        }
    }

    private suspend fun loadPlatformState(): PlatformUiState? {
        val result = runCatching {
            withContext(Dispatchers.IO) { PlatformStateRepository().load() }
        }
        result.onFailure {
            AppLogger.e("PlatformPage", "load platform state failed", it)
        }
        return result.getOrNull()
    }

    override fun onResume() {
        super.onResume()
        when (arguments?.getInt(ARG_POSITION)) {
            0 -> reloadWorkbench()
            1 -> reloadTaskList()
            2 -> reloadTemplateList()
            3 -> reloadToolsSummary()
        }
    }

    override fun onDestroyView() {
        taskSection = null
        templatesPage = null
        toolsPage = null
        workbench = null
        super.onDestroyView()
    }

    private fun openPrimaryInternal(route: PlatformRoute) {
        if (!route.primary || !isAdded) return
        startActivity(
            Intent(requireContext(), PlatformMainActivity::class.java).apply {
                putExtra(PlatformDeepLinks.EXTRA_ROUTE, route.key)
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
        )
    }

    /**
     * 新建任务复用旧版 TaskCreatorDialog；平台页只负责接住 requestAddNewTasks，
     * 手势/点击自动化直接进真实流程编辑器，不伪造任务。
     */
    private fun openQuickCreator(mode: Int) {
        if (!isAdded) return
        when (mode) {
            PlatformWorkbenchSection.QUICK_NEW -> {
                PlatformSubpageActivity.start(requireContext(), PlatformRoute.EDITOR)
            }
            PlatformWorkbenchSection.QUICK_GESTURE -> {
                openQuickFlow(
                    R.string.perform_custom_gestures,
                    XTask.TYPE_ONESHOT,
                    TaskCreatorDialog.QUICK_TASK_CREATOR_GESTURE_RECORDER
                )
            }
            PlatformWorkbenchSection.QUICK_CLICK -> {
                openQuickFlow(
                    R.string.click_automation,
                    XTask.TYPE_ONESHOT,
                    TaskCreatorDialog.QUICK_TASK_CREATOR_CLICK_AUTOMATION
                )
            }
        }
    }

    private fun openQuickFlow(@StringRes titleRes: Int, type: Int, quickMode: Int) {
        TaskCreatorDialog.REQUESTED_QUICK_TASK_CREATOR = quickMode
        val metadata = XTask.Metadata(getString(titleRes), type).apply {
            version = BuildConfig.VERSION_CODE
        }
        val task = XTask().apply { this.metadata = metadata }
        FlowEditorDialog()
            .initBase(task, false)
            .doOnTaskEdited {
                taskShowcaseViewModel.requestAddNewTasks.value = listOf(task)
            }
            .show(parentFragmentManager, "quick-flow")
    }

    private fun handleImport(uri: Uri?) {
        if (uri == null || !isAdded) return
        val imported = TaskCommandController.parseTaskUris(
            requireContext().contentResolver, listOf(uri)
        )
        if (imported.tasks.isEmpty()) {
            Toast.makeText(requireContext(), R.string.autotask_shell_import_empty, Toast.LENGTH_SHORT)
                .show()
            return
        }
        val message = buildString {
            append(imported.tasks.joinToString("\n") { it.title })
            if (imported.rejected > 0) {
                append("\n\n")
                append(getString(R.string.error_checksum_mismatch, imported.rejected))
            }
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.autotask_action_import)
            .setMessage(message)
            .setPositiveButton(R.string.autotask_action_confirm) { _, _ ->
                lifecycleScope.launch {
                    val result = TaskCommandController.importTasks(imported.tasks)
                    if (!isAdded) return@launch
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.autotask_shell_import_success, result.succeeded.size),
                        Toast.LENGTH_SHORT
                    ).show()
                    reloadToolsSummary()
                    reloadWorkbench()
                }
            }
            .setNegativeButton(R.string.autotask_action_cancel, null)
            .show()
    }

    private fun handleExport(uri: Uri?) {
        if (uri == null || !isAdded) return
        val resolver = requireContext().contentResolver
        lifecycleScope.launch {
            val error = runCatching {
                TaskCommandController.exportArchive(resolver, uri)
            }.exceptionOrNull()
            if (!isAdded) return@launch
            if (error == null) {
                Toast.makeText(
                    requireContext(), R.string.autotask_shell_export_success, Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(
                    requireContext(),
                    getString(
                        R.string.autotask_shell_export_failed,
                        error.localizedMessage ?: error.javaClass.simpleName
                    ),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun handleDiagnosticsExport(uri: Uri?) {
        if (uri == null || !isAdded) return
        val context = requireContext()
        val resolver = context.contentResolver
        lifecycleScope.launch {
            val error = runCatching {
                withContext(Dispatchers.IO) {
                    DiagnosticsExporter.export(context, resolver, uri)
                }
            }.exceptionOrNull()
            if (!isAdded) return@launch
            if (error == null) {
                Toast.makeText(
                    requireContext(), R.string.autotask_diag_export_success, Toast.LENGTH_SHORT
                ).show()
            } else {
                AppLogger.e("Diagnostics", "export failed", error)
                Toast.makeText(
                    requireContext(),
                    getString(
                        R.string.autotask_diag_export_failed,
                        error.localizedMessage ?: error.javaClass.simpleName
                    ),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    companion object {
        private const val ARG_POSITION = "position"
        private const val ARG_SCROLL_Y = "scroll_y"

        fun newInstance(position: Int, scrollY: Int = 0) = PlatformPageFragment().apply {
            arguments = Bundle().apply {
                putInt(ARG_POSITION, position)
                putInt(ARG_SCROLL_Y, scrollY)
            }
        }
    }
}
