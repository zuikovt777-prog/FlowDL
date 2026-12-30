package com.flowdl.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.flowdl.app.data.model.AppSettings
import com.flowdl.app.data.model.DownloadStatus
import com.flowdl.app.ui.screens.DownloadsScreen
import com.flowdl.app.ui.screens.HomeScreen
import com.flowdl.app.ui.screens.SettingsScreen
import com.flowdl.app.ui.theme.FlowDlTheme

private enum class MainTab(val route: String, val label: String) {
    HOME("home", "Главная"),
    DOWNLOADS("downloads", "Загрузки"),
    SETTINGS("settings", "Настройки")
}

class MainActivity : ComponentActivity() {

    private var pendingTab = mutableStateOf<String?>(null)
    private var pendingUrl = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeIntent(intent)

        val app = application as FlowDlApp

        setContent {
            val settings by app.settingsRepository.settings.collectAsState(initial = AppSettings())
            val downloads by app.downloadRepository.allDownloads.collectAsState(initial = emptyList())

            FlowDlTheme(
                themeMode = settings.themeMode,
                dynamicColors = settings.dynamicColors
            ) {
                MainContent(
                    app = app,
                    settings = settings,
                    downloads = downloads,
                    requestedTab = pendingTab.value,
                    onRequestedTabConsumed = { pendingTab.value = null },
                    requestedUrl = pendingUrl.value,
                    onRequestedUrlConsumed = { pendingUrl.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        consumeIntent(intent)
    }

    private fun consumeIntent(intent: Intent?) {
        intent?.getStringExtra(EXTRA_OPEN_TAB)?.let { pendingTab.value = it }
        intent?.getStringExtra(EXTRA_INITIAL_URL)?.let { pendingUrl.value = it }
    }

    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        const val EXTRA_INITIAL_URL = "extra_initial_url"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainContent(
    app: FlowDlApp,
    settings: AppSettings,
    downloads: List<com.flowdl.app.data.db.DownloadEntity>,
    requestedTab: String?,
    onRequestedTabConsumed: () -> Unit,
    requestedUrl: String?,
    onRequestedUrlConsumed: () -> Unit
) {
    val context = LocalContext.current
    var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {}

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(requestedTab) {
        when (requestedTab) {
            "downloads" -> {
                currentTab = MainTab.DOWNLOADS
                onRequestedTabConsumed()
            }
            "settings" -> {
                currentTab = MainTab.SETTINGS
                onRequestedTabConsumed()
            }
            "home" -> {
                currentTab = MainTab.HOME
                onRequestedTabConsumed()
            }
        }
    }

    LaunchedEffect(requestedUrl) {
        if (!requestedUrl.isNullOrBlank()) {
            currentTab = MainTab.HOME
        }
    }

    val activeCount = downloads.count {
        it.status in setOf(
            DownloadStatus.QUEUED,
            DownloadStatus.DOWNLOADING,
            DownloadStatus.PROCESSING
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (currentTab) {
                            MainTab.HOME -> "FlowDL"
                            MainTab.DOWNLOADS -> "Загрузки"
                            MainTab.SETTINGS -> "Настройки"
                        }
                    )
                }
            )
        },
        bottomBar = {
            NavigationBar {
                MainTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = {
                            val icon = when (tab) {
                                MainTab.HOME -> Icons.Rounded.Home
                                MainTab.DOWNLOADS -> Icons.Rounded.Download
                                MainTab.SETTINGS -> Icons.Rounded.Settings
                            }
                            if (tab == MainTab.DOWNLOADS && activeCount > 0) {
                                BadgedBox(badge = { Badge { Text(activeCount.toString()) } }) {
                                    Icon(icon, contentDescription = tab.label)
                                }
                            } else {
                                Icon(icon, contentDescription = tab.label)
                            }
                        },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        androidx.compose.foundation.layout.Box(modifier = Modifier.padding(innerPadding)) {
            when (currentTab) {
                MainTab.HOME -> HomeScreen(
                    settings = settings,
                    repository = app.downloadRepository,
                    initialUrl = requestedUrl,
                    onInitialUrlConsumed = onRequestedUrlConsumed,
                    onNavigateToDownloads = { currentTab = MainTab.DOWNLOADS }
                )
                MainTab.DOWNLOADS -> DownloadsScreen(
                    downloads = downloads,
                    repository = app.downloadRepository
                )
                MainTab.SETTINGS -> SettingsScreen(
                    settings = settings,
                    settingsRepository = app.settingsRepository,
                    repository = app.downloadRepository
                )
            }
        }
    }
}
