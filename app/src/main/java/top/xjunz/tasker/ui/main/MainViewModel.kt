/*
 * Copyright (c) 2023 xjunz. All rights reserved.
 */

package top.xjunz.tasker.ui.main

import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import top.xjunz.shared.ktx.casted
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import top.xjunz.tasker.app
import top.xjunz.tasker.ktx.format
import top.xjunz.tasker.ktx.isTrue
import top.xjunz.tasker.ktx.observeTransient
import top.xjunz.tasker.ktx.peekActivity
import top.xjunz.tasker.ktx.setValueIfObserved
import top.xjunz.tasker.service.A11yAutomatorService
import top.xjunz.tasker.service.OperatingMode
import top.xjunz.tasker.service.a11yAutomatorService
import top.xjunz.tasker.service.controller.ServiceController
import top.xjunz.tasker.service.serviceController
import top.xjunz.tasker.task.applet.option.AppletOptionFactory
import top.xjunz.tasker.task.storage.TaskStorage
import java.io.File

/**
 * @author xjunz 2022/07/08
 */
class MainViewModel : ViewModel(), ServiceController.ServiceStateListener {

    companion object {

        fun LifecycleOwner.peekMainViewModel(): MainViewModel {
            return ViewModelProvider(peekActivity() as ComponentActivity)[MainViewModel::class.java]
        }
    }

    private val onDialogShown = MutableLiveData<DialogStackManager.StackEntry>()

    private val onDialogDismissed = MutableLiveData<DialogStackManager.StackEntry>()

    val taskNumbers = Array<MutableLiveData<Int>>(3) { MutableLiveData() }

    val appbarHeight = MutableLiveData<Int>()

    val paddingBottom = MutableLiveData<Int>()

    val allTaskLoaded = MutableLiveData<Boolean>()

    val onNewIntent = MutableLiveData<Pair<Uri?, Any?>>()

    val stopServiceConfirmation = MutableLiveData<Boolean>()

    val isServiceRunning = MutableLiveData(false)

    val isServiceBinding = MutableLiveData<Boolean>()

    val serviceBindingError = MutableLiveData<Any?>()

    val operatingMode = MutableLiveData(OperatingMode.CURRENT)

    val requestShareFile = MutableLiveData<File>()

    val requestImportTask = MutableLiveData<Intent>()

    /**
     * 启动时加载失败的任务文件（审计 P1-6）。
     * 非空表示有任务因为 checksum 不符/文件损坏被移到 `.brk`，
     * UI 需要提示用户，否则表现为「任务凭空消失」。
     */
    val loadFailures = MutableLiveData<List<Pair<String, String>>>()

    init {
        AppletOptionFactory.preloadIfNeeded()
        if (TaskStorage.storageTaskLoaded) {
            allTaskLoaded.value = true
        } else viewModelScope.launch {
            TaskStorage.loadAllTasks()
            allTaskLoaded.value = true
            TaskStorage.loadFailures.toList().takeIf { it.isNotEmpty() }?.let {
                loadFailures.value = it
            }
        }
    }

    fun notifyDialogShown(tag: String?, isFullScreen: Boolean) {
        onDialogShown.value = DialogStackManager.push(
            requireNotNull(tag) { "Tag is null" }, isFullScreen
        )
    }

    fun notifyDialogDismissed() {
        onDialogDismissed.value = DialogStackManager.pop()
    }

    fun doOnDialogShown(
        lifecycleOwner: LifecycleOwner,
        block: (DialogStackManager.StackEntry) -> Unit
    ) {
        lifecycleOwner.observeTransient(onDialogShown, block)
    }

    fun doOnDialogDismissed(
        lifecycleOwner: LifecycleOwner,
        block: (DialogStackManager.StackEntry) -> Unit
    ) {
        lifecycleOwner.observeTransient(onDialogDismissed, block)
    }

    fun setCurrentOperatingMode(mode: OperatingMode) {
        serviceController.removeStateListener()
        Preferences.operatingMode = mode.VALUE
        serviceController.setStateListener(this)
        operatingMode.value = mode
        isServiceRunning.value = serviceController.isServiceRunning
        if (mode == OperatingMode.Accessibility
            && A11yAutomatorService.get()?.isInspectorMode == true
        ) {
            a11yAutomatorService.switchToWorkerMode()
        }
    }

    fun toggleService() {
        if (isServiceRunning.isTrue) {
            serviceController.stopService()
        } else {
            serviceController.bindService()
        }
    }

    override fun onStartBinding() {
        isServiceBinding.postValue(true)
    }

    override fun onError(t: Any?) {
        isServiceBinding.postValue(false)
        isServiceRunning.postValue(false)
        serviceBindingError.postValue(t)
    }

    override fun onServiceStarted() {
        isServiceBinding.postValue(false)
        isServiceRunning.postValue(true)
    }

    override fun onServiceDisconnected() {
        isServiceRunning.postValue(false)
    }

    fun <V> doOnRouted(
        lifecycleOwner: LifecycleOwner,
        host: String,
        block: (V) -> Unit
    ) {
        lifecycleOwner.observeTransient(onNewIntent) {
            if (it.first?.host == host) {
                block(it.second!!.casted())
            }
        }
    }

    fun doOnRouted(
        lifecycleOwner: LifecycleOwner,
        host: String,
        block: () -> Unit
    ) {
        lifecycleOwner.observeTransient(onNewIntent) {
            if (it.first?.host == host) {
                block()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
    }
}