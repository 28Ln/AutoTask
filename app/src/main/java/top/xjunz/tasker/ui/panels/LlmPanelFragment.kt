/*
 * Copyright (c) 2026 fusion project - LLM panel page.
 */

package top.xjunz.tasker.ui.panels

import android.os.Bundle
import android.view.View
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.R
import top.xjunz.tasker.core.AppConfig
import top.xjunz.tasker.databinding.FragmentLlmPanelBinding
import top.xjunz.tasker.ktx.format
import top.xjunz.tasker.ktx.show
import top.xjunz.tasker.ktx.str
import top.xjunz.tasker.ktx.text
import top.xjunz.tasker.task.llm.LlmClient
import top.xjunz.tasker.task.llm.SafetyPolicy
import top.xjunz.tasker.ui.base.BaseFragment
import top.xjunz.tasker.ui.common.TextEditorDialog
import top.xjunz.tasker.ui.main.ScrollTarget
import top.xjunz.tasker.util.ClickListenerUtil.setNoDoubleClickListener

/**
 * LLM 业务面板（fusion 新增）：把原 About 页的 LLM 配置独立成页，
 * 增加逐项可视化配置与连通性测试。
 *
 * @author fusion 2026/11/2
 */
class LlmPanelFragment : BaseFragment<FragmentLlmPanelBinding>(), ScrollTarget {

    override fun getScrollTarget(): RecyclerView? {
        return null
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.tvBaseUrl.setNoDoubleClickListener {
            TextEditorDialog().init(
                R.string.llm_settings.str, Preferences.llmBaseUrl
            ) { input ->
                Preferences.llmBaseUrl = input
                refreshSummary()
                null
            }.setAllowEmptyInput().setHint(AppConfig.Llm.DEFAULT_BASE_URL)
                .show(childFragmentManager)
        }
        binding.tvModel.setNoDoubleClickListener {
            TextEditorDialog().init(
                R.string.llm_model.str, Preferences.llmModel
            ) { input ->
                Preferences.llmModel = input
                refreshSummary()
                null
            }.setAllowEmptyInput().show(childFragmentManager)
        }
        binding.tvApiKey.setNoDoubleClickListener {
            TextEditorDialog().init(
                R.string.llm_api_key.str, Preferences.llmApiKey
            ) { input ->
                Preferences.llmApiKey = input
                refreshSummary()
                null
            }.setAllowEmptyInput().setHint("sk-… (可留空，本地 Ollama 无需 Key)")
                .show(childFragmentManager)
        }
        binding.msSensitiveWrite.isChecked = Preferences.llmAllowSensitiveWrite
        binding.msSensitiveWrite.setOnCheckedChangeListener { _, checked ->
            Preferences.llmAllowSensitiveWrite = checked
            SafetyPolicy.init(top.xjunz.tasker.app, checked)
        }
        binding.btnTest.setNoDoubleClickListener {
            runConnectivityTest()
        }
        refreshSummary()
    }

    private fun refreshSummary() {
        binding.tvBaseUrl.text = getString(R.string.format_llm_base_url, Preferences.llmBaseUrl)
        binding.tvModel.text = getString(R.string.format_llm_model, Preferences.llmModel)
        val key = Preferences.llmApiKey
        binding.tvApiKey.text = getString(
            R.string.format_llm_api_key,
            if (key.isBlank()) getString(R.string.llm_key_not_set) else "••••" + key.takeLast(4)
        )
    }

    private fun runConnectivityTest() {
        val baseUrl = Preferences.llmBaseUrl
        val model = Preferences.llmModel
        if (baseUrl.isBlank() || model.isBlank()) {
            binding.tvTestResult.visibility = View.VISIBLE
            binding.tvTestResult.text = R.string.format_llm_test_fail.format("服务地址或模型未配置")
            return
        }
        binding.btnTest.isEnabled = false
        binding.tvTestResult.visibility = View.VISIBLE
        binding.tvTestResult.text = R.string.llm_test_running.text
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    LlmClient.chat(
                        listOf(LlmClient.ChatMessage("user", "回复两个字: 正常")),
                        top.xjunz.tasker.task.applet.option.registry.LlmConfigStore.load()
                    )
                }
            }
            binding.btnTest.isEnabled = true
            binding.tvTestResult.text = result.fold(
                onSuccess = { R.string.format_llm_test_ok.format(it.take(200)) },
                onFailure = { R.string.format_llm_test_fail.format(it.message ?: it.javaClass.simpleName) }
            )
        }
    }
}
