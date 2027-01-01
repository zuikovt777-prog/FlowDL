package com.flowdl.app.util

import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import java.io.File

object CookiesHelper {
    private const val COOKIES_FILE_NAME = "youtube_cookies.txt"

    fun getCookiesFile(context: Context): File = File(context.filesDir, COOKIES_FILE_NAME)

    fun hasCookies(context: Context): Boolean {
        val file = getCookiesFile(context)
        return file.exists() && file.length() > 20L
    }

    fun clearCookies(context: Context) {
        runCatching {
            val file = getCookiesFile(context)
            if (file.exists()) file.delete()
        }
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        }
    }

    /**
     * Imports a Netscape-format cookies.txt file chosen by the user via SAF.
     * Copies into app-private storage because yt-dlp may rewrite the cookie file on exit.
     */
    fun importFromUri(context: Context, uri: Uri): Int {
        val text = context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader(Charsets.UTF_8).readText()
        } ?: error("Не удалось прочитать выбранный файл cookies")

        val trimmed = text.trim()
        if (trimmed.isBlank()) {
            error("Выбранный файл cookies пуст")
        }

        val hasNetscapeRows = trimmed.lineSequence()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .any { it.split('\t').size >= 7 }

        val content = if (trimmed.startsWith("# Netscape HTTP Cookie File") || hasNetscapeRows) {
            if (trimmed.startsWith("# Netscape HTTP Cookie File")) trimmed else "# Netscape HTTP Cookie File\n$trimmed"
        } else {
            error("Неверный формат файла. Нужен cookies.txt в формате Netscape.")
        }

        val outFile = getCookiesFile(context)
        outFile.writeText(content + "\n", Charsets.UTF_8)

        return content.lineSequence()
            .count { it.isNotBlank() && !it.startsWith("#") && it.split('\t').size >= 7 }
    }

    /**
     * Exports cookies collected in Android WebView CookieManager into Netscape cookies.txt format.
     */
    fun exportFromWebView(context: Context): Int {
        val cm = CookieManager.getInstance()
        cm.flush()

        val domains = listOf(
            ".youtube.com" to "https://www.youtube.com",
            ".youtube.com" to "https://m.youtube.com",
            ".google.com" to "https://accounts.google.com",
            ".google.com" to "https://www.google.com",
            ".googlevideo.com" to "https://www.youtube.com"
        )

        // Keep unique (domain, name) entries
        val cookieMap = linkedMapOf<Pair<String, String>, String>()
        for ((targetDomain, url) in domains) {
            val raw = cm.getCookie(url) ?: continue
            raw.split(';').forEach { pair ->
                val eq = pair.indexOf('=')
                if (eq > 0) {
                    val name = pair.substring(0, eq).trim()
                    val value = pair.substring(eq + 1).trim()
                    if (name.isNotBlank()) {
                        cookieMap[targetDomain to name] = value
                    }
                }
            }
        }

        if (cookieMap.isEmpty()) {
            return 0
        }

        val expiryEpoch = (System.currentTimeMillis() / 1000L) + 365L * 24L * 3600L
        val sb = StringBuilder()
        sb.appendLine("# Netscape HTTP Cookie File")
        sb.appendLine("# Exported by FlowDL")
        cookieMap.forEach { (key, value) ->
            val (domain, name) = key
            // domain  includeSubdomains  path  secure  expiry  name  value
            sb.append(domain)
                .append('\t').append("TRUE")
                .append('\t').append("/")
                .append('\t').append("TRUE")
                .append('\t').append(expiryEpoch)
                .append('\t').append(name)
                .append('\t').append(value)
                .append('\n')
        }

        getCookiesFile(context).writeText(sb.toString(), Charsets.UTF_8)
        return cookieMap.size
    }

    fun hasGoogleAuthCookies(): Boolean {
        val cm = CookieManager.getInstance()
        val yt = cm.getCookie("https://www.youtube.com").orEmpty() +
            cm.getCookie("https://m.youtube.com").orEmpty()
        val google = cm.getCookie("https://accounts.google.com").orEmpty()
        val combined = "$yt;$google"
        return combined.contains("SID=") ||
            combined.contains("SAPISID=") ||
            combined.contains("__Secure-3PSID=") ||
            combined.contains("LOGIN_INFO=")
    }
}
