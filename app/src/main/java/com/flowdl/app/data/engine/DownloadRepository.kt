package com.flowdl.app.data.engine

import android.content.Context
import android.util.Log
import com.flowdl.app.data.db.DownloadDao
import com.flowdl.app.data.db.DownloadEntity
import com.flowdl.app.data.model.DownloadOptions
import com.flowdl.app.data.model.DownloadOptionsSerializer
import com.flowdl.app.data.model.DownloadStatus
import com.flowdl.app.data.model.MediaInfo
import com.flowdl.app.data.model.UpdateChannelOption
import com.flowdl.app.data.prefs.SettingsRepository
import com.flowdl.app.service.DownloadService
import com.flowdl.app.util.StorageHelper
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class DownloadRepository(
    private val context: Context,
    private val dao: DownloadDao,
    private val settingsRepository: SettingsRepository,
    val engine: YtDlpEngine
) {
    private val pauseRequestedIds = ConcurrentHashMap.newKeySet<String>()
    private val cancelRequestedIds = ConcurrentHashMap.newKeySet<String>()

    val allDownloads: Flow<List<DownloadEntity>> = dao.observeAll()
    val activeDownloads: Flow<List<DownloadEntity>> = dao.observeActive()

    suspend fun fetchMediaInfo(url: String): MediaInfo = engine.fetchMediaInfo(url)

    suspend fun getYtDlpVersion(): String = engine.getVersion()

    suspend fun updateYtDlp(channel: UpdateChannelOption): String = engine.updateYtDlp(channel)

    suspend fun enqueueDownload(options: DownloadOptions): String {
        val id = UUID.randomUUID().toString()
        val settings = settingsRepository.settings.first()
        val resolvedOptions = options.copy(
            saveTreeUri = options.saveTreeUri ?: settings.saveTreeUri,
            savePathLabel = if (options.saveTreeUri != null) options.savePathLabel else settings.savePathLabel
        )
        val summary = DownloadOptionsSerializer.buildSummary(resolvedOptions)
        val entity = DownloadEntity(
            id = id,
            url = resolvedOptions.url,
            title = resolvedOptions.title.ifBlank { resolvedOptions.url },
            uploader = resolvedOptions.uploader,
            thumbnailUrl = resolvedOptions.thumbnailUrl,
            formatSummary = summary,
            modeName = resolvedOptions.mode.name,
            optionsJson = DownloadOptionsSerializer.toJson(resolvedOptions),
            status = DownloadStatus.QUEUED,
            outputLocationLabel = resolvedOptions.savePathLabel
        )
        dao.upsert(entity)
        DownloadService.start(context)
        return id
    }

    suspend fun pauseDownload(id: String) {
        pauseRequestedIds.add(id)
        cancelRequestedIds.remove(id)
        val item = dao.getById(id) ?: return
        if (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.PROCESSING) {
            engine.cancelProcess(id)
            dao.updateStatus(id, DownloadStatus.PAUSED, null)
        } else if (item.status == DownloadStatus.QUEUED) {
            dao.updateStatus(id, DownloadStatus.PAUSED, null)
        }
    }

    suspend fun resumeOrRetry(id: String) {
        pauseRequestedIds.remove(id)
        cancelRequestedIds.remove(id)
        val item = dao.getById(id) ?: return
        dao.updateStatus(id, DownloadStatus.QUEUED, null)
        DownloadService.start(context)
    }

    suspend fun cancelDownload(id: String) {
        cancelRequestedIds.add(id)
        pauseRequestedIds.remove(id)
        val item = dao.getById(id) ?: return
        if (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.PROCESSING) {
            engine.cancelProcess(id)
        }
        cleanupStaging(id)
        dao.updateStatus(id, DownloadStatus.CANCELLED, null)
    }

    suspend fun deleteDownload(id: String) {
        cancelRequestedIds.add(id)
        pauseRequestedIds.remove(id)
        engine.cancelProcess(id)
        cleanupStaging(id)
        dao.deleteById(id)
    }

    suspend fun clearFinished() {
        dao.clearFinished()
    }

    suspend fun getNextQueued(): DownloadEntity? = dao.getQueued().firstOrNull()

    suspend fun recoverInterruptedTasks() {
        val running = dao.getRunning()
        running.forEach { task ->
            dao.updateStatus(task.id, DownloadStatus.PAUSED, "Загрузка прервана, нажмите для продолжения")
        }
    }

    suspend fun executeTask(
        entity: DownloadEntity,
        onProgressUpdate: (title: String, progress: Float, etaSeconds: Long, line: String) -> Unit
    ) {
        val id = entity.id
        pauseRequestedIds.remove(id)
        cancelRequestedIds.remove(id)

        val options = runCatching {
            DownloadOptionsSerializer.fromJson(entity.optionsJson)
        }.getOrElse {
            dao.updateStatus(id, DownloadStatus.FAILED, "Ошибка чтения параметров загрузки")
            return
        }

        val stagingDir = getStagingDir(id)
        stagingDir.mkdirs()

        dao.updateProgress(id, DownloadStatus.DOWNLOADING, entity.progress, -1L, "Подготовка...")
        onProgressUpdate(entity.title, entity.progress, -1L, "Подготовка...")

        try {
            engine.ensureInitialized()

            // Refresh title/thumbnail if task was queued without pre-fetch
            if (options.title.isBlank()) {
                runCatching {
                    val info = engine.fetchMediaInfo(options.url)
                    dao.updateMetadata(id, info.title, info.uploader, info.thumbnailUrl)
                }
            }

            val request = engine.buildDownloadRequest(options, stagingDir)
            var lastDbUpdate = 0L

            YoutubeDL.getInstance().execute(request, id) { progress, etaInSeconds, line ->
                if (pauseRequestedIds.contains(id) || cancelRequestedIds.contains(id)) return@execute

                val cleanLine = line.orEmpty().trim()
                val isProcessing = cleanLine.contains("[Merger]", ignoreCase = true) ||
                    cleanLine.contains("[ExtractAudio]", ignoreCase = true) ||
                    cleanLine.contains("[VideoConvertor]", ignoreCase = true) ||
                    cleanLine.contains("[EmbedThumbnail]", ignoreCase = true) ||
                    cleanLine.contains("[Metadata]", ignoreCase = true) ||
                    cleanLine.contains("[VideoRemuxer]", ignoreCase = true) ||
                    cleanLine.contains("ffmpeg", ignoreCase = true)

                val clampedProgress = progress.coerceIn(0f, 100f)
                val now = System.currentTimeMillis()
                if (now - lastDbUpdate > 300 || clampedProgress >= 99.5f || isProcessing) {
                    lastDbUpdate = now
                    val currentStatus = if (isProcessing) DownloadStatus.PROCESSING else DownloadStatus.DOWNLOADING
                    val statusLine = when {
                        cleanLine.contains("[VideoConvertor]", ignoreCase = true) -> "Перекодирование FPS (FFmpeg)..."
                        cleanLine.contains("[Merger]", ignoreCase = true) -> "Склейка видео и аудио..."
                        cleanLine.contains("[ExtractAudio]", ignoreCase = true) -> "Извлечение и кодирование аудио..."
                        cleanLine.contains("[EmbedThumbnail]", ignoreCase = true) -> "Встраивание обложки..."
                        cleanLine.contains("[Metadata]", ignoreCase = true) -> "Запись метаданных..."
                        cleanLine.contains("[VideoRemuxer]", ignoreCase = true) -> "Перепаковка контейнера..."
                        else -> cleanLine.take(120)
                    }
                    onProgressUpdate(entity.title, clampedProgress, etaInSeconds, statusLine)
                    runCatching {
                        kotlinx.coroutines.runBlocking {
                            dao.updateProgress(id, currentStatus, clampedProgress, etaInSeconds, statusLine)
                        }
                    }
                }
            }

            if (pauseRequestedIds.contains(id)) {
                dao.updateStatus(id, DownloadStatus.PAUSED, null)
                return
            }
            if (cancelRequestedIds.contains(id)) {
                cleanupStaging(id)
                dao.updateStatus(id, DownloadStatus.CANCELLED, null)
                return
            }

            // Export completed media files (and optional .srt) from staging dir to user's chosen location
            val outputFiles = stagingDir.walkTopDown()
                .filter { it.isFile }
                .filterNot {
                    it.extension.equals("part", ignoreCase = true) ||
                        it.extension.equals("ytdl", ignoreCase = true) ||
                        it.extension.equals("temp", ignoreCase = true) ||
                        it.name.endsWith(".jpg") ||
                        it.name.endsWith(".webp") ||
                        it.name.endsWith(".png")
                }
                .sortedByDescending { it.length() }
                .toList()

            if (outputFiles.isEmpty()) {
                throw IllegalStateException("Загрузка завершилась, но итоговый файл не найден.")
            }

            val subFolder = if (options.isPlaylist) {
                options.title.takeIf { it.isNotBlank() } ?: "Playlist"
            } else null

            var primaryResult: com.flowdl.app.util.SavedFileResult? = null
            var totalSize = 0L

            for (file in outputFiles) {
                val exported = StorageHelper.exportFile(
                    context = context,
                    sourceFile = file,
                    saveTreeUri = options.saveTreeUri,
                    savePathLabel = options.savePathLabel,
                    subFolderName = subFolder
                )
                totalSize += exported.sizeBytes
                if (primaryResult == null && !file.extension.equals("srt", ignoreCase = true) && !file.extension.equals("vtt", ignoreCase = true)) {
                    primaryResult = exported
                }
            }

            val finalPrimary = primaryResult ?: StorageHelper.exportFile(
                context = context,
                sourceFile = outputFiles.first(),
                saveTreeUri = options.saveTreeUri,
                savePathLabel = options.savePathLabel,
                subFolderName = subFolder
            )

            val doneText = if (outputFiles.size > 1 && options.isPlaylist) {
                "Сохранено файлов: ${outputFiles.size}"
            } else {
                "Сохранено в ${finalPrimary.locationLabel}"
            }

            dao.markCompleted(
                id = id,
                uri = finalPrimary.uri,
                fileName = finalPrimary.fileName,
                mimeType = finalPrimary.mimeType,
                sizeBytes = totalSize,
                lastLine = doneText
            )
            cleanupStaging(id)
        } catch (e: CancellationException) {
            if (pauseRequestedIds.contains(id)) {
                dao.updateStatus(id, DownloadStatus.PAUSED, null)
            } else if (cancelRequestedIds.contains(id)) {
                cleanupStaging(id)
                dao.updateStatus(id, DownloadStatus.CANCELLED, null)
            } else {
                dao.updateStatus(id, DownloadStatus.PAUSED, "Загрузка приостановлена")
            }
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Download error for $id", e)
            when {
                pauseRequestedIds.contains(id) -> {
                    dao.updateStatus(id, DownloadStatus.PAUSED, null)
                }
                cancelRequestedIds.contains(id) -> {
                    cleanupStaging(id)
                    dao.updateStatus(id, DownloadStatus.CANCELLED, null)
                }
                else -> {
                    val friendly = humanizeError(e)
                    dao.updateStatus(id, DownloadStatus.FAILED, friendly)
                }
            }
        } finally {
            pauseRequestedIds.remove(id)
            cancelRequestedIds.remove(id)
        }
    }

    private fun getStagingDir(taskId: String): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, "staging/$taskId")
    }

    private fun cleanupStaging(taskId: String) {
        runCatching {
            getStagingDir(taskId).deleteRecursively()
        }
    }

    private fun humanizeError(e: Exception): String {
        val msg = e.message.orEmpty()
        return when {
            msg.contains("destroyed", ignoreCase = true) -> "Загрузка остановлена"
            msg.contains("Video unavailable", ignoreCase = true) -> "Видео недоступно или удалено"
            msg.contains("Private video", ignoreCase = true) -> "Это приватное видео"
            msg.contains("Sign in to confirm", ignoreCase = true) -> "YouTube запросил подтверждение возраста/входа"
            msg.contains("Unable to resolve host", ignoreCase = true) ||
                msg.contains("Network is unreachable", ignoreCase = true) -> "Нет подключения к интернету"
            msg.contains("No space left", ignoreCase = true) -> "Недостаточно свободного места на устройстве"
            msg.isNotBlank() -> msg.lines().lastOrNull { it.isNotBlank() }?.take(220) ?: msg.take(220)
            else -> "Неизвестная ошибка загрузки"
        }
    }

    companion object {
        private const val TAG = "DownloadRepository"
    }
}
