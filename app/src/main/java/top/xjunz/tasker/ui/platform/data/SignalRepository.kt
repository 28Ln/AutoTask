/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform.data

import top.xjunz.tasker.Preferences
import top.xjunz.tasker.task.risk.SignalHub as RiskSignalHub
import top.xjunz.tasker.task.signal.SignalHub

data class SignalState(
    val enabled: Boolean,
    val running: Boolean,
    val port: Int,
    val groups: List<String>,
    val latestByGroup: Map<String, String>,
    val recent: List<SignalRow> = emptyList()
)

/** 最近信号（跨分组），供 SignalHub 页只读展示。 */
data class SignalRow(
    val ts: Long,
    val group: String,
    val signal: String,
    val status: SignalStatus,
    val detail: String?
)

enum class SignalStatus { ACCEPTED, QUEUED, REJECTED }

class SignalRepository {

    fun load(): SignalState {
        val latest = synchronized(SignalHub.lastSignalByGroup) {
            SignalHub.lastSignalByGroup.toMap()
        }
        val recent = runCatching {
            RiskSignalHub.recentRecords(10).map { rec ->
                SignalRow(
                    ts = rec.ts,
                    group = RiskSignalHub.displayGroup(rec.group),
                    signal = rec.signal,
                    status = when {
                        rec.hit -> SignalStatus.ACCEPTED
                        rec.detail?.contains("待用户确认") == true -> SignalStatus.QUEUED
                        else -> SignalStatus.REJECTED
                    },
                    detail = rec.detail
                )
            }
        }.getOrDefault(emptyList())
        return SignalState(
            enabled = Preferences.signalEnabled,
            running = SignalHub.isRunning,
            port = Preferences.signalPort,
            groups = SignalHub.knownGroups,
            latestByGroup = latest,
            recent = recent
        )
    }
}
