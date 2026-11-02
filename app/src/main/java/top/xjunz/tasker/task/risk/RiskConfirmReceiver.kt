/*
 * Copyright (c) 2026. Fusion project - risk confirm broadcast receiver.
 */

package top.xjunz.tasker.task.risk

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 风控确认放行接收器：用户点按确认通知（action 为 [SignalHub.ACTION_CONFIRM]）后，
 * 通知 [SignalHub] 放行对应分组的挂起执行。
 *
 * @author fusion 2026/11/2
 */
class RiskConfirmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SignalHub.ACTION_CONFIRM) return
        val group = intent.getStringExtra(SignalHub.EXTRA_GROUP) ?: return
        SignalHub.onUserConfirmed(group)
    }

}
