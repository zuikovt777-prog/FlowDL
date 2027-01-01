package com.flowdl.app.data.engine

import android.content.Context
import android.util.Log
import com.flowdl.app.data.model.AudioBitrate
import com.flowdl.app.data.model.DownloadMode
import com.flowdl.app.data.model.DownloadOptions
import com.flowdl.app.data.model.FpsMode
import com.flowdl.app.data.model.MediaInfo
import com.flowdl.app.data.model.SubtitleMode
import com.flowdl.app.data.model.SubtitleOption
import com.flowdl.app.data.model.UpdateChannelOption
import com.flowdl.app.data.model.VideoContainer
import com.flowdl.app.data.model.VideoResolution
import com.flowdl.app.data.model.VideoStreamOption
import com.flowdl.app.data.model.AudioStreamOption
import com.flowdl.app.util.CookiesHelper
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

class YtDlpEngine(private val context: Context) {

    private val initMutex = Mutex()

    @Volatile
    private var initialized = false

    suspend fun ensureInitialized() {
        if (initialized) return
        initMutex.withLock {
            if (initialized) return
            withContext(Dispatchers.IO) {
                try {
                    YoutubeDL.getInstance().init(context)
                    FFmpeg.getInstance().init(context)
                    initialized = true
                } catch (e: YoutubeDLException) {
                    Log.e(TAG, "Failed to initialize yt-dlp/ffmpeg", e)
                    throw e
                }
            }
        }
    }

    suspend fun getVersion(): String {
        return runCatching {
            ensureInitialized()
            withContext(Dispatchers.IO) {
                YoutubeDL.getInstance().version(context) ?: "Неизвестно"
            }
        }.getOrDefault("Не инициализировано")
    }

    suspend fun updateYtDlp(channel: UpdateChannelOption, timeoutMs: Long = 60_000L): String {
        ensureInitialized()
        return try {
            withTimeout(timeoutMs) {
                withContext(Dispatchers.IO) {
                    val ytChannel = when (channel) {
                        UpdateChannelOption.STABLE -> YoutubeDL.UpdateChannel.STABLE
                        UpdateChannelOption.NIGHTLY -> YoutubeDL.UpdateChannel.NIGHTLY
                    }
                    val status = YoutubeDL.getInstance().updateYoutubeDL(context, ytChannel)
                    when (status) {
                        YoutubeDL.UpdateStatus.DONE -> "yt-dlp успешно обновлён (${channel.label})"
                        YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "Установлена актуальная версия (${channel.label})"
                        null -> "Не удалось определить статус обновления"
                    }
                }
            }
        } catch (_: TimeoutCancellationException) {
            throw IllegalStateException("Превышено время ожидания (60 с). Попробуйте временно отключить VPN или сменить сервер.")
        }
    }

    suspend fun clearCache(): String {
        ensureInitialized()
        return withContext(Dispatchers.IO) {
            val request = YoutubeDLRequest("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
            request.addOption("--rm-cache-dir")
            request.addOption("--skip-download")
            request.addOption("--simulate")
            runCatching {
                YoutubeDL.getInstance().execute(request, "rmcache_${System.currentTimeMillis()}")
            }
            "Кэш yt-dlp очищен"
        }
    }

    suspend fun fetchMediaInfo(
        url: String,
        useCookies: Boolean = false,
        forceIpv4: Boolean = false
    ): MediaInfo {
        ensureInitialized()
        return withContext(Dispatchers.IO) {
            try {
                executeFetchMediaInfo(url, useCookies, forceIpv4, useFallbackClient = false)
            } catch (firstErr: Exception) {
                if (isRetryableYouTubeRestriction(firstErr.message)) {
                    executeFetchMediaInfo(url, useCookies, forceIpv4, useFallbackClient = true)
                } else {
                    throw firstErr
                }
            }
        }
    }

    private fun executeFetchMediaInfo(
        url: String,
        useCookies: Boolean,
        forceIpv4: Boolean,
        useFallbackClient: Boolean
    ): MediaInfo {
        val request = YoutubeDLRequest(url)
        request.addOption("--dump-single-json")
        request.addOption("--flat-playlist")
        request.addOption("--no-warnings")
        request.addOption("--skip-download")
        if (forceIpv4) {
            request.addOption("-4")
        }
        if (useFallbackClient) {
            request.addOption("--extractor-args", "youtube:player_client=web_embedded,tv,web")
        }
        applyCookiesIfAvailable(request, useCookies)

        val response = YoutubeDL.getInstance().execute(request, "info_${System.currentTimeMillis()}")
        val raw = response.out.trim()
        if (raw.isBlank()) {
            throw IllegalStateException("yt-dlp вернул пустой ответ. Проверьте ссылку.")
        }

        // Extract last valid JSON line if any extra output appears
        val jsonLine = raw.lineSequence()
            .map { it.trim() }
            .lastOrNull { it.startsWith("{") && it.endsWith("}") }
            ?: raw

        return parseMediaInfo(url, JSONObject(jsonLine))
    }

    fun isRetryableYouTubeRestriction(message: String?): Boolean {
        val msg = message.orEmpty()
        return msg.contains("403", ignoreCase = true) ||
            msg.contains("Sign in to confirm", ignoreCase = true) ||
            msg.contains("confirm your age", ignoreCase = true) ||
            msg.contains("age-restricted", ignoreCase = true) ||
            msg.contains("not a bot", ignoreCase = true)
    }

    private fun applyCookiesIfAvailable(request: YoutubeDLRequest, useCookies: Boolean) {
        if (useCookies && CookiesHelper.hasCookies(context)) {
            request.addOption("--cookies", CookiesHelper.getCookiesFile(context).absolutePath)
        }
    }

    fun buildDownloadRequest(
        options: DownloadOptions,
        stagingDir: File,
        useFallbackClient: Boolean = false
    ): YoutubeDLRequest {
        stagingDir.mkdirs()
        val request = YoutubeDLRequest(options.url)

        request.addOption("--continue")
        request.addOption("--no-warnings")
        request.addOption("--newline")
        request.addOption("--no-mtime")
        request.addOption("--retries", "5")
        request.addOption("--fragment-retries", "5")
        request.addOption("--retry-sleep", "1")
        if (options.forceIpv4) {
            request.addOption("-4")
        }
        if (useFallbackClient) {
            request.addOption("--extractor-args", "youtube:player_client=web_embedded,tv,web")
        }
        applyCookiesIfAvailable(request, options.useCookies)
        request.addOption("-P", stagingDir.absolutePath)

        // Output filename template
        val template = if (options.isPlaylist) {
            "%(playlist_index|0)02d - %(title).120s [%(id)s].%(ext)s"
        } else {
            "%(title).120s [%(id)s].%(ext)s"
        }
        request.addOption("-o", template)

        // Playlist flags
        if (options.isPlaylist) {
            request.addOption("--yes-playlist")
            val items = options.playlistItems.trim()
            if (items.isNotBlank()) {
                request.addOption("--playlist-items", items)
            }
        } else {
            request.addOption("--no-playlist")
        }

        // Format / quality / FPS / container logic
        when (options.mode) {
            DownloadMode.AUDIO_ONLY -> configureAudioOnly(request, options)
            DownloadMode.VIDEO_ONLY -> configureVideoOnly(request, options)
            DownloadMode.VIDEO_AUDIO -> configureVideoAudio(request, options)
        }

        // Metadata & Thumbnail
        if (options.embedMetadata) {
            request.addOption("--embed-metadata")
            if (options.mode != DownloadMode.AUDIO_ONLY) {
                request.addOption("--embed-chapters")
            }
        }
        if (options.embedThumbnail) {
            val thumbSupported = when (options.mode) {
                DownloadMode.AUDIO_ONLY -> true
                DownloadMode.VIDEO_ONLY -> false
                DownloadMode.VIDEO_AUDIO -> options.videoContainer != VideoContainer.WEBM
            }
            if (thumbSupported) {
                request.addOption("--embed-thumbnail")
                request.addOption("--convert-thumbnails", "jpg")
            }
        }

        // Subtitles (only relevant for video modes)
        if (options.mode != DownloadMode.AUDIO_ONLY && options.subtitleMode != SubtitleMode.NONE) {
            val langs = options.subtitleLangs.trim().ifBlank { "ru,en" }
            request.addOption("--write-subs")
            request.addOption("--write-auto-subs")
            request.addOption("--sub-langs", langs)
            when (options.subtitleMode) {
                SubtitleMode.EMBED -> {
                    if (options.videoContainer != VideoContainer.WEBM) {
                        request.addOption("--embed-subs")
                    }
                    request.addOption("--convert-subs", "srt")
                }
                SubtitleMode.SAVE_SRT -> {
                    request.addOption("--convert-subs", "srt")
                }
                SubtitleMode.NONE -> Unit
            }
        }

        return request
    }

    fun cancelProcess(processId: String) {
        runCatching {
            YoutubeDL.getInstance().destroyProcessById(processId)
        }
    }

    private fun configureAudioOnly(request: YoutubeDLRequest, options: DownloadOptions) {
        val abrFilter = options.audioBitrate.kbps?.let { "[abr<=$it]" }.orEmpty()
        val formatSelector = if (abrFilter.isNotEmpty()) {
            "bestaudio$abrFilter/bestaudio/best"
        } else {
            "bestaudio/best"
        }
        request.addOption("-f", formatSelector)
        request.addOption("-x")
        request.addOption("--audio-format", options.audioContainer.ext)
        val quality = options.audioBitrate.kbps?.let { "${it}K" } ?: "0"
        request.addOption("--audio-quality", quality)
    }

    private fun configureVideoOnly(request: YoutubeDLRequest, options: DownloadOptions) {
        val selector = buildVideoStreamSelector(
            resolution = options.resolution,
            fpsLimit = if (options.fpsMode == FpsMode.ORIGINAL) options.streamFpsLimit else null,
            preferMp4Compatible = options.videoContainer == VideoContainer.MP4 ||
                (options.fpsMode == FpsMode.REENCODE && options.videoContainer == VideoContainer.MKV &&
                    options.resolution.maxHeight != null && options.resolution.maxHeight <= 1080)
        )
        request.addOption("-f", selector)

        if (options.fpsMode == FpsMode.REENCODE) {
            applyFpsReencode(request, options.videoContainer, options.customReencodeFps, options.resolution, includeAudio = false)
        } else {
            request.addOption("--remux-video", options.videoContainer.ext)
        }
    }

    private fun configureVideoAudio(request: YoutubeDLRequest, options: DownloadOptions) {
        val preferMp4 = options.videoContainer == VideoContainer.MP4 ||
            (options.fpsMode == FpsMode.REENCODE && options.videoContainer == VideoContainer.MKV &&
                options.resolution.maxHeight != null && options.resolution.maxHeight <= 1080)

        val videoSelector = buildVideoStreamSelector(
            resolution = options.resolution,
            fpsLimit = if (options.fpsMode == FpsMode.ORIGINAL) options.streamFpsLimit else null,
            preferMp4Compatible = preferMp4
        )
        val audioSelector = buildAudioStreamSelector(
            bitrate = options.audioBitrate,
            preferM4a = preferMp4
        )
        val heightFilter = options.resolution.maxHeight?.let { "[height<=$it]" }.orEmpty()
        // Parentheses are REQUIRED in yt-dlp because '+' binds tighter than '/'.
        // Without them, "bestvideo[ext=mp4]/bestvideo+bestaudio" downloads VIDEO ONLY!
        val combinedSelector = "($videoSelector)+($audioSelector)/best$heightFilter/best"
        request.addOption("-f", combinedSelector)

        if (options.fpsMode == FpsMode.REENCODE) {
            applyFpsReencode(request, options.videoContainer, options.customReencodeFps, options.resolution, includeAudio = true)
        } else {
            request.addOption("--merge-output-format", options.videoContainer.ext)
        }
    }

    private fun buildAudioStreamSelector(
        bitrate: AudioBitrate,
        preferM4a: Boolean
    ): String {
        val abrFilter = bitrate.kbps?.let { "[abr<=$it]" }.orEmpty()
        return if (preferM4a) {
            if (abrFilter.isNotEmpty()) {
                "bestaudio[ext=m4a]$abrFilter/bestaudio[ext=m4a]/bestaudio$abrFilter/bestaudio"
            } else {
                "bestaudio[ext=m4a]/bestaudio"
            }
        } else {
            if (abrFilter.isNotEmpty()) {
                "bestaudio$abrFilter/bestaudio"
            } else {
                "bestaudio"
            }
        }
    }

    private fun applyFpsReencode(
        request: YoutubeDLRequest,
        targetContainer: VideoContainer,
        targetFps: Int,
        resolution: VideoResolution,
        includeAudio: Boolean
    ) {
        val fps = targetFps.coerceIn(1, 120)
        // Use a different intermediate merge container so yt-dlp's VideoConvertor never skips re-encoding.
        val tempMergeContainer = when (targetContainer) {
            VideoContainer.MP4, VideoContainer.WEBM -> "mkv"
            VideoContainer.MKV -> {
                if (resolution.maxHeight != null && resolution.maxHeight <= 1080) "mp4" else "webm"
            }
        }
        request.addOption("--merge-output-format", tempMergeContainer)
        request.addOption("--recode-video", targetContainer.ext)

        val videoArgs = when (targetContainer) {
            VideoContainer.WEBM -> "-r $fps -c:v libvpx-vp9 -crf 30 -b:v 0 -deadline realtime -cpu-used 4"
            VideoContainer.MP4, VideoContainer.MKV -> "-r $fps -c:v libx264 -preset veryfast -crf 22 -pix_fmt yuv420p"
        }
        val audioArgs = if (includeAudio) {
            when (targetContainer) {
                VideoContainer.WEBM -> " -c:a libopus -b:a 128k"
                VideoContainer.MP4, VideoContainer.MKV -> " -c:a aac -b:a 192k"
            }
        } else {
            " -an"
        }
        request.addOption("--postprocessor-args", "VideoConvertor+ffmpeg_o:$videoArgs$audioArgs")
    }

    private fun buildVideoStreamSelector(
        resolution: VideoResolution,
        fpsLimit: Int?,
        preferMp4Compatible: Boolean
    ): String {
        val heightFilter = resolution.maxHeight?.let { "[height<=$it]" }.orEmpty()
        val fpsFilter = fpsLimit?.let { "[fps<=$it]" }.orEmpty()

        return if (preferMp4Compatible) {
            "bestvideo[ext=mp4]$heightFilter$fpsFilter/bestvideo$heightFilter$fpsFilter/bestvideo$heightFilter/bestvideo"
        } else {
            "bestvideo$heightFilter$fpsFilter/bestvideo$heightFilter/bestvideo"
        }
    }

    private fun parseMediaInfo(fallbackUrl: String, json: JSONObject): MediaInfo {
        val isPlaylist = json.optString("_type") == "playlist" || json.has("entries")
        val id = json.optString("id", "")
        val title = json.optString("title").ifBlank { "Видео YouTube" }
        val uploader = json.optString("uploader")
            .ifBlank { json.optString("channel") }
            .ifBlank { json.optString("uploader_id") }
        val duration = json.optDouble("duration", 0.0).toLong().coerceAtLeast(0L)
        val thumbnail = json.optString("thumbnail").takeIf { it.isNotBlank() }
            ?: json.optJSONArray("thumbnails")?.let { arr ->
                if (arr.length() > 0) arr.optJSONObject(arr.length() - 1)?.optString("url") else null
            }?.takeIf { it.isNotBlank() }

        if (isPlaylist) {
            val entries = json.optJSONArray("entries")
            val titles = mutableListOf<String>()
            var playlistThumb = thumbnail
            if (entries != null) {
                for (i in 0 until entries.length()) {
                    val item = entries.optJSONObject(i) ?: continue
                    val entryTitle = item.optString("title").takeIf { it.isNotBlank() }
                    if (entryTitle != null && titles.size < 25) {
                        titles.add(entryTitle)
                    }
                    if (playlistThumb == null) {
                        playlistThumb = item.optJSONArray("thumbnails")?.let { arr ->
                            if (arr.length() > 0) arr.optJSONObject(arr.length() - 1)?.optString("url") else null
                        }?.takeIf { it.isNotBlank() }
                    }
                }
            }
            return MediaInfo(
                url = fallbackUrl,
                id = id,
                title = title,
                uploader = uploader.ifBlank { "Плейлист YouTube" },
                durationSeconds = duration,
                thumbnailUrl = playlistThumb,
                isPlaylist = true,
                playlistCount = entries?.length() ?: json.optInt("playlist_count", 0),
                playlistTitles = titles,
                videoStreams = emptyList(),
                audioStreams = emptyList(),
                availableHeights = listOf(2160, 1440, 1080, 720, 480, 360, 240, 144),
                availableFps = listOf(60, 30),
                availableSubtitles = emptyList()
            )
        }

        val videoStreams = mutableListOf<VideoStreamOption>()
        val audioStreams = mutableListOf<AudioStreamOption>()
        val formatsArray = json.optJSONArray("formats")
        if (formatsArray != null) {
            for (i in 0 until formatsArray.length()) {
                val f = formatsArray.optJSONObject(i) ?: continue
                val formatId = f.optString("format_id")
                val vcodec = f.optString("vcodec", "none")
                val acodec = f.optString("acodec", "none")
                val ext = f.optString("ext", "")
                val size = f.optLong("filesize", -1L).takeIf { it > 0 }
                    ?: f.optLong("filesize_approx", 0L)

                val hasVideo = vcodec != "none" && vcodec.isNotBlank()
                val hasAudio = acodec != "none" && acodec.isNotBlank()
                val height = f.optInt("height", 0)
                val fps = f.optDouble("fps", 0.0)
                val abr = f.optDouble("abr", 0.0)

                if (hasVideo && height > 0) {
                    videoStreams.add(
                        VideoStreamOption(
                            formatId = formatId,
                            height = height,
                            fps = if (fps.isNaN()) 0.0 else fps,
                            ext = ext,
                            vcodec = vcodec,
                            filesizeBytes = size
                        )
                    )
                }
                if (hasAudio && !hasVideo) {
                    audioStreams.add(
                        AudioStreamOption(
                            formatId = formatId,
                            abr = if (abr.isNaN()) 0.0 else abr,
                            ext = ext,
                            acodec = acodec,
                            filesizeBytes = size
                        )
                    )
                }
            }
        }

        val heights = videoStreams.map { it.height }.distinct().sortedDescending()
        val fpsList = videoStreams
            .mapNotNull { it.fps.takeIf { f -> f > 0.5 }?.roundToInt() }
            .distinct()
            .sortedDescending()

        val subs = mutableListOf<SubtitleOption>()
        parseSubtitlesObject(json.optJSONObject("subtitles"), isAuto = false, out = subs)
        parseSubtitlesObject(json.optJSONObject("automatic_captions"), isAuto = true, out = subs)

        return MediaInfo(
            url = json.optString("webpage_url").ifBlank { fallbackUrl },
            id = id,
            title = title,
            uploader = uploader,
            durationSeconds = duration,
            thumbnailUrl = thumbnail,
            isPlaylist = false,
            playlistCount = 0,
            playlistTitles = emptyList(),
            videoStreams = videoStreams.sortedWith(compareByDescending<VideoStreamOption> { it.height }.thenByDescending { it.fps }),
            audioStreams = audioStreams.sortedByDescending { it.abr },
            availableHeights = heights,
            availableFps = fpsList,
            availableSubtitles = subs.distinctBy { it.langCode }.take(40)
        )
    }

    private fun parseSubtitlesObject(
        obj: JSONObject?,
        isAuto: Boolean,
        out: MutableList<SubtitleOption>
    ) {
        if (obj == null) return
        val keys = obj.keys()
        while (keys.hasNext()) {
            val lang = keys.next()
            if (lang.endsWith("-orig")) continue
            val arr = obj.optJSONArray(lang)
            val name = arr?.optJSONObject(0)?.optString("name")?.takeIf { it.isNotBlank() } ?: lang
            out.add(SubtitleOption(langCode = lang, name = name, isAutoGenerated = isAuto))
        }
    }

    companion object {
        private const val TAG = "YtDlpEngine"
    }
}
