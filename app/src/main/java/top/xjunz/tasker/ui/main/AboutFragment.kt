/*
 * Copyright (c) 2023 xjunz. All rights reserved.
 */

package top.xjunz.tasker.ui.main

import android.app.Activity
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import androidx.activity.result.ActivityResultCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.viewModels
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import top.xjunz.shared.utils.illegalArgument
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import top.xjunz.tasker.core.AppConfig
import top.xjunz.tasker.ui.common.TextEditorDialog
import top.xjunz.tasker.ui.common.showSignalPlatformDialog
import top.xjunz.tasker.app
import top.xjunz.tasker.autostart.AutoStartUtil
import top.xjunz.tasker.databinding.FragmentAboutBinding
import top.xjunz.tasker.databinding.ItemMainOptionBinding
import top.xjunz.tasker.ktx.format
import top.xjunz.tasker.ktx.observe
import top.xjunz.tasker.ktx.observeError
import top.xjunz.tasker.ktx.show
import top.xjunz.tasker.ktx.str
import top.xjunz.tasker.ktx.text
import top.xjunz.tasker.ktx.toast
import top.xjunz.tasker.service.currentService
import top.xjunz.tasker.service.floatingInspector
import top.xjunz.tasker.service.isFloatingInspectorShown
import top.xjunz.tasker.service.serviceController
import top.xjunz.tasker.task.storage.TaskStorage.X_TASK_FILE_ARCHIVE_SUFFIX
import top.xjunz.tasker.ui.EntryRouterActivity
import top.xjunz.tasker.ui.base.BaseFragment
import top.xjunz.tasker.ui.base.inlineAdapter
import top.xjunz.tasker.ui.main.MainViewModel.Companion.peekMainViewModel
import top.xjunz.tasker.ui.platform.TaskCommandController
import top.xjunz.tasker.util.ClickListenerUtil.setNoDoubleClickListener
import top.xjunz.tasker.util.Feedbacks
import top.xjunz.tasker.util.formatCurrentTime

/**
 * @author xjunz 2023/03/01
 */
class AboutFragment : BaseFragment<FragmentAboutBinding>(), ScrollTarget,
    ActivityResultCallback<Uri?> {

    private class InnerViewModel : ViewModel() {

        val onSaveToStorageError = MutableLiveData<Throwable>()

        fun saveTasksArchiveToStorage(contentResolver: ContentResolver, uri: Uri) {
            viewModelScope.async {
                TaskCommandController.exportArchive(contentResolver, uri)
                toast(R.string.saved_to_storage)
            }.invokeOnCompletion {
                if (it != null && it !is CancellationException) {
                    onSaveToStorageError.postValue(it)
                }
            }
        }
    }

    private val viewModel by viewModels<InnerViewModel>()

    private lateinit var saveToSAFLauncher: ActivityResultLauncher<String>

    private val adapter by lazy {
        inlineAdapter(MainOption.ALL_OPTIONS, ItemMainOptionBinding::class.java, {
            binding.root.setNoDoubleClickListener {
                onOptionClicked(it, MainOption.ALL_OPTIONS[adapterPosition])
            }
            binding.root.setOnLongClickListener {
                if (MainOption.ALL_OPTIONS[adapterPosition] == MainOption.VersionInfo) {
                    togglePlatformUi()
                    true
                } else {
                    false
                }
            }
        }) { binding, _, option ->
            binding.tvTitle.text = option.title.text
            val desc = option.desc.invoke()
            binding.tvDesc.isVisible = desc != null
            if (desc != null) {
                binding.tvDesc.text = when (desc) {
                    is Int -> desc.text
                    is CharSequence -> desc
                    else -> desc.toString()
                }
            }
            binding.ivIcon.setImageResource(option.icon)
            binding.tvDesc2.isVisible = option.longDesc != -1
            if (option.longDesc != -1) {
                binding.tvDesc2.text = option.longDesc.text
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        saveToSAFLauncher =
            registerForActivityResult(object : ActivityResultContract<String, Uri?>() {
                override fun createIntent(context: Context, input: String): Intent {
                    return Intent.createChooser(
                        Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("*/*").putExtra(Intent.EXTRA_TITLE, input),
                        R.string.select_export_path.str
                    )
                }

                override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
                    if (resultCode == Activity.RESULT_CANCELED) toast(R.string.cancelled)
                    return intent?.data
                }
            }, this)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.rvOption.adapter = adapter
        val mvm = peekMainViewModel()
        observe(mvm.appbarHeight) {
            binding.rvOption.updatePadding(top = it)
        }
        observe(mvm.paddingBottom) {
            binding.rvOption.updatePadding(bottom = it)
        }
        observeError(viewModel.onSaveToStorageError)
    }

    private fun togglePlatformUi() {
        Preferences.uiPlatformV2 = !Preferences.uiPlatformV2
        toast(
            if (Preferences.uiPlatformV2) {
                R.string.autotask_shell_switch_on
            } else {
                R.string.autotask_shell_switch_off
            }
        )
        startActivity(
            Intent(requireContext(), EntryRouterActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        requireActivity().finish()
    }

    private fun onOptionClicked(view: View, option: MainOption) {
        fun updateOption() {
            adapter.notifyItemChanged(MainOption.ALL_OPTIONS.indexOf(option))
        }
        when (option) {
            MainOption.Feedback -> {
                val menu = PopupMenu(requireContext(), view, Gravity.END)
                menu.inflate(R.menu.feedbacks)
                menu.setOnMenuItemClickListener {
                    when (it.itemId) {
                        R.id.item_feedback_email -> Feedbacks.feedbackByEmail(null)

                        R.id.item_feedback_group -> Feedbacks.addGroup()
                    }
                    return@setOnMenuItemClickListener true
                }
                menu.show()
            }

            MainOption.About -> {
                /* no-op */
            }

            MainOption.NightMode -> {
                val popupMenu = PopupMenu(requireContext(), view, Gravity.END)
                popupMenu.inflate(R.menu.night_modes)
                popupMenu.setOnMenuItemClickListener {
                    val mode = when (it.itemId) {
                        R.id.item_turn_on -> {
                            AppCompatDelegate.MODE_NIGHT_YES
                        }

                        R.id.item_turn_off -> {
                            AppCompatDelegate.MODE_NIGHT_NO
                        }

                        R.id.item_follow_system -> {
                            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                        }

                        else -> illegalArgument()
                    }
                    if (Preferences.nightMode != mode) {
                        AppCompatDelegate.setDefaultNightMode(mode)
                        if (isFloatingInspectorShown) {
                            floatingInspector.viewModel.onConfigurationChanged()
                        }
                        Preferences.nightMode = mode
                        updateOption()
                    }
                    return@setOnMenuItemClickListener true
                }
                popupMenu.show()
            }

            MainOption.VersionInfo -> VersionInfoDialog().show(childFragmentManager)
            MainOption.AutoStart -> {
                AutoStartUtil.toggleAutoStart(!AutoStartUtil.isAutoStartEnabled)
                updateOption()
            }

            MainOption.WakeLock -> {
                Preferences.enableWakeLock = !Preferences.enableWakeLock
                if (serviceController.isServiceRunning) {
                    if (Preferences.enableWakeLock) {
                        currentService.acquireWakeLock()
                    } else {
                        currentService.releaseWakeLock()
                    }
                }
                updateOption()
            }

            MainOption.LlmSettings -> showLlmSettingsDialog()

            MainOption.SignalPlatform -> showSignalPlatformDialog()

            MainOption.ExportTasks -> {
                toast(R.string.select_export_path)
                saveToSAFLauncher.launch(
                    R.string.format_task_archive_name.format(
                        formatCurrentTime(), X_TASK_FILE_ARCHIVE_SUFFIX
                    )
                )
            }
        }
    }

    override fun getScrollTarget(): RecyclerView? {
        return if (isAdded) binding.rvOption else null
    }

    override fun onActivityResult(result: Uri?) {
        if (result == null) return
        viewModel.saveTasksArchiveToStorage(requireActivity().contentResolver, result)
    }

    private fun showLlmSettingsDialog() {
        // 链式顺序配置：BaseURL → Model → API Key（可空）→ 敏感界面写开关（二选一），
        // 每项确认后弹下一项
        TextEditorDialog().init(
            R.string.llm_settings.str, Preferences.llmBaseUrl
        ) { input ->
            Preferences.llmBaseUrl = input
            TextEditorDialog().init(
                R.string.llm_model.str, Preferences.llmModel
            ) { model ->
                Preferences.llmModel = model
                TextEditorDialog().init(
                    R.string.llm_api_key.str, Preferences.llmApiKey
                ) { key ->
                    Preferences.llmApiKey = key
                    showLlmSensitiveWriteDialog()
                    null
                }.setAllowEmptyInput().setHint("sk-… (可留空，本地 Ollama 无需 Key)")
                    .show(childFragmentManager)
                null
            }.setAllowEmptyInput().show(childFragmentManager)
            null
        }.setAllowEmptyInput().setHint(AppConfig.Llm.DEFAULT_BASE_URL).show(childFragmentManager)
    }

    /**
     * 第四个弹窗：敏感界面是否允许写操作（默认禁止）。
     * 用 TextEditorDialog 的下拉数据实现二选一，当前值回显在标题里；
     * 切换后需同步刷新 SafetyPolicy 的运行时开关。
     */
    private fun showLlmSensitiveWriteDialog() {
        val options = arrayOf(R.string.toggle_off.str, R.string.toggle_on.str)
        val current = Preferences.llmAllowSensitiveWrite
        val title = R.string.llm_sensitive_write_title.format(
            (if (current) R.string.toggle_on else R.string.toggle_off).str
        )
        TextEditorDialog().init(title, options[if (current) 1 else 0]) { input ->
            val allow = input == options[1]
            if (allow != current) {
                Preferences.llmAllowSensitiveWrite = allow
                // 同步运行时开关（SafetyPolicy 已在 App.onCreate 完成首次初始化）
                top.xjunz.tasker.task.llm.SafetyPolicy.init(app, allow)
                toast(if (allow) R.string.toggle_on else R.string.toggle_off)
            }
            null
        }.setAllowEmptyInput().setDropDownData(options, options).show(childFragmentManager)
    }

    /**
     * 平台设置（fusion 新增）：信号中心 端口 → 令牌 → 开关 三连弹窗。
     * 审计 P2：实现已抽到 [top.xjunz.tasker.ui.common.SignalPlatformDialog]，
     * 此处只负责刷新列表项。
     */
    private fun showSignalPlatformDialog() {
        showSignalPlatformDialog {
            adapter.notifyItemChanged(
                MainOption.ALL_OPTIONS.indexOf(MainOption.SignalPlatform)
            )
        }
    }
}