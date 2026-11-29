/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.task.import

import kotlinx.serialization.json.Json
import top.xjunz.tasker.engine.dto.AppletChecksum.calculateChecksum
import top.xjunz.tasker.engine.dto.XTaskDTO
import top.xjunz.tasker.engine.dto.toDTO
import top.xjunz.tasker.engine.task.XTask
import top.xjunz.tasker.task.applet.option.AppletOptionFactory
import top.xjunz.tasker.task.runtime.LocalTaskManager
import top.xjunz.tasker.task.storage.TaskStorage
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * 导入冲突处理策略。默认 [KEEP_BOTH]：导入的同名任务不覆盖本地任务，
 * 保证「导入不会悄悄替换用户已有任务」。
 */
enum class ImportConflict {
    KEEP_BOTH,
    OVERWRITE,
    SKIP
}

data class ImportOutcome(
    val added: List<String>,
    val overwritten: List<String>,
    val skipped: List<String>,
    val rejected: Int
) {
    val importedCount: Int get() = added.size + overwritten.size
    val total: Int get() = added.size + overwritten.size + skipped.size
    val empty: Boolean get() = total == 0 && rejected == 0
}

data class ImportPlan(
    val add: List<String>,
    val overwrite: List<String>,
    val skip: List<String>
)

/**
 * 模板/任务导入器：解析 `TaskCommandController` 已解析的 [XTask] 列表，
 * 按 [ImportConflict] 处理同名冲突，再落盘。
 *
 * 隔离原则：只处理 XTask 对象，不改 `.xtsk` schema、不改 [TaskStorage] 存储格式、
 * 不调用引擎语义；[plan] 是纯函数，可在 JVM 单测覆盖。
 */
object TaskImporter {

    /**
     * 纯规划：按冲突策略把导入标题分为 新增 / 覆盖 / 跳过。可单测。
     */
    fun plan(
        localTitles: Set<String>,
        incomingTitles: List<String>,
        conflict: ImportConflict
    ): ImportPlan {
        val add = mutableListOf<String>()
        val overwrite = mutableListOf<String>()
        val skip = mutableListOf<String>()
        val seen = HashSet<String>()
        incomingTitles.forEach { title ->
            if (!seen.add(title)) return@forEach
            if (title in localTitles) {
                when (conflict) {
                    ImportConflict.KEEP_BOTH -> add.add(title)
                    ImportConflict.OVERWRITE -> overwrite.add(title)
                    ImportConflict.SKIP -> skip.add(title)
                }
            } else {
                add.add(title)
            }
        }
        return ImportPlan(add, overwrite, skip)
    }

    /**
     * 解析单个 `.xtsk` / `.xtsks` 流（SAF 输入流不可 seek，先读成字节再分别按
     * 单 JSON 或 ZIP 解析）。返回通过 checksum 的任务与拒绝数。
     */
    fun parseStream(input: InputStream): Pair<List<XTask>, Int> {
        val bytes = input.use { it.readBytes() }
        val tasks = arrayListOf<XTask>()
        var rejected = 0
        val json = Json { ignoreUnknownKeys = true }
        val single = runCatching {
            json.decodeFromString(XTaskDTO.serializer(), bytes.toString(Charsets.UTF_8))
        }.getOrNull()
        if (single != null) {
            if (single.verifyChecksum()) tasks.add(single.toXTask(AppletOptionFactory, true))
            else rejected++
            return tasks to rejected
        }
        runCatching {
            ZipInputStream(bytes.inputStream()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val text = zip.readBytes().toString(Charsets.UTF_8)
                    val dto = runCatching { json.decodeFromString(XTaskDTO.serializer(), text) }
                        .getOrNull()
                    if (dto == null) continue
                    if (dto.verifyChecksum()) tasks.add(dto.toXTask(AppletOptionFactory, true))
                    else rejected++
                }
            }
        }.onFailure { rejected += 1 }
        return tasks to rejected
    }

    /** 把 [tasks] 按策略写入存储；返回结果用于 UI 汇总。 */
    suspend fun apply(tasks: List<XTask>, conflict: ImportConflict): ImportOutcome {
        val added = mutableListOf<String>()
        val overwritten = mutableListOf<String>()
        val skipped = mutableListOf<String>()
        val byTitle = TaskStorage.getAllTasks().associateBy { it.title }.toMutableMap()
        for (task in tasks) {
            val existing = byTitle[task.title]
            if (existing == null) {
                TaskStorage.persistTask(task)
                TaskStorage.addTask(task)
                byTitle[task.title] = task
                added.add(task.title)
                continue
            }
            when (conflict) {
                ImportConflict.SKIP -> skipped.add(task.title)
                ImportConflict.OVERWRITE -> {
                    runCatching {
                        TaskStorage.removeTask(existing)
                        LocalTaskManager.removeTask(existing)
                    }
                    TaskStorage.persistTask(task)
                    TaskStorage.addTask(task)
                    byTitle[task.title] = task
                    overwritten.add(task.title)
                }
                ImportConflict.KEEP_BOTH -> {
                    val copy = task.duplicateWithTitle(uniqueImportTitle(task.title, byTitle.keys))
                    TaskStorage.persistTask(copy)
                    TaskStorage.addTask(copy)
                    byTitle[copy.title] = copy
                    added.add(copy.title)
                }
            }
        }
        return ImportOutcome(added, overwritten, skipped, rejected = 0).also { lastImport = it }
    }

    /** 生成不撞名的「（导入）」后缀标题。 */
    fun uniqueImportTitle(base: String, existing: Set<String>): String {
        val suffix = "（导入）"
        var candidate = base + suffix
        var i = 2
        while (candidate in existing) {
            candidate = "$base$suffix$i"
            i++
        }
        return candidate
    }

    /** 最近一次批量导入的结果，供模板页「最近导入」展示；仅内存，重启即清。 */
    @Volatile
    var lastImport: ImportOutcome? = null
        private set

    /**
     * 复制任务并改标题；标题参与 checksum，必须按新标题重算后再落盘，
     * 否则加载时 `verifyChecksum()` 会失败、文件被重命名为 `.brk`。
     */
    fun XTask.duplicateWithTitle(newTitle: String): XTask {
        val dto = toDTO()
        dto.metadata.title = newTitle
        dto.metadata.checksum = dto.calculateChecksum()
        return dto.toXTask(AppletOptionFactory, false)
    }
}