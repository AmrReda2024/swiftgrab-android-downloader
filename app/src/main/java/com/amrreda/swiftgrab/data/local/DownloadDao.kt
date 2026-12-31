package com.amrreda.swiftgrab.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {

    @Transaction
    @Query("SELECT * FROM download_tasks WHERE isVault = 0 ORDER BY createdAtMillis DESC")
    fun observePublicTasks(): Flow<List<TaskWithSegments>>

    @Transaction
    @Query("SELECT * FROM download_tasks WHERE isVault = 1 ORDER BY createdAtMillis DESC")
    fun observeVaultTasks(): Flow<List<TaskWithSegments>>

    @Transaction
    @Query("SELECT * FROM download_tasks ORDER BY createdAtMillis DESC")
    fun observeAllTasks(): Flow<List<TaskWithSegments>>

    @Transaction
    @Query("SELECT * FROM download_tasks WHERE id = :taskId")
    suspend fun getTaskWithSegments(taskId: Long): TaskWithSegments?

    @Query("SELECT * FROM download_tasks WHERE id = :taskId")
    suspend fun getTaskById(taskId: Long): DownloadTaskEntity?

    @Query("SELECT * FROM download_tasks WHERE status IN ('QUEUED', 'CONNECTING', 'DOWNLOADING', 'VERIFYING') ORDER BY createdAtMillis ASC")
    suspend fun getActiveAndQueuedTasks(): List<DownloadTaskEntity>

    @Query("SELECT * FROM download_tasks WHERE status = 'SCHEDULED' AND (scheduledAtMillis > 0 AND scheduledAtMillis <= :nowMillis)")
    suspend fun getDueScheduledTasks(nowMillis: Long): List<DownloadTaskEntity>

    @Query("SELECT * FROM download_tasks WHERE status = 'SCHEDULED' AND nightQueueOnly = 1")
    suspend fun getNightQueueTasks(): List<DownloadTaskEntity>

    @Query("SELECT * FROM download_tasks WHERE isVault = 0 AND status = 'COMPLETED' ORDER BY completedAtMillis DESC")
    suspend fun getCompletedPublicTasks(): List<DownloadTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: DownloadTaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<DownloadTaskEntity>): List<Long>

    @Update
    suspend fun updateTask(task: DownloadTaskEntity)

    @Query("UPDATE download_tasks SET status = :status, speedBytesPerSec = :speed, etaSeconds = :eta, errorMessage = :error, updatedAtMillis = :updatedAt WHERE id = :taskId")
    suspend fun updateTaskStatus(
        taskId: Long,
        status: String,
        speed: Long = 0L,
        eta: Long = -1L,
        error: String = "",
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE download_tasks SET downloadedBytes = :downloaded, totalBytes = :total, speedBytesPerSec = :speed, etaSeconds = :eta, supportsRange = :supportsRange, updatedAtMillis = :updatedAt WHERE id = :taskId")
    suspend fun updateTaskProgress(
        taskId: Long,
        downloaded: Long,
        total: Long,
        speed: Long,
        eta: Long,
        supportsRange: Boolean,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM download_tasks WHERE id = :taskId")
    suspend fun deleteTaskById(taskId: Long)

    @Query("DELETE FROM download_tasks WHERE isVault = 0 AND status = 'COMPLETED'")
    suspend fun deleteCompletedPublicTasks()

    // Segments
    @Query("SELECT * FROM download_segments WHERE taskId = :taskId ORDER BY segmentIndex ASC")
    suspend fun getSegmentsForTask(taskId: Long): List<DownloadSegmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSegments(segments: List<DownloadSegmentEntity>)

    @Query("UPDATE download_segments SET downloadedBytes = :downloaded, isCompleted = :isCompleted WHERE id = :segmentId")
    suspend fun updateSegmentProgress(segmentId: Long, downloaded: Long, isCompleted: Boolean)

    @Query("DELETE FROM download_segments WHERE taskId = :taskId")
    suspend fun deleteSegmentsForTask(taskId: Long)

    // Bookmarks
    @Query("SELECT * FROM browser_bookmarks ORDER BY createdAtMillis DESC")
    fun observeBookmarks(): Flow<List<BrowserBookmarkEntity>>

    @Query("SELECT COUNT(*) FROM browser_bookmarks")
    suspend fun countBookmarks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BrowserBookmarkEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmarks(bookmarks: List<BrowserBookmarkEntity>)

    @Query("DELETE FROM browser_bookmarks WHERE url = :url")
    suspend fun deleteBookmarkByUrl(url: String)

    @Query("DELETE FROM browser_bookmarks WHERE id = :id")
    suspend fun deleteBookmarkById(id: Long)
}
