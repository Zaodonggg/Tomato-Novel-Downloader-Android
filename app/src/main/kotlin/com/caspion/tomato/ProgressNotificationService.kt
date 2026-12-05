package com.caspion.tomato

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * 一般任務（更新主程式、下載安裝包）的實況通知：
 *  - 前景服務保進程
 *  - Android 16+ 用 ProgressStyle + promoted ongoing，可上島
 * 由呼叫端用 START / PROGRESS / STOP 驅動，不用自己輪詢。
 */
class ProgressNotificationService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setShowBadge(false)
            enableVibration(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
                    .ifBlank { getString(R.string.notif_update_title) }
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    build(title, 0),
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    } else {
                        0
                    },
                )
            }
            ACTION_PROGRESS -> {
                val pct = intent.getIntExtra(EXTRA_PCT, 0).coerceIn(0, 100)
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
                    .ifBlank { getString(R.string.notif_update_title) }
                runCatching {
                    getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, build(title, pct))
                }
            }
            ACTION_STOP -> {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun build(title: String, pct: Int): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_tomato)
            .setContentTitle(title)
            .setContentText(getString(R.string.progress_percent, pct))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setProgress(100, pct, false)
            .setContentIntent(contentIntent)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
        if (Build.VERSION.SDK_INT >= 36) {
            builder.setStyle(Notification.ProgressStyle().setProgress(pct))
            builder.setShortCriticalText("$pct%")
            builder.setRequestPromotedOngoing(true)
        } else {
            builder.setSubText("$pct%")
        }
        return builder.build()
    }

    companion object {
        private const val CHANNEL_ID = "download_progress"
        private const val NOTIFICATION_ID = 4232
        private const val ACTION_START = "com.caspion.tomato.action.PROGRESS_START"
        private const val ACTION_PROGRESS = "com.caspion.tomato.action.PROGRESS_UPDATE"
        private const val ACTION_STOP = "com.caspion.tomato.action.PROGRESS_STOP"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_PCT = "pct"

        fun start(ctx: Context, title: String) {
            val intent = Intent(ctx, ProgressNotificationService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_TITLE, title)
            runCatching { ContextCompat.startForegroundService(ctx, intent) }
        }

        fun update(ctx: Context, pct: Int, title: String) {
            val intent = Intent(ctx, ProgressNotificationService::class.java)
                .setAction(ACTION_PROGRESS)
                .putExtra(EXTRA_PCT, pct)
                .putExtra(EXTRA_TITLE, title)
            runCatching { ctx.startService(intent) }
        }

        fun stop(ctx: Context) {
            val intent = Intent(ctx, ProgressNotificationService::class.java)
                .setAction(ACTION_STOP)
            runCatching { ctx.startService(intent) }
        }
    }
}
