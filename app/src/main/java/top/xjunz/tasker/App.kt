/*
 * Copyright (c) 2022 xjunz. All rights reserved.
 */

package top.xjunz.tasker

import android.app.Application
import android.content.SharedPreferences
import android.content.res.Resources.Theme
import android.os.Build
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.sui.Sui
import com.blankj.utilcode.util.Utils
import top.xjunz.tasker.core.logging.AppLogger
import top.xjunz.tasker.core.logging.FileLogSink
import top.xjunz.tasker.ui.platform.data.RunStore
import java.io.File


/**
 * @author xjunz 2021/6/25
 */
val isAppProcess: Boolean get() = App.instance != null

val isPrivilegedProcess: Boolean get() = !isAppProcess

val app: App get() = requireNotNull(App.instance)

const val upForGrabs = true

class App : Application() {

    private var appThemeRef: Theme? = null

    val appTheme: Theme
        get() = checkNotNull(appThemeRef) {
            "App theme is not initialized; call App.setAppTheme() before reading it"
        }

    companion object {

        var instance: App? = null
            private set

        private const val SHARED_FILE_CACHE_SUBDIR_NAME = "share"
    }

    fun setAppTheme(theme: Theme) {
        appThemeRef = theme
    }

    fun getSharedFileCacheDir(): File {
        return File(cacheDir, SHARED_FILE_CACHE_SUBDIR_NAME)
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        // 先装日志/运行记录落盘，后面任何 init 失败都有文件可查。
        FileLogSink.init(this)
        RunStore.install()
        AppLogger.i(
            "App",
            "onCreate v${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE}) " +
                "uiPlatformV2=${Preferences.uiPlatformV2}"
        )
        Sui.init(BuildConfig.APPLICATION_ID)
        Utils.init(this)
        top.xjunz.tasker.task.llm.SafetyPolicy.init(this, Preferences.llmAllowSensitiveWrite)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            HiddenApiBypass.addHiddenApiExemptions("")
        }
        // fusion 新增：按开关拉起平台信号中心（SignalHub）
        top.xjunz.tasker.task.signal.SignalHub.maybeStartOnAppCreate()
        // 审计 P1-9：保活壳原先只在开机广播里启动，用户手动打开 App 时根本不存在，
        // 与「降低待机回收」的设计意图不符。这里补上正常启动路径。
        if (top.xjunz.tasker.autostart.AutoStartUtil.isMyAutoStartComponentEnabled &&
            Preferences.standbyServiceEnabled
        ) {
            runCatching {
                top.xjunz.tasker.service.StandbyForegroundService.start(this)
            }.onFailure {
                // 后台启动前台服务的限制因 ROM 而异，失败不影响主流程
                top.xjunz.shared.trace.logcat("standby service start failed: ${it.message}")
            }
        }
    }

    fun sharedPrefsOf(name: String): SharedPreferences {
        return getSharedPreferences(name, MODE_PRIVATE)
    }
}
