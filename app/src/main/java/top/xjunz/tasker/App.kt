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
import java.io.File
import java.lang.ref.WeakReference


/**
 * @author xjunz 2021/6/25
 */
val isAppProcess: Boolean get() = App.instance != null

val isPrivilegedProcess: Boolean get() = !isAppProcess

val app: App get() = requireNotNull(App.instance)

const val upForGrabs = true

class App : Application() {

    private lateinit var appThemeRef: WeakReference<Theme>

    val appTheme get() = requireNotNull(appThemeRef.get())

    companion object {

        var instance: App? = null
            private set

        private const val SHARED_FILE_CACHE_SUBDIR_NAME = "share"
    }

    fun setAppTheme(theme: Theme) {
        appThemeRef = WeakReference(theme)
    }

    fun getSharedFileCacheDir(): File {
        return File(cacheDir, SHARED_FILE_CACHE_SUBDIR_NAME)
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        Sui.init(BuildConfig.APPLICATION_ID)
        Utils.init(this)
        top.xjunz.tasker.task.llm.SafetyPolicy.init(this, Preferences.llmAllowSensitiveWrite)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            HiddenApiBypass.addHiddenApiExemptions("")
        }
        // fusion 新增：按开关拉起平台信号中心（SignalHub）
        top.xjunz.tasker.task.signal.SignalHub.maybeStartOnAppCreate()
    }

    fun sharedPrefsOf(name: String): SharedPreferences {
        return getSharedPreferences(name, MODE_PRIVATE)
    }
}
