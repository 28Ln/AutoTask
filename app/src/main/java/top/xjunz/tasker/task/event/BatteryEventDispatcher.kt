/*
 * Copyright (c) 2026. Fusion project - battery event dispatcher.
 */

package top.xjunz.tasker.task.event

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import top.xjunz.tasker.bridge.ContextBridge
import top.xjunz.tasker.engine.runtime.Event
import top.xjunz.tasker.engine.task.EventDispatcher

/**
 * 电量事件分发器（fusion 新增）：
 * 监听 [Intent.ACTION_BATTERY_CHANGED] 系统粘性广播，检出电量百分比变化后，
 * 以 [Event.EVENT_BATTERY_CAPACITY_CHANGED] 分发，电量值经 [BatteryEventDispatcher.EXTRA_CAPACITY]
 * 附加在事件上，供规则以 [top.xjunz.tasker.task.applet.criterion.EventFilter] 的结果值引用。
 *
 * @author fusion 2026/11/2
 */
class BatteryEventDispatcher : EventDispatcher() {

    companion object {
        /**
         * [Event.putExtra] 的 key：当前电量百分比。
         */
        const val EXTRA_CAPACITY = 0
    }

    private var previousCapacity: Int? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_BATTERY_CHANGED) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level < 0 || scale <= 0) return
            val capacity = level * 100 / scale
            val prev = previousCapacity
            previousCapacity = capacity
            // 首次收到粘性广播只用于同步初始值，不分发事件
            if (prev != null && prev != capacity) {
                dispatchEvents(
                    Event.obtain(Event.EVENT_BATTERY_CAPACITY_CHANGED).apply {
                        putExtra(EXTRA_CAPACITY, capacity)
                    }
                )
            }
        }
    }

    override fun destroy() {
        ContextBridge.getContext().unregisterReceiver(receiver)
        previousCapacity = null
    }

    override fun onRegistered() {
        val context = ContextBridge.getContext()
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        // 系统定向发出的保护性广播，标记为 NOT_EXPORTED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }
    }
}
