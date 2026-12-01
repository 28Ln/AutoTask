/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.task.llm

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * D10/D08：金融/交易包与界面关键词必须被敏感判定覆盖，
 * 普通笔记类界面不能被误判。
 */
class SafetyPolicyTest {

    @Test
    fun `major exchanges are sensitive by package`() {
        listOf(
            "com.binance.dev",
            "com.okx.app",
            "com.bybit.app",
            "com.coinbase.android",
            "com.ibkr.mobile",
            "com.icbc.mobile",
        ).forEach {
            assertTrue("应判定为敏感包: $it", SafetyPolicy.isSensitivePackage(it))
        }
    }

    @Test
    fun `unknown package with financial text is sensitive`() {
        assertTrue(
            SafetyPolicy.isSensitiveScreen(
                "com.example.notes", "可用余额 1200 USDT，持仓 2 张，立即下单"
            )
        )
        assertTrue(
            SafetyPolicy.isSensitiveScreen(
                "com.example.chat", "Please enter your password and verification code"
            )
        )
    }

    @Test
    fun `ordinary text is not sensitive`() {
        assertFalse(SafetyPolicy.isSensitiveScreen("com.example.notes", "今天下午三点开会"))
        assertFalse(SafetyPolicy.isSensitivePackage("com.example.notbank.app"))
    }
}
