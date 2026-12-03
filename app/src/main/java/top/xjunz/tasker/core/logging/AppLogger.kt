/*
 * Copyright (c) 2026 AutoTask platform.
 *
 * Thin logger facade over the existing shared-library logcat API.
 * New code should use AppLogger; legacy logcat calls stay compatible.
 *
 * Every line also goes to FileLogSink so crash/diagnostics can trace what
 * happened before the process died. Both destinations receive redacted text.
 */

package top.xjunz.tasker.core.logging

import android.util.Log
import top.xjunz.shared.trace.logcat

object AppLogger {

    fun d(tag: String, message: Any?) = emit(Log.DEBUG, tag, message)

    fun i(tag: String, message: Any?) = emit(Log.INFO, tag, message)

    fun w(tag: String, message: Any?) = emit(Log.WARN, tag, message)

    fun e(tag: String, message: Any?, error: Throwable? = null) {
        emit(Log.ERROR, tag, if (error == null) message else "$message: ${error.message}")
        if (error != null) {
            val trace = LogSanitizer.redact(error.stackTraceToString())
            Log.e(tag, trace)
            FileLogSink.write(Log.ERROR, tag, trace)
        }
    }

    /**
     * Scoped logger for one task/run/signal. Keep ids in the message so logcat
     * can be filtered without a second logging backend.
     */
    fun scoped(tag: String, traceId: String): ScopedLogger = ScopedLogger(tag, traceId)

    private fun emit(priority: Int, tag: String, message: Any?) {
        val text = LogSanitizer.redact(message?.toString() ?: "null")
        logcat(text, priority, tag)
        FileLogSink.write(priority, tag, text)
    }

    class ScopedLogger internal constructor(
        private val tag: String,
        private val traceId: String,
    ) {
        fun d(message: Any?) = AppLogger.d(tag, "[$traceId] $message")
        fun i(message: Any?) = AppLogger.i(tag, "[$traceId] $message")
        fun w(message: Any?) = AppLogger.w(tag, "[$traceId] $message")
        fun e(message: Any?, error: Throwable? = null) =
            AppLogger.e(tag, "[$traceId] $message", error)
    }
}
