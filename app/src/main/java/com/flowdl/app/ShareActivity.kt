package com.flowdl.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.flowdl.app.data.model.AppSettings
import com.flowdl.app.data.model.DownloadOptions
import com.flowdl.app.data.model.MediaInfo
import com.flowdl.app.ui.components.DownloadOptionsEditor
import com.flowdl.app.ui.components.MediaPreviewCard
import com.flowdl.app.ui.theme.FlowDlTheme
import com.flowdl.app.util.StorageHelper
import com.flowdl.app.util.UrlUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ShareActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val sharedText = when (intent?.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            else -> null
        }
        val url = UrlUtils.extractUrl(sharedText)
        if (url == null) {
            Toast.makeText(this, "Не удалось найти ссылку YouTube", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val app = application as FlowDlApp

        setContent {
            val settings by app.settingsRepository.settings.collectAsState(initial = AppSettings())

            FlowDlTheme(
                themeMode = settings.themeMode,
                dynamicColors = settings.dynamicColors
            ) {
                ShareOverlaySheet(
                    app = app,
                    url = url,
                    onDismiss = { finish() },
                    onOpenFullApp = {
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                putExtra(MainActivity.EXTRA_INITIAL_URL, url)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            }
                        )
                        finish()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareOverlaySheet(
    app: FlowDlApp,
    url: String,
    onDismiss: () -> Unit,
    onOpenFullApp: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var mediaInfo by remember { mutableStateOf<MediaInfo?>(null) }
    var options by remember { mutableStateOf(DownloadOptions(url = url, isPlaylist = UrlUtils.looksLikePlaylist(url))) }

    LaunchedEffect(url) {
        val defaults = app.settingsRepository.settings.first()
        options = options.copy(
            mode = defaults.defaultMode,
            resolution = defaults.defaultResolution,
            videoContainer = defaults.defaultVideoContainer,
            audioContainer = defaults.defaultAudioContainer,
            audioBitrate = defaults.defaultAudioBitrate,
            fpsMode = defaults.defaultFpsMode,
            streamFpsLimit = defaults.defaultStreamFps,
            customReencodeFps = defaults.defaultCustomFps,
            subtitleMode = defaults.defaultSubtitleMode,
            subtitleLangs = defaults.defaultSubtitleLangs,
            embedThumbnail = defaults.defaultEmbedThumbnail,
            embedMetadata = defaults.defaultEmbedMetadata,
            saveTreeUri = defaults.saveTreeUri,
            savePathLabel = defaults.savePathLabel
        )

        runCatching { app.downloadRepository.fetchMediaInfo(url) }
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
                loadError = err.message ?: "Не удалось загрузить информацию о ролике"
            }
        isLoading = false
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
            options = options.copy(saveTreeUri = uri.toString(), savePathLabel = label)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Скачать через FlowDL",
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(onClick = onOpenFullApp) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "Открыть приложение"
                    )
                }
            }

            if (isLoading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Получаем доступные форматы...", style = MaterialTheme.typography.bodyMedium)
                }
            } else if (mediaInfo != null) {
                MediaPreviewCard(info = mediaInfo!!)
            } else if (loadError != null) {
                Text(
                    text = loadError.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            DownloadOptionsEditor(
                options = options,
                mediaInfo = mediaInfo,
                onOptionsChange = { options = it },
                onPickFolder = { folderPicker.launch(null) },
                compact = true
            )

            Button(
                onClick = {
                    val finalOptions = options.copy(
                        url = mediaInfo?.url ?: url,
                        title = mediaInfo?.title ?: options.title.ifBlank { url },
                        uploader = mediaInfo?.uploader ?: options.uploader,
                        thumbnailUrl = mediaInfo?.thumbnailUrl ?: options.thumbnailUrl
                    )
                    scope.launch {
                        app.downloadRepository.enqueueDownload(finalOptions)
                        Toast.makeText(context, "Загрузка начата в фоне", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (options.isPlaylist) "Скачать плейлист" else "Скачать",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
