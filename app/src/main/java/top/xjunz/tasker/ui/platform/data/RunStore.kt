/*
 * Copyright (c) 2026 AutoTask platform.
 *
 * Durable run history. TaskSnapshot is intentionally memory-only (max 10 per
 * task); this store appends finished runs to JSONL so Logs/Run pages survive
 * process death and can be exported for diagnosis.
 */

package top.xjunz.tasker.ui.platform.data

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import top.xjunz.tasker.app
import top.xjunz.tasker.core.AppConfig
import top.xjunz.tasker.core.logging.AppLogger
import top.xjunz.tasker.core.logging.LogSanitizer
import top.xjunz.tasker.engine.task.TaskRunHooks
import top.xjunz.tasker.engine.task.TaskSnapshot
import top.xjunz.tasker.engine.task.XTask
import java.io.File

/**
 * One line in `filesDir/runs/runs.jsonl`.
 *
 * Keep every field optional with a default: an older/newer app must be able to
 * read the file without crashing the Logs page.
 */
@Serializable
data class RunRecord(
    val id: String,
    val taskId: String = "",
    val taskTitle: String = "",
    val startedAt: Long = 0,
    val endedAt: Long = 0,
    val successful: Boolean = false,
    val running: Boolean = false,
    val durationMs: Long? = null,
    val log: String? = null,
    val completedSteps: Int = 0,
    val totalSteps: Int = 0,
    val currentStep: String? = null,
)

@OptIn(ExperimentalSerializationApi::class)
object RunStore {

    private const val DIR = "runs"
    private const val FILE = "runs.jsonl"
    private const val MAX_LOG_CHARS = 32_000
    private const val TRIM_BYTES = 2L * 1024 * 1024

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    @Volatile
    private var installed = false

    fun defaultFile(): File = File(app.filesDir, "$DIR/$FILE")

    /** Wire the engine completion hook once. Safe to call from App.onCreate. */
    fun install() {
        if (installed) return
        installed = true
        TaskRunHooks.onRunFinished = { task, snapshot ->
            record(task, snapshot)
        }
    }

    fun record(task: XTask, snapshot: TaskSnapshot) {
        runCatching {
            val item = RunRepository().projectSnapshot(task, snapshot)
            append(defaultFile(), item)
            pruneIfNeeded(defaultFile())
        }.onFailure {
            // Do not recurse through the same logger if the file itself failed.
            AppLogger.e("RunStore", "record failed: ${it.message}")
        }
    }

    /**
     * Read newest-first, applying retention. Bad/partial JSONL lines are skipped
     * instead of failing the whole page.
     */
    fun load(
        file: File? = null,
        now: Long = System.currentTimeMillis(),
        retentionDays: Int = AppConfig.Diagnostics.LOG_RETENTION_DAYS,
        maxEntries: Int = AppConfig.Diagnostics.LOG_MAX_ENTRIES,
    ): List<RunItem> {
        val target = file ?: runCatching { defaultFile() }.getOrNull() ?: return emptyList()
        if (!target.exists()) return emptyList()
        val cutoff = now - retentionDays.coerceAtLeast(1) * 86_400_000L
        return runCatching {
            target.useLines { lines ->
                lines.mapNotNull { line ->
                    if (line.isBlank()) return@mapNotNull null
                    runCatching { json.decodeFromString<RunRecord>(line) }
                        .getOrNull()
                        ?.toItem()
                        ?.takeIf { it.startedAt >= cutoff }
                }.toList()
            }
        }.getOrElse {
            AppLogger.e("RunStore", "load failed: ${it.message}")
            emptyList()
        }.sortedByDescending { it.startedAt }
            .take(maxEntries.coerceAtLeast(1))
    }

    fun append(file: File, item: RunItem) {
        val parent = file.parentFile
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            error("cannot create ${parent.path}")
        }
        val record = item.toRecord()
        file.appendText(json.encodeToString(record) + "\n", Charsets.UTF_8)
    }

    /**
     * Keep the file bounded. Called after append; only rewrites when the file is
     * already over the soft limit, so normal runs are one append.
     */
    fun pruneIfNeeded(
        file: File,
        now: Long = System.currentTimeMillis(),
        retentionDays: Int = AppConfig.Diagnostics.LOG_RETENTION_DAYS,
        maxEntries: Int = AppConfig.Diagnostics.LOG_MAX_ENTRIES,
    ) {
        if (!file.exists() || file.length() < TRIM_BYTES) return
        val kept = load(file, now, retentionDays, maxEntries)
        val tmp = File(file.parentFile, "${file.name}.tmp")
        runCatching {
            tmp.bufferedWriter(Charsets.UTF_8).use { writer ->
                kept.asReversed().forEach { writer.append(json.encodeToString(it.toRecord())).append('\n') }
            }
            if (!tmp.renameTo(file)) {
                file.delete()
                if (!tmp.renameTo(file)) error("rename failed")
            }
        }.onFailure {
            tmp.delete()
            AppLogger.e("RunStore", "prune failed: ${it.message}")
        }
    }

    fun clearForTest(file: File) {
        file.delete()
    }

    private fun RunItem.toRecord() = RunRecord(
        id = id,
        taskId = taskId,
        taskTitle = taskTitle,
        startedAt = startedAt,
        endedAt = endedAt,
        successful = successful,
        running = running,
        durationMs = durationMs,
        log = log?.let(LogSanitizer::redact)?.take(MAX_LOG_CHARS),
        completedSteps = completedSteps,
        totalSteps = totalSteps,
        currentStep = currentStep,
    )

    private fun RunRecord.toItem() = RunItem(
        id = id,
        taskId = taskId,
        taskTitle = taskTitle,
        startedAt = startedAt,
        endedAt = endedAt,
        successful = successful,
        running = running,
        durationMs = durationMs,
        log = log,
        completedSteps = completedSteps,
        totalSteps = totalSteps,
        currentStep = currentStep,
    )
}
