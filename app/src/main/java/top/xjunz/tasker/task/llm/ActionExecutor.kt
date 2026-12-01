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

    /** D11：模型只能输出这些原语；open_app/find_tap 不再给模型默认权限。 */
    val ALLOWED_ACTIONS = setOf(
        "tap", "long_press", "swipe", "text", "back", "home"
    )

    /** 允许切换包名的动作；其它动作必须停留在决策时的前台包。 */
    private val PACKAGE_SWITCH_ACTIONS = setOf("open_app", "home")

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
        val initialPkg = env.foregroundPackage()
        for (action in plan.actions) {
            val type = action.type.lowercase()
            val pkg = env.foregroundPackage()
            val policyReason = actionPolicyReason(action, type, initialPkg, env, pkg)
            if (policyReason != null) {
                blocked++
                SafetyPolicy.audit("deny_llm_action", pkg, type, policyReason)
                break
            }
            val reason = SafetyPolicy.gate(env.callerKey, pkg, env.screenTextSnapshot(), type)
            if (reason != null) {
                blocked++
                SafetyPolicy.audit("deny_sensitive_write", pkg, type, reason)
                break // 安全拒绝：立即停止，不给"绕过探测"留空间
            }
            runCatching {
                when (type) {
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
                    else -> throw IllegalArgumentException("Unknown action: $type")
                }
            }.onSuccess {
                executed++
                SafetyPolicy.audit("task", pkg, type)
            }.onFailure {
                failed++
                lastError = "$type: ${it.message}"
                SafetyPolicy.audit("task_error", pkg, type, it.message)
            }
        }
        return ExecResult(executed, blocked, failed, lastError)
    }

    /**
     * D11 动作策略：
     * 1. 白名单之外一律拒绝；
     * 2. open_app 默认不授权，即使启用也必须是显式目标包且不在金融包名单；
     * 3. 除 home/open_app 外，动作前后前台包必须一致，防止模型把操作带到别的 App。
     */
    private fun actionPolicyReason(
        action: LlmAction,
        type: String,
        initialPkg: String?,
        env: ActionEnv,
        currentPkg: String?,
    ): String? {
        if (type !in ALLOWED_ACTIONS && type !in PACKAGE_SWITCH_ACTIONS) {
            return "action_not_allowed: $type"
        }
        if (type == "open_app") {
            val target = action.text
            if (!env.allowOpenApp) return "open_app_not_authorized"
            if (target.isNullOrBlank()) return "open_app_target_missing"
            if (env.allowedPackages.isNotEmpty() && target !in env.allowedPackages) {
                return "open_app_target_not_allowed: $target"
            }
            if (SafetyPolicy.isSensitivePackage(target)) {
                return "open_app_sensitive_target: $target"
            }
        }
        if (type !in PACKAGE_SWITCH_ACTIONS && initialPkg != null &&
            currentPkg != null && currentPkg != initialPkg
        ) {
            return "package_changed: $initialPkg -> $currentPkg"
        }
        return null
    }

    /** 动作原语环境。实现方将 LLM 意图映射到 coroutine-ui-automator / AssistsCore API。 */
    interface ActionEnv {
        val callerKey: String

        /** D11：默认不允许模型切 App；需要时由调用方显式开启并限定包。 */
        val allowOpenApp: Boolean get() = false

        /** D11：允许 open_app 的目标包；空集表示不额外限定，但仍受敏感包名单约束。 */
        val allowedPackages: Set<String> get() = emptySet()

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
