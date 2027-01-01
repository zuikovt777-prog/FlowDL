package com.flowdl.app.data.model

import org.json.JSONObject

object DownloadOptionsSerializer {
    fun toJson(options: DownloadOptions): String {
        val obj = JSONObject()
        obj.put("url", options.url)
        obj.put("title", options.title)
        obj.put("uploader", options.uploader)
        obj.put("thumbnailUrl", options.thumbnailUrl ?: JSONObject.NULL)
        obj.put("mode", options.mode.name)
        obj.put("resolution", options.resolution.name)
        obj.put("videoContainer", options.videoContainer.name)
        obj.put("audioContainer", options.audioContainer.name)
        obj.put("audioBitrate", options.audioBitrate.name)
        obj.put("fpsMode", options.fpsMode.name)
        obj.put("streamFpsLimit", options.streamFpsLimit ?: JSONObject.NULL)
        obj.put("customReencodeFps", options.customReencodeFps)
        obj.put("isPlaylist", options.isPlaylist)
        obj.put("playlistItems", options.playlistItems)
        obj.put("subtitleMode", options.subtitleMode.name)
        obj.put("subtitleLangs", options.subtitleLangs)
        obj.put("embedThumbnail", options.embedThumbnail)
        obj.put("embedMetadata", options.embedMetadata)
        obj.put("saveTreeUri", options.saveTreeUri ?: JSONObject.NULL)
        obj.put("savePathLabel", options.savePathLabel)
        obj.put("forceIpv4", options.forceIpv4)
        obj.put("useCookies", options.useCookies)
        return obj.toString()
    }

    fun fromJson(json: String): DownloadOptions {
        val obj = JSONObject(json)
        return DownloadOptions(
            url = obj.optString("url"),
            title = obj.optString("title"),
            uploader = obj.optString("uploader"),
            thumbnailUrl = obj.optNullableString("thumbnailUrl"),
            mode = obj.optString("mode").toEnum(DownloadMode.VIDEO_AUDIO),
            resolution = obj.optString("resolution").toEnum(VideoResolution.FHD_1080),
            videoContainer = obj.optString("videoContainer").toEnum(VideoContainer.MP4),
            audioContainer = obj.optString("audioContainer").toEnum(AudioContainer.M4A),
            audioBitrate = obj.optString("audioBitrate").toEnum(AudioBitrate.K192),
            fpsMode = obj.optString("fpsMode").toEnum(FpsMode.ORIGINAL),
            streamFpsLimit = if (obj.isNull("streamFpsLimit")) null else obj.optInt("streamFpsLimit").takeIf { it > 0 },
            customReencodeFps = obj.optInt("customReencodeFps", 30).coerceIn(1, 120),
            isPlaylist = obj.optBoolean("isPlaylist", false),
            playlistItems = obj.optString("playlistItems", ""),
            subtitleMode = obj.optString("subtitleMode").toEnum(SubtitleMode.NONE),
            subtitleLangs = obj.optString("subtitleLangs", "ru,en"),
            embedThumbnail = obj.optBoolean("embedThumbnail", true),
            embedMetadata = obj.optBoolean("embedMetadata", true),
            saveTreeUri = obj.optNullableString("saveTreeUri"),
            savePathLabel = obj.optString("savePathLabel", "Downloads/FlowDL"),
            forceIpv4 = obj.optBoolean("forceIpv4", false),
            useCookies = obj.optBoolean("useCookies", false)
        )
    }

    fun buildSummary(options: DownloadOptions): String {
        val parts = mutableListOf<String>()
        when (options.mode) {
            DownloadMode.AUDIO_ONLY -> {
                parts.add("Аудио")
                parts.add(options.audioContainer.label)
                parts.add(options.audioBitrate.label)
            }
            DownloadMode.VIDEO_ONLY -> {
                parts.add("Видео")
                parts.add(options.resolution.label)
                parts.add(options.videoContainer.label)
                parts.add(fpsSummary(options))
            }
            DownloadMode.VIDEO_AUDIO -> {
                parts.add(options.resolution.label)
                parts.add(options.videoContainer.label)
                parts.add(fpsSummary(options))
                if (options.audioBitrate != AudioBitrate.BEST) {
                    parts.add(options.audioBitrate.label)
                }
            }
        }
        if (options.isPlaylist) parts.add("Плейлист")
        return parts.filter { it.isNotBlank() }.joinToString(" • ")
    }

    private fun fpsSummary(options: DownloadOptions): String {
        return when (options.fpsMode) {
            FpsMode.REENCODE -> "${options.customReencodeFps} fps (FFmpeg)"
            FpsMode.ORIGINAL -> options.streamFpsLimit?.let { "≤${it} fps" } ?: "Авто FPS"
        }
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() }
    }

    private inline fun <reified T : Enum<T>> String.toEnum(default: T): T {
        return runCatching { enumValueOf<T>(this) }.getOrDefault(default)
    }
}
