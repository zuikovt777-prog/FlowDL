package com.flowdl.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.TypeConverter
import com.flowdl.app.data.model.DownloadStatus
import kotlinx.coroutines.flow.Flow

class DownloadConverters {
    @TypeConverter
    fun fromStatus(status: DownloadStatus): String = status.name

    @TypeConverter
    fun toStatus(value: String): DownloadStatus =
        runCatching { DownloadStatus.valueOf(value) }.getOrDefault(DownloadStatus.FAILED)
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status IN ('QUEUED', 'DOWNLOADING', 'PROCESSING', 'PAUSED') ORDER BY createdAt ASC")
    fun observeActive(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE status IN ('DOWNLOADING', 'PROCESSING')")
    suspend fun getRunning(): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE status = 'QUEUED' ORDER BY createdAt ASC")
    suspend fun getQueued(): List<DownloadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadEntity)

    @Query("UPDATE downloads SET status = :status, progress = :progress, etaSeconds = :eta, lastLine = :line, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateProgress(
        id: String,
        status: DownloadStatus,
        progress: Float,
        eta: Long,
        line: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE downloads SET status = :status, errorMessage = :error, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStatus(
        id: String,
        status: DownloadStatus,
        error: String? = null,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE downloads SET status = 'COMPLETED', progress = 100, etaSeconds = 0, outputUri = :uri, outputFileName = :fileName, outputMimeType = :mimeType, fileSizeBytes = :sizeBytes, errorMessage = NULL, lastLine = :lastLine, updatedAt = :updatedAt WHERE id = :id")
    suspend fun markCompleted(
        id: String,
        uri: String?,
        fileName: String?,
        mimeType: String?,
        sizeBytes: Long,
        lastLine: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE downloads SET title = :title, uploader = :uploader, thumbnailUrl = :thumbnailUrl, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateMetadata(
        id: String,
        title: String,
        uploader: String,
        thumbnailUrl: String?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM downloads WHERE status IN ('COMPLETED', 'FAILED', 'CANCELLED')")
    suspend fun clearFinished()
}
