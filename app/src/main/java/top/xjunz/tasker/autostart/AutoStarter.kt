/*
 * Copyright (c) 2022 xjunz. All rights reserved.
 */

package top.xjunz.tasker.autostart

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import rikka.shizuku.Shizuku
import top.xjunz.tasker.service.StandbyForegroundService
import top.xjunz.tasker.service.controller.ShizukuAutomatorServiceController
import top.xjunz.tasker.util.ShizukuUtil

/**
 * @author xjunz 2021/8/16
 */
class AutoStarter : BroadcastReceiver() {

    private val oneShotBinderReceivedListener = object : Shizuku.OnBinderReceivedListener {
        override fun onBinderReceived() {
            Shizuku.removeBinderReceivedListener(this)
            if (ShizukuUtil.isShizukuAvailable) {
                // TODO: Show countdown as a notification
                ShizukuAutomatorServiceController.bindServiceOnBoot()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED
            || intent.action == Intent.ACTION_LOCKED_BOOT_COMPLETED
        ) {
            // 启动待机保活壳服务，将进程锚定为前台服务（仅当用户开启了开机自启时）
            if (AutoStartUtil.isMyAutoStartComponentEnabled && top.xjunz.tasker.Preferences.standbyServiceEnabled) {
                StandbyForegroundService.start(context)
            }
            Shizuku.addBinderReceivedListenerSticky(oneShotBinderReceivedListener)
        }
    }
}
