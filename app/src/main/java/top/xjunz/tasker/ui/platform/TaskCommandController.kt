/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import top.xjunz.shared.trace.logcat
import top.xjunz.shared.trace.logcatStackTrace
import top.xjunz.tasker.app
import top.xjunz.tasker.engine.dto.XTaskDTO
import top.xjunz.tasker.engine.task.XTask
import top.xjunz.tasker.ktx.compress
import top.xjunz.tasker.task.applet.option.AppletOptionFactory
import top.xjunz.tasker.task.runtime.LocalTaskManager
import top.xjunz.tasker.task.runtime.LocalTaskManager.isEnabled
import top.xjunz.tasker.task.storage.TaskStorage
import top.xjunz.tasker.task.storage.TaskStorage.fileOnStorage
import top.xjunz.tasker.task.storage.TaskStorage.getFileName
import java.io.File
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class TaskImportResult(
    val tasks: List<XTask>,
    val rejected: Int
)

data class TaskAddResult(
    val succeeded: List<XTask>,
    val duplicated: List<XTask>
)

enum class TaskRunMode {
    TOGGLE_RESIDENT,
    ONESHOT_ASSISTANT,
    UNSUPPORTED
}

/**
 * 新旧壳共用的任务命令层。
 *
 * 这里只搬业务动作：解析/导入、导出、分享文件准备、启停、删除。
 * UI（ActivityResult、对话框、toast）留在各自壳里，不复制两份业务逻辑。
 */
object TaskCommandController {

    private const val MAX_IMPORT_DEPTH = 3
    private const val MAX_IMPORT_FILES = 200

    @OptIn(ExperimentalSerializationApi::class)
    fun parseTaskUris(
        resolver: ContentResolver,
        uris: Collection<Uri>
    ): TaskImportResult {
        val tasks = arrayListOf<XTask>()
        var rejected = 0
        for (uri in uris) {
            try {
                runCatching {
                    resolver.openInputStream(uri)?.use {
                        val dto = Json.decodeFromStream<XTaskDTO>(it)
                        if (dto.verifyChecksum()) {
                            tasks.add(dto.toXTask(AppletOptionFactory, true))
                        } else {
                            rejected++
                            logcat("import rejected: checksum mismatch for $uri")
                        }
                    }
                }.onFailure {
                    resolver.openInputStream(uri)?.use { input ->
                        ZipInputStream(input).use { zip ->
                            var entry = zip.nextEntry
                            while (entry != null) {
                                val dto = Json.decodeFromStream<XTaskDTO>(zip)
                                if (dto.verifyChecksum()) {
                                    tasks.add(dto.toXTask(AppletOptionFactory, true))
                                } else {
                                    rejected++
                                    logcat("import rejected: checksum mismatch in ${entry.name}")
                                }
                                entry = zip.nextEntry
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                t.logcatStackTrace()
            }
        }
        return TaskImportResult(tasks, rejected)
    }

    /**
     * 扫描 SAF 目录，下探到最多 [MAX_IMPORT_DEPTH] 层，单次最多 [MAX_IMPORT_FILES] 个任务文件。
     */
    fun collectTaskUris(resolver: ContentResolver, treeUri: Uri): List<Uri> {
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
        val out = arrayListOf<Uri>()
        collectTaskFiles(resolver, treeUri, rootUri, out, 0)
        if (out.size >= MAX_IMPORT_FILES) {
            logcat("import: reached file cap $MAX_IMPORT_FILES, some tasks may be skipped")
        }
        return out
    }

    private fun collectTaskFiles(
        resolver: ContentResolver,
        treeUri: Uri,
        dirUri: Uri,
        out: MutableList<Uri>,
        depth: Int
    ) {
        if (depth > MAX_IMPORT_DEPTH || out.size >= MAX_IMPORT_FILES) return
        val children = resolver.query(
            dirUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            ),
            null, null, null
        ) ?: return
        val subDirs = arrayListOf<Uri>()
        children.use { cursor ->
            while (cursor.moveToNext()) {
                if (out.size >= MAX_IMPORT_FILES) break
                val docId = cursor.getString(0) ?: continue
                val mime = cursor.getString(1)
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    subDirs.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, docId))
                    continue
                }
                val fileName = docId.substringAfterLast('/')
                if (fileName.endsWith(TaskStorage.X_TASK_FILE_SUFFIX, true)
                    || fileName.endsWith(TaskStorage.X_TASK_FILE_ARCHIVE_SUFFIX, true)
                ) {
                    out.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, docId))
                }
            }
        }
        subDirs.forEach { collectTaskFiles(resolver, treeUri, it, out, depth + 1) }
    }

    /**
     * 把已解析任务写入 TaskStorage；重复项不覆盖，返回给 UI 汇总提示。
     */
    suspend fun importTasks(tasks: List<XTask>): TaskAddResult = withContext(Dispatchers.IO) {
        val duplicated = mutableListOf<XTask>()
        val succeeded = mutableListOf<XTask>()
        tasks.forEach { task ->
            if (TaskStorage.getAllTasks().contains(task)) {
                duplicated.add(task)
            } else {
                TaskStorage.persistTask(task)
                TaskStorage.addTask(task)
                succeeded.add(task)
            }
        }
        TaskAddResult(succeeded, duplicated)
    }

    /**
     * 运行路由：常驻任务走启停命令，单次任务进入任务助手；壳层只负责执行路由结果。
     */
    fun resolveRunMode(task: XTask): TaskRunMode = when (task.metadata.taskType) {
        XTask.TYPE_RESIDENT -> TaskRunMode.TOGGLE_RESIDENT
        XTask.TYPE_ONESHOT -> TaskRunMode.ONESHOT_ASSISTANT
        else -> TaskRunMode.UNSUPPORTED
    }

    /**
     * 旧壳的“运行/启停”动作：常驻任务切换启用状态，单次任务由调用方进入任务助手。
     */
    fun toggleTask(task: XTask): Boolean {
        if (task.isEnabled) {
            LocalTaskManager.removeTask(task)
        } else {
            LocalTaskManager.enableResidentTask(task)
        }
        return TaskStorage.toggleTaskFilename(task)
    }

    fun deleteTask(task: XTask) {
        TaskStorage.removeTask(task)
        LocalTaskManager.removeTask(task)
    }

    /**
     * 分享前把任务文件复制到共享缓存；返回的 File 由壳层交给系统分享。
     */
    fun prepareShareFile(task: XTask): File {
        val origin = task.fileOnStorage
        val target = File(
            app.getSharedFileCacheDir(),
            task.title.replace('/', '\\') + TaskStorage.X_TASK_FILE_SUFFIX
        )
        origin.copyRecursively(target, true)
        return target
    }

    /**
     * 导出全部任务为 .xtsks zip；SAF 目标由壳层选择。
     */
    suspend fun exportArchive(resolver: ContentResolver, uri: Uri) {
        withContext(Dispatchers.IO) {
            resolver.openOutputStream(uri)?.use { output ->
                ZipOutputStream(output).use { zip ->
                    TaskStorage.getAllTasks().forEach { task ->
                        zip.compress(task.fileOnStorage, task.getFileName(false))
                    }
                }
            }
        }
    }
}
