/*
 * Copyright (c) 2022 xjunz. All rights reserved.
 */

package top.xjunz.tasker

import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import top.xjunz.tasker.core.AppConfig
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

    /**
     * D07：信号 token 属于高价值凭据，不能继续明文写 `global`。
     * EncryptedSharedPreferences 的 key 由 Android Keystore 保护；迁移时只读取
     * 一次旧值并立即删除明文，之后所有读写都走加密容器。
     *
     * 若设备 Keystore 不可用（极端情况），返回 null，getter 不再回退明文，
     * 服务端会因 token 为空拒绝所有外部信号——安全失败，不静默降级。
     */
    private val secureGlobal by lazy {
        runCatching {
            val masterKey = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
            EncryptedSharedPreferences.create(
                "secure_global",
                masterKey,
                app,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }.getOrNull()
    }

    var operatingMode by global.primitive("operating_mode", OperatingMode.Privilege.VALUE)

    var showLongClickToSelectTip by global.primitive("tip_long_click_to_select", true)
    var showSwipeToRemoveTip by global.primitive("tip_swipe_to_remove", true)
    var showDragToMoveTip by global.primitive("tip_drag_to_move", true)
    var showToggleRelationTip by global.primitive("tip_toggle_relation", true)
    var showLongClickToHost by global.primitive("tip_long_click_to_host", true)

    var nightMode by global.primitive("night_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)

    /** 平台化新壳开关；关闭时完全保留旧 5 tab 壳，用于灰度和回滚。 */
    var uiPlatformV2 by global.primitive(
        "ui_platform_v2",
        AppConfig.Platform.UI_PLATFORM_V2_DEFAULT
    )

    var privacyPolicyAcknowledged by global.primitive("privacy_policy_acknowledged", false)

    /** 列表密度：0=舒适，1=紧凑。只影响行高与卡片内边距，不改字号。 */
    var uiDensityCompact by global.primitive("ui_density_compact", false)

    /** 动效开关：false 时页面转场 0ms、进度不 pulse、列表不 stagger。 */
    var uiMotionEnabled by global.primitive("ui_motion_enabled", true)

    /** 日志保留天数（展示与策略）；快照保留天数。 */
    var logRetentionDays by global.primitive(
        "log_retention_days", AppConfig.Diagnostics.LOG_RETENTION_DAYS
    )

    var snapshotRetentionDays by global.primitive(
        "snapshot_retention_days", AppConfig.Diagnostics.SNAPSHOT_RETENTION_DAYS
    )

    var enableWakeLock by global.primitive("enable_wake_lock", false)

    /** 待机保活前台服务；关闭后 App 启动与开机自启都不再拉起该服务。 */
    var standbyServiceEnabled by global.primitive("standby_service_enabled", true)

    var recordedVersionCode by global.primitive("recorded_version_code", -1)

    var llmBaseUrl by global.string("llm_base_url", AppConfig.Llm.DEFAULT_BASE_URL)

    var llmModel by global.string("llm_model", AppConfig.Llm.DEFAULT_MODEL)

    /**
     * LLM API key 与 signal token 同级：高价值凭据，不能明文落 `global`。
     * 旧值只读一次迁移到 EncryptedSharedPreferences，随后立即删除明文。
     * Keystore 不可用时安全失败为空 key，不回退明文。
     */
    var llmApiKey: String
        get() {
            val secure = secureGlobal
            if (secure != null) {
                val encrypted = secure.getString("llm_api_key", "").orEmpty()
                if (encrypted.isNotEmpty()) return encrypted
                val legacy = global.getString("llm_api_key", "").orEmpty()
                if (legacy.isNotEmpty()) {
                    secure.edit { putString("llm_api_key", legacy) }
                    global.edit { remove("llm_api_key") }
                }
                return legacy
            }
            return ""
        }
        set(value) {
            val secure = secureGlobal
            if (secure != null) {
                secure.edit { putString("llm_api_key", value) }
                global.edit { remove("llm_api_key") }
            }
        }

    var llmAllowSensitiveWrite by global.primitive("llm_allow_sensitive_write", false)

    var flashlightOn by global.primitive("flashlight_on", false)

    /** 平台信号中心总开关（fusion 新增）：关闭则不启动 HTTP 服务 */
    var signalEnabled by global.primitive("signal_enabled", false)

    /** 平台信号中心监听端口（fusion 新增） */
    var signalPort by global.primitive("signal_port", AppConfig.Signal.DEFAULT_PORT)

    /**
     * 平台信号中心访问令牌（fusion 新增）：为空时拒绝所有外部信号请求并告警，
     * 避免未鉴权的任意应用触发本机任务。
     */
    /**
     * 平台信号中心访问令牌（fusion 新增）：为空时拒绝所有外部信号请求并告警。
     * D07：优先读 EncryptedSharedPreferences；旧明文只用于一次性迁移。
     */
    var signalToken: String
        get() {
            val secure = secureGlobal
            if (secure != null) {
                val encrypted = secure.getString("signal_token", "").orEmpty()
                if (encrypted.isNotEmpty()) return encrypted
                val legacy = global.getString("signal_token", "").orEmpty()
                if (legacy.isNotEmpty()) {
                    secure.edit { putString("signal_token", legacy) }
                    global.edit { remove("signal_token") }
                }
                return legacy
            }
            return ""
        }
        set(value) {
            val secure = secureGlobal
            if (secure != null) {
                secure.edit { putString("signal_token", value) }
                global.edit { remove("signal_token") }
            }
        }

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