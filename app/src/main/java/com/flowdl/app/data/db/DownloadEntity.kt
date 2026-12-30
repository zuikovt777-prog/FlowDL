package com.flowdl.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.flowdl.app.data.model.DownloadStatus

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val uploader: String,
    val thumbnailUrl: String?,
    val formatSummary: String,
    val modeName: String,
    val optionsJson: String,
    val status: DownloadStatus,
    val progress: Float = 0f,
    val etaSeconds: Long = -1L,
    val lastLine: String = "",
    val outputUri: String? = null,
    val outputFileName: String? = null,
    val outputMimeType: String? = null,
    val outputLocationLabel: String = "Downloads/FlowDL",
    val fileSizeBytes: Long = 0L,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
