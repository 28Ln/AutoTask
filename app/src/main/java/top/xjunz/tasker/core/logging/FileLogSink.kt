/*
 * Copyright (c) 2026 AutoTask platform.
 *
 * File sink for AppLogger. Logcat remains the primary stream; this sink makes
 * the same lines survive process death and be exportable in diagnostics.
 */

package top.xjunz.tasker.core.logging

import android.content.Context
import android.util.Log
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.core.AppConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FileLogSink {

    private const val DIR = "logs"
    private const val PREFIX = "autotask-"
    private const val MAX_FILE_BYTES = 512L * 1024

    private val lock = Any()
    private val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val stampFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    @Volatile
    private var dir: File? = null

    @Volatile
    private var lastPruneDay: String? = null

    fun init(context: Context) {
        synchronized(lock) {
            dir = File(context.filesDir, DIR).apply { mkdirs() }
            lastPruneDay = null
            pruneLocked()
        }
    }

    fun write(priority: Int, tag: String, message: String) {
        val root = dir ?: return
        val safe = LogSanitizer.redact(message)
        synchronized(lock) {
            runCatching {
                val day = dayFormat.format(Date())
                if (day != lastPruneDay) {
                    lastPruneDay = day
                    pruneLocked()
                }
                val file = File(root, "$PREFIX$day.log")
                val line = "${stampFormat.format(Date())} ${level(priority)}/$tag: $safe\n"
                file.appendText(line, Charsets.UTF_8)
                if (file.length() > MAX_FILE_BYTES) {
                    trimLocked(file, AppConfig.Diagnostics.LOG_MAX_ENTRIES)
                }
            }
        }
    }

    fun logFiles(): List<File> {
        val root = dir ?: return emptyList()
        return root.listFiles { f -> f.isFile && f.name.startsWith(PREFIX) }
            ?.sortedByDescending { it.name }
            ?: emptyList()
    }

    fun pruneNow() {
        synchronized(lock) { pruneLocked() }
    }

    private fun pruneLocked() {
        val root = dir ?: return
        val keepDays = runCatching { Preferences.logRetentionDays }
            .getOrDefault(AppConfig.Diagnostics.LOG_RETENTION_DAYS)
            .coerceAtLeast(1)
        val cutoff = System.currentTimeMillis() - keepDays * 86_400_000L
        root.listFiles { f -> f.isFile && f.name.startsWith(PREFIX) }?.forEach { file ->
            if (file.lastModified() < cutoff) file.delete()
        }
        val today = File(root, "$PREFIX${dayFormat.format(Date())}.log")
        if (today.exists() && today.length() > MAX_FILE_BYTES) {
            trimLocked(today, AppConfig.Diagnostics.LOG_MAX_ENTRIES)
        }
    }

    private fun trimLocked(file: File, maxEntries: Int) {
        val lines = runCatching { file.readLines(Charsets.UTF_8) }.getOrNull() ?: return
        if (lines.size <= maxEntries) return
        val kept = lines.takeLast(maxEntries.coerceAtLeast(1))
        val tmp = File(file.parentFile, "${file.name}.tmp")
        runCatching {
            tmp.writeText(kept.joinToString("\n", postfix = "\n"), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.delete()
                if (!tmp.renameTo(file)) error("rename failed")
            }
        }.onFailure {
            tmp.delete()
            Log.w(AppConfig.Diagnostics.TAG, "trim log failed: ${it.message}")
        }
    }

    private fun level(priority: Int): String = when (priority) {
        Log.VERBOSE -> "V"
        Log.DEBUG -> "D"
        Log.INFO -> "I"
        Log.WARN -> "W"
        Log.ERROR -> "E"
        else -> "?"
    }
}
