/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.pages

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import top.xjunz.tasker.ui.platform.PlatformUiState
import top.xjunz.tasker.ui.platform.navigation.PlatformRoute

/**
 * G3 页面宿主：由 [top.xjunz.tasker.ui.platform.PlatformPageFragment]（一级 tab）与
 * [top.xjunz.tasker.ui.platform.PlatformSubpageActivity]（子页）实现。
 *
 * 页面只通过这个窄接口与壳交互，不直接持有 Activity/Fragment，便于单一实现被两处复用。
 */
interface PlatformPageHost {
    fun hostContext(): Context
    fun pageScope(): CoroutineScope
    fun openSubpage(route: PlatformRoute, id: String? = null)
    fun openPrimary(route: PlatformRoute)
    fun reload()
    /** 设置类变更（主题/密度/动效）后重绘当前壳，尽量保留滚动位置、不重启 Activity。 */
    fun relocateKeepScroll() = reload()

    /**
     * 主题/密度切换后重应用外观：壳需要重新 setTheme + 重建内容树，
     * 但不重建 Activity（窗口 id 不变）。默认等价于 [reload]。
     */
    fun applyAppearance() = reload()
    fun toast(message: CharSequence)
    fun importFromFile()
    fun exportAll()
    /** 导出脱敏诊断包（日志/运行记录/崩溃/元信息）到 SAF。 */
    fun exportDiagnostics()
    fun startService()
    suspend fun loadState(): PlatformUiState?
}