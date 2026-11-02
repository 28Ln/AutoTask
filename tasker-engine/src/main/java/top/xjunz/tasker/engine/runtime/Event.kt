/*
 * Copyright (c) 2022 xjunz. All rights reserved.
 */

package top.xjunz.tasker.engine.runtime

import android.util.SparseArray
import androidx.core.util.forEach
import top.xjunz.shared.ktx.casted

/**
 * @author xjunz 2022/10/30
 */
class Event private constructor(
    private var _type: Int,
    pkgName: String? = null,
    actName: String? = null,
    paneTitle: String? = null
) {

    val type get() = _type

    val componentInfo = ComponentInfo().also {
        it.packageName = pkgName
        it.activityName = actName
        it.paneTitle = paneTitle
    }

    private val extras by lazy { SparseArray<Any>() }

    companion object {
        /** [EVENT_SIGNAL_RECEIVED] 事件的信号名 extra 键（fusion 新增）。 */
        const val EXTRA_SIGNAL_NAME = 0

        /** [EVENT_SIGNAL_RECEIVED] 事件的信号参数 JSON extra 键（fusion 新增）。 */
        const val EXTRA_SIGNAL_PARAMS = 1

        /**
         * The undefined event. Does not match any event even itself.
         */
        const val EVENT_UNDEFINED = -1

        /**
         * The event when a new package is entered. Always be accompanied with [EVENT_ON_PACKAGE_EXITED].
         */
        const val EVENT_ON_PACKAGE_ENTERED = 1

        /**
         * The event when the current package is left. Always be accompanied with [EVENT_ON_PACKAGE_ENTERED].
         */
        const val EVENT_ON_PACKAGE_EXITED = 2

        /**
         * The event when any content is changed in current window.
         */
        const val EVENT_ON_CONTENT_CHANGED = 3

        /**
         * When a status bar notification is received.
         */
        const val EVENT_ON_NOTIFICATION_RECEIVED = 4

        const val EVENT_ON_NEW_WINDOW = 5

        const val EVENT_ON_PRIMARY_CLIP_CHANGED = 6

        const val EVENT_ON_TICK = 7

        const val EVENT_ON_TOAST_RECEIVED = 8

        const val EVENT_ON_FILE_CREATED = 9

        const val EVENT_ON_FILE_DELETED = 10

        const val EVENT_ON_WIFI_CONNECTED = 11

        const val EVENT_ON_WIFI_DISCONNECTED = 12

        const val EVENT_ON_NETWORK_AVAILABLE = 13

        const val EVENT_ON_NETWORK_UNAVAILABLE = 14

        /**
         * 屏幕亮起时（fusion 新增）。
         */
        const val EVENT_SCREEN_ON = 15

        /**
         * 屏幕熄灭时（fusion 新增）。
         */
        const val EVENT_SCREEN_OFF = 16

        /**
         * 充电电源接入时（fusion 新增）。
         */
        const val EVENT_POWER_CONNECTED = 17

        /**
         * 充电电源断开时（fusion 新增）。
         */
        const val EVENT_POWER_DISCONNECTED = 18

        /**
         * 电量百分比发生变化时（fusion 新增）。
         */
        const val EVENT_BATTERY_CAPACITY_CHANGED = 19

        /**
         * 有应用被安装时（fusion 新增）。
         */
        const val EVENT_PACKAGE_ADDED = 20

        /**
         * 有应用被卸载时（fusion 新增）。
         */
        const val EVENT_PACKAGE_REMOVED = 21

        /**
         * 设备被锁屏时（fusion 新增）。
         */
        const val EVENT_KEYGUARD_LOCKED = 22

        /**
         * 设备被解锁时（fusion 新增）。
         */
        const val EVENT_KEYGUARD_UNLOCKED = 23

        /**
         * 平台信号到达时（fusion 新增）。extra[EXTRA_SIGNAL_NAME] = 信号名，
         * extra[EXTRA_SIGNAL_PARAMS] = 信号参数 JSON 字符串，由 SignalHub 分发。
         */
        const val EVENT_SIGNAL_RECEIVED = 24

        fun obtain(
            eventType: Int,
            pkgName: String? = null,
            actName: String? = null,
            paneTitle: String? = null
        ): Event {
            return Event(eventType, pkgName, actName, paneTitle)
        }
    }

    fun <V> getExtra(key: Int): V {
        return extras[key].casted()
    }

    override fun toString(): String {
        val typeName = when (type) {
            EVENT_ON_CONTENT_CHANGED -> "contentChanged"
            EVENT_ON_PACKAGE_ENTERED -> "pkgEntered"
            EVENT_ON_PACKAGE_EXITED -> "pkgExited"
            EVENT_ON_NOTIFICATION_RECEIVED -> "statusBarNotificationReceived"
            EVENT_ON_NEW_WINDOW -> "newWindow"
            EVENT_ON_PRIMARY_CLIP_CHANGED -> "primaryClipChanged"
            EVENT_ON_TICK -> "tick"
            EVENT_ON_TOAST_RECEIVED -> "toastNotificationReceived"
            EVENT_SCREEN_ON -> "screenOn"
            EVENT_SCREEN_OFF -> "screenOff"
            EVENT_POWER_CONNECTED -> "powerConnected"
            EVENT_POWER_DISCONNECTED -> "powerDisconnected"
            EVENT_BATTERY_CAPACITY_CHANGED -> "batteryCapacityChanged"
            EVENT_PACKAGE_ADDED -> "pkgAdded"
            EVENT_PACKAGE_REMOVED -> "pkgRemoved"
            EVENT_KEYGUARD_LOCKED -> "keyguardLocked"
            EVENT_KEYGUARD_UNLOCKED -> "keyguardUnlocked"
            EVENT_SIGNAL_RECEIVED -> "signalReceived"
            else -> "undefined"
        }
        return "Event(type=$typeName, compInfo=$componentInfo)"
    }

    fun putExtra(key: Int, value: Any) {
        extras.put(key, value)
    }

    private fun extrasHashcode(): Int {
        var hash = 0
        extras.forEach { key, value ->
            hash += 31 * hash + key + value.hashCode()
        }
        return hash
    }

    override fun hashCode(): Int {
        var result = _type
        result = 31 * result + componentInfo.hashCode()
        result = 31 * result + extrasHashcode()
        return result
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Event) return false

        if (_type != other._type) return false
        if (componentInfo != other.componentInfo) return false
        if (extrasHashcode() != other.extrasHashcode()) return false

        return true
    }


}