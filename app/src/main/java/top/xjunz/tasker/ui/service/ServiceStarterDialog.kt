/*
 * Copyright (c) 2022 xjunz. All rights reserved.
 */

package top.xjunz.tasker.ui.service

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.xjunz.tasker.BuildConfig
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import top.xjunz.tasker.app
import top.xjunz.tasker.databinding.DialogServiceStarterBinding
import top.xjunz.tasker.ktx.beginAutoTransition
import top.xjunz.tasker.ktx.text
import top.xjunz.tasker.ktx.toast
import top.xjunz.tasker.service.A11yAutomatorService
import top.xjunz.tasker.service.OperatingMode
import top.xjunz.tasker.service.a11yAutomatorService
import top.xjunz.tasker.service.serviceController
import top.xjunz.tasker.ui.base.BaseBottomSheetDialog
import top.xjunz.tasker.util.ClickListenerUtil.setNoDoubleClickListener

/**
 * @author xjunz 2022/12/24
 *
 * 服务启动面板不依赖 MainActivity/MainViewModel，旧壳与新壳都可直接使用。
 */
class ServiceStarterDialog : BaseBottomSheetDialog<DialogServiceStarterBinding>() {

    private lateinit var overlaySettingLauncher: ActivityResultLauncher<Intent>

    private var statePollJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        overlaySettingLauncher =
            registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
                if (!Settings.canDrawOverlays(app)) {
                    toast(R.string.grant_failed)
                }
            }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.btnStart.setNoDoubleClickListener {
            startService()
        }
        val currentMode = OperatingMode.CURRENT
        binding.rgModes.check(
            if (currentMode == OperatingMode.Privilege)
                R.id.rb_mode_shizuku else R.id.rb_mode_a11y
        )
        binding.rgModes.setOnCheckedChangeListener { _, checkedId ->
            applyOperatingMode(
                if (checkedId == R.id.rb_mode_shizuku) OperatingMode.Privilege
                else OperatingMode.Accessibility
            )
        }
        binding.btnGrantOverlay.setNoDoubleClickListener {
            toast(R.string.pls_enable_overlay_manually)
            overlaySettingLauncher.launch(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                    .setData(Uri.parse("package:${BuildConfig.APPLICATION_ID}"))
            )
        }
        applyOperatingMode(currentMode)
        binding.btnStart.isEnabled = true
        binding.tvState.text = R.string.service_not_started.text
    }

    private fun startService() {
        binding.btnStart.isEnabled = false
        binding.spreadContainer.clearSpreading()
        binding.tvState.text = R.string.launching.text
        serviceController.bindService()
        statePollJob?.cancel()
        statePollJob = viewLifecycleOwner.lifecycleScope.launch {
            repeat(120) {
                if (serviceController.isServiceRunning) {
                    toast(R.string.service_started)
                    dismissSafely()
                    return@launch
                }
                delay(500)
            }
            binding.btnStart.isEnabled = true
            binding.spreadContainer.startSpreading()
            binding.tvState.text = R.string.service_not_started.text
        }
    }

    private fun applyOperatingMode(mode: OperatingMode) {
        Preferences.operatingMode = mode.VALUE
        binding.root.rootView.beginAutoTransition()
        binding.containerOverlayPermission.isVisible = mode == OperatingMode.Accessibility
        if (mode == OperatingMode.Privilege) {
            binding.tvMode.text = R.string.shizuku.text
            binding.tvModeIntro.text = R.string.desc_shizuku_mode.text
        } else {
            binding.tvMode.text = R.string.a11y_service.text
            binding.tvModeIntro.text = R.string.desc_a11y_mode.text
            if (A11yAutomatorService.get()?.isInspectorMode == true) {
                a11yAutomatorService.switchToWorkerMode()
            }
        }
    }

    override fun onDestroyView() {
        statePollJob?.cancel()
        statePollJob = null
        super.onDestroyView()
    }

    private fun updateOverlayButton() {
        binding.btnGrantOverlay.let {
            it.isEnabled = !Settings.canDrawOverlays(app)
            if (it.isEnabled) {
                it.setIconResource(R.drawable.ic_chevron_right_24px)
                it.text = R.string.goto_grant.text
            } else {
                it.setIconResource(R.drawable.ic_done_24px)
                it.text = R.string.granted.text
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updateOverlayButton()
    }

}