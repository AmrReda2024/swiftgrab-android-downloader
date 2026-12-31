package com.amrreda.swiftgrab.data.repository

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.amrreda.swiftgrab.data.local.BrowserBookmarkEntity
import com.amrreda.swiftgrab.data.local.DownloadDao
import com.amrreda.swiftgrab.data.local.DownloadSegmentEntity
import com.amrreda.swiftgrab.data.local.DownloadTaskEntity
import com.amrreda.swiftgrab.data.local.TaskWithSegments
import com.amrreda.swiftgrab.data.model.DownloadCategory
import com.amrreda.swiftgrab.data.model.DownloadStatus
import com.amrreda.swiftgrab.engine.ChecksumCalculator
import com.amrreda.swiftgrab.engine.FileCategoryDetector
import com.amrreda.swiftgrab.engine.FileHashes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class DownloadRepository(
    private val context: Context,
    private val dao: DownloadDao
) {
    fun observePublicTasks(): Flow<List<TaskWithSegments>> = dao.observePublicTasks()
    fun observeVaultTasks(): Flow<List<TaskWithSegments>> = dao.observeVaultTasks()
    fun observeAllTasks(): Flow<List<TaskWithSegments>> = dao.observeAllTasks()
    fun observeBookmarks(): Flow<List<BrowserBookmarkEntity>> = dao.observeBookmarks()

    suspend fun getTaskById(taskId: Long): DownloadTaskEntity? = dao.getTaskById(taskId)
    suspend fun getTaskWithSegments(taskId: Long): TaskWithSegments? = dao.getTaskWithSegments(taskId)
    suspend fun getActiveAndQueuedTasks(): List<DownloadTaskEntity> = dao.getActiveAndQueuedTasks()
    suspend fun getDueScheduledTasks(now: Long): List<DownloadTaskEntity> = dao.getDueScheduledTasks(now)
    suspend fun getNightQueueTasks(): List<DownloadTaskEntity> = dao.getNightQueueTasks()
    suspend fun getCompletedPublicTasks(): List<DownloadTaskEntity> = dao.getCompletedPublicTasks()

    suspend fun createTask(task: DownloadTaskEntity): Long = dao.insertTask(task)
    suspend fun updateTask(task: DownloadTaskEntity) = dao.updateTask(task)

    suspend fun updateTaskStatus(
        taskId: Long,
        status: DownloadStatus,
        speed: Long = 0L,
        eta: Long = -1L,
        error: String = ""
    ) = dao.updateTaskStatus(taskId, status.name, speed, eta, error)

    suspend fun updateTaskProgress(
        taskId: Long,
        downloaded: Long,
        total: Long,
        speed: Long,
        eta: Long,
        supportsRange: Boolean
    ) = dao.updateTaskProgress(taskId, downloaded, total, speed, eta, supportsRange)

    suspend fun getSegments(taskId: Long): List<DownloadSegmentEntity> = dao.getSegmentsForTask(taskId)
    suspend fun replaceSegments(taskId: Long, segments: List<DownloadSegmentEntity>) {
        dao.deleteSegmentsForTask(taskId)
        dao.insertSegments(segments)
    }

    suspend fun deleteTask(taskId: Long, deleteFile: Boolean) = withContext(Dispatchers.IO) {
        val task = dao.getTaskById(taskId)
        if (task != null && deleteFile) {
            if (task.localFilePath.isNotBlank()) {
                runCatching { File(task.localFilePath).delete() }
            }
            if (task.publicContentUri.isNotBlank()) {
                runCatching { context.contentResolver.delete(Uri.parse(task.publicContentUri), null, null) }
            }
        }
        dao.deleteTaskById(taskId)
    }

    suspend fun clearCompletedPublic() = dao.deleteCompletedPublicTasks()

    fun getVaultDir(): File {
        val dir = File(context.filesDir, "vault")
        if (!dir.exists()) dir.mkdirs()
        val nomedia = File(dir, ".nomedia")
        if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
        return dir
    }

    fun getActiveWorkDir(): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        val dir = File(base, "active")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getFallbackCompletedDir(category: DownloadCategory): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        val dir = File(base, "SwiftGrab/${category.folderName}")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun resolveWorkingFile(taskId: Long, fileName: String, isVault: Boolean): File {
        val clean = FileCategoryDetector.sanitizeFileName(fileName).ifBlank { "file_$taskId" }
        return if (isVault) {
            uniqueFile(getVaultDir(), clean)
        } else {
            File(getActiveWorkDir(), "task_${taskId}_$clean")
        }
    }

    private fun uniqueFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val base = fileName.substringBeforeLast('.', fileName)
        val ext = if (fileName.contains('.')) ".${fileName.substringAfterLast('.')}" else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "${base}_($counter)$ext")
            counter++
        }
        return candidate
    }

    /**
     * Exports a completed non-vault file into the device's public Downloads/SwiftGrab/<Category>/ directory.
     * Returns pair of (finalLocalFilePath, publicContentUriString).
     */
    suspend fun exportToPublicDownloads(
        workingFile: File,
        fileName: String,
        mimeType: String,
        category: DownloadCategory
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        val safeName = FileCategoryDetector.sanitizeFileName(fileName).ifBlank { workingFile.name }
        val resolvedMime = mimeType.ifBlank { FileCategoryDetector.guessMimeType(safeName) }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, resolvedMime)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/SwiftGrab/${category.folderName}")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val insertedUri = runCatching {
                resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
            }.getOrNull()

            if (insertedUri != null) {
                val copied = runCatching {
                    resolver.openOutputStream(insertedUri)?.use { out ->
                        FileInputStream(workingFile).use { input ->
                            input.copyTo(out, 64 * 1024)
                        }
                    } ?: error("Null output stream")
                    val ready = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                    resolver.update(insertedUri, ready, null, null)
                }.isSuccess

                if (copied) {
                    // Keep workingFile intact inside app-scoped storage? Better: move to app completed cache only if export fails;
                    // removing workingFile avoids duplicating huge files!
                    runCatching { workingFile.delete() }
                    return@withContext Pair("", insertedUri.toString())
                } else {
                    runCatching { resolver.delete(insertedUri, null, null) }
                }
            }
        }

        // Fallback for API 26-28 or MediaStore refusal
        val destDir = getFallbackCompletedDir(category)
        val destFile = uniqueFile(destDir, safeName)
        runCatching {
            workingFile.copyTo(destFile, overwrite = false)
            workingFile.delete()
        }.onFailure {
            return@withContext Pair(workingFile.absolutePath, "")
        }
        Pair(destFile.absolutePath, "")
    }

    /**
     * Moves a completed public task into the hidden private Vault directory (.nomedia).
     */
    suspend fun moveTaskToVault(taskId: Long): Boolean = withContext(Dispatchers.IO) {
        val task = dao.getTaskById(taskId) ?: return@withContext false
        if (task.isVault || task.statusEnum != DownloadStatus.COMPLETED) return@withContext false

        val vaultDest = uniqueFile(getVaultDir(), task.fileName)
        val copied = when {
            task.publicContentUri.isNotBlank() -> {
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(task.publicContentUri))?.use { input ->
                        FileOutputStream(vaultDest).use { out -> input.copyTo(out, 64 * 1024) }
                    } ?: error("Unable to open public URI")
                    context.contentResolver.delete(Uri.parse(task.publicContentUri), null, null)
                }.isSuccess
            }
            task.localFilePath.isNotBlank() && File(task.localFilePath).exists() -> {
                runCatching {
                    val src = File(task.localFilePath)
                    src.copyTo(vaultDest, overwrite = false)
                    src.delete()
                }.isSuccess
            }
            else -> false
        }

        if (!copied) {
            runCatching { vaultDest.delete() }
            return@withContext false
        }

        dao.updateTask(
            task.copy(
                isVault = true,
                localFilePath = vaultDest.absolutePath,
                publicContentUri = "",
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        true
    }

    /**
     * Exports a Vault file back to public Downloads and removes it from the Vault.
     */
    suspend fun exportTaskFromVault(taskId: Long): Boolean = withContext(Dispatchers.IO) {
        val task = dao.getTaskById(taskId) ?: return@withContext false
        if (!task.isVault || task.localFilePath.isBlank()) return@withContext false
        val src = File(task.localFilePath)
        if (!src.exists()) return@withContext false

        val (newPath, newUri) = exportToPublicDownloads(
            workingFile = src,
            fileName = task.fileName,
            mimeType = task.mimeType,
            category = task.categoryEnum
        )
        dao.updateTask(
            task.copy(
                isVault = false,
                localFilePath = newPath,
                publicContentUri = newUri,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        true
    }

    fun getOpenableUri(task: DownloadTaskEntity): Uri? {
        if (task.publicContentUri.isNotBlank()) {
            return Uri.parse(task.publicContentUri)
        }
        if (task.localFilePath.isNotBlank()) {
            val file = File(task.localFilePath)
            if (file.exists()) {
                return runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }.getOrNull()
            }
        }
        return null
    }

    fun createOpenIntent(task: DownloadTaskEntity): Intent? {
        val uri = getOpenableUri(task) ?: return null
        val mime = task.mimeType.ifBlank { FileCategoryDetector.guessMimeType(task.fileName) }
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createShareIntent(task: DownloadTaskEntity): Intent? {
        val uri = getOpenableUri(task) ?: return null
        val mime = task.mimeType.ifBlank { FileCategoryDetector.guessMimeType(task.fileName) }
        return Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun computeHashesForUri(uri: Uri): FileHashes? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                ChecksumCalculator.computeHashes(input)
            }
        }.getOrNull()
    }

    // Bookmarks
    suspend fun ensureDefaultBookmarks() {
        if (dao.countBookmarks() > 0) return
        dao.insertBookmarks(
            listOf(
                BrowserBookmarkEntity(title = "Internet Archive", url = "https://archive.org/details/opensource_movies"),
                BrowserBookmarkEntity(title = "Project Gutenberg", url = "https://www.gutenberg.org/ebooks/search/?sort_order=downloads"),
                BrowserBookmarkEntity(title = "Wikimedia Commons", url = "https://commons.wikimedia.org/wiki/Main_Page"),
                BrowserBookmarkEntity(title = "Test Files", url = "https://ash-speed.hetzner.com/")
            )
        )
    }

    suspend fun toggleBookmark(title: String, url: String, exists: Boolean) {
        if (exists) {
            dao.deleteBookmarkByUrl(url)
        } else {
            dao.insertBookmark(BrowserBookmarkEntity(title = title.ifBlank { url }, url = url))
        }
    }

    suspend fun deleteBookmark(id: Long) = dao.deleteBookmarkById(id)
}
