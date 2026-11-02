/*
 * Copyright (c) 2026. Fusion project - device state event dispatcher.
 */

package top.xjunz.tasker.task.event

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.os.HandlerCompat
import top.xjunz.tasker.bridge.BatteryManagerBridge
import top.xjunz.tasker.bridge.ContextBridge
import top.xjunz.tasker.engine.runtime.Event
import top.xjunz.tasker.engine.task.EventDispatcher

/**
 * 设备状态事件分发器（fusion 新增），承载以下广播族事件：
 * - 屏幕亮/灭（[Intent.ACTION_SCREEN_ON]/[Intent.ACTION_SCREEN_OFF] 广播）
 * - 充电接入/断开（[Intent.ACTION_POWER_CONNECTED]/[Intent.ACTION_POWER_DISCONNECTED] 广播）
 * - 锁屏/解锁（[Intent.ACTION_USER_PRESENT] 广播 + [KeyguardManager] 状态检查）
 * - 应用装卸（[Intent.ACTION_PACKAGE_ADDED]/[Intent.ACTION_PACKAGE_REMOVED] 广播）
 *
 * 这些广播均由系统发出且只应发给动态注册的接收器，因此参考 [NetworkEventDispatcher] 的模式，
 * 在 [onRegistered] 中动态注册，在 [destroy] 中注销，不污染 Manifest。
 *
 * @author fusion 2026/11/2
 */
class DeviceStateEventDispatcher : EventDispatcher() {

    companion object {

        /**
         * 屏幕熄灭后延迟确认锁屏状态的时间（毫秒），避免广播先于锁屏界面出现的竞态。
         */
        private const val KEYGUARD_CHECK_DELAY_MILLS = 500L
    }

    private var isScreenOn = false

    private var isPowerConnected = false

    private var isKeyguardLocked = false

    private val handler by lazy {
        HandlerCompat.createAsync(Looper.getMainLooper())
    }

    private val keyguardManager by lazy {
        ContextBridge.getContext().getSystemService(KeyguardManager::class.java)
    }

    private val powerManager by lazy {
        ContextBridge.getContext().getSystemService(android.os.PowerManager::class.java)
    }

    /**
     * 设备状态广播接收器。屏幕亮灭、充电插拔广播不携带额外数据，
     * 在回调里比对前后状态去重后再分发，避免重复事件。
     */
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> {
                    isScreenOn = true
                    dispatchEvents(Event.obtain(Event.EVENT_SCREEN_ON))
                }

                Intent.ACTION_SCREEN_OFF -> {
                    isScreenOn = false
                    dispatchEvents(Event.obtain(Event.EVENT_SCREEN_OFF))
                    // 屏幕熄灭后延迟确认是否进入锁屏（安全锁），作为"锁屏"事件的触发点
                    handler.postDelayed({
                        if (!isScreenOn && keyguardManager.isKeyguardLocked) {
                            isKeyguardLocked = true
                            dispatchEvents(Event.obtain(Event.EVENT_KEYGUARD_LOCKED))
                        }
                    }, KEYGUARD_CHECK_DELAY_MILLS)
                }

                Intent.ACTION_POWER_CONNECTED -> {
                    if (!isPowerConnected) {
                        isPowerConnected = true
                        dispatchEvents(Event.obtain(Event.EVENT_POWER_CONNECTED))
                    }
                }

                Intent.ACTION_POWER_DISCONNECTED -> {
                    if (isPowerConnected) {
                        isPowerConnected = false
                        dispatchEvents(Event.obtain(Event.EVENT_POWER_DISCONNECTED))
                    }
                }

                Intent.ACTION_USER_PRESENT -> {
                    if (isKeyguardLocked) {
                        isKeyguardLocked = false
                    }
                    dispatchEvents(Event.obtain(Event.EVENT_KEYGUARD_UNLOCKED))
                }

                Intent.ACTION_PACKAGE_ADDED -> {
                    if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
                    dispatchPackageEvent(Event.EVENT_PACKAGE_ADDED, intent)
                }

                Intent.ACTION_PACKAGE_REMOVED -> {
                    if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
                    dispatchPackageEvent(Event.EVENT_PACKAGE_REMOVED, intent)
                }
            }
        }
    }

    /**
     * 应用装卸广播的包名位于 data Uri（scheme 为 "package"）中。
     */
    private fun dispatchPackageEvent(eventType: Int, intent: Intent) {
        val pkg = intent.data?.schemeSpecificPart
        if (pkg.isNullOrEmpty()) return
        dispatchEvents(Event.obtain(eventType, pkgName = pkg))
    }

    override fun destroy() {
        handler.removeCallbacksAndMessages(null)
        ContextBridge.getContext().unregisterReceiver(receiver)
    }

    override fun onRegistered() {
        val context = ContextBridge.getContext()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_USER_PRESENT)
            // 应用装卸广播要求声明 package scheme
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }
        // 这些广播均为系统定向发出的保护性广播，接收器只需接收系统广播，故标记为 NOT_EXPORTED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }
        isScreenOn = powerManager.isInteractive
        isPowerConnected = BatteryManagerBridge.isCharging
        isKeyguardLocked = keyguardManager.isKeyguardLocked
    }
}
