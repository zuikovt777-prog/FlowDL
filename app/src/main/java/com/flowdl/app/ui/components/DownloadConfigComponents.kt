package com.flowdl.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.flowdl.app.data.model.AudioBitrate
import com.flowdl.app.data.model.AudioContainer
import com.flowdl.app.data.model.DownloadMode
import com.flowdl.app.data.model.DownloadOptions
import com.flowdl.app.data.model.FpsMode
import com.flowdl.app.data.model.MediaInfo
import com.flowdl.app.data.model.SubtitleMode
import com.flowdl.app.data.model.VideoContainer
import com.flowdl.app.data.model.VideoResolution
import com.flowdl.app.util.FormatUtils
import kotlin.math.roundToInt

@Composable
fun MediaPreviewCard(
    info: MediaInfo,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                if (!info.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = info.thumbnailUrl,
                        contentDescription = info.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                }
                val badgeText = when {
                    info.isPlaylist && info.playlistCount > 0 -> "${info.playlistCount} видео"
                    info.durationSeconds > 0 -> FormatUtils.formatDuration(info.durationSeconds)
                    else -> ""
                }
                if (badgeText.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = info.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (info.uploader.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (info.isPlaylist) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = info.uploader,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!info.isPlaylist && info.availableHeights.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    val maxH = info.availableHeights.first()
                    val maxFps = info.availableFps.maxOrNull()
                    val cap = buildString {
                        append("До ${if (maxH >= 2160) "4K" else "${maxH}p"}")
                        if (maxFps != null && maxFps > 0) append(" • до ${maxFps} fps")
                    }
                    Text(
                        text = cap,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DownloadOptionsEditor(
    options: DownloadOptions,
    mediaInfo: MediaInfo?,
    onOptionsChange: (DownloadOptions) -> Unit,
    onPickFolder: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    var advancedExpanded by remember { mutableStateOf(!compact) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Mode selector
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            DownloadMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = options.mode == mode,
                    onClick = { onOptionsChange(options.copy(mode = mode)) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = DownloadMode.entries.size
                    ),
                    icon = {
                        val icon = when (mode) {
                            DownloadMode.VIDEO_AUDIO -> Icons.Rounded.Movie
                            DownloadMode.VIDEO_ONLY -> Icons.Rounded.Videocam
                            DownloadMode.AUDIO_ONLY -> Icons.Rounded.AudioFile
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (compact) mode.shortLabel else mode.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }

        // 2. Resolution (for video modes)
        if (options.mode != DownloadMode.AUDIO_ONLY) {
            SectionTitle("Разрешение")
            val availableHeights = mediaInfo?.availableHeights.orEmpty()
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                VideoResolution.entries.forEach { res ->
                    val available = res.maxHeight == null || availableHeights.isEmpty() ||
                        availableHeights.any { it >= (res.maxHeight - 20) }
                    val label = if (res.maxHeight == 2160) "4K" else if (res.maxHeight == 1440) "2K" else if (res == VideoResolution.BEST) "Макс." else "${res.maxHeight}p"
                    FilterChip(
                        selected = options.resolution == res,
                        onClick = { onOptionsChange(options.copy(resolution = res)) },
                        enabled = available || options.resolution == res,
                        label = { Text(label) }
                    )
                }
            }

            // 3. Video container
            SectionTitle("Контейнер видео")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoContainer.entries.forEach { container ->
                    FilterChip(
                        selected = options.videoContainer == container,
                        onClick = { onOptionsChange(options.copy(videoContainer = container)) },
                        label = { Text(container.label) }
                    )
                }
            }

            // 4. FPS control
            SectionTitle("Частота кадров (FPS)", icon = Icons.Rounded.Speed)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                FpsMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = options.fpsMode == mode,
                        onClick = { onOptionsChange(options.copy(fpsMode = mode)) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = FpsMode.entries.size
                        ),
                        label = {
                            Text(
                                text = mode.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            if (options.fpsMode == FpsMode.ORIGINAL) {
                val detectedFps = mediaInfo?.availableFps?.filter { it > 0 }.orEmpty()
                val fpsChoices = (detectedFps + listOf(60, 30, 24)).distinct().sortedDescending()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = options.streamFpsLimit == null,
                        onClick = { onOptionsChange(options.copy(streamFpsLimit = null)) },
                        label = { Text("Авто") }
                    )
                    fpsChoices.forEach { fps ->
                        FilterChip(
                            selected = options.streamFpsLimit == fps,
                            onClick = { onOptionsChange(options.copy(streamFpsLimit = fps)) },
                            label = { Text("≤$fps fps") }
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Целевой FPS: ${options.customReencodeFps}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Перекодирование займёт больше времени",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Slider(
                        value = options.customReencodeFps.toFloat(),
                        onValueChange = { value ->
                            onOptionsChange(options.copy(customReencodeFps = value.roundToInt().coerceIn(1, 120)))
                        },
                        valueRange = 10f..120f,
                        steps = 21
                    )
                    val presets = listOf(15, 24, 25, 30, 48, 50, 60)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        presets.forEach { preset ->
                            FilterChip(
                                selected = options.customReencodeFps == preset,
                                onClick = { onOptionsChange(options.copy(customReencodeFps = preset)) },
                                label = { Text("$preset") }
                            )
                        }
                    }
                }
            }
        }

        // 5. Audio container (audio-only mode)
        if (options.mode == DownloadMode.AUDIO_ONLY) {
            SectionTitle("Формат аудио")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioContainer.entries.forEach { container ->
                    FilterChip(
                        selected = options.audioContainer == container,
                        onClick = { onOptionsChange(options.copy(audioContainer = container)) },
                        label = { Text(container.label) }
                    )
                }
            }
        }

        // 6. Audio bitrate (for video+audio and audio-only)
        if (options.mode != DownloadMode.VIDEO_ONLY) {
            SectionTitle("Битрейт звука")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AudioBitrate.entries.forEach { bitrate ->
                    FilterChip(
                        selected = options.audioBitrate == bitrate,
                        onClick = { onOptionsChange(options.copy(audioBitrate = bitrate)) },
                        label = { Text(bitrate.label) }
                    )
                }
            }
        }

        // 7. Save path row
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { onPickFolder() }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Путь сохранения",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = options.savePathLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "Изменить",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // 8. Collapsible advanced section (playlist, subtitles, thumbnail, metadata)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { advancedExpanded = !advancedExpanded }
                .padding(vertical = 6.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Дополнительно (плейлист, субтитры, теги)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                imageVector = if (advancedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(
            visible = advancedExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Playlist toggle
                SwitchSettingRow(
                    title = "Скачивать как плейлист",
                    subtitle = if (mediaInfo?.isPlaylist == true && mediaInfo.playlistCount > 0) {
                        "Найдено видео: ${mediaInfo.playlistCount}"
                    } else {
                        "Создаст подпапку для роликов из плейлиста"
                    },
                    checked = options.isPlaylist,
                    onCheckedChange = { onOptionsChange(options.copy(isPlaylist = it)) }
                )

                if (options.isPlaylist) {
                    OutlinedTextField(
                        value = options.playlistItems,
                        onValueChange = { onOptionsChange(options.copy(playlistItems = it)) },
                        label = { Text("Диапазон видео (необязательно)") },
                        placeholder = { Text("Например: 1-5 или 1,3,7") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Metadata & Thumbnail
                SwitchSettingRow(
                    title = "Встраивать метаданные",
                    subtitle = "Название, канал, главы (где поддерживается)",
                    checked = options.embedMetadata,
                    onCheckedChange = { onOptionsChange(options.copy(embedMetadata = it)) }
                )

                SwitchSettingRow(
                    title = "Встраивать обложку",
                    subtitle = "Для MP4, MKV, MP3, M4A, Opus",
                    checked = options.embedThumbnail,
                    onCheckedChange = { onOptionsChange(options.copy(embedThumbnail = it)) }
                )

                // Subtitles (for video modes)
                if (options.mode != DownloadMode.AUDIO_ONLY) {
                    SectionTitle("Субтитры", icon = Icons.Rounded.Subtitles)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubtitleMode.entries.forEach { subMode ->
                            FilterChip(
                                selected = options.subtitleMode == subMode,
                                onClick = { onOptionsChange(options.copy(subtitleMode = subMode)) },
                                label = { Text(subMode.label) }
                            )
                        }
                    }
                    if (options.subtitleMode != SubtitleMode.NONE) {
                        OutlinedTextField(
                            value = options.subtitleLangs,
                            onValueChange = { onOptionsChange(options.copy(subtitleLangs = it)) },
                            label = { Text("Языки субтитров") },
                            placeholder = { Text("ru,en") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SectionTitle(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium
        )
    }
}

@Composable
fun SwitchSettingRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
