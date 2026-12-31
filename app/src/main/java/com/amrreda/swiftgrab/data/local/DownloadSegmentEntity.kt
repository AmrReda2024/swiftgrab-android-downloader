package com.amrreda.swiftgrab.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "download_segments",
    foreignKeys = [
        ForeignKey(
            entity = DownloadTaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["taskId"])]
)
data class DownloadSegmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val taskId: Long,
    val segmentIndex: Int,
    val startByte: Long,
    val endByte: Long, // -1 means unknown length single-stream download
    val downloadedBytes: Long = 0L,
    val isCompleted: Boolean = false
) {
    val totalBytes: Long
        get() = if (endByte >= startByte) (endByte - startByte + 1L) else -1L

    val progressFraction: Float
        get() = when {
            isCompleted -> 1f
            totalBytes > 0L -> (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }
}
