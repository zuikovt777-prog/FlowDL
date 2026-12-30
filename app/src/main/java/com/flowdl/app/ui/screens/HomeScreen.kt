package com.flowdl.app.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.flowdl.app.data.model.DownloadOptions
import com.flowdl.app.data.model.MediaInfo
import com.flowdl.app.ui.components.DownloadOptionsEditor
import com.flowdl.app.ui.components.MediaPreviewCard
import com.flowdl.app.util.StorageHelper
import com.flowdl.app.util.UrlUtils
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    settings: AppSettings,
    repository: DownloadRepository,
    initialUrl: String? = null,
    onInitialUrlConsumed: () -> Unit = {},
    onNavigateToDownloads: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var urlText by remember { mutableStateOf("") }
    var isFetching by remember { mutableStateOf(false) }
    var fetchError by remember { mutableStateOf<String?>(null) }
    var mediaInfo by remember { mutableStateOf<MediaInfo?>(null) }

    var options by remember {
        mutableStateOf(
            DownloadOptions(
                url = "",
                mode = settings.defaultMode,
                resolution = settings.defaultResolution,
                videoContainer = settings.defaultVideoContainer,
                audioContainer = settings.defaultAudioContainer,
                audioBitrate = settings.defaultAudioBitrate,
                fpsMode = settings.defaultFpsMode,
                streamFpsLimit = settings.defaultStreamFps,
                customReencodeFps = settings.defaultCustomFps,
                subtitleMode = settings.defaultSubtitleMode,
                subtitleLangs = settings.defaultSubtitleLangs,
                embedThumbnail = settings.defaultEmbedThumbnail,
                embedMetadata = settings.defaultEmbedMetadata,
                saveTreeUri = settings.saveTreeUri,
                savePathLabel = settings.savePathLabel
            )
        )
    }

    // Keep defaults in sync when user changes settings and hasn't loaded a video yet
    LaunchedEffect(settings) {
        if (mediaInfo == null && urlText.isBlank()) {
            options = options.copy(
                mode = settings.defaultMode,
                resolution = settings.defaultResolution,
                videoContainer = settings.defaultVideoContainer,
                audioContainer = settings.defaultAudioContainer,
                audioBitrate = settings.defaultAudioBitrate,
                fpsMode = settings.defaultFpsMode,
                streamFpsLimit = settings.defaultStreamFps,
                customReencodeFps = settings.defaultCustomFps,
                subtitleMode = settings.defaultSubtitleMode,
                subtitleLangs = settings.defaultSubtitleLangs,
                embedThumbnail = settings.defaultEmbedThumbnail,
                embedMetadata = settings.defaultEmbedMetadata,
                saveTreeUri = settings.saveTreeUri,
                savePathLabel = settings.savePathLabel
            )
        }
    }

    fun analyzeUrl(raw: String) {
        val extracted = UrlUtils.extractUrl(raw)
        if (extracted == null) {
            fetchError = "Вставьте корректную ссылку YouTube"
            return
        }
        urlText = extracted
        fetchError = null
        isFetching = true
        options = options.copy(
            url = extracted,
            isPlaylist = UrlUtils.looksLikePlaylist(extracted)
        )
        scope.launch {
            runCatching { repository.fetchMediaInfo(extracted) }
                .onSuccess { info ->
                    mediaInfo = info
                    options = options.copy(
                        url = info.url,
                        title = info.title,
                        uploader = info.uploader,
                        thumbnailUrl = info.thumbnailUrl,
                        isPlaylist = info.isPlaylist
                    )
                }
                .onFailure { err ->
                    fetchError = err.message ?: "Не удалось получить информацию о видео"
                }
            isFetching = false
        }
    }

    LaunchedEffect(initialUrl) {
        if (!initialUrl.isNullOrBlank()) {
            onInitialUrlConsumed()
            analyzeUrl(initialUrl)
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            val label = StorageHelper.getDisplayNameFromTreeUri(context, uri)
            options = options.copy(
                saveTreeUri = uri.toString(),
                savePathLabel = label
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // URL input card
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
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = urlText,
                    onValueChange = {
                        urlText = it
                        fetchError = null
                        options = options.copy(url = it.trim())
                    },
                    label = { Text("Ссылка на видео или плейлист") },
                    placeholder = { Text("https://youtu.be/...") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Link, contentDescription = null)
                    },
                    trailingIcon = {
                        if (urlText.isNotEmpty()) {
                            IconButton(onClick = {
                                urlText = ""
                                mediaInfo = null
                                fetchError = null
                            }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Очистить")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                            val extracted = UrlUtils.extractUrl(clip)
                            if (extracted != null) {
                                urlText = extracted
                                analyzeUrl(extracted)
                            } else {
                                Toast.makeText(context, "В буфере обмена нет ссылки", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Вставить")
                    }

                    Button(
                        onClick = { analyzeUrl(urlText) },
                        enabled = urlText.isNotBlank() && !isFetching,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isFetching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Форматы")
                        }
                    }
                }

                if (fetchError != null) {
                    Text(
                        text = fetchError.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // Video preview card (when analyzed)
        mediaInfo?.let { info ->
            MediaPreviewCard(info = info)
        }

        // Download options configurator
        DownloadOptionsEditor(
            options = options,
            mediaInfo = mediaInfo,
            onOptionsChange = { options = it },
            onPickFolder = { folderPicker.launch(null) },
            compact = false
        )

        Spacer(Modifier.height(4.dp))

        // Primary Download CTA
        Button(
            onClick = {
                val extracted = UrlUtils.extractUrl(urlText)
                if (extracted == null) {
                    Toast.makeText(context, "Сначала вставьте ссылку YouTube", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                val finalOptions = options.copy(
                    url = extracted,
                    title = mediaInfo?.title ?: options.title.ifBlank { extracted },
                    uploader = mediaInfo?.uploader ?: options.uploader,
                    thumbnailUrl = mediaInfo?.thumbnailUrl ?: options.thumbnailUrl
                )
                scope.launch {
                    repository.enqueueDownload(finalOptions)
                    Toast.makeText(context, "Добавлено в очередь загрузок", Toast.LENGTH_SHORT).show()
                    onNavigateToDownloads()
                }
            },
            enabled = urlText.isNotBlank(),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Icon(Icons.Rounded.Download, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (options.isPlaylist) "Скачать плейлист" else "Скачать",
                style = MaterialTheme.typography.titleMedium
            )
        }

        Spacer(Modifier.height(16.dp))
    }
}
