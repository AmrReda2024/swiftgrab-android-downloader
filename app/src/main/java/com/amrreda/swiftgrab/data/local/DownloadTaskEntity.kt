package com.amrreda.swiftgrab.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.amrreda.swiftgrab.data.model.DownloadCategory
import com.amrreda.swiftgrab.data.model.DownloadStatus

@Entity(tableName = "download_tasks")
data class DownloadTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val url: String,
    val finalUrl: String = "",
    val fileName: String,
    val mimeType: String = "application/octet-stream",
    val category: String = DownloadCategory.OTHER.name,
    val status: String = DownloadStatus.QUEUED.name,
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long = -1L,
    val segmentCount: Int = 8,
    val supportsRange: Boolean = false,
    val isVault: Boolean = false,
    val localFilePath: String = "",
    val publicContentUri: String = "",
    val expectedChecksum: String = "",
    val md5Hash: String = "",
    val sha256Hash: String = "",
    val checksumMatched: Boolean? = null,
    val referer: String = "",
    val cookies: String = "",
    val userAgent: String = "",
    val scheduledAtMillis: Long = 0L,
    val nightQueueOnly: Boolean = false,
    val errorMessage: String = "",
    val retryCount: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val completedAtMillis: Long = 0L
) {
    val categoryEnum: DownloadCategory
        get() = runCatching { DownloadCategory.valueOf(category) }.getOrDefault(DownloadCategory.OTHER)

    val statusEnum: DownloadStatus
        get() = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.QUEUED)

    val progressFraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}
