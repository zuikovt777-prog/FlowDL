package com.flowdl.app.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.flowdl.app.FlowDlApp
import com.flowdl.app.MainActivity
import com.flowdl.app.R
import com.flowdl.app.data.model.DownloadStatus
import com.flowdl.app.util.FormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class DownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isProcessingLoop = AtomicBoolean(false)
    private var currentJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val taskId = intent?.getStringExtra(EXTRA_TASK_ID)
        val app = application as FlowDlApp

        when (action) {
            ACTION_PAUSE -> {
                if (taskId != null) {
                    serviceScope.launch { app.downloadRepository.pauseDownload(taskId) }
                }
                return START_NOT_STICKY
            }
            ACTION_CANCEL -> {
                if (taskId != null) {
                    serviceScope.launch { app.downloadRepository.cancelDownload(taskId) }
                }
                return START_NOT_STICKY
            }
        }

        val initialNotification = buildProgressNotification(
            taskId = null,
            title = "FlowDL",
            text = "Подготовка очереди загрузок...",
            progress = 0,
            indeterminate = true
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, initialNotification)
        }

        startQueueWorkerIfIdle()
        return START_NOT_STICKY
    }

    private fun startQueueWorkerIfIdle() {
        if (!isProcessingLoop.compareAndSet(false, true)) return

        currentJob = serviceScope.launch {
            val app = application as FlowDlApp
            val repo = app.downloadRepository
            val nm = getSystemService(NotificationManager::class.java)

            try {
                while (true) {
                    val next = repo.getNextQueued() ?: break

                    repo.executeTask(next) { title, progress, etaSeconds, statusLine ->
                        val etaText = FormatUtils.formatEta(etaSeconds)
                        val text = buildString {
                            if (statusLine.isNotBlank()) append(statusLine) else append("Скачивание...")
                            if (etaText.isNotBlank() && progress < 99.5f) append(" • ~$etaText")
                        }
                        val notification = buildProgressNotification(
                            taskId = next.id,
                            title = title.ifBlank { "Загрузка видео" },
                            text = text,
                            progress = progress.toInt().coerceIn(0, 100),
                            indeterminate = progress <= 0.1f || statusLine.contains("FFmpeg", true) || statusLine.contains("Склейка", true)
                        )
                        nm?.notify(NOTIFICATION_ID, notification)
                    }

                    // Check final status to show completion/error notification
                    val finished = app.database.downloadDao().getById(next.id)
                    if (finished != null) {
                        when (finished.status) {
                            DownloadStatus.COMPLETED -> showResultNotification(
                                nm = nm,
                                id = finished.id.hashCode(),
                                title = "Готово: ${finished.title}",
                                text = finished.lastLine.ifBlank { "Файл сохранён" }
                            )
                            DownloadStatus.FAILED -> showResultNotification(
                                nm = nm,
                                id = finished.id.hashCode(),
                                title = "Ошибка: ${finished.title}",
                                text = finished.errorMessage ?: "Не удалось скачать файл"
                            )
                            else -> Unit
                        }
                    }
                }
            } finally {
                isProcessingLoop.set(false)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun buildProgressNotification(
        taskId: String?,
        title: String,
        text: String,
        progress: Int,
        indeterminate: Boolean
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_TAB, "downloads")
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, FlowDlApp.CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .setProgress(100, progress, indeterminate)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)

        if (taskId != null) {
            val pausePi = PendingIntent.getService(
                this,
                taskId.hashCode(),
                Intent(this, DownloadService::class.java).apply {
                    action = ACTION_PAUSE
                    putExtra(EXTRA_TASK_ID, taskId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val cancelPi = PendingIntent.getService(
                this,
                taskId.hashCode() + 1,
                Intent(this, DownloadService::class.java).apply {
                    action = ACTION_CANCEL
                    putExtra(EXTRA_TASK_ID, taskId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Пауза", pausePi)
            builder.addAction(0, "Отмена", cancelPi)
        }

        return builder.build()
    }

    private fun showResultNotification(
        nm: NotificationManager?,
        id: Int,
        title: String,
        text: String
    ) {
        if (nm == null) return
        val openPi = PendingIntent.getActivity(
            this,
            id,
            Intent(this, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_TAB, "downloads")
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, FlowDlApp.CHANNEL_COMPLETED)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .build()

        nm.notify(id, notification)
    }

    override fun onDestroy() {
        currentJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.flowdl.app.action.START"
        const val ACTION_PAUSE = "com.flowdl.app.action.PAUSE"
        const val ACTION_CANCEL = "com.flowdl.app.action.CANCEL"
        const val EXTRA_TASK_ID = "extra_task_id"

        fun start(context: Context) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
