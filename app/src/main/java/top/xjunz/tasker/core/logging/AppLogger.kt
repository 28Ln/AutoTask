/*
 * Copyright (c) 2026 AutoTask platform.
 *
 * Thin logger facade over the existing shared-library logcat API.
 * New code should use AppLogger; legacy logcat calls stay compatible.
 */

package top.xjunz.tasker.core.logging

import android.util.Log
import top.xjunz.shared.trace.logcat
import top.xjunz.shared.trace.logcatStackTrace

object AppLogger {

    fun d(tag: String, message: Any?) = logcat(message, Log.DEBUG, tag)

    fun i(tag: String, message: Any?) = logcat(message, Log.INFO, tag)

    fun w(tag: String, message: Any?) = logcat(message, Log.WARN, tag)

    fun e(tag: String, message: Any?, error: Throwable? = null) {
        logcat(if (error == null) message else "$message: ${error.message}", Log.ERROR, tag)
        error?.logcatStackTrace()
    }

    /**
     * Scoped logger for one task/run/signal. Keep ids in the message so logcat
     * can be filtered without a second logging backend.
     */
    fun scoped(tag: String, traceId: String): ScopedLogger = ScopedLogger(tag, traceId)

    class ScopedLogger internal constructor(
        private val tag: String,
        private val traceId: String,
    ) {
        fun i(message: Any?) = AppLogger.i(tag, "[$traceId] $message")
        fun w(message: Any?) = AppLogger.w(tag, "[$traceId] $message")
        fun e(message: Any?, error: Throwable? = null) =
            AppLogger.e(tag, "[$traceId] $message", error)
    }
}
