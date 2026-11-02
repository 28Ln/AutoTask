/*
 * Copyright (c) 2022 xjunz. All rights reserved.
 */

package top.xjunz.tasker

import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import top.xjunz.tasker.service.OperatingMode
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty
import kotlin.reflect.jvm.javaType

/**
 * @author xjunz 2022/04/21
 */
object Preferences {

    private val global by lazy {
        app.sharedPrefsOf("global")
    }

    var operatingMode by global.primitive("operating_mode", OperatingMode.Privilege.VALUE)

    var showLongClickToSelectTip by global.primitive("tip_long_click_to_select", true)
    var showSwipeToRemoveTip by global.primitive("tip_swipe_to_remove", true)
    var showDragToMoveTip by global.primitive("tip_drag_to_move", true)
    var showToggleRelationTip by global.primitive("tip_toggle_relation", true)
    var showLongClickToHost by global.primitive("tip_long_click_to_host", true)

    var nightMode by global.primitive("night_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)

    var privacyPolicyAcknowledged by global.primitive("privacy_policy_acknowledged", false)

    var enableWakeLock by global.primitive("enable_wake_lock", false)

    var recordedVersionCode by global.primitive("recorded_version_code", -1)

    var llmBaseUrl by global.string("llm_base_url", "http://127.0.0.1:11434/v1")

    var llmModel by global.string("llm_model", "qwen2.5vl:7b")

    var llmApiKey by global.string("llm_api_key", "")

    var llmAllowSensitiveWrite by global.primitive("llm_allow_sensitive_write", false)

    var flashlightOn by global.primitive("flashlight_on", false)

    /** 平台信号中心总开关（fusion 新增）：关闭则不启动 HTTP 服务 */
    var signalEnabled by global.primitive("signal_enabled", false)

    /** 平台信号中心监听端口（fusion 新增） */
    var signalPort by global.primitive("signal_port", 8765)

    /**
     * 平台信号中心访问令牌（fusion 新增）：为空时拒绝所有外部信号请求并告警，
     * 避免未鉴权的任意应用触发本机任务。
     */
    var signalToken by global.string("signal_token", "")

    private fun SharedPreferences.string(
        name: String,
        defValue: String
    ): StringConfiguration {
        return StringConfiguration(this, name, defValue)
    }

    class StringConfiguration(
        private val sp: SharedPreferences,
        private val key: String,
        private val defValue: String
    ) : ReadWriteProperty<Any, String> {
        override fun getValue(thisRef: Any, property: KProperty<*>): String {
            return sp.getString(key, defValue) ?: defValue
        }

        override fun setValue(thisRef: Any, property: KProperty<*>, value: String) {
            sp.edit { putString(key, value) }
        }
    }

    private fun <T> SharedPreferences.nullable(
        name: String,
        defValue: T?
    ): NullableConfiguration<T> {
        return NullableConfiguration(this, name, defValue)
    }

    private fun <T> SharedPreferences.primitive(
        name: String,
        defValue: T
    ): PrimitiveConfiguration<T> {
        return PrimitiveConfiguration(this, name, defValue)
    }

    @Suppress("UNCHECKED_CAST")
    class PrimitiveConfiguration<T>(
        private val sp: SharedPreferences,
        private val key: String,
        private val defValue: T
    ) : ReadWriteProperty<Any, T> {
        override fun getValue(thisRef: Any, property: KProperty<*>): T {
            return when (val type = property.returnType.javaType) {
                Boolean::class.java -> sp.getBoolean(key, defValue as Boolean) as T
                Int::class.java -> sp.getInt(key, defValue as Int) as T
                Long::class.java -> sp.getLong(key, defValue as Long) as T
                Float::class.java -> sp.getFloat(key, defValue as Float) as T
                else -> error("unsupported type: $type")
            }
        }

        override fun setValue(thisRef: Any, property: KProperty<*>, value: T) {
            sp.edit {
                when (val type = property.returnType.javaType) {
                    Boolean::class.java -> putBoolean(key, value as Boolean)
                    Int::class.java -> putInt(key, value as Int)
                    Long::class.java -> putLong(key, value as Long)
                    Float::class.java -> putFloat(key, value as Float)
                    else -> error("unsupported type: $type")
                }
            }
        }

    }

    @Suppress("UNCHECKED_CAST")
    class NullableConfiguration<T : Any?>(
        private val sp: SharedPreferences,
        private val key: String,
        private val defValue: T?
    ) : ReadWriteProperty<Any, T?> {

        override fun getValue(thisRef: Any, property: KProperty<*>): T? {
            return when (val type = property.returnType.javaType) {
                String::class.java -> sp.getString(key, defValue as? String) as T
                Set::class.java -> sp.getStringSet(
                    key, defValue as? Set<String>
                ) as T

                else -> error("unsupported type: $type")
            }
        }

        override fun setValue(thisRef: Any, property: KProperty<*>, value: T?) {
            sp.edit {
                when (val type = property.returnType.javaType) {
                    String::class.java -> putString(key, value as? String)
                    Set::class.java -> putStringSet(key, value as? Set<String>)
                    else -> error("unsupported type: $type")
                }
            }
        }
    }
}