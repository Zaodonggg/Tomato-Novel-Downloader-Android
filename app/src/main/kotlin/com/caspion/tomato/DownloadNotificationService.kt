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
import android.graphics.drawable.Icon
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 下載時的前景服務：
 *  - 讓行程不會被系統回收（保進程）
 *  - 發送原生進度通知；Android 16+ 用 Live Updates（ProgressStyle + promoted ongoing），可上「島」
 *  - 自己輪詢 /api/jobs，任務結束就自動收掉
 */
class DownloadNotificationService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var polling: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val port = intent?.getIntExtra(EXTRA_PORT, 0) ?: 0
        val jobId = intent?.getLongExtra(EXTRA_JOB_ID, -1L) ?: -1L
        if (intent?.action == ACTION_CANCEL) {
            if (port > 0 && jobId >= 0) {
                runCatching { Api.cancel("http://127.0.0.1:$port", jobId) }
            }
            polling?.cancel()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        var title = intent?.getStringExtra(EXTRA_TITLE).orEmpty()
            .ifBlank { getString(R.string.notif_default_title) }
        if (port <= 0 || jobId < 0) {
            stopSelf()
            return START_NOT_STICKY
        }

        val initial = buildNotification(title, 0, 0, 0, "queued", port, jobId)
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            initial,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            },
        )

        polling?.cancel()
        polling = scope.launch {
            val base = "http://127.0.0.1:$port"
            while (isActive) {
                val list = runCatching { Api.jobs(base) }.getOrNull()
                val latest = list?.firstOrNull { it.id == jobId }
                if (latest != null) {
                    if (latest.title.isNotBlank()) title = latest.title
                    val pct = (latest.fraction * 100).toInt().coerceIn(0, 100)
                    notify(
                        buildNotification(
                            title = title,
                            pct = pct,
                            saved = latest.savedChapters,
                            total = latest.totalChapters,
                            state = latest.state,
                            port = port,
                            jobId = jobId,
                        ),
                    )
                    if (latest.isFinished) break
                }
                delay(1200)
            }
            ServiceCompat.stopForeground(this@DownloadNotificationService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        polling?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    private fun createChannel() {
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

    private fun notify(notification: Notification) {
        runCatching {
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(
        title: String,
        pct: Int,
        saved: Int,
        total: Int,
        state: String,
        port: Int,
        jobId: Long,
    ): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = when (state) {
            "done" -> getString(R.string.notif_done)
            "failed", "partial" -> getString(R.string.notif_failed)
            else -> getString(R.string.notif_progress_text, saved, total)
        }

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_tomato)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setProgress(100, pct, false)
            .setContentIntent(contentIntent)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .setVisibility(Notification.VISIBILITY_PUBLIC)

        val cancelIntent = Intent(this, DownloadNotificationService::class.java)
            .setAction(ACTION_CANCEL)
            .putExtra(EXTRA_PORT, port)
            .putExtra(EXTRA_JOB_ID, jobId)
        val cancelPending = PendingIntent.getService(
            this,
            1,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        builder.addAction(
            Notification.Action.Builder(
                Icon.createWithResource(this, R.drawable.ic_stat_cancel),
                getString(R.string.notif_cancel),
                cancelPending,
            ).build(),
        )

        // Android 16：Live Updates，可被提升到狀態列/島上顯示
        if (Build.VERSION.SDK_INT >= 36) {
            val style = Notification.ProgressStyle()
                .setProgressIndeterminate(false)
                .setStyledByProgress(true)
                .setProgress(pct)
            builder.setStyle(style)
            builder.setShortCriticalText("$pct%")
            builder.setRequestPromotedOngoing(true)
        } else {
            builder.setSubText("$pct%")
        }
        return builder.build()
    }

    companion object {
        private const val CHANNEL_ID = "download_progress"
        private const val NOTIFICATION_ID = 4231
        private const val EXTRA_PORT = "port"
        private const val EXTRA_JOB_ID = "job_id"
        private const val EXTRA_TITLE = "title"
        private const val ACTION_CANCEL = "com.caspion.tomato.action.CANCEL_JOB"

        fun start(ctx: Context, port: Int, jobId: Long, title: String) {
            val intent = Intent(ctx, DownloadNotificationService::class.java)
                .putExtra(EXTRA_PORT, port)
                .putExtra(EXTRA_JOB_ID, jobId)
                .putExtra(EXTRA_TITLE, title)
            runCatching { ContextCompat.startForegroundService(ctx, intent) }
        }
    }
}
