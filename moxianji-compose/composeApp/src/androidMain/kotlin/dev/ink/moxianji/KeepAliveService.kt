package dev.ink.moxianji

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.IBinder

/**
 * 后台保活：前台服务 + 常驻通知，切后台/锁屏时进程不被系统随手清掉。
 * 只占一条静音通知，不联网、不轮询、不耗电（不做定时任务）。
 */
class KeepAliveService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "后台保活", NotificationManager.IMPORTANCE_MIN),
            )
        }
        val tap = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setContentTitle("墨线机在后台待命")
            .setContentText("角色消息不会因为切到后台被系统清掉")
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setOngoing(true)
            .setContentIntent(tap)
            .build()
        startForeground(NOTIFICATION_ID, notification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    companion object {
        const val CHANNEL = "moxianji.keepalive"
        const val NOTIFICATION_ID = 1001
    }
}

/** 开机后如果用户开着保活，就把服务拉起来。 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (PrefsLayoutStore(context).get("keep.alive") != "1") return
        runCatching {
            context.startForegroundService(Intent(context, KeepAliveService::class.java))
        }
    }
}
