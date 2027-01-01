<div align="center">

# FlowDL

**Минималистичный Android-загрузчик видео и аудио с YouTube в стиле Material You**

[🇷🇺 Русский](README.md) · [🇬🇧 English](README.en.md)

[![Release](https://img.shields.io/github/v/release/zuikovt777-prog/FlowDL?style=flat-square&color=4259A8&label=Release)](https://github.com/zuikovt777-prog/FlowDL/releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/zuikovt777-prog/FlowDL/build.yml?branch=main&style=flat-square&label=CI%20Build)](https://github.com/zuikovt777-prog/FlowDL/actions)
[![Platform](https://img.shields.io/badge/Android-7.0%2B%20(API%2024%E2%80%9335)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/zuikovt777-prog/FlowDL/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square)](https://developer.android.com/jetpack/compose)
[![License](https://img.shields.io/github/license/zuikovt777-prog/FlowDL?style=flat-square)](LICENSE)

[**Скачать APK**](https://github.com/zuikovt777-prog/FlowDL/releases/latest) · [Возможности](#-возможности) · [Как это работает](#-как-это-работает) · [Установка](#-установка) · [FAQ и решения проблем](#-частые-вопросы-и-решения-проблем)

</div>

---

## О проекте

**FlowDL** — современное Android-приложение с открытым исходным кодом для скачивания видео и аудио с YouTube прямо на смартфон. Интерфейс выполнен в минималистичном стиле **Material You** (с поддержкой динамических цветов Android 12+ и светлой/тёмной/системной темы), а под капотом работают проверенные инструменты **`yt-dlp`** и **`FFmpeg`** через [`youtubedl-android`](https://github.com/junkfood02/youtubedl-android).

Никакой рекламы, подписок и лишних серверов — вся обработка, склейка потоков и перекодирование происходят **локально на вашем устройстве**.

---

## ✨ Возможности

| Категория | Что умеет FlowDL |
| :--- | :--- |
| **Качество видео** | Выбор разрешения от **144p до 4K (2160p)** или «Макс. доступное» |
| **Режимы загрузки** | **Видео + звук**, **Только видео**, **Только звук** |
| **Контейнеры и форматы** | Видео: `MP4`, `MKV`, `WebM` · Аудио: `MP3`, `M4A`, `Opus` |
| **Битрейт аудио** | `64`, `96`, `128`, `192`, `256`, `320 kbps` или «Макс.» |
| **Регулировка FPS** | Два режима: **из потока** (24/30/60/Авто — быстро, без потерь) и **перекодирование через FFmpeg** (любой FPS от `10` до `120` с пресетами `15/24/25/30/48/50/60`) |
| **Меню «Поделиться»** | Нажмите *Поделиться* в YouTube → **«Скачать в FlowDL»**: откроется компактное окно прямо поверх YouTube без перехода в приложение |
| **Выбор папки сохранения** | Через системный **Storage Access Framework** (`OpenDocumentTree`); по умолчанию — `Downloads/FlowDL` |
| **Очередь и история** | Foreground-сервис с уведомлением о прогрессе, **пауза/продолжение** (`--continue`), отмена, повтор при ошибке, фильтры, открытие и отправка файлов |
| **Плейлисты и субтитры** | Скачивание плейлиста целиком или диапазона (например `1-5`), субтитры — встраивание в видео или сохранение в `.srt` |
| **Метаданные и обложки** | Автоматическое встраивание названия, автора, глав и обложки (для поддерживаемых контейнеров) |
| **Обновление `yt-dlp`** | Прямо из настроек (по умолчанию канал **`Nightly`**, также доступен **`Stable`**), с таймаутом 60 с, отменой и очисткой кэша |
| **18+ и защита от ботов** | Встроенный вход в аккаунт YouTube (WebView → Netscape cookies), импорт `cookies.txt`, автоповтор с fallback-клиентами и переключатель **IPv4 (`-4`)** |
| **Дизайн Material You** | Jetpack Compose + Material 3, динамическая палитра Android 12+, тёмная / светлая / системная темы |

---

## 📥 Установка

Перейдите на страницу [**Releases**](https://github.com/zuikovt777-prog/FlowDL/releases/latest) и скачайте APK под архитектуру вашего устройства:

| Файл | Размер | Для каких устройств |
| :--- | :---: | :--- |
| **`app-arm64-v8a-release.apk`** | ~64 МБ | **Рекомендуется.** Большинство современных смартфонов (ARM64) |
| `app-armeabi-v7a-release.apk` | ~58 МБ | Старые 32-битные Android-устройства |
| `app-x86_64-release.apk` | ~67 МБ | Эмуляторы и устройства на x86_64 |
| `app-universal-release.apk` | ~203 МБ | Универсальный пакет со всеми архитектурами |

**Шаги установки:**
1. Скачайте подходящий APK и откройте его на телефоне.
2. При запросе разрешите установку из этого источника («Неизвестные источники»).
3. На Android 13+ при первом запуске разрешите уведомления, чтобы видеть прогресс фоновых загрузок и кнопки управления.

---

## 🚀 Как пользоваться

### Способ 1 — прямо из YouTube («Поделиться»)
1. В приложении YouTube нажмите **«Поделиться»** под видео.
2. Выберите **«Скачать в FlowDL»**.
3. Поверх YouTube появится компактное окно с превью ролика, выбором режима, разрешения, битрейта, контейнера и FPS.
4. Нажмите **«Скачать»** — загрузка пойдёт в фоне с уведомлением.

### Способ 2 — по ссылке в приложении
1. Откройте **FlowDL** и нажмите **«Вставить»** (или вставьте ссылку вручную).
2. Нажмите **«Форматы»**, чтобы подгрузить превью, доступные разрешения, FPS и субтитры.
3. Настройте параметры (включая путь сохранения, плейлист, субтитры, метаданные и обложку) и нажмите **«Скачать»**.

### Видео с проверкой возраста (18+) и запросом входа
Если YouTube отвечает *"Sign in to confirm your age"* или *"confirm you're not a bot"*:
1. Откройте **Настройки → Cookies YouTube (18+ / вход)** (или нажмите **«Войти»** прямо на карточке с ошибкой).
2. Авторизуйтесь через встроенное окно **«Войти в YouTube»** и нажмите **«Сохранить»** — либо импортируйте готовый файл **`cookies.txt`** в формате Netscape.
3. Cookies хранятся **только локально** во внутреннем хранилище приложения (`filesDir/youtube_cookies.txt`) и никуда не отправляются, кроме запросов `yt-dlp` к YouTube. Удалить их можно в любой момент кнопкой **«Выйти и удалить cookies»**.

---

## ⚙️ Как это работает

```mermaid
flowchart LR
    A["YouTube / ссылка / Share Sheet"] --> B["HomeScreen / ShareActivity"]
    B --> C["YtDlpEngine\n(метаданные и команды)"]
    C --> D["DownloadRepository\n+ Room DB (очередь и история)"]
    D --> E["DownloadService\n(Foreground Service + уведомления)"]
    E --> F["youtubedl-android\n(yt-dlp + Python + FFmpeg)"]
    F --> G["Изолированная staging-папка\n(поддержка --continue / паузы)"]
    G --> H["StorageHelper\n(MediaStore Downloads / SAF папка)"]
```

### Ключевые технические решения
- **Корректная склейка видео + звука**: селектор форматов в `YtDlpEngine` использует явную группировку в скобках `($videoSelector)+($audioSelector)/best...` (в `yt-dlp` оператор `+` имеет более высокий приоритет, чем `/`). Для контейнера `MP4` приоритетно выбирается аудио `m4a`/AAC для максимальной совместимости со всеми Android-плеерами.
- **Два режима FPS**:
  - *Из потока* — фильтрация `[fps<=N]` при выборе потока (мгновенно и без потери качества).
  - *Перекодирование (FFmpeg)* — промежуточное слияние в другой контейнер и гарантированный запуск `VideoConvertor` (`--recode-video`) с заданным `-r <fps>` (`libx264` для `MP4`/`MKV` и `libvpx-vp9` для `WebM`).
- **Надёжное сохранение на Android 7–15**: `yt-dlp` работает в приватной staging-папке (что исключает ошибки доступа Scoped Storage при склейке, встраивании обложек и возобновлении `.part`-файлов), а после завершения `StorageHelper` аккуратно переносит результат в `Downloads/FlowDL` (через `MediaStore`) или в выбранную пользователем SAF-папку (`DocumentFile`).
- **Устойчивость к ограничениям YouTube**: при `HTTP 403`, проверке возраста или антибот-проверке приложение автоматически очищает кэш (для `403`) и выполняет повторную попытку с fallback-клиентами `youtube:player_client=web_embedded,tv,web`.
- **Распаковка нативных бинарников**: в `app/build.gradle.kts` включено `packaging.jniLibs.useLegacyPackaging = true`, что необходимо `youtubedl-android` для корректного запуска Python и FFmpeg из `nativeLibraryDir`.

---

## 🛠 Технологический стек

- **Язык**: Kotlin `2.0.21`
- **UI**: Jetpack Compose (BOM `2024.12.01`), Material 3 (Material You), Coil `2.7.0`
- **Движок**: `io.github.junkfood02.youtubedl-android` (`library` + `ffmpeg` `0.18.1`)
- **Хранение данных**: Room `2.6.1` (KSP) для очереди/истории, DataStore Preferences `1.1.1` для настроек
- **Хранилище файлов**: MediaStore (Android 10+) + DocumentFile / Storage Access Framework
- **Фоновая работа**: Foreground Service (`dataSync`), Kotlin Coroutines `1.9.0`
- **Сборка и CI**: Android Gradle Plugin `8.7.3`, Gradle `8.11.1`, GitHub Actions (`compileSdk = 35`, `minSdk = 24`)

### Структура проекта

```text
app/src/main/java/com/flowdl/app/
├── FlowDlApp.kt                     # Инициализация зависимостей и каналов уведомлений
├── MainActivity.kt                  # Навигация (Главная / Загрузки / Настройки)
├── ShareActivity.kt                 # Прозрачный overlay для меню «Поделиться»
├── YouTubeLoginActivity.kt          # WebView для входа в YouTube и экспорта cookies
├── data/
│   ├── db/                          # Room: AppDatabase, DownloadDao, DownloadEntity
│   ├── engine/                      # YtDlpEngine и DownloadRepository
│   ├── model/                       # Модели данных и сериализатор параметров
│   └── prefs/                       # SettingsRepository (DataStore)
├── service/
│   └── DownloadService.kt           # Foreground-сервис с уведомлением и действиями
├── ui/
│   ├── components/                  # Общий конфигуратор форматов, FPS и превью
│   ├── screens/                     # HomeScreen, DownloadsScreen, SettingsScreen
│   └── theme/                       # Material You палитра, типографика и формы
└── util/
    ├── CookiesHelper.kt             # Экспорт/импорт Netscape cookies.txt
    ├── FormatUtils.kt               # Парсинг URL и форматирование размеров/времени
    └── StorageHelper.kt             # Работа с SAF, MediaStore, открытием и шарингом
```

---

## 💻 Сборка из исходников

### Требования
- **JDK 17** (например, Eclipse Temurin 17)
- **Android Studio** или **Android SDK 35** + Build Tools `35.0.0`
- **Gradle 8.11.1** (или встроенный в Android Studio)

### Команды
```bash
git clone https://github.com/zuikovt777-prog/FlowDL.git
cd FlowDL
# Укажите путь к SDK в local.properties (Android Studio создаст его автоматически)
gradle assembleRelease
```
Готовые APK появятся в `app/build/outputs/apk/release/`.

Также настроен workflow [**`.github/workflows/build.yml`**](.github/workflows/build.yml) — при пуше в `main` собираются Debug и Release APK, а при пуше тега `v*` автоматически создаётся GitHub Release с прикреплёнными файлами.

---

## ❓ Частые вопросы и решения проблем

- **`HTTP Error 403: Forbidden` при скачивании**  
  Перейдите в **Настройки → Движок yt-dlp**, убедитесь, что выбран канал **`Nightly`**, и нажмите **«Обновить yt-dlp»**. Если обновление зависает, попробуйте временно отключить VPN или сменить сервер. Также помогает кнопка **«Очистить кэш yt-dlp»** и переключатель **«Форсировать IPv4 (-4)»**.
- **YouTube просит подтвердить возраст или что вы не бот**  
  Войдите в аккаунт через **Настройки → Cookies YouTube (18+ / вход)** или импортируйте `cookies.txt` (экспортированный из браузера в формате Netscape).
- **Почему APK весит ~60 МБ?**  
  Внутри приложения уже встроены Python, `yt-dlp` и `FFmpeg` (благодаря чему не нужно ставить Termux или внешние утилиты). Для минимального размера скачивайте сборку `arm64-v8a`, а не `universal`.
- **Приложение не обновляется поверх старого APK**  
  Если установлена сборка с другой подписью (например, из GitHub Actions поверх локальной или наоборот), один раз удалите старую версию и установите новую.

---

## ⚖️ Правовое уведомление

Проект распространяется под лицензией [**MIT**](LICENSE).  
Используйте приложение исключительно для личного скачивания контента в соответствии с правилами YouTube и законодательством вашей страны. Автор не связан с YouTube / Google LLC.

---

<sub>Разработано с участием нейросети (AI).</sub>
