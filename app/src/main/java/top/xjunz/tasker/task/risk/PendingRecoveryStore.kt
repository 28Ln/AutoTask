/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.task.risk

import org.json.JSONArray
import org.json.JSONObject
import top.xjunz.tasker.app

/**
 * D25：待确认队列的轻量持久化。
 *
 * XTask 含运行时闭包，不能直接序列化；这里只存恢复所需的最小字段：
 * group / signal / taskId / queuedAt / 最近信号 JSON。应用重启后按 taskId
 * 找当前已启用的任务重建挂起项；找不到的任务写入审计，不静默吞掉。
 */
object PendingRecoveryStore {

    private const val PREFS = "risk_pending"
    private const val KEY = "pending"

    data class Snapshot(
        val group: String,
        val signal: String,
        val taskId: String,
        val queuedAt: Long,
        val payload: String?,
    )

    @Synchronized
    fun save(entries: List<Snapshot>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("group", e.group)
                    put("signal", e.signal)
                    put("taskId", e.taskId)
                    put("queuedAt", e.queuedAt)
                    put("payload", e.payload ?: "")
                }
            )
        }
        app.getSharedPreferences(PREFS, 0).edit().putString(KEY, arr.toString()).apply()
    }

    @Synchronized
    fun load(): List<Snapshot> {
        val raw = app.getSharedPreferences(PREFS, 0).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val taskId = o.optString("taskId").orEmpty()
                    if (taskId.isBlank()) continue
                    add(
                        Snapshot(
                            group = o.optString("group").orEmpty(),
                            signal = o.optString("signal").orEmpty(),
                            taskId = taskId,
                            queuedAt = o.optLong("queuedAt", 0L),
                            payload = o.optString("payload").takeIf { it.isNotBlank() },
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun clear() {
        app.getSharedPreferences(PREFS, 0).edit().remove(KEY).apply()
    }
}
