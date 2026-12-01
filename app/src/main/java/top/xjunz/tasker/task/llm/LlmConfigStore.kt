/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.task.llm

import top.xjunz.tasker.Preferences

/**
 * D16：LLM 配置存储职责从 applet 注册表文件抽出，注册表只引用。
 *
 * 读写同一组 Preferences 键，行为与旧 `LlmConfigStore` 完全一致；
 * 单独成文件后修改配置结构不再触碰 applet 注册顺序。
 */
object LlmConfigStore {

    fun load(): LlmClient.LlmConfig = LlmClient.LlmConfig(
        baseUrl = Preferences.llmBaseUrl,
        model = Preferences.llmModel,
        apiKey = Preferences.llmApiKey,
    )

    fun update(config: LlmClient.LlmConfig) {
        Preferences.llmBaseUrl = config.baseUrl
        Preferences.llmModel = config.model
        Preferences.llmApiKey = config.apiKey
    }
}
