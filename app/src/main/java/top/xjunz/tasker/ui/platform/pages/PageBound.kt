/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.pages

import top.xjunz.tasker.ui.platform.PlatformUiState

/**
 * 依赖 [PlatformUiState] 的子页：壳负责加载状态并调用 [bind]，
 * 页面自己决定渲染或错误态（state 为 null）。
 */
interface PageBound {
    fun bind(state: PlatformUiState?)
}