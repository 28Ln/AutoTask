/*
 * Copyright (c) 2026. Fusion project - risk confirm broadcast receiver.
 */

package top.xjunz.tasker.task.risk

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 风控确认放行接收器：用户点按确认通知（action 为 [SignalHub.ACTION_CONFIRM]）后，
 * 只放行 intent 中 [SignalHub.EXTRA_PENDING_ID] 对应的那一条。
 *
 * D04：不再读取 group 后整队放行；没有 pending id 的旧通知直接忽略。
 *
 * @author fusion 2026/11/2
 */
class RiskConfirmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SignalHub.ACTION_CONFIRM) return
        val pendingId = intent.getLongExtra(SignalHub.EXTRA_PENDING_ID, -1L)
        if (pendingId <= 0L) return
        SignalHub.onUserConfirmed(pendingId)
    }

}
