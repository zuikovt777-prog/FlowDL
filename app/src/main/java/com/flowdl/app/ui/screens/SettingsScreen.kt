package com.flowdl.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.flowdl.app.data.engine.DownloadRepository
import com.flowdl.app.data.model.AppSettings
import com.flowdl.app.data.model.AudioBitrate
import com.flowdl.app.data.model.AudioContainer
import com.flowdl.app.data.model.DownloadMode
import com.flowdl.app.data.model.FpsMode
import com.flowdl.app.data.model.ThemeMode
import com.flowdl.app.data.model.UpdateChannelOption
import com.flowdl.app.data.model.VideoContainer
import com.flowdl.app.data.model.VideoResolution
import com.flowdl.app.data.prefs.SettingsRepository
import com.flowdl.app.ui.components.SectionTitle
import com.flowdl.app.ui.components.SwitchSettingRow
import com.flowdl.app.util.StorageHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    repository: DownloadRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var ytDlpVersion by remember { mutableStateOf("...") }
    var isUpdating by remember { mutableStateOf(false) }
    var updateStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        ytDlpVersion = repository.getYtDlpVersion()
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            val label = StorageHelper.getDisplayNameFromTreeUri(context, uri)
            scope.launch {
                settingsRepository.update {
                    it.copy(saveTreeUri = uri.toString(), savePathLabel = label)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Storage card
        SettingsCard {
            SectionTitle("Сохранение файлов", icon = Icons.Rounded.FolderOpen)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { folderPicker.launch(null) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Папка по умолчанию", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = settings.savePathLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (settings.saveTreeUri != null) {
                    IconButton(onClick = {
                        scope.launch {
                            settingsRepository.update {
                                it.copy(saveTreeUri = null, savePathLabel = "Downloads/FlowDL")
                            }
                        }
                    }) {
                        Icon(Icons.Rounded.Restore, contentDescription = "Сбросить папку")
                    }
                }
            }
        }

        // Defaults card
        SettingsCard {
            SectionTitle("Параметры по умолчанию", icon = Icons.Rounded.Tune)
            Spacer(Modifier.height(10.dp))

            Text("Режим", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DownloadMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.defaultMode == mode,
                        onClick = { scope.launch { settingsRepository.update { it.copy(defaultMode = mode) } } },
                        label = { Text(mode.shortLabel) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("Разрешение видео", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoResolution.entries.forEach { res ->
                    val label = if (res.maxHeight == 2160) "4K" else if (res.maxHeight == 1440) "2K" else if (res == VideoResolution.BEST) "Макс." else "${res.maxHeight}p"
                    FilterChip(
                        selected = settings.defaultResolution == res,
                        onClick = { scope.launch { settingsRepository.update { it.copy(defaultResolution = res) } } },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("Контейнер видео", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VideoContainer.entries.forEach { container ->
                    FilterChip(
                        selected = settings.defaultVideoContainer == container,
                        onClick = { scope.launch { settingsRepository.update { it.copy(defaultVideoContainer = container) } } },
                        label = { Text(container.label) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("Формат и битрейт аудио", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioContainer.entries.forEach { container ->
                    FilterChip(
                        selected = settings.defaultAudioContainer == container,
                        onClick = { scope.launch { settingsRepository.update { it.copy(defaultAudioContainer = container) } } },
                        label = { Text(container.label) }
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioBitrate.entries.forEach { bitrate ->
                    FilterChip(
                        selected = settings.defaultAudioBitrate == bitrate,
                        onClick = { scope.launch { settingsRepository.update { it.copy(defaultAudioBitrate = bitrate) } } },
                        label = { Text(bitrate.label) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("Режим FPS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FpsMode.entries.forEach { fpsMode ->
                    FilterChip(
                        selected = settings.defaultFpsMode == fpsMode,
                        onClick = { scope.launch { settingsRepository.update { it.copy(defaultFpsMode = fpsMode) } } },
                        label = { Text(fpsMode.label) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            SwitchSettingRow(
                title = "Встраивать метаданные",
                checked = settings.defaultEmbedMetadata,
                onCheckedChange = { checked ->
                    scope.launch { settingsRepository.update { it.copy(defaultEmbedMetadata = checked) } }
                }
            )
            SwitchSettingRow(
                title = "Встраивать обложку",
                checked = settings.defaultEmbedThumbnail,
                onCheckedChange = { checked ->
                    scope.launch { settingsRepository.update { it.copy(defaultEmbedThumbnail = checked) } }
                }
            )
        }

        // Appearance card
        SettingsCard {
            SectionTitle("Внешний вид", icon = Icons.Rounded.Palette)
            Spacer(Modifier.height(10.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = settings.themeMode == mode,
                        onClick = { scope.launch { settingsRepository.update { it.copy(themeMode = mode) } } },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ThemeMode.entries.size
                        ),
                        label = { Text(mode.label, maxLines = 1) }
                    )
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Spacer(Modifier.height(10.dp))
                SwitchSettingRow(
                    title = "Динамические цвета (Material You)",
                    subtitle = "Подстраивать палитру под обои системы",
                    checked = settings.dynamicColors,
                    onCheckedChange = { checked ->
                        scope.launch { settingsRepository.update { it.copy(dynamicColors = checked) } }
                    }
                )
            }
        }

        // yt-dlp updater card
        SettingsCard {
            SectionTitle("Движок yt-dlp", icon = Icons.Rounded.SystemUpdate)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Текущая версия: $ytDlpVersion",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                UpdateChannelOption.entries.forEachIndexed { index, ch ->
                    SegmentedButton(
                        selected = settings.updateChannel == ch,
                        onClick = { scope.launch { settingsRepository.update { it.copy(updateChannel = ch) } } },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = UpdateChannelOption.entries.size
                        ),
                        label = { Text(ch.label) }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (isUpdating) return@Button
                    isUpdating = true
                    updateStatus = null
                    scope.launch {
                        runCatching { repository.updateYtDlp(settings.updateChannel) }
                            .onSuccess { msg ->
                                updateStatus = msg
                                ytDlpVersion = repository.getYtDlpVersion()
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                            .onFailure { err ->
                                updateStatus = "Ошибка обновления: ${err.message}"
                            }
                        isUpdating = false
                    }
                },
                enabled = !isUpdating,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isUpdating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Обновление...")
                } else {
                    Text("Обновить yt-dlp")
                }
            }

            if (!updateStatus.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = updateStatus.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            content()
        }
    }
}
