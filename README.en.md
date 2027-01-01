<div align="center">

# FlowDL

**Minimalist Material You YouTube video & audio downloader for Android**

[🇷🇺 Русский](README.md) · [🇬🇧 English](README.en.md)

[![Release](https://img.shields.io/github/v/release/zuikovt777-prog/FlowDL?style=flat-square&color=4259A8&label=Release)](https://github.com/zuikovt777-prog/FlowDL/releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/zuikovt777-prog/FlowDL/build.yml?branch=main&style=flat-square&label=CI%20Build)](https://github.com/zuikovt777-prog/FlowDL/actions)
[![Platform](https://img.shields.io/badge/Android-7.0%2B%20(API%2024%E2%80%9335)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/zuikovt777-prog/FlowDL/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square)](https://developer.android.com/jetpack/compose)
[![License](https://img.shields.io/github/license/zuikovt777-prog/FlowDL?style=flat-square)](LICENSE)

[**Download APK**](https://github.com/zuikovt777-prog/FlowDL/releases/latest) · [Features](#-features) · [How It Works](#-how-it-works) · [Installation](#-installation) · [Troubleshooting](#-troubleshooting--faq)

</div>

---

## About

**FlowDL** is a modern, open-source Android app for downloading video and audio from YouTube directly to your phone. It features a clean **Material You** UI (dynamic colors on Android 12+ and light / dark / system themes) powered by **`yt-dlp`** and **`FFmpeg`** via [`youtubedl-android`](https://github.com/junkfood02/youtubedl-android).

No ads, no subscriptions, no third-party servers — stream extraction, muxing, and transcoding happen **locally on your device**.

> **Note:** The app interface is currently in **Russian**.

---

## ✨ Features

| Category | Capabilities |
| :--- | :--- |
| **Video Resolution** | Select from **144p up to 4K (2160p)**, or pick "Best available" |
| **Download Modes** | **Video + audio**, **Video only**, **Audio only** |
| **Containers & Formats** | Video: `MP4`, `MKV`, `WebM` · Audio: `MP3`, `M4A`, `Opus` |
| **Audio Bitrate** | `64`, `96`, `128`, `192`, `256`, `320 kbps`, or "Best" |
| **FPS Control** | Two modes: **stream FPS** (24/30/60/Auto — fast & lossless) and **FFmpeg re-encode** (custom `10–120 fps` with `15/24/25/30/48/50/60` presets) |
| **Android Share Sheet** | Tap *Share* in YouTube → **FlowDL** to open a compact Material You bottom sheet directly over YouTube |
| **Custom Save Path** | Choose any folder using the system **Storage Access Framework** (`OpenDocumentTree`); defaults to `Downloads/FlowDL` |
| **Queue & History** | Foreground service with progress notification, **pause/resume** (`--continue`), cancel, retry, status filters, open & share files |
| **Playlists & Subtitles** | Download full playlists or ranges (e.g. `1-5`); embed subtitles or save standalone `.srt` files |
| **Metadata & Cover Art** | Embed title, uploader, chapters, and thumbnail (for supported containers) |
| **Built-in `yt-dlp` Updater** | Update directly in Settings (**`Nightly`** by default, **`Stable`** also available) with a 60s timeout, cancel button, and cache clear |
| **Age-Gate & Bot Checks** | Built-in YouTube sign-in WebView (exports Netscape cookies), `cookies.txt` import, automatic fallback client retries, and **Force IPv4 (`-4`)** toggle |
| **Material You UI** | Jetpack Compose + Material 3, dynamic colors (Android 12+), light / dark / system themes |

---

## 📥 Installation

Go to [**Releases**](https://github.com/zuikovt777-prog/FlowDL/releases/latest) and download the APK matching your device architecture:

| File | Size | Target devices |
| :--- | :---: | :--- |
| **`app-arm64-v8a-release.apk`** | ~64 MB | **Recommended.** Most modern Android phones (ARM64) |
| `app-armeabi-v7a-release.apk` | ~58 MB | Older 32-bit Android devices |
| `app-x86_64-release.apk` | ~67 MB | Emulators and x86_64 devices |
| `app-universal-release.apk` | ~203 MB | Universal APK containing all ABIs |

**Install steps:**
1. Download the APK and open it on your Android device.
2. Allow installation from your browser/file manager if prompted ("Unknown sources").
3. On Android 13+, grant notification permission on first launch to see background progress and pause/cancel controls.

---

## 🚀 Usage

### Option 1 — Share directly from YouTube
1. In the YouTube app, tap **Share** on any video.
2. Choose **Скачать в FlowDL**.
3. A compact bottom sheet appears directly over YouTube where you can pick mode, resolution, audio bitrate, container, and FPS.
4. Tap **Download** — it runs in the background with a live progress notification.

### Option 2 — Paste a link inside the app
1. Open **FlowDL** and paste a YouTube video or playlist link.
2. Tap **Formats** to fetch the preview, available resolutions, stream FPS, and subtitles.
3. Adjust settings (including save folder, playlist range, subtitles, metadata, thumbnail) and tap **Download**.

### Age-restricted (18+) & sign-in checks
If YouTube returns *"Sign in to confirm your age"* or *"confirm you're not a bot"*:
1. Open **Settings → Cookies YouTube (18+ / вход)** (or tap the **Sign in** button right on the failed download card).
2. Sign in via the embedded WebView and tap **Save**, or import an existing Netscape-format **`cookies.txt`** file.
3. Cookies are stored **strictly locally** inside app-private storage (`filesDir/youtube_cookies.txt`) and are only passed to `yt-dlp` when talking to YouTube. You can remove them anytime with **Logout & delete cookies**.

---

## ⚙️ How It Works

```mermaid
flowchart LR
    A["YouTube / URL / Share Sheet"] --> B["HomeScreen / ShareActivity"]
    B --> C["YtDlpEngine\n(metadata & command builder)"]
    C --> D["DownloadRepository\n+ Room DB (queue & history)"]
    D --> E["DownloadService\n(Foreground Service + notifications)"]
    E --> F["youtubedl-android\n(yt-dlp + Python + FFmpeg)"]
    F --> G["Isolated staging dir\n(--continue / pause support)"]
    G --> H["StorageHelper\n(MediaStore Downloads / SAF folder)"]
```

### Key Technical Details
- **Reliable Video + Audio muxing**: `YtDlpEngine` explicitly parenthesizes format selectors `($videoSelector)+($audioSelector)/best...` (in `yt-dlp`, `+` binds tighter than `/`). For `MP4`, it prioritizes `m4a`/AAC audio streams for universal playback across Android players.
- **Dual FPS modes**:
  - *Stream FPS* — filters `[fps<=N]` directly during format selection (instant, zero quality loss).
  - *FFmpeg Re-encode* — merges into an alternate intermediate container so `yt-dlp`'s `VideoConvertor` (`--recode-video`) always executes with `-r <fps>` (`libx264` for `MP4`/`MKV`, `libvpx-vp9` for `WebM`).
- **Scoped Storage safe (Android 7–15)**: `yt-dlp` downloads and post-processes inside an app-private staging directory (ensuring muxing, thumbnail embedding, and `.part` resume always succeed). Once finished, `StorageHelper` exports files to `Downloads/FlowDL` (`MediaStore`) or the user-selected SAF folder (`DocumentFile`).
- **Restriction resilience**: On `HTTP 403`, age-gate, or bot-check errors, the app clears cache (for `403`) and automatically retries once with `youtube:player_client=web_embedded,tv,web`.
- **Native binary extraction**: `packaging.jniLibs.useLegacyPackaging = true` is configured in `app/build.gradle.kts` so `youtubedl-android` can extract and execute bundled Python and FFmpeg binaries from `nativeLibraryDir`.

---

## 🛠 Tech Stack

- **Language**: Kotlin `2.0.21`
- **UI**: Jetpack Compose (BOM `2024.12.01`), Material 3 (Material You), Coil `2.7.0`
- **Engine**: `io.github.junkfood02.youtubedl-android` (`library` + `ffmpeg` `0.18.1`)
- **Persistence**: Room `2.6.1` (KSP) for queue/history, DataStore Preferences `1.1.1` for settings
- **Storage**: MediaStore (Android 10+) + DocumentFile / Storage Access Framework
- **Background work**: Foreground Service (`dataSync`), Kotlin Coroutines `1.9.0`
- **Build & CI**: Android Gradle Plugin `8.7.3`, Gradle `8.11.1`, GitHub Actions (`compileSdk = 35`, `minSdk = 24`)

### Project Structure

```text
app/src/main/java/com/flowdl/app/
├── FlowDlApp.kt                     # App initialization & notification channels
├── MainActivity.kt                  # Main navigation (Home / Downloads / Settings)
├── ShareActivity.kt                 # Translucent Share Sheet bottom-sheet overlay
├── YouTubeLoginActivity.kt          # Embedded WebView login & cookie exporter
├── data/
│   ├── db/                          # Room: AppDatabase, DownloadDao, DownloadEntity
│   ├── engine/                      # YtDlpEngine & DownloadRepository
│   ├── model/                       # Data models & options serializer
│   └── prefs/                       # SettingsRepository (DataStore)
├── service/
│   └── DownloadService.kt           # Foreground service with progress & actions
├── ui/
│   ├── components/                  # Shared format/FPS configurator & preview card
│   ├── screens/                     # HomeScreen, DownloadsScreen, SettingsScreen
│   └── theme/                       # Material You palette, typography & shapes
└── util/
    ├── CookiesHelper.kt             # Netscape cookies.txt import/export helper
    ├── FormatUtils.kt               # URL extractor & duration/size formatting
    └── StorageHelper.kt             # SAF, MediaStore, open & share helpers
```

---

## 💻 Building from Source

### Prerequisites
- **JDK 17** (e.g., Eclipse Temurin 17)
- **Android Studio** or **Android SDK 35** + Build Tools `35.0.0`
- **Gradle 8.11.1** (or Android Studio's integrated Gradle)

### Build commands
```bash
git clone https://github.com/zuikovt777-prog/FlowDL.git
cd FlowDL
# Point sdk.dir in local.properties to your Android SDK (Android Studio does this automatically)
gradle assembleRelease
```
Built APKs are written to `app/build/outputs/apk/release/`.

A ready-to-use GitHub Actions workflow is included at [`.github/workflows/build.yml`](.github/workflows/build.yml): pushes to `main` build Debug & Release APKs, and pushing a `v*` tag automatically publishes a GitHub Release with attached APKs.

---

## ❓ Troubleshooting & FAQ

- **`HTTP Error 403: Forbidden` while downloading**  
  Go to **Settings → yt-dlp Engine**, keep the **`Nightly`** channel selected, and tap **Update yt-dlp**. If updating stalls, try temporarily disabling your VPN or switching servers. Clearing the `yt-dlp` cache and toggling **Force IPv4 (`-4`)** can also help.
- **YouTube asks to confirm age or that you're not a bot**  
  Sign in via **Settings → Cookies YouTube** or import a Netscape-format `cookies.txt` file exported from your browser.
- **Why is the APK ~60 MB?**  
  Python, `yt-dlp`, and `FFmpeg` are bundled inside the app so no Termux or external tools are required. Grab `arm64-v8a` instead of `universal` for the smallest install.
- **Update fails to install over an older APK**  
  If the previous build was signed with a different key (e.g. GitHub Actions vs. local debug key), uninstall it once before installing the new build.

---

## ⚖️ License & Disclaimer

Licensed under the [**MIT License**](LICENSE).  
Please use this software only for personal downloads in compliance with YouTube's Terms of Service and your local laws. This project is not affiliated with YouTube or Google LLC.

---

<sub>Created with the assistance of a neural network (AI).</sub>
