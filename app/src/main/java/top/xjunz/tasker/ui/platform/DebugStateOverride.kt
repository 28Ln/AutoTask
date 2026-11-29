/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform

/**
 * Release-safe seam for the debug-only UI fixture harness.
 *
 * 生产包（release/debug 默认）不含 fixture 类，[impl] 解析为 null，[apply] 原样返回真实状态。
 * 只有 debug 包里存在 `top.xjunz.tasker.ui.platform.fixture.DebugStateFixtures` 且其开关文件
 * `files/ui_fixture.mode` 非空时才替换，用于截取 running run / 48 任务 / 220 任务 / 2000 日志
 * 等边界状态的验收证据（证据标 SIMULATED）。生产数据路径不注入 mock 行。
 */
object DebugStateOverride {

    private val impl: ((PlatformUiState) -> PlatformUiState)? by lazy {
        runCatching {
            val clazz = Class.forName("top.xjunz.tasker.ui.platform.fixture.DebugStateFixtures")
            val instance = clazz.getField("INSTANCE").get(null)
            val method = clazz.getMethod("apply", PlatformUiState::class.java)
            val fn: (PlatformUiState) -> PlatformUiState = { state ->
                method.invoke(instance, state) as PlatformUiState
            }
            fn
        }.getOrNull()
    }

    fun apply(state: PlatformUiState): PlatformUiState = impl?.invoke(state) ?: state
}
