/*
 * Copyright (c) 2026 AutoTask platform.
 *
 * Redaction shared by file logs, run records and diagnostics exports.
 * Keep this dependency-free so it can be unit-tested on the JVM.
 */

package top.xjunz.tasker.core.logging

object LogSanitizer {

    private val bearer = Regex("(?i)(bearer\\s+)[A-Za-z0-9._~+/=-]+")
    private val keyValue = Regex(
        "(?i)((?:api[_-]?key|access[_-]?token|refresh[_-]?token|token|password|secret|authorization)\\s*[:=]\\s*)[^\\s,;]+"
    )
    private val skLike = Regex("(?i)\\bsk-[A-Za-z0-9_-]{12,}")
    private val signalToken = Regex("(?i)(signal[_-]?token\\s*[:=]\\s*)[^\\s,;]+")

    fun redact(message: String): String {
        var out = message
        out = bearer.replace(out, "$1***")
        out = keyValue.replace(out, "$1***")
        out = signalToken.replace(out, "$1***")
        out = skLike.replace(out, "sk-***")
        return out
    }
}
