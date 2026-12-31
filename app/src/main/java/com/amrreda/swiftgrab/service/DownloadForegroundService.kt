package com.amrreda.swiftgrab.service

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
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.amrreda.swiftgrab.MainActivity
import com.amrreda.swiftgrab.R
import com.amrreda.swiftgrab.SwiftGrabApp
import com.amrreda.swiftgrab.data.local.DownloadTaskEntity
import com.amrreda.swiftgrab.engine.ActiveTransferSummary
import com.amrreda.swiftgrab.ui.components.formatBytesPerSec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DownloadForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = applicationContext as SwiftGrabApp
        when (intent?.action) {
            ACTION_PAUSE_ALL -> {
                app.coordinator.pauseAll()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RESUME_ALL -> {
                CoroutineScope(Dispatchers.IO).launch {
                    app.coordinator.resumeAllPaused()
                }
                return START_STICKY
            }
            ACTION_CANCEL_ALL -> {
                app.coordinator.pauseAll()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val activeCount = intent?.getIntExtra(EXTRA_ACTIVE_COUNT, 1) ?: 1
                val speed = intent?.getLongExtra(EXTRA_SPEED, 0L) ?: 0L
                val progress = intent?.getIntExtra(EXTRA_PROGRESS, 0) ?: 0
                val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty()

                val notification = buildProgressNotification(this, activeCount, speed, progress, title)
                val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                } else {
                    0
                }
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
                return START_STICKY
            }
        }
    }

    companion object {
        const val CHANNEL_ACTIVE_ID = "swiftgrab_active_downloads"
        const val CHANNEL_COMPLETED_ID = "swiftgrab_completed_downloads"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_UPDATE = "com.amrreda.swiftgrab.ACTION_UPDATE"
        const val ACTION_STOP = "com.amrreda.swiftgrab.ACTION_STOP"
        const val ACTION_PAUSE_ALL = "com.amrreda.swiftgrab.ACTION_PAUSE_ALL"
        const val ACTION_RESUME_ALL = "com.amrreda.swiftgrab.ACTION_RESUME_ALL"
        const val ACTION_CANCEL_ALL = "com.amrreda.swiftgrab.ACTION_CANCEL_ALL"

        private const val EXTRA_ACTIVE_COUNT = "active_count"
        private const val EXTRA_SPEED = "speed"
        private const val EXTRA_PROGRESS = "progress"
        private const val EXTRA_TITLE = "title"

        fun createChannels(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val activeChannel = NotificationChannel(
                CHANNEL_ACTIVE_ID,
                context.getString(R.string.channel_downloads_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.channel_downloads_desc)
                setShowBadge(false)
            }
            val completedChannel = NotificationChannel(
                CHANNEL_COMPLETED_ID,
                context.getString(R.string.channel_completed_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_completed_desc)
            }
            nm.createNotificationChannel(activeChannel)
            nm.createNotificationChannel(completedChannel)
        }

        fun startOrUpdate(context: Context, summary: ActiveTransferSummary) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_ACTIVE_COUNT, summary.activeCount)
                putExtra(EXTRA_SPEED, summary.totalSpeedBytesPerSec)
                putExtra(EXTRA_PROGRESS, summary.overallProgressPercent)
                putExtra(EXTRA_TITLE, summary.currentTitle)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(NOTIFICATION_ID)
            runCatching {
                context.stopService(Intent(context, DownloadForegroundService::class.java))
            }
        }

        fun showCompletedNotification(context: Context, task: DownloadTaskEntity) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val app = context.applicationContext as? SwiftGrabApp
            val contentIntent = if (!task.isVault) {
                app?.repository?.createOpenIntent(task)
            } else {
                Intent(context, MainActivity::class.java)
            } ?: Intent(context, MainActivity::class.java)

            val pending = PendingIntent.getActivity(
                context,
                (task.id.toInt() + 2000),
                contentIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val title = if (task.isVault) "🔒 ${task.fileName}" else task.fileName
            val body = if (task.checksumMatched == false) {
                "⚠ Checksum mismatch — ${context.getString(R.string.app_name)}"
            } else {
                "✓ Completed"
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_COMPLETED_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(pending)
                .setAutoCancel(true)
                .addAction(0, context.getString(R.string.action_open), pending)
                .build()

            runCatching { nm.notify((task.id.toInt() + 2000), notification) }
        }

        fun showFailedNotification(context: Context, task: DownloadTaskEntity, error: String) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val openApp = PendingIntent.getActivity(
                context,
                (task.id.toInt() + 4000),
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_COMPLETED_ID)
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentTitle(task.fileName)
                .setContentText(error.take(120))
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .build()
            runCatching { nm.notify((task.id.toInt() + 4000), notification) }
        }

        private fun buildProgressNotification(
            context: Context,
            activeCount: Int,
            speedBytesPerSec: Long,
            progressPercent: Int,
            currentTitle: String
        ): Notification {
            val openIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val pauseIntent = PendingIntent.getService(
                context,
                1,
                Intent(context, DownloadForegroundService::class.java).apply { action = ACTION_PAUSE_ALL },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val cancelIntent = PendingIntent.getService(
                context,
                2,
                Intent(context, DownloadForegroundService::class.java).apply { action = ACTION_CANCEL_ALL },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val titleText = if (activeCount > 1) {
                "${context.getString(R.string.app_name)} ($activeCount)"
            } else {
                currentTitle.ifBlank { context.getString(R.string.app_name) }
            }
            val speedText = if (speedBytesPerSec > 0L) formatBytesPerSec(speedBytesPerSec) else "..."
            val contentText = "$speedText • $progressPercent%"

            return NotificationCompat.Builder(context, CHANNEL_ACTIVE_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(titleText)
                .setContentText(contentText)
                .setProgress(100, progressPercent.coerceIn(0, 100), progressPercent == 0 && speedBytesPerSec == 0L)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(openIntent)
                .addAction(0, context.getString(R.string.action_pause_all), pauseIntent)
                .addAction(0, context.getString(R.string.action_cancel_all), cancelIntent)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .build()
        }
    }
}
