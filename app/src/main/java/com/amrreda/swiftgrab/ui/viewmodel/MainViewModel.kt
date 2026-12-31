package com.amrreda.swiftgrab.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amrreda.swiftgrab.SwiftGrabApp
import com.amrreda.swiftgrab.data.local.BrowserBookmarkEntity
import com.amrreda.swiftgrab.data.local.DownloadTaskEntity
import com.amrreda.swiftgrab.data.local.TaskWithSegments
import com.amrreda.swiftgrab.data.model.DownloadCategory
import com.amrreda.swiftgrab.data.model.DownloadStatus
import com.amrreda.swiftgrab.data.model.ProbeResult
import com.amrreda.swiftgrab.data.preferences.AppSettings
import com.amrreda.swiftgrab.data.preferences.ThemeMode
import com.amrreda.swiftgrab.engine.ActiveTransferSummary
import com.amrreda.swiftgrab.engine.FileCategoryDetector
import com.amrreda.swiftgrab.engine.FileHashes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class StatusFilter { ALL, ACTIVE, SCHEDULED, COMPLETED, FAILED }
enum class SortOption { NEWEST, SIZE, NAME, SPEED }

data class StorageStats(
    val freeBytes: Long = 0L,
    val totalBytes: Long = 1L
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) ((totalBytes - freeBytes).toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class ProbeUiState(
    val isLoading: Boolean = false,
    val result: ProbeResult? = null,
    val error: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SwiftGrabApp
    val repository = app.repository
    val settingsRepository = app.settingsRepository
    val coordinator = app.coordinator

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val transferSummary: StateFlow<ActiveTransferSummary> = coordinator.summary
    val isOnWifi: StateFlow<Boolean> = coordinator.isOnWifi

    val publicTasksRaw: StateFlow<List<TaskWithSegments>> = repository.observePublicTasks()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val bookmarks: StateFlow<List<BrowserBookmarkEntity>> = repository.observeBookmarks()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _statusFilter = MutableStateFlow(StatusFilter.ALL)
    val statusFilter: StateFlow<StatusFilter> = _statusFilter.asStateFlow()

    private val _categoryFilter = MutableStateFlow<DownloadCategory?>(null)
    val categoryFilter: StateFlow<DownloadCategory?> = _categoryFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.NEWEST)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _clipboardUrl = MutableStateFlow<String?>(null)
    val clipboardUrl: StateFlow<String?> = _clipboardUrl.asStateFlow()
    private var lastDismissedClipboardUrl: String? = null

    private val _pendingIncomingUrl = MutableStateFlow<String?>(null)
    val pendingIncomingUrl: StateFlow<String?> = _pendingIncomingUrl.asStateFlow()

    private val _probeState = MutableStateFlow(ProbeUiState())
    val probeState: StateFlow<ProbeUiState> = _probeState.asStateFlow()

    private val _storageStats = MutableStateFlow(readStorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _standaloneHashLoading = MutableStateFlow(false)
    val standaloneHashLoading: StateFlow<Boolean> = _standaloneHashLoading.asStateFlow()

    private val _standaloneHashes = MutableStateFlow<Pair<String, FileHashes>?>(null)
    val standaloneHashes: StateFlow<Pair<String, FileHashes>?> = _standaloneHashes.asStateFlow()

    val filteredTasks: StateFlow<List<TaskWithSegments>> = combine(
        publicTasksRaw,
        _statusFilter,
        _categoryFilter,
        _searchQuery,
        _sortOption
    ) { tasks, status, category, query, sort ->
        val filtered = tasks.filter { item ->
            val t = item.task
            val matchesStatus = when (status) {
                StatusFilter.ALL -> true
                StatusFilter.ACTIVE -> t.statusEnum.isActive || t.statusEnum == DownloadStatus.PAUSED
                StatusFilter.SCHEDULED -> t.statusEnum == DownloadStatus.SCHEDULED
                StatusFilter.COMPLETED -> t.statusEnum == DownloadStatus.COMPLETED
                StatusFilter.FAILED -> t.statusEnum == DownloadStatus.FAILED || t.statusEnum == DownloadStatus.CANCELED
            }
            val matchesCategory = category == null || t.categoryEnum == category
            val q = query.trim()
            val matchesQuery = q.isEmpty() ||
                t.fileName.contains(q, ignoreCase = true) ||
                t.url.contains(q, ignoreCase = true)
            matchesStatus && matchesCategory && matchesQuery
        }

        when (sort) {
            SortOption.NEWEST -> filtered.sortedByDescending { it.task.createdAtMillis }
            SortOption.SIZE -> filtered.sortedByDescending { maxOf(it.task.totalBytes, it.task.downloadedBytes) }
            SortOption.NAME -> filtered.sortedBy { it.task.fileName.lowercase() }
            SortOption.SPEED -> filtered.sortedByDescending { it.task.speedBytesPerSec }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun setStatusFilter(filter: StatusFilter) { _statusFilter.value = filter }
    fun setCategoryFilter(category: DownloadCategory?) { _categoryFilter.value = category }
    fun setSearchQuery(query: String) { _searchQuery.value = query }
    fun setSortOption(sort: SortOption) { _sortOption.value = sort }

    fun refreshStorageStats() {
        viewModelScope.launch(Dispatchers.IO) {
            _storageStats.value = readStorageStats()
        }
    }

    private fun readStorageStats(): StorageStats {
        return runCatching {
            val path = Environment.getDataDirectory()
            val stat = StatFs(path.path)
            StorageStats(
                freeBytes = stat.availableBytes,
                totalBytes = stat.totalBytes
            )
        }.getOrDefault(StorageStats())
    }

    fun onClipboardTextChecked(text: String?) {
        if (!settings.value.clipboardMonitor) return
        val candidate = text?.trim() ?: return
        if (!FileCategoryDetector.isHttpUrl(candidate)) return
        if (candidate == lastDismissedClipboardUrl) return
        _clipboardUrl.value = candidate
    }

    fun dismissClipboardBanner() {
        lastDismissedClipboardUrl = _clipboardUrl.value
        _clipboardUrl.value = null
    }

    fun consumeClipboardUrl(): String? {
        val url = _clipboardUrl.value
        lastDismissedClipboardUrl = url
        _clipboardUrl.value = null
        return url
    }

    fun setIncomingUrl(url: String) {
        if (FileCategoryDetector.isHttpUrl(url)) {
            _pendingIncomingUrl.value = url.trim()
        }
    }

    fun consumeIncomingUrl(): String? {
        val url = _pendingIncomingUrl.value
        _pendingIncomingUrl.value = null
        return url
    }

    fun resetProbe() {
        _probeState.value = ProbeUiState()
    }

    fun probeUrl(url: String, referer: String = "", userAgent: String = "", cookies: String = "") {
        val trimmed = url.trim()
        if (!FileCategoryDetector.isHttpUrl(trimmed)) return
        viewModelScope.launch {
            _probeState.value = ProbeUiState(isLoading = true)
            val headers = buildMap {
                if (referer.isNotBlank()) put("Referer", referer)
                if (userAgent.isNotBlank()) put("User-Agent", userAgent)
                if (cookies.isNotBlank()) put("Cookie", cookies)
            }
            val result = coordinator.downloader.probe(trimmed, headers)
            _probeState.value = result.fold(
                onSuccess = { ProbeUiState(isLoading = false, result = it) },
                onFailure = { ProbeUiState(isLoading = false, error = it.message ?: "Error") }
            )
        }
    }

    fun enqueueDownload(
        url: String,
        fileName: String,
        segmentCount: Int,
        isVault: Boolean,
        expectedChecksum: String = "",
        referer: String = "",
        cookies: String = "",
        userAgent: String = "",
        delayMinutes: Int = 0,
        nightQueueOnly: Boolean = false
    ) {
        val probe = _probeState.value.result?.takeIf { it.url == url.trim() }
        val scheduledAt = if (delayMinutes > 0 && !nightQueueOnly) {
            System.currentTimeMillis() + delayMinutes * 60_000L
        } else {
            0L
        }
        viewModelScope.launch {
            coordinator.enqueueNewDownload(
                url = url.trim(),
                fileName = fileName.ifBlank { probe?.fileName.orEmpty() },
                segmentCount = segmentCount,
                isVault = isVault,
                expectedChecksum = expectedChecksum,
                referer = referer,
                cookies = cookies,
                userAgent = userAgent,
                scheduledAtMillis = scheduledAt,
                nightQueueOnly = nightQueueOnly,
                knownTotalBytes = probe?.totalBytes ?: -1L,
                knownMimeType = probe?.mimeType.orEmpty(),
                knownSupportsRange = probe?.supportsRange ?: false
            )
            _probeState.value = ProbeUiState()
        }
    }

    fun enqueueBatch(urls: List<String>, segmentCount: Int, isVault: Boolean) {
        viewModelScope.launch {
            urls.filter { FileCategoryDetector.isHttpUrl(it) }.distinct().forEach { url ->
                coordinator.enqueueNewDownload(
                    url = url,
                    fileName = FileCategoryDetector.extractFileName(url),
                    segmentCount = segmentCount,
                    isVault = isVault
                )
            }
        }
    }

    fun pauseTask(taskId: Long) = coordinator.pauseTask(taskId)
    fun resumeTask(taskId: Long) = coordinator.startOrResumeTask(taskId)
    fun deleteTask(taskId: Long, deleteFile: Boolean) = coordinator.cancelTask(taskId, deleteFile)
    fun pauseAll() = coordinator.pauseAll()
    fun resumeAll() = coordinator.resumeAll()
    fun clearCompleted() {
        viewModelScope.launch { repository.clearCompletedPublic() }
    }

    fun moveTaskToVault(taskId: Long, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = repository.moveTaskToVault(taskId)
            onResult(ok)
        }
    }

    fun exportTaskFromVault(taskId: Long, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = repository.exportTaskFromVault(taskId)
            onResult(ok)
        }
    }

    // Bookmarks
    fun toggleBookmark(title: String, url: String) {
        viewModelScope.launch {
            val exists = bookmarks.value.any { it.url == url }
            repository.toggleBookmark(title, url, exists)
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { repository.deleteBookmark(id) }
    }

    // Settings updates
    fun setLanguage(lang: String) = viewModelScope.launch { settingsRepository.setLanguage(lang) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { settingsRepository.setDynamicColor(enabled) }
    fun setDefaultSegments(count: Int) = viewModelScope.launch { settingsRepository.setDefaultSegments(count) }
    fun setMaxConcurrent(count: Int) = viewModelScope.launch { settingsRepository.setMaxConcurrentDownloads(count) }
    fun setSpeedLimitKbps(kbps: Int) = viewModelScope.launch { settingsRepository.setSpeedLimitKbps(kbps) }
    fun setWifiOnly(enabled: Boolean) = viewModelScope.launch { settingsRepository.setWifiOnly(enabled) }
    fun setMaxRetries(retries: Int) = viewModelScope.launch { settingsRepository.setMaxRetries(retries) }
    fun setClipboardMonitor(enabled: Boolean) = viewModelScope.launch { settingsRepository.setClipboardMonitor(enabled) }
    fun setVaultBiometricEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setVaultBiometricEnabled(enabled) }

    fun setNightSchedule(enabled: Boolean, startMinutes: Int, endMinutes: Int) {
        viewModelScope.launch {
            settingsRepository.setNightSchedule(enabled, startMinutes, endMinutes)
        }
    }

    // Standalone device file checksum tool
    fun computeStandaloneHash(uri: Uri, displayName: String) {
        viewModelScope.launch {
            _standaloneHashLoading.value = true
            _standaloneHashes.value = null
            val hashes = withContext(Dispatchers.IO) {
                repository.computeHashesForUri(uri)
            }
            if (hashes != null) {
                _standaloneHashes.value = displayName to hashes
            }
            _standaloneHashLoading.value = false
        }
    }
}
