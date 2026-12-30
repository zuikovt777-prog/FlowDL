package com.flowdl.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.flowdl.app.data.db.AppDatabase
import com.flowdl.app.data.engine.DownloadRepository
import com.flowdl.app.data.engine.YtDlpEngine
import com.flowdl.app.data.prefs.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FlowDlApp : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var ytDlpEngine: YtDlpEngine
        private set

    lateinit var downloadRepository: DownloadRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()

        database = AppDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        ytDlpEngine = YtDlpEngine(this)
        downloadRepository = DownloadRepository(
            context = this,
            dao = database.downloadDao(),
            settingsRepository = settingsRepository,
            engine = ytDlpEngine
        )

        appScope.launch {
            runCatching { ytDlpEngine.ensureInitialized() }
            runCatching { downloadRepository.recoverInterruptedTasks() }
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return

            val progressChannel = NotificationChannel(
                CHANNEL_DOWNLOADS,
                "Активные загрузки",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Прогресс скачивания видео и аудио"
                setShowBadge(false)
            }

            val completedChannel = NotificationChannel(
                CHANNEL_COMPLETED,
                "Завершённые загрузки",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Уведомления о завершении или ошибках загрузки"
            }

            nm.createNotificationChannel(progressChannel)
            nm.createNotificationChannel(completedChannel)
        }
    }

    companion object {
        const val CHANNEL_DOWNLOADS = "flowdl_downloads"
        const val CHANNEL_COMPLETED = "flowdl_completed"
    }
}
