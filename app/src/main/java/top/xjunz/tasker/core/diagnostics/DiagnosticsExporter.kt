/*
 * Copyright (c) 2026 AutoTask platform.
 *
 * One-tap diagnostics bundle: metadata, redacted logs, durable runs and crash
 * reports. No API key / signal token / raw preference dump is included.
 */

package top.xjunz.tasker.core.diagnostics

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import org.json.JSONObject
import top.xjunz.tasker.BuildConfig
import top.xjunz.tasker.Preferences
import top.xjunz.tasker.core.AppConfig
import top.xjunz.tasker.core.logging.FileLogSink
import top.xjunz.tasker.core.logging.LogSanitizer
import top.xjunz.tasker.ui.platform.data.RunStore
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object DiagnosticsExporter {

    private val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)

    fun defaultName(): String = "autotask-diagnostics-${stamp.format(Date())}.zip"

    /**
     * Build the zip in cache and copy it to the SAF uri. The temporary zip is
     * always deleted; the caller only sees the SAF document.
     */
    fun export(context: Context, resolver: ContentResolver, uri: Uri) {
        val zip = createZip(context)
        try {
            val out = resolver.openOutputStream(uri) ?: error("cannot open output stream")
            out.use { target ->
                zip.inputStream().use { source -> source.copyTo(target) }
            }
        } finally {
            zip.delete()
        }
    }

    fun createZip(context: Context, now: Long = System.currentTimeMillis()): File {
        val dir = File(context.cacheDir, "diagnostics").apply { mkdirs() }
        val zip = File(dir, defaultName())
        ZipOutputStream(FileOutputStream(zip).buffered()).use { zos ->
            addText(zos, now, "README.txt", readme())
            addText(zos, now, "meta.json", meta(context, now).toString(2))
            addText(zos, now, "config/settings.json", settings().toString(2))

            FileLogSink.logFiles().forEach { file ->
                addTextFile(zos, now, "logs/${file.name}", file)
            }
            val runs = RunStore.defaultFile()
            if (runs.exists()) addTextFile(zos, now, "runs/runs.jsonl", runs)

            val crashDir = File(context.filesDir, "crash")
            crashDir.listFiles { f -> f.isFile && f.name.endsWith(".txt") }
                ?.sortedByDescending { it.name }
                ?.take(20)
                ?.forEach { file ->
                    addTextFile(zos, now, "crashes/${file.name}", file)
                }
        }
        return zip
    }

    private fun meta(context: Context, now: Long): JSONObject {
        val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
        return JSONObject()
            .put("generatedAt", iso(now))
            .put("package", context.packageName)
            .put("versionName", pkg.versionName ?: BuildConfig.VERSION_NAME)
            .put("versionCode", PackageInfoCompat.getLongVersionCode(pkg))
            .put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
            .put("android", "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            .put("abis", Build.SUPPORTED_ABIS.joinToString(","))
            .put("uiPlatformV2", Preferences.uiPlatformV2)
            .put("signalEnabled", Preferences.signalEnabled)
            .put("standbyServiceEnabled", Preferences.standbyServiceEnabled)
            .put("llmConfigured", Preferences.llmApiKey.isNotBlank())
            .put("logRetentionDays", Preferences.logRetentionDays)
            .put("snapshotRetentionDays", Preferences.snapshotRetentionDays)
            .put("runCount", RunStore.load().size)
            .put("logFileCount", FileLogSink.logFiles().size)
            .put("redaction", "LogSanitizer v1 (bearer/api_key/token/secret/sk-*)")
    }

    private fun settings(): JSONObject = JSONObject()
        .put("nightMode", Preferences.nightMode)
        .put("uiDensityCompact", Preferences.uiDensityCompact)
        .put("uiMotionEnabled", Preferences.uiMotionEnabled)
        .put("uiPlatformV2", Preferences.uiPlatformV2)
        .put("logRetentionDays", Preferences.logRetentionDays)
        .put("snapshotRetentionDays", Preferences.snapshotRetentionDays)
        .put("standbyServiceEnabled", Preferences.standbyServiceEnabled)
        .put("signalEnabled", Preferences.signalEnabled)
        .put("signalPort", Preferences.signalPort)
        .put("llmBaseUrl", Preferences.llmBaseUrl)
        .put("llmModel", Preferences.llmModel)
        .put("llmApiKey", if (Preferences.llmApiKey.isBlank()) "" else "***")
        .put("signalToken", if (Preferences.signalToken.isBlank()) "" else "***")

    private fun readme(): String = """
        AutoTask diagnostics bundle
        ===========================
        meta.json            app/device/version/flags and counts
        config/settings.json non-secret settings (keys are masked)
        logs/*.log           redacted AppLogger file sink
        runs/runs.jsonl      durable run history (redacted)
        crashes/*.txt        redacted crash reports (max 20)
        Nothing here contains a full API key, signal token or password.
        Review before sharing outside your team.
    """.trimIndent()

    private fun addText(zos: ZipOutputStream, now: Long, name: String, text: String) {
        putEntry(zos, now, name, LogSanitizer.redact(text).toByteArray(Charsets.UTF_8))
    }

    private fun addTextFile(zos: ZipOutputStream, now: Long, name: String, file: File) {
        runCatching { file.readText(Charsets.UTF_8) }
            .onSuccess { addText(zos, now, name, it) }
            .onFailure { addText(zos, now, "$name.error.txt", "cannot read: ${it.message}") }
    }

    private fun putEntry(zos: ZipOutputStream, now: Long, name: String, bytes: ByteArray) {
        zos.putNextEntry(ZipEntry(name).apply { time = now })
        zos.write(bytes)
        zos.closeEntry()
    }

    private fun iso(now: Long): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(Date(now))
}
