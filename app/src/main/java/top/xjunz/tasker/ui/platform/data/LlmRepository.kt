/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.data

import top.xjunz.tasker.Preferences

data class LlmState(
    val configured: Boolean,
    val baseUrl: String,
    val model: String,
    val allowSensitiveWrite: Boolean
)

class LlmRepository {

    fun load(): LlmState {
        val baseUrl = Preferences.llmBaseUrl
        val model = Preferences.llmModel
        return LlmState(
            configured = Preferences.llmApiKey.isNotBlank() && baseUrl.isNotBlank() && model.isNotBlank(),
            baseUrl = baseUrl,
            model = model,
            allowSensitiveWrite = Preferences.llmAllowSensitiveWrite
        )
    }
}
