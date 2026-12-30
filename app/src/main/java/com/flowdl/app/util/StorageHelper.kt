package com.flowdl.app.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.FileInputStream

data class SavedFileResult(
    val uri: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val locationLabel: String
)

object StorageHelper {
    fun getDisplayNameFromTreeUri(context: Context, treeUri: Uri): String {
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val cleaned = docId.substringAfter(':').trim('/')
            if (cleaned.isNotBlank()) cleaned else {
                DocumentFile.fromTreeUri(context, treeUri)?.name ?: treeUri.lastPathSegment ?: "Выбранная папка"
            }
        }.getOrDefault("Выбранная папка")
    }

    fun detectMimeType(file: File): String {
        val ext = file.extension.lowercase()
        return when (ext) {
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "opus" -> "audio/opus"
            "srt" -> "application/x-subrip"
            "vtt" -> "text/vtt"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }
    }

    fun exportFile(
        context: Context,
        sourceFile: File,
        saveTreeUri: String?,
        savePathLabel: String,
        subFolderName: String? = null
    ): SavedFileResult {
        val mimeType = detectMimeType(sourceFile)
        val fileName = sourceFile.name
        val sizeBytes = sourceFile.length()

        if (!saveTreeUri.isNullOrBlank()) {
            val treeUri = Uri.parse(saveTreeUri)
            val rootDir = DocumentFile.fromTreeUri(context, treeUri)
            if (rootDir != null && rootDir.canWrite()) {
                val targetDir = if (!subFolderName.isNullOrBlank()) {
                    val safeSub = sanitizeName(subFolderName)
                    rootDir.findFile(safeSub)?.takeIf { it.isDirectory }
                        ?: rootDir.createDirectory(safeSub)
                        ?: rootDir
                } else {
                    rootDir
                }

                // Avoid collisions cleanly
                val existing = targetDir.findFile(fileName)
                val finalName = if (existing != null) {
                    uniqueName(targetDir, fileName)
                } else {
                    fileName
                }

                val destDoc = targetDir.createFile(mimeType, finalName)
                    ?: error("Не удалось создать файл в выбранной папке")

                context.contentResolver.openOutputStream(destDoc.uri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                } ?: error("Не удалось открыть поток записи для выбранной папки")

                return SavedFileResult(
                    uri = destDoc.uri.toString(),
                    fileName = finalName,
                    mimeType = mimeType,
                    sizeBytes = sizeBytes,
                    locationLabel = if (!subFolderName.isNullOrBlank()) "$savePathLabel/${sanitizeName(subFolderName)}" else savePathLabel
                )
            }
        }

        // Default fallback: Downloads/FlowDL via MediaStore (Android 10+) or public dir (Android 7–9)
        return saveToDownloads(context, sourceFile, mimeType, subFolderName)
    }

    private fun saveToDownloads(
        context: Context,
        sourceFile: File,
        mimeType: String,
        subFolderName: String?
    ): SavedFileResult {
        val safeSub = subFolderName?.takeIf { it.isNotBlank() }?.let { "/${sanitizeName(it)}" }.orEmpty()
        val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/FlowDL$safeSub"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, sourceFile.name)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Не удалось сохранить файл в Downloads")

            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            } ?: error("Не удалось записать файл в Downloads")

            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)

            SavedFileResult(
                uri = uri.toString(),
                fileName = sourceFile.name,
                mimeType = mimeType,
                sizeBytes = sourceFile.length(),
                locationLabel = "Downloads/FlowDL$safeSub"
            )
        } else {
            @Suppress("DEPRECATION")
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val targetDir = File(downloadsDir, "FlowDL$safeSub").apply { mkdirs() }
            val destFile = resolveUniqueFile(targetDir, sourceFile.name)
            sourceFile.copyTo(destFile, overwrite = false)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destFile)
            SavedFileResult(
                uri = uri.toString(),
                fileName = destFile.name,
                mimeType = mimeType,
                sizeBytes = destFile.length(),
                locationLabel = "Downloads/FlowDL$safeSub"
            )
        }
    }

    private fun uniqueName(dir: DocumentFile, original: String): String {
        val dot = original.lastIndexOf('.')
        val base = if (dot > 0) original.substring(0, dot) else original
        val ext = if (dot > 0) original.substring(dot) else ""
        var index = 1
        while (dir.findFile("$base ($index)$ext") != null && index < 500) {
            index++
        }
        return "$base ($index)$ext"
    }

    private fun resolveUniqueFile(dir: File, original: String): File {
        val candidate = File(dir, original)
        if (!candidate.exists()) return candidate
        val dot = original.lastIndexOf('.')
        val base = if (dot > 0) original.substring(0, dot) else original
        val ext = if (dot > 0) original.substring(dot) else ""
        var index = 1
        while (File(dir, "$base ($index)$ext").exists() && index < 500) {
            index++
        }
        return File(dir, "$base ($index)$ext")
    }

    fun sanitizeName(name: String): String {
        return name.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().take(80).ifBlank { "Playlist" }
    }

    fun openFile(context: Context, uriString: String, mimeType: String?) {
        val uri = Uri.parse(uriString)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Открыть файл").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    fun shareFile(context: Context, uriString: String, mimeType: String?) {
        val uri = Uri.parse(uriString)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType ?: "*/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Поделиться файлом").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
