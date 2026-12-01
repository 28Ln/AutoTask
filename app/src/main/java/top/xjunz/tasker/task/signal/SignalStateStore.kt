/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.task.signal

import top.xjunz.tasker.app
import top.xjunz.tasker.core.AppConfig

/**
 * D24：最近一次分组信号的持久化快照。
 *
 * 原实现只放在内存 Map，进程被杀后“最新信号参数”判定读不到任何值，
 * 恢复后的任务会拿到空参数。这里用 SharedPreferences 保存 JSON 字符串，
 * 只保存最近一条/组，容量由 [AppConfig.Signal.MAX_LAST_SIGNAL_GROUPS] 约束。
 */
object SignalStateStore {

    private const val PREFS = "signal_state"
    private const val KEY_LAST = "last_signal_by_group"
    private const val KEY_SAVED_AT = "last_signal_saved_at"

    @Synchronized
    fun load(): Map<String, String> {
        val raw = app.getSharedPreferences(PREFS, 0).getString(KEY_LAST, null) ?: return emptyMap()
        return runCatching {
            val obj = org.json.JSONObject(raw)
            buildMap {
                obj.keys().forEach { key ->
                    put(key, obj.getString(key))
                }
            }
        }.getOrDefault(emptyMap())
    }

    @Synchronized
    fun save(values: Map<String, String>) {
        val trimmed = values.entries
            .sortedByDescending { it.key }
            .take(AppConfig.Signal.MAX_LAST_SIGNAL_GROUPS)
            .associate { it.key to it.value }
        val obj = org.json.JSONObject()
        trimmed.forEach { (k, v) -> obj.put(k, v) }
        app.getSharedPreferences(PREFS, 0).edit()
            .putString(KEY_LAST, obj.toString())
            .putLong(KEY_SAVED_AT, System.currentTimeMillis())
            .apply()
    }

    @Synchronized
    fun clear() {
        app.getSharedPreferences(PREFS, 0).edit().clear().apply()
    }

    /** 给诊断/证据用；不参与恢复。 */
    fun savedAt(): Long = app.getSharedPreferences(PREFS, 0).getLong(KEY_SAVED_AT, 0L)
}
