/*
 * Copyright (c) 2026 AutoTask platform.
 *
 * Small, testable error model. UI may show userMessage; logs carry code/cause.
 */

package top.xjunz.tasker.core.error

import top.xjunz.tasker.core.logging.AppLogger

enum class ErrorDomain {
    CONFIG,
    SIGNAL,
    TASK,
    LLM,
    STORAGE,
    UI,
    UNKNOWN,
}

data class AppError(
    val domain: ErrorDomain,
    val code: String,
    val userMessage: String,
    val cause: Throwable? = null,
    val recoverable: Boolean = true,
) {
    companion object {
        fun from(domain: ErrorDomain, code: String, cause: Throwable): AppError {
            val message = cause.message?.take(160) ?: cause::class.java.simpleName
            return AppError(
                domain = domain,
                code = code,
                userMessage = message,
                cause = cause,
                recoverable = true,
            )
        }
    }
}

object ErrorReporter {

    fun report(error: AppError, traceId: String? = null) {
        val tag = error.domain.name
        val prefix = traceId?.let { "[$it] " } ?: ""
        AppLogger.e(tag, "$prefix${error.code}: ${error.userMessage}", error.cause)
    }
}

inline fun <T> runAppCatching(
    domain: ErrorDomain,
    code: String,
    traceId: String? = null,
    onError: (AppError) -> Unit = {},
    block: () -> T,
): T? {
    return try {
        block()
    } catch (t: Throwable) {
        val error = AppError.from(domain, code, t)
        ErrorReporter.report(error, traceId)
        onError(error)
        null
    }
}
