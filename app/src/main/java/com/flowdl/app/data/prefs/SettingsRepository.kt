package com.flowdl.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.flowdl.app.data.model.AppSettings
import com.flowdl.app.data.model.AudioBitrate
import com.flowdl.app.data.model.AudioContainer
import com.flowdl.app.data.model.DownloadMode
import com.flowdl.app.data.model.FpsMode
import com.flowdl.app.data.model.SubtitleMode
import com.flowdl.app.data.model.ThemeMode
import com.flowdl.app.data.model.UpdateChannelOption
import com.flowdl.app.data.model.VideoContainer
import com.flowdl.app.data.model.VideoResolution
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "flowdl_settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val DEFAULT_MODE = stringPreferencesKey("default_mode")
        val DEFAULT_RESOLUTION = stringPreferencesKey("default_resolution")
        val DEFAULT_VIDEO_CONTAINER = stringPreferencesKey("default_video_container")
        val DEFAULT_AUDIO_CONTAINER = stringPreferencesKey("default_audio_container")
        val DEFAULT_AUDIO_BITRATE = stringPreferencesKey("default_audio_bitrate")
        val DEFAULT_FPS_MODE = stringPreferencesKey("default_fps_mode")
        val DEFAULT_STREAM_FPS = intPreferencesKey("default_stream_fps")
        val DEFAULT_CUSTOM_FPS = intPreferencesKey("default_custom_fps")
        val DEFAULT_EMBED_THUMBNAIL = booleanPreferencesKey("default_embed_thumbnail")
        val DEFAULT_EMBED_METADATA = booleanPreferencesKey("default_embed_metadata")
        val DEFAULT_SUBTITLE_MODE = stringPreferencesKey("default_subtitle_mode")
        val DEFAULT_SUBTITLE_LANGS = stringPreferencesKey("default_subtitle_langs")
        val SAVE_TREE_URI = stringPreferencesKey("save_tree_uri")
        val SAVE_PATH_LABEL = stringPreferencesKey("save_path_label")
        val DYNAMIC_COLORS = booleanPreferencesKey("dynamic_colors")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val UPDATE_CHANNEL = stringPreferencesKey("update_channel")
        val MAX_CONCURRENT = intPreferencesKey("max_concurrent")
        val FORCE_IPV4 = booleanPreferencesKey("force_ipv4")
        val USE_COOKIES = booleanPreferencesKey("use_cookies")
        val COOKIES_INFO = stringPreferencesKey("cookies_info")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            defaultMode = prefs[Keys.DEFAULT_MODE].toEnum(DownloadMode.VIDEO_AUDIO),
            defaultResolution = prefs[Keys.DEFAULT_RESOLUTION].toEnum(VideoResolution.FHD_1080),
            defaultVideoContainer = prefs[Keys.DEFAULT_VIDEO_CONTAINER].toEnum(VideoContainer.MP4),
            defaultAudioContainer = prefs[Keys.DEFAULT_AUDIO_CONTAINER].toEnum(AudioContainer.M4A),
            defaultAudioBitrate = prefs[Keys.DEFAULT_AUDIO_BITRATE].toEnum(AudioBitrate.K192),
            defaultFpsMode = prefs[Keys.DEFAULT_FPS_MODE].toEnum(FpsMode.ORIGINAL),
            defaultStreamFps = prefs[Keys.DEFAULT_STREAM_FPS]?.takeIf { it > 0 },
            defaultCustomFps = prefs[Keys.DEFAULT_CUSTOM_FPS] ?: 30,
            defaultEmbedThumbnail = prefs[Keys.DEFAULT_EMBED_THUMBNAIL] ?: true,
            defaultEmbedMetadata = prefs[Keys.DEFAULT_EMBED_METADATA] ?: true,
            defaultSubtitleMode = prefs[Keys.DEFAULT_SUBTITLE_MODE].toEnum(SubtitleMode.NONE),
            defaultSubtitleLangs = prefs[Keys.DEFAULT_SUBTITLE_LANGS] ?: "ru,en",
            saveTreeUri = prefs[Keys.SAVE_TREE_URI]?.takeIf { it.isNotBlank() },
            savePathLabel = prefs[Keys.SAVE_PATH_LABEL] ?: "Downloads/FlowDL",
            dynamicColors = prefs[Keys.DYNAMIC_COLORS] ?: true,
            themeMode = prefs[Keys.THEME_MODE].toEnum(ThemeMode.SYSTEM),
            updateChannel = prefs[Keys.UPDATE_CHANNEL].toEnum(UpdateChannelOption.NIGHTLY),
            maxConcurrentDownloads = (prefs[Keys.MAX_CONCURRENT] ?: 1).coerceIn(1, 3),
            forceIpv4 = prefs[Keys.FORCE_IPV4] ?: false,
            useCookies = prefs[Keys.USE_COOKIES] ?: false,
            cookiesInfo = prefs[Keys.COOKIES_INFO] ?: ""
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val current = AppSettings(
                defaultMode = prefs[Keys.DEFAULT_MODE].toEnum(DownloadMode.VIDEO_AUDIO),
                defaultResolution = prefs[Keys.DEFAULT_RESOLUTION].toEnum(VideoResolution.FHD_1080),
                defaultVideoContainer = prefs[Keys.DEFAULT_VIDEO_CONTAINER].toEnum(VideoContainer.MP4),
                defaultAudioContainer = prefs[Keys.DEFAULT_AUDIO_CONTAINER].toEnum(AudioContainer.M4A),
                defaultAudioBitrate = prefs[Keys.DEFAULT_AUDIO_BITRATE].toEnum(AudioBitrate.K192),
                defaultFpsMode = prefs[Keys.DEFAULT_FPS_MODE].toEnum(FpsMode.ORIGINAL),
                defaultStreamFps = prefs[Keys.DEFAULT_STREAM_FPS]?.takeIf { it > 0 },
                defaultCustomFps = prefs[Keys.DEFAULT_CUSTOM_FPS] ?: 30,
                defaultEmbedThumbnail = prefs[Keys.DEFAULT_EMBED_THUMBNAIL] ?: true,
                defaultEmbedMetadata = prefs[Keys.DEFAULT_EMBED_METADATA] ?: true,
                defaultSubtitleMode = prefs[Keys.DEFAULT_SUBTITLE_MODE].toEnum(SubtitleMode.NONE),
                defaultSubtitleLangs = prefs[Keys.DEFAULT_SUBTITLE_LANGS] ?: "ru,en",
                saveTreeUri = prefs[Keys.SAVE_TREE_URI]?.takeIf { it.isNotBlank() },
                savePathLabel = prefs[Keys.SAVE_PATH_LABEL] ?: "Downloads/FlowDL",
                dynamicColors = prefs[Keys.DYNAMIC_COLORS] ?: true,
                themeMode = prefs[Keys.THEME_MODE].toEnum(ThemeMode.SYSTEM),
                updateChannel = prefs[Keys.UPDATE_CHANNEL].toEnum(UpdateChannelOption.NIGHTLY),
                maxConcurrentDownloads = (prefs[Keys.MAX_CONCURRENT] ?: 1).coerceIn(1, 3),
                forceIpv4 = prefs[Keys.FORCE_IPV4] ?: false,
                useCookies = prefs[Keys.USE_COOKIES] ?: false,
                cookiesInfo = prefs[Keys.COOKIES_INFO] ?: ""
            )
            val next = transform(current)
            prefs[Keys.DEFAULT_MODE] = next.defaultMode.name
            prefs[Keys.DEFAULT_RESOLUTION] = next.defaultResolution.name
            prefs[Keys.DEFAULT_VIDEO_CONTAINER] = next.defaultVideoContainer.name
            prefs[Keys.DEFAULT_AUDIO_CONTAINER] = next.defaultAudioContainer.name
            prefs[Keys.DEFAULT_AUDIO_BITRATE] = next.defaultAudioBitrate.name
            prefs[Keys.DEFAULT_FPS_MODE] = next.defaultFpsMode.name
            prefs[Keys.DEFAULT_STREAM_FPS] = next.defaultStreamFps ?: -1
            prefs[Keys.DEFAULT_CUSTOM_FPS] = next.defaultCustomFps.coerceIn(1, 120)
            prefs[Keys.DEFAULT_EMBED_THUMBNAIL] = next.defaultEmbedThumbnail
            prefs[Keys.DEFAULT_EMBED_METADATA] = next.defaultEmbedMetadata
            prefs[Keys.DEFAULT_SUBTITLE_MODE] = next.defaultSubtitleMode.name
            prefs[Keys.DEFAULT_SUBTITLE_LANGS] = next.defaultSubtitleLangs
            prefs[Keys.SAVE_TREE_URI] = next.saveTreeUri.orEmpty()
            prefs[Keys.SAVE_PATH_LABEL] = next.savePathLabel
            prefs[Keys.DYNAMIC_COLORS] = next.dynamicColors
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.UPDATE_CHANNEL] = next.updateChannel.name
            prefs[Keys.MAX_CONCURRENT] = next.maxConcurrentDownloads.coerceIn(1, 3)
            prefs[Keys.FORCE_IPV4] = next.forceIpv4
            prefs[Keys.USE_COOKIES] = next.useCookies
            prefs[Keys.COOKIES_INFO] = next.cookiesInfo
        }
    }

    private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T {
        if (this == null) return default
        return runCatching { enumValueOf<T>(this) }.getOrDefault(default)
    }
}
