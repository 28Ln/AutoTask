/*
 * Copyright (c) 2026. Fusion project - safety policy for LLM-driven actions.
 * Rules translated from astrbot_plugin_excalibur plugin/safety/policy.py (GPL-3.0, personal use).
 */

package top.xjunz.tasker.task.llm

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * LLM 动作安全闸门：
 * 1. 敏感界面双重判定（前台包名 ∈ 敏感集合 OR 界面文本命中关键词）
 * 2. 敏感界面默认"拦写不拦看"
 * 3. 滑动窗口限流（默认 60s / 20 次）
 * 4. JSONL 审计日志（>5MB 轮转）
 *
 * @author fusion 2026/11/1
 */
object SafetyPolicy {

    /** 截图/读屏即外传画面，故金融/认证类包全禁 */
    private val SENSITIVE_PACKAGES = setOf(
        "com.tencent.mm",                            // 微信
        "com.tencent.mobileqq",                      // QQ
        "com.eg.android.AlipayGphone",               // 支付宝
        "com.icbc",                                  // 工商银行
        "com.chinamworld.main",                      // 建设银行
        "com.cmbchina.ccd.pluto.cmbActivity",        // 招商银行
        "com.android.settings",                      // 系统设置
        "com.google.android.apps.authenticator2",    // Google 验证器
        "com.microsoft.authenticator",               // Microsoft 验证器
        "com.bitwarden.authenticator",               // Bitwarden
        // 审计 P1-4：币安主包。交易页含余额/持仓/订单/API 密钥，
        // 截图外传给任意 base URL 等于泄露全部账户状态。
        "com.binance.dev",
        // 币安的其他发行渠道包名，一并屏蔽
        "com.binance.dev.debug",
        "com.binance.us",
        "com.binance.p2p",
    )

    /**
     * D10：仅靠包名白名单永远落后于业务（OKX/Bybit/IBKR/银行/券商）。
     * 这里用包名段匹配覆盖主要交易/银行/支付类 App；未知包名再靠界面文本兜底。
     * 注意只匹配完整包名段，避免 `com.example.notbank` 这类误伤。
     */
    private val FINANCIAL_PACKAGE_PATTERNS = listOf(
        Regex("(^|\\.)(binance|okx|bybit|coinbase|kraken|kucoin|bitget|mexc|huobi|htx|gate|bitfinex)(\\.|$)"),
        Regex("(^|\\.)(ibkr|interactivebrokers|robinhood|schwab|fidelity|tdameritrade|webull)(\\.|$)"),
        Regex("(^|\\.)(icbc|ccb|boc|cmb|abchina|bank|banking|paypal|alipay|wechat|tencent\\.mm)(\\.|$)"),
    )

    /** 界面全文关键词（lowercase 匹配）；覆盖交易/账户/支付/密钥类信息。 */
    private val SENSITIVE_KEYWORDS = listOf(
        "支付密码", "请输入密码", "验证码", "银行卡号", "余额", "持仓", "订单", "下单",
        "买入", "卖出", "转账", "提现", "充值", "助记词", "私钥", "api key", "apikey",
        "password", "passcode", "verification code", "balance", "position", "open orders",
        "place order", "buy", "sell", "withdraw", "seed phrase", "private key", "cvv",
    )

    /** 在屏幕留痕迹的动作视为写操作 */
    private val WRITE_ACTIONS = setOf(
        "tap", "long_press", "swipe", "text", "key", "open_app", "find_tap", "install_apk"
    )

    private const val RATE_WINDOW_MS = 60_000L
    private const val RATE_LIMIT = 20
    private const val AUDIT_MAX_BYTES = 5L * 1024 * 1024

    @Serializable
    data class AuditEntry(
        val ts: Long,
        val kind: String,
        val pkg: String? = null,
        val action: String? = null,
        val reason: String? = null,
    )

    private val json = Json { encodeDefaults = false }
    private val rateBuckets = HashMap<String, ArrayDeque<Long>>()
    private lateinit var auditFile: File
    private var allowSensitiveWrite = false

    fun init(context: Context, allowSensitiveWrite: Boolean = false) {
        this.allowSensitiveWrite = allowSensitiveWrite
        auditFile = File(context.filesDir, "audit.jsonl")
    }

    /** 敏感界面判定：包名命中或全文本关键词命中 */
    fun isSensitiveScreen(pkg: String?, allText: String?): Boolean {
        if (isSensitivePackage(pkg)) return true
        if (!allText.isNullOrBlank()) {
            val lower = allText.lowercase()
            if (SENSITIVE_KEYWORDS.any { lower.contains(it) }) return true
        }
        return false
    }

    /** D10：包名白名单 + 金融段正则，未知包名由界面关键词兜底。 */
    fun isSensitivePackage(pkg: String?): Boolean {
        if (pkg.isNullOrBlank()) return false
        val lower = pkg.lowercase()
        if (SENSITIVE_PACKAGES.any { it.equals(lower, ignoreCase = true) }) return true
        return FINANCIAL_PACKAGE_PATTERNS.any { it.containsMatchIn(lower) }
    }

    /**
     * 动作闸门。返回 null 表示放行；返回字符串为拒绝原因（应记审计并放弃该动作）。
     * @param callerKey 限流桶键（调用来源标识，如 applet id）
     */
    fun gate(callerKey: String, pkg: String?, screenText: String?, action: String): String? {
        // 1) 限流（含 LLM 决策与动作执行总频次）
        rateCheck(callerKey)?.let { return "rate_limited: $it" }
        // 2) 敏感界面写拦截
        if (isSensitiveScreen(pkg, screenText) && action.lowercase() in WRITE_ACTIONS) {
            return if (allowSensitiveWrite) null else "sensitive_write_blocked: pkg=$pkg action=$action"
        }
        return null
    }

    /** 滑动窗口限流；超限返回剩余等待秒数 */
    private fun rateCheck(key: String): String? {
        val now = System.currentTimeMillis()
        val deque = rateBuckets.getOrPut(key) { ArrayDeque() }
        while (deque.isNotEmpty() && now - deque.first() > RATE_WINDOW_MS) {
            deque.removeFirst()
        }
        if (deque.size >= RATE_LIMIT) {
            val waitSec = (RATE_WINDOW_MS - (now - deque.first())) / 1000 + 1
            return "${waitSec}s"
        }
        deque.addLast(now)
        return null
    }

    /** JSONL 审计；写失败仅告警不打断主流程 */
    fun audit(kind: String, pkg: String? = null, action: String? = null, reason: String? = null) {
        if (!::auditFile.isInitialized) return
        runCatching {
            if (auditFile.length() > AUDIT_MAX_BYTES) {
                val rotated = File(auditFile.parentFile, auditFile.name + ".1")
                rotated.delete()
                auditFile.renameTo(rotated)
            }
            val entry = AuditEntry(
                ts = System.currentTimeMillis(), kind = kind,
                pkg = pkg, action = action, reason = reason
            )
            auditFile.appendText(json.encodeToString(AuditEntry.serializer(), entry) + "\n")
        }
    }

    fun clearRateBuckets() {
        rateBuckets.clear()
    }
}
