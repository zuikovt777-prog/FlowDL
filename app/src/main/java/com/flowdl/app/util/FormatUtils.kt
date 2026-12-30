package com.flowdl.app.util

import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object UrlUtils {
    private val URL_REGEX = Regex("""https?://[^\s"'<>]+""")

    fun extractUrl(rawText: String?): String? {
        if (rawText.isNullOrBlank()) return null
        val match = URL_REGEX.find(rawText) ?: return null
        return match.value.trimEnd('.', ',', ';', ')')
    }

    fun looksLikePlaylist(url: String): Boolean {
        return url.contains("list=", ignoreCase = true) ||
            url.contains("/playlist", ignoreCase = true)
    }
}

object FormatUtils {
    fun formatDuration(seconds: Long): String {
        if (seconds <= 0) return ""
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%d:%02d", m, s)
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return ""
        val units = arrayOf("Б", "КБ", "МБ", "ГБ", "ТБ")
        val group = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(group.toDouble())
        return if (group == 0) {
            "${bytes} Б"
        } else {
            String.format(Locale.US, "%.1f %s", value, units[group])
        }
    }

    fun formatEta(seconds: Long): String {
        if (seconds < 0) return ""
        return when {
            seconds < 60 -> "${seconds} с"
            seconds < 3600 -> "${seconds / 60} мин ${seconds % 60} с"
            else -> "${seconds / 3600} ч ${(seconds % 3600) / 60} мин"
        }
    }
}
