/*
 * Copyright (c) 2026. Fusion project - LLM action executor.
 */

package top.xjunz.tasker.task.llm

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * LLM 输出的动作序列执行器。
 *
 * LLM 返回 JSON：
 * {"thought":"...","actions":[{"type":"tap","x":540,"y":960},{"type":"text","text":"你好"}]}
 *
 * 支持的动作：tap / long_press / swipe / text / back / home / open_app / find_tap
 * 每个动作执行前经过 [SafetyPolicy.gate]，被拒动作记审计并中止后续动作。
 *
 * @author fusion 2026/11/1
 */
object ActionExecutor {

    @Serializable
    data class LlmAction(
        val type: String,
        val x: Int? = null,
        val y: Int? = null,
        val x2: Int? = null,
        val y2: Int? = null,
        val text: String? = null,
        val durationMs: Long = 0,
    )

    @Serializable
    data class LlmPlan(
        val thought: String? = null,
        val actions: List<LlmAction> = emptyList(),
    )

    @Serializable
    data class ExecResult(
        val executed: Int,
        val blocked: Int,
        val failed: Int,
        val lastError: String? = null,
    )

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(output: String): LlmPlan {
        // 容忍 LLM 用 ```json 围栏包裹
        val cleaned = output.trim()
            .removePrefix("```json").removePrefix("```")
            .removeSuffix("```").trim()
        return json.decodeFromString(LlmPlan.serializer(), cleaned)
    }

    /**
     * 顺序执行动作序列。每个动作独立 try-catch：单动作失败不中止整个计划
     * （但被安全策略拒绝后中止，避免在敏感界面上继续探测）。
     *
     * @param env 动作原语的环境桥，由调用方（Applet）注入，避免本类依赖服务实例
     */
    suspend fun execute(plan: LlmPlan, env: ActionEnv): ExecResult {
        var executed = 0; var blocked = 0; var failed = 0
        var lastError: String? = null
        for (action in plan.actions) {
            val pkg = env.foregroundPackage()
            val reason = SafetyPolicy.gate(env.callerKey, pkg, env.screenTextSnapshot(), action.type)
            if (reason != null) {
                blocked++
                SafetyPolicy.audit("deny_sensitive_write", pkg, action.type, reason)
                break // 安全拒绝：立即停止，不给"绕过探测"留空间
            }
            runCatching {
                when (action.type.lowercase()) {
                    "tap" -> env.tap(checkNotNull(action.x), checkNotNull(action.y))
                    "long_press" -> env.longPress(checkNotNull(action.x), checkNotNull(action.y))
                    "swipe" -> env.swipe(
                        checkNotNull(action.x), checkNotNull(action.y),
                        checkNotNull(action.x2), checkNotNull(action.y2), action.durationMs
                    )
                    "text" -> env.inputText(checkNotNull(action.text))
                    "back" -> env.back()
                    "home" -> env.home()
                    "open_app" -> env.openApp(checkNotNull(action.text))
                    "find_tap" -> env.findAndTap(checkNotNull(action.text))
                    else -> throw IllegalArgumentException("Unknown action: ${action.type}")
                }
            }.onSuccess {
                executed++
                SafetyPolicy.audit("task", pkg, action.type)
            }.onFailure {
                failed++
                lastError = "${action.type}: ${it.message}"
                SafetyPolicy.audit("task_error", pkg, action.type, it.message)
            }
        }
        return ExecResult(executed, blocked, failed, lastError)
    }

    /** 动作原语环境。实现方将 LLM 意图映射到 coroutine-ui-automator / AssistsCore API。 */
    interface ActionEnv {
        val callerKey: String

        /** 当前前台包名（IME 排除后的最优窗口） */
        fun foregroundPackage(): String?

        /** 界面文本快照（供敏感关键词判定），可为 null */
        fun screenTextSnapshot(): String?

        suspend fun tap(x: Int, y: Int)
        suspend fun longPress(x: Int, y: Int)
        suspend fun swipe(x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Long)
        suspend fun inputText(text: String)
        suspend fun back()
        suspend fun home()
        suspend fun openApp(nameOrPkg: String)
        suspend fun findAndTap(text: String)
    }
}
