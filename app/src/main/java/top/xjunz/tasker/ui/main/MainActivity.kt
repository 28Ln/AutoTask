/*
 * Copyright (c) 2023 xjunz. All rights reserved.
 */

package top.xjunz.tasker.ui.main

import android.Manifest
import android.annotation.SuppressLint
import android.content.DialogInterface
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.*
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.content.ContextCompat
import androidx.core.view.*
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withStarted
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.behavior.HideBottomViewOnScrollBehavior
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.shape.MaterialShapeDrawable
import kotlinx.coroutines.launch
import top.xjunz.shared.trace.logcat
import top.xjunz.shared.utils.illegalArgument
import top.xjunz.tasker.*
import top.xjunz.tasker.databinding.ActivityMainBinding
import top.xjunz.tasker.engine.applet.util.hierarchy
import top.xjunz.tasker.engine.task.XTask
import top.xjunz.tasker.ktx.*
import top.xjunz.tasker.service.floatingInspector
import top.xjunz.tasker.service.serviceController
import top.xjunz.tasker.task.inspector.InspectorMode
import top.xjunz.tasker.task.runtime.LocalTaskManager
import top.xjunz.tasker.task.runtime.LocalTaskManager.isEnabled
import top.xjunz.tasker.task.storage.TaskStorage
import top.xjunz.tasker.ui.base.DialogStackMixin
import top.xjunz.tasker.ui.outer.GlobalCrashHandler
import top.xjunz.tasker.ui.platform.TaskCommandController
import top.xjunz.tasker.ui.platform.TaskRunMode
import top.xjunz.tasker.ui.service.ServiceStarterDialog
import top.xjunz.tasker.ui.task.editor.FlowEditorDialog
import top.xjunz.tasker.ui.task.inspector.FloatingInspectorDialog
import top.xjunz.tasker.ui.panels.HubPanelFragment
import top.xjunz.tasker.ui.task.showcase.*
import top.xjunz.tasker.util.ClickListenerUtil.setNoDoubleClickListener
import top.xjunz.tasker.util.ClickListenerUtil.setOnDoubleClickListener
import top.xjunz.tasker.util.ShizukuUtil
import java.io.File
import java.util.*
import java.util.concurrent.TimeoutException

/**
 * @author xjunz 2021/6/20 21:05
 */
class MainActivity : AppCompatActivity(), DialogStackManager.Callback {

    private val mainViewModel by viewModels<MainViewModel>()

    private val binding: ActivityMainBinding by lazy {
        ActivityMainBinding.inflate(layoutInflater)
    }

    private val viewModel by viewModels<TaskShowcaseViewModel>()

    private val scrollTargets = arrayOfNulls<ScrollTarget>(5)

    private lateinit var fabBehaviour: HideBottomViewOnScrollBehavior<View>

    private val bottomItemIds
        get() = intArrayOf(
            R.id.item_running_tasks,
            R.id.item_resident_tasks,
            R.id.item_oneshot_tasks,
            R.id.item_hub_panel
        )

    private val viewPagerAdapter by lazy {
        object : FragmentStateAdapter(this) {

            override fun getItemCount(): Int = 5

            override fun createFragment(position: Int): Fragment {
                val f = when (position) {
                    0 -> EnabledTaskFragment()
                    1 -> ResidentTaskFragment()
                    2 -> OneshotTaskFragment()
                    3 -> HubPanelFragment()
                    4 -> AboutFragment()
                    else -> illegalArgument()
                }
                scrollTargets[position] = f
                return f
            }
        }
    }

    private var currentOperatingFile: File? = null

    private lateinit var fileShareLauncher: ActivityResultLauncher<Intent>

    private lateinit var saveToSAFLauncher: ActivityResultLauncher<Intent>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val lightTheme = resources.getBoolean(R.bool.lightTheme)
        if ((lightTheme && Preferences.nightMode == AppCompatDelegate.MODE_NIGHT_YES)
            || (!lightTheme && Preferences.nightMode == AppCompatDelegate.MODE_NIGHT_NO)
        ) {
            AppCompatDelegate.setDefaultNightMode(Preferences.nightMode)
            return // recreate
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        fileShareLauncher =
            registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                currentOperatingFile?.delete()
                currentOperatingFile = null
            }
        saveToSAFLauncher =
            registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                currentOperatingFile?.delete()
            }
        app.setAppTheme(theme)
        setContentView(binding.root)
        initViews()
        observeData()
        initServiceController()
        DialogStackManager.setCallback(this)
        if (!Preferences.privacyPolicyAcknowledged) {
            PrivacyPolicyDialog().show(supportFragmentManager)
        }
        if (intent.action == Intent.ACTION_VIEW && intent.scheme == "content") {
            mainViewModel.requestImportTask.value = intent
        }
        GlobalCrashHandler.init()
        requestNotificationPermissionIfNeeded()
    }

    /**
     * 审计 P1-10：Android 13+ 未授予 POST_NOTIFICATIONS 时，前台服务通知、
     * 风控确认通知、信号通知全部静默不显示——用户会以为「信号没来」。
     * 只请求一次（系统会记住拒绝），不阻塞任何流程。
     */
    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) return
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            logcat("POST_NOTIFICATIONS granted=$ok")
        }.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private var isExited = false

    override fun onDialogPush(stack: Stack<DialogStackManager.StackEntry>) {
        if (!DialogStackManager.isVisible(null) && !isExited) {
            DialogStackMixin.animateExit(window)
            isExited = true
        }
    }

    override fun onDialogPop(stack: Stack<DialogStackManager.StackEntry>) {
        if (DialogStackManager.isVisible(null) && isExited) {
            DialogStackMixin.animateReturn(window)
            isExited = false
        }
    }

    private fun initServiceController() {
        serviceController.setStateListener(mainViewModel)
        serviceController.bindExistingServiceIfExists()
    }

    override fun onResume() {
        super.onResume()
        serviceController.syncStatus()
    }

    private fun observeData() {
        observeTransient(viewModel.requestEditTask) {
            val task = it.first
            val prevChecksum = task.checksum
            FlowEditorDialog().initBase(task, false).doOnTaskEdited {
                viewModel.updateTask(prevChecksum, task)
            }.setFlowToNavigate(it.second?.hierarchy).show(supportFragmentManager)
        }
        observeTransient(viewModel.requestTrackTask) {
            FlowEditorDialog().initBase(it, true).setTrackMode().show(supportFragmentManager)
        }
        observeTransient(viewModel.requestToggleTask) { task ->
            when (TaskCommandController.resolveRunMode(task)) {
                TaskRunMode.TOGGLE_RESIDENT -> {
                    val title = if (task.isEnabled) R.string.prompt_disable_task.text
                    else R.string.prompt_enable_task.text
                    makeSimplePromptDialog(msg = title) {
                        viewModel.toggleTask(task)
                    }.setNeutralButton(
                        if (task.isEnabled) R.string.disable_all_tasks else R.string.enable_all_tasks
                    ) { _, _ ->
                        val tasks = TaskStorage.getAllTasks().filter {
                            it.isResident && it.isEnabled == task.isEnabled
                        }.toList()
                        tasks.forEach {
                            viewModel.toggleTask(it)
                        }
                    }.show().also {
                        it.getButton(DialogInterface.BUTTON_NEUTRAL)
                            .setTextColor(ColorScheme.colorError)
                    }
                }

                TaskRunMode.ONESHOT_ASSISTANT -> {
                    if (!serviceController.isServiceRunning) {
                        ServiceStarterDialog().show(supportFragmentManager)
                    } else {
                        FloatingInspectorDialog().setMode(InspectorMode.TASK_ASSISTANT)
                            .doOnSucceeded {
                                floatingInspector.viewModel.isCollapsed.value = false
                            }.show(supportFragmentManager)
                    }
                }

                TaskRunMode.UNSUPPORTED -> Unit
            }
        }
        observeDangerousConfirmation(
            viewModel.requestDeleteTask, R.string.prompt_delete_task, R.string.delete
        ) {
            viewModel.deleteRequestedTask()
        }
        observeTransient(viewModel.onNewTaskAdded) {
            when (it.metadata.taskType) {
                XTask.TYPE_ONESHOT -> {
                    binding.viewPager.currentItem = 2
                }

                XTask.TYPE_RESIDENT -> {
                    binding.viewPager.currentItem = 1
                }
            }
        }
        observeTransient(viewModel.requestAddNewTasks) {
            viewModel.addRequestedTasks()
        }
        observeTransient(viewModel.onTaskDeleted) {
            fabBehaviour.slideUp(binding.fabAction)
        }
        observe(mainViewModel.isServiceRunning) {
            binding.btnServiceControl.isActivated = it
            if (it) {
                binding.btnServiceControl.setText(R.string.stop_service)
                binding.btnServiceControl.setIconResource(R.drawable.ic_baseline_stop_24)
                viewModel.listenTaskPauseStateChanges()
            } else {
                binding.btnServiceControl.setText(R.string.start_service)
                binding.btnServiceControl.setIconResource(R.drawable.ic_baseline_play_arrow_24)
            }
        }
        observeDialog(mainViewModel.loadFailures) { failures ->
            // 审计 P1-6：任务文件损坏/校验失败时必须让用户知道，
            // 否则表现为「我明明有 3 个任务，怎么只剩 2 个」。
            val detail = failures.joinToString("\n") { (name, reason) -> "$name\n  $reason" }
            makeSimplePromptDialog(
                title = R.string.error_occurred.str,
                msg = getString(R.string.error_task_load_failed, failures.size) + "\n\n" + detail
            ).show()
        }
        observeDialog(mainViewModel.serviceBindingError) {
            if (it is TimeoutException) {
                makeSimplePromptDialog(msg = R.string.prompt_shizuku_time_out).setTitle(R.string.error_occurred)
                    .setNegativeButton(R.string.launch_shizuku_manager) { _, _ ->
                        ShizukuUtil.launchShizukuManager()
                    }.setPositiveButton(R.string.retry) { _, _ ->
                        serviceController.bindService()
                    }.show()
            } else {
                val error = if (it is Throwable) it.stackTraceToString() else it.toString()
                if (error.contains("registered")) {
                    makeSimplePromptDialog(
                        title = R.string.tip,
                        msg = R.string.error_automation_already_registered
                    ).show()
                } else {
                    showErrorDialog(error)
                }
            }
        }
        observeDangerousConfirmation(
            mainViewModel.stopServiceConfirmation, R.string.prompt_stop_service, R.string.stop
        ) {
            mainViewModel.toggleService()
        }
        observeTransient(mainViewModel.requestShareFile) {
            currentOperatingFile = it
            fileShareLauncher.launch(
                Intent.createChooser(
                    Intent(Intent.ACTION_SEND)
                        .addCategory(Intent.CATEGORY_DEFAULT)
                        .putExtra(Intent.EXTRA_STREAM, it.makeContentUri())
                        .setType("*/*")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                    R.string.share_this_task.str
                )
            )
        }
        observeTransient(mainViewModel.requestImportTask) {
            handleImportTask(it)
        }
        mainViewModel.taskNumbers.forEachIndexed { index, ld ->
            observeNotNull(ld) {
                binding.bottomBar.getOrCreateBadge(bottomItemIds[index]).number = it
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun initViews() {
        binding.tvTitle.setOnDoubleClickListener {
            Preferences.showDragToMoveTip = true
            Preferences.showToggleRelationTip = true
            Preferences.showSwipeToRemoveTip = true
            Preferences.showLongClickToSelectTip = true
        }
        if (BuildConfig.DEBUG) {
            binding.tvTitle.setOnLongClickListener {
                error("Crash test!")
            }
        }
        binding.appBar.applySystemInsets { v, insets ->
            v.updatePadding(top = insets.top)
            v.doOnPreDraw {
                mainViewModel.appbarHeight.value = it.height
            }
        }
        binding.bottomBar.applySystemInsets { v, insets ->
            v.updatePadding(bottom = insets.bottom)
        }
        binding.fabAction.doOnPreDraw {
            mainViewModel.paddingBottom.value = it.height + binding.bottomBar.height
        }
        binding.bottomBar.background.let {
            it as MaterialShapeDrawable
            it.elevation = 4.dpFloat
            it.alpha = (.88 * 0xFF).toInt()
        }
        binding.btnServiceControl.setNoDoubleClickListener {
            if (it.isActivated) {
                mainViewModel.stopServiceConfirmation.value = true
            } else {
                ServiceStarterDialog().show(supportFragmentManager)
            }
        }
        binding.fabAction.setNoDoubleClickListener {
            TaskCreatorDialog().show(supportFragmentManager)
        }
        binding.viewPager.adapter = viewPagerAdapter
        binding.bottomBar.setOnItemSelectedListener {
            binding.viewPager.currentItem = binding.bottomBar.menu.indexOf(it)
            return@setOnItemSelectedListener true
        }
        fabBehaviour =
            ((binding.fabAction.layoutParams as CoordinatorLayout.LayoutParams).behavior as HideBottomViewOnScrollBehavior<View>)
        binding.viewPager.registerOnPageChangeCallback(object :
            ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                binding.bottomBar.selectedItemId =
                    binding.bottomBar.menu.getItem(position).itemId
                ((binding.bottomBar.layoutParams as CoordinatorLayout.LayoutParams).behavior
                        as HideBottomViewOnScrollBehavior<View>).slideUp(
                    binding.bottomBar,
                    true
                )
                fabBehaviour.slideUp(binding.fabAction, true)
                binding.appBar.setLiftOnScrollTargetView(scrollTargets[position]?.getScrollTarget())
                for (i in 0..bottomItemIds.lastIndex) {
                    // The trailing "more" page has no badge; hide all badges on it.
                    binding.bottomBar.getOrCreateBadge(bottomItemIds[i])
                        .isVisible = i == position && position < bottomItemIds.lastIndex
                }
            }
        })
    }

    @SuppressLint("MissingSuperCall")
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // On old devices, onStart() may be called after onNewIntent(), hence there
        // will be no active observers.
        lifecycleScope.launch {
            lifecycle.withStarted {
                if (intent.action == Intent.ACTION_VIEW && intent.scheme == "content") {
                    mainViewModel.requestImportTask.value = intent
                } else {
                    mainViewModel.onNewIntent.setValueIfObserved(intent.data to EventCenter.fetchTransientValue())
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceController.unbindService()
        DialogStackManager.destroyAll()
        ColorScheme.release()
    }

    private fun handleImportTask(result: Intent?) {
        if (result == null) return
        if (result.getBooleanExtra(TaskCreatorDialog.EXTRA_IMPORT_FROM_FOLDER, false)) {
            handleImportTaskFolder(result.data)
            return
        }
        // Collect Uris
        val uris = arrayListOf(result.data)
        val clipData = result.clipData
        if (clipData != null) {
            for (i in 0 until clipData.itemCount) {
                uris.add(clipData.getItemAt(i)?.uri)
            }
        }
        val imported = TaskCommandController.parseTaskUris(
            contentResolver, uris.filterNotNull()
        )
        if (imported.rejected > 0) {
            toast(getString(R.string.error_checksum_mismatch, imported.rejected))
        }
        if (imported.tasks.isEmpty()) {
            toast(R.string.error_unsupported_file)
        } else {
            TaskListDialog().setTaskList(imported.tasks).setTitle(R.string.import_tasks.text)
                .show(supportFragmentManager)
        }
    }

    /**
     * SAF 目录导入：扫描与解析交给 [TaskCommandController]，这里只保留选择后的 UI。
     */
    private fun handleImportTaskFolder(treeUri: Uri?) {
        if (treeUri == null) return
        val uris = TaskCommandController.collectTaskUris(contentResolver, treeUri)
        val imported = TaskCommandController.parseTaskUris(contentResolver, uris)
        if (imported.rejected > 0) {
            toast(getString(R.string.error_checksum_mismatch, imported.rejected))
        }
        if (imported.tasks.isEmpty()) {
            toast(R.string.error_unsupported_file)
        } else {
            TaskListDialog().setTaskList(imported.tasks).setTitle(R.string.import_from_folder.text)
                .show(supportFragmentManager)
        }
    }
}