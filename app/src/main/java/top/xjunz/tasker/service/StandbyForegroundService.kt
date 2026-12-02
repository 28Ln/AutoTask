/*
 * Copyright (c) 2026. Fusion project - standby reliability foreground service.
 */

package top.xjunz.tasker.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import top.xjunz.shared.trace.logcat
import top.xjunz.tasker.R
import top.xjunz.tasker.ktx.str

/**
 * 待机保活壳服务（最小版）：设备重启后由 [top.xjunz.tasker.autostart.AutoStarter]
 * 以 startForegroundService 启动，以低优先级常驻通知将本进程锚定为前台服务，
 * 降低无障碍服务所在进程在待机期间被系统回收的概率。
 *
 * 注意：本服务仅作为进程壳，不承载任何任务调度逻辑
 * （完整 PENDING_TASK 重启恢复队列将在后续版本实现）。
 *
 * FGS 类型为 specialUse（见 manifest 声明），需 FOREGROUND_SERVICE_SPECIAL_USE 权限。
 *
 * @author fusion 2026/11/2
 */
class StandbyForegroundService : Service() {

    companion object {

        private const val CHANNEL_ID = "standby"

        private const val NOTIFICATION_ID = 1

        fun start(context: Context) {
            val intent = Intent(context, StandbyForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, StandbyForegroundService::class.java))
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                R.string.standby_service_channel.str,
                NotificationManager.IMPORTANCE_MIN
            )
            channel.description = R.string.standby_service_channel_desc.str
            channel.setShowBadge(false)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        // 被系统回收后若资源允许则尝试重建，维持进程锚点
        return START_STICKY
    }

    private fun startAsForeground() {
        // 点击通知回到应用主界面
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val contentIntent = if (launchIntent != null) {
            android.app.PendingIntent.getActivity(
                this, 0, launchIntent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
        } else null
        val notification: Notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_baseline_auto_awesome_24)
                .setContentTitle(R.string.standby_service_running.str)
                .setContentText(R.string.standby_service_running_desc.str)
                .setContentIntent(contentIntent)
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setSmallIcon(R.drawable.ic_baseline_auto_awesome_24)
                .setContentTitle(R.string.standby_service_running.str)
                .setContentText(R.string.standby_service_running_desc.str)
                .setContentIntent(contentIntent)
                .setPriority(Notification.PRIORITY_MIN)
                .setOngoing(true)
                .build()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // 审计 P0-6：原为 SYSTEM_EXEMPTED（仅特权应用可用，普通应用必抛 SecurityException）。
            // 现与 manifest 一致改为 SPECIAL_USE。仍加 runCatching 兜底：
            // 部分 OEM ROM 对 specialUse 也有额外限制，宁可退化成无类型前台服务，
            // 也不要让保活壳在开机自启时把进程崩掉。
            runCatching {
                startForeground(
                    NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            }.onFailure {
                logcat("startForeground(specialUse) failed, fallback: ${it.message}")
                startForeground(NOTIFICATION_ID, notification)
            }
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
    }
}
