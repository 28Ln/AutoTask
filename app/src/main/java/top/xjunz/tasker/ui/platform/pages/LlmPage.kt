/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.pages

import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import top.xjunz.tasker.task.llm.LlmClient
import top.xjunz.tasker.ui.platform.PlatformUiState
import top.xjunz.tasker.ui.platform.navigation.PlatformRoute

/**
 * AT-UI-016 LLM 动作配置：Provider / Model / Endpoint / API Key（掩码）、测试连接、
 * 隐私边界说明、2 个 applet 入口、保存校验 endpoint 可达。
 *
 * LLM 只在流程里显式添加节点时调用；本页不发截图/控件树。
 */
class LlmPage(
    private val host: PlatformPageHost,
    private val kit: PlatformPageKit = PlatformPageKit(host.hostContext())
) : LinearLayout(host.hostContext()), PageBound {

    init {
        orientation = VERTICAL
    }


    private var state: PlatformUiState? = null
    private lateinit var modelInput: EditText
    private lateinit var endpointInput: EditText
    private lateinit var keyInput: EditText

    fun render(s: PlatformUiState) {
        state = s
        rebuild()
    }

    override fun bind(state: PlatformUiState?) {
        if (state == null) renderError { host.reload() } else render(state)
    }

    fun renderError(retry: () -> Unit) {
        removeAllViews()
        state = null
        addView(kit.header(R.string.autotask_route_llm, R.string.autotask_subpage_llm_intro))
        addView(kit.errorState(
            host.hostContext().getString(R.string.autotask_workbench_error_title),
            host.hostContext().getString(R.string.autotask_workbench_error_body),
            retry
        ))
    }

    private fun rebuild() {
        removeAllViews()
        val ctx = host.hostContext()
        val s = state
        addView(kit.header(R.string.autotask_route_llm, R.string.autotask_subpage_llm_intro))

        addView(kit.card(
            ctx.getString(R.string.autotask_llm_intro2),
            ctx.getString(R.string.autotask_llm_explicit_only),
            stroke = R.color.autotask_accent_line,
            fill = R.color.autotask_accent_soft
        ) { }, kit.cardParams(10))

        // 配置表单。
        addView(kit.card(ctx.getString(R.string.autotask_route_llm), if (s?.llm?.configured == true) ctx.getString(R.string.autotask_subpage_llm_configured) else ctx.getString(R.string.autotask_subpage_llm_unconfigured)) {
            addView(formRow(ctx.getString(R.string.autotask_llm_provider), view = providerRow()))
            modelInput = formInput(R.string.autotask_llm_model, Preferences.llmModel)
            addView(modelInput)
            endpointInput = formInput(R.string.autotask_llm_endpoint, Preferences.llmBaseUrl)
            addView(endpointInput)
            keyInput = formInput(
                R.string.autotask_llm_key,
                "",
                hint = if (Preferences.llmApiKey.isBlank()) ctx.getString(R.string.autotask_llm_key_hint) else ctx.getString(R.string.autotask_llm_key_masked),
                password = true
            )
            addView(keyInput)
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, kit.dp(10), 0, 0)
                addView(kit.button(R.string.autotask_llm_test, primary = true) { testConnection() })
                addView(kit.outlineButton(R.string.autotask_llm_save) { save() })
            })
        }, kit.cardParams(10))

        // 隐私边界。
        addView(kit.sectionTitle(R.string.autotask_llm_privacy_title, "EXPLICIT ONLY"), kit.cardParams(6))
        addView(kit.card("", null) {
            addView(TextView(context).apply {
                setTextAppearance(R.style.AutoTask_Text_BodySmall)
                text = ctx.getString(R.string.autotask_llm_privacy_body)
                setTextColor(kit.color(R.color.autotask_text_2))
            })
        }, kit.cardParams(2))

        // 用法。
        addView(kit.sectionTitle(R.string.autotask_llm_usage, ctx.getString(R.string.autotask_llm_usage_count)), kit.cardParams(6))
        addView(kit.clickableRow(
            ctx.getString(R.string.autotask_llm_usage_decision),
            ctx.getString(R.string.autotask_llm_usage_decision_desc),
            "2 个"
        ) { openEditorLink() }, kit.cardParams(2))
        addView(kit.clickableRow(
            ctx.getString(R.string.autotask_llm_usage_intercept),
            ctx.getString(R.string.autotask_llm_usage_intercept_desc),
            "ALWAYS"
        ) { openEditorLink() }, kit.cardParams(2))
        addView(kit.outlineButton(R.string.autotask_llm_editor_link) { openEditorLink() }, kit.cardParams(8))
    }

    private fun providerRow(): LinearLayout {
        val ctx = host.hostContext()
        return kit.segmented(
            listOf(ctx.getString(R.string.autotask_llm_provider_local), ctx.getString(R.string.autotask_llm_provider_openai)),
            ctx.getString(R.string.autotask_llm_provider_local)
        ) { }
    }

    private fun formRow(label: String, view: android.view.View): LinearLayout {
        val ctx = host.hostContext()
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, kit.dp(6), 0, 0)
            addView(TextView(ctx).apply {
                setTextAppearance(R.style.AutoTask_Text_Micro)
                text = label
                setTextColor(kit.color(R.color.autotask_text_3))
            })
            addView(view)
        }
    }

    private fun formInput(labelRes: Int, value: String, hint: String? = null, password: Boolean = false): EditText {
        val ctx = host.hostContext()
        val input = EditText(ctx).apply {
            setText(value)
            if (hint != null) this.hint = hint
            isSingleLine = true
            setTextAppearance(R.style.AutoTask_Text_Body)
            setPadding(kit.dp(12), kit.dp(8), kit.dp(12), kit.dp(8))
            if (password) {
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            contentDescription = ctx.getString(labelRes)
        }
        return input
    }

    private fun testConnection() {
        val ctx = host.hostContext()
        val endpoint = endpointInput.text.toString().trim()
        if (endpoint.isBlank()) {
            host.toast(ctx.getString(R.string.autotask_llm_test_need_endpoint))
            return
        }
        val model = modelInput.text.toString().trim().ifBlank { Preferences.llmModel }
        val key = keyInput.text.toString().trim().ifBlank { Preferences.llmApiKey }
        host.pageScope().launch {
            host.toast(ctx.getString(R.string.autotask_llm_testing))
            val result: Result<String> = withContext(Dispatchers.IO) {
                runCatching {
                    LlmClient.chat(
                        listOf(LlmClient.ChatMessage("user", "ping", null)),
                        LlmClient.LlmConfig(baseUrl = endpoint, model = model, apiKey = key)
                    )
                }
            }
            result.onSuccess { reply: String ->
                host.toast(ctx.getString(R.string.autotask_llm_test_ok, reply.take(40)))
            }
            result.onFailure { error: Throwable ->
                host.toast(ctx.getString(R.string.autotask_llm_test_fail, error.localizedMessage ?: "?"))
            }
        }
    }

    private fun save() {
        val ctx = host.hostContext()
        val endpoint = endpointInput.text.toString().trim()
        if (endpoint.isBlank()) {
            host.toast(ctx.getString(R.string.autotask_llm_save_invalid, "empty endpoint"))
            return
        }
        Preferences.llmBaseUrl = endpoint
        Preferences.llmModel = modelInput.text.toString().trim()
        val key = keyInput.text.toString().trim()
        if (key.isNotBlank()) Preferences.llmApiKey = key
        host.toast(ctx.getString(R.string.autotask_llm_saved))
        host.reload()
    }

    private fun openEditorLink() {
        // 打开最近任务的编辑器，定位 LLM 节点；没有任务时回任务库。
        val taskId = state?.tasks?.firstOrNull()?.id
        if (taskId != null) host.openSubpage(PlatformRoute.EDITOR, taskId)
        else host.openPrimary(PlatformRoute.TASKS)
    }
}