package com.amrreda.swiftgrab.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.amrreda.swiftgrab.data.local.DownloadSegmentEntity
import com.amrreda.swiftgrab.data.local.DownloadTaskEntity
import com.amrreda.swiftgrab.data.model.DownloadStatus
import com.amrreda.swiftgrab.data.preferences.SettingsRepository
import com.amrreda.swiftgrab.data.repository.DownloadRepository
import com.amrreda.swiftgrab.service.DownloadForegroundService
import com.amrreda.swiftgrab.service.DownloadSchedulerWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class ActiveTransferSummary(
    val activeCount: Int = 0,
    val totalSpeedBytesPerSec: Long = 0L,
    val overallProgressPercent: Int = 0,
    val currentTitle: String = ""
)

class DownloadCoordinator(
    private val context: Context,
    private val repository: DownloadRepository,
    private val settingsRepository: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val bandwidthLimiter = BandwidthLimiter()
    val downloader = MultiSegmentDownloader(bandwidthLimiter = bandwidthLimiter)

    private val jobsMutex = Mutex()
    private val activeJobs = ConcurrentHashMap<Long, Job>()
    private val stopFlags = ConcurrentHashMap<Long, AtomicBoolean>()
    private val liveSpeeds = ConcurrentHashMap<Long, Long>()
    private val liveProgress = ConcurrentHashMap<Long, Pair<Long, Long>>() // downloaded to total
    private val liveNames = ConcurrentHashMap<Long, String>()

    private val _summary = MutableStateFlow(ActiveTransferSummary())
    val summary: StateFlow<ActiveTransferSummary> = _summary.asStateFlow()

    private val _isOnWifi = MutableStateFlow(true)
    val isOnWifi: StateFlow<Boolean> = _isOnWifi.asStateFlow()

    init {
        scope.launch {
            repository.ensureDefaultBookmarks()
        }
        scope.launch {
            settingsRepository.settingsFlow.collectLatest { settings ->
                bandwidthLimiter.setLimitBytesPerSec(settings.speedLimitKbps.toLong() * 1024L)
                if (settings.nightScheduleEnabled) {
                    DownloadSchedulerWorker.scheduleNightWindowCheck(context, settings.nightStartMinutes)
                }
                scheduleNext()
            }
        }
        observeNetworkChanges()
        scope.launch {
            // Re-hydrate any tasks left QUEUED/DOWNLOADING if app was killed by OS
            val interrupted = repository.getActiveAndQueuedTasks()
            interrupted.forEach { task ->
                if (task.statusEnum == DownloadStatus.DOWNLOADING || task.statusEnum == DownloadStatus.CONNECTING || task.statusEnum == DownloadStatus.VERIFYING) {
                    repository.updateTaskStatus(task.id, DownloadStatus.PAUSED)
                }
            }
            scheduleNext()
        }
    }

    private fun observeNetworkChanges() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        _isOnWifi.value = checkWifiConnected(cm)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _isOnWifi.value = checkWifiConnected(cm)
                scope.launch { scheduleNext() }
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                val wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                _isOnWifi.value = wifi
                scope.launch {
                    val settings = settingsRepository.getCurrentSettings()
                    if (settings.wifiOnly && !wifi && activeJobs.isNotEmpty()) {
                        pauseAll()
                    } else if (wifi) {
                        scheduleNext()
                    }
                }
            }

            override fun onLost(network: Network) {
                _isOnWifi.value = checkWifiConnected(cm)
            }
        }
        runCatching {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(req, callback)
        }
    }

    private fun checkWifiConnected(cm: ConnectivityManager): Boolean {
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    suspend fun enqueueNewDownload(
        url: String,
        fileName: String,
        segmentCount: Int,
        isVault: Boolean,
        expectedChecksum: String = "",
        referer: String = "",
        cookies: String = "",
        userAgent: String = "",
        scheduledAtMillis: Long = 0L,
        nightQueueOnly: Boolean = false,
        knownTotalBytes: Long = -1L,
        knownMimeType: String = "",
        knownSupportsRange: Boolean = false
    ): Long {
        val resolvedName = FileCategoryDetector.sanitizeFileName(
            fileName.ifBlank { FileCategoryDetector.extractFileName(url, null, knownMimeType) }
        )
        val resolvedMime = knownMimeType.ifBlank { FileCategoryDetector.guessMimeType(resolvedName) }
        val category = FileCategoryDetector.detectCategory(resolvedName, resolvedMime)

        val isScheduledFuture = scheduledAtMillis > System.currentTimeMillis() + 5_000L || nightQueueOnly
        val status = if (isScheduledFuture) DownloadStatus.SCHEDULED else DownloadStatus.QUEUED

        val task = DownloadTaskEntity(
            url = url.trim(),
            fileName = resolvedName,
            mimeType = resolvedMime,
            category = category.name,
            status = status.name,
            totalBytes = knownTotalBytes,
            segmentCount = segmentCount.coerceIn(1, 16),
            supportsRange = knownSupportsRange,
            isVault = isVault,
            expectedChecksum = expectedChecksum.trim(),
            referer = referer,
            cookies = cookies,
            userAgent = userAgent,
            scheduledAtMillis = scheduledAtMillis,
            nightQueueOnly = nightQueueOnly
        )
        val taskId = repository.createTask(task)

        if (scheduledAtMillis > System.currentTimeMillis() + 5_000L) {
            DownloadSchedulerWorker.scheduleAt(context, taskId, scheduledAtMillis)
        } else if (nightQueueOnly) {
            val settings = settingsRepository.getCurrentSettings()
            DownloadSchedulerWorker.scheduleNightWindowCheck(context, settings.nightStartMinutes)
        } else {
            scheduleNext()
        }
        return taskId
    }

    suspend fun triggerScheduledTasks(): Int {
        val now = System.currentTimeMillis()
        val settings = settingsRepository.getCurrentSettings()
        var triggered = 0

        val due = repository.getDueScheduledTasks(now)
        due.forEach { task ->
            repository.updateTaskStatus(task.id, DownloadStatus.QUEUED)
            triggered++
        }

        if (settings.nightScheduleEnabled && isWithinTimeWindow(settings.nightStartMinutes, settings.nightEndMinutes)) {
            val nightTasks = repository.getNightQueueTasks()
            nightTasks.forEach { task ->
                repository.updateTaskStatus(task.id, DownloadStatus.QUEUED)
                triggered++
            }
        }

        if (triggered > 0) {
            scheduleNext()
        }
        return triggered
    }

    private fun isWithinTimeWindow(startMinutes: Int, endMinutes: Int): Boolean {
        val cal = Calendar.getInstance()
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return if (startMinutes <= endMinutes) {
            nowMinutes in startMinutes..endMinutes
        } else {
            nowMinutes >= startMinutes || nowMinutes <= endMinutes
        }
    }

    fun startOrResumeTask(taskId: Long) {
        scope.launch {
            val task = repository.getTaskById(taskId) ?: return@launch
            if (task.statusEnum == DownloadStatus.COMPLETED) return@launch
            repository.updateTaskStatus(taskId, DownloadStatus.QUEUED, error = "")
            scheduleNext()
        }
    }

    fun pauseTask(taskId: Long) {
        scope.launch {
            stopFlags[taskId]?.set(true)
            activeJobs[taskId]?.cancel()
            activeJobs.remove(taskId)
            stopFlags.remove(taskId)
            liveSpeeds.remove(taskId)
            liveProgress.remove(taskId)
            liveNames.remove(taskId)
            repository.updateTaskStatus(taskId, DownloadStatus.PAUSED, speed = 0L, eta = -1L)
            refreshSummaryAndService()
            scheduleNext()
        }
    }

    fun cancelTask(taskId: Long, deleteFile: Boolean = true) {
        scope.launch {
            stopFlags[taskId]?.set(true)
            activeJobs[taskId]?.cancel()
            activeJobs.remove(taskId)
            stopFlags.remove(taskId)
            liveSpeeds.remove(taskId)
            liveProgress.remove(taskId)
            liveNames.remove(taskId)
            repository.deleteTask(taskId, deleteFile)
            refreshSummaryAndService()
            scheduleNext()
        }
    }

    fun pauseAll() {
        scope.launch {
            val activeIds = activeJobs.keys.toList()
            activeIds.forEach { id ->
                stopFlags[id]?.set(true)
                activeJobs[id]?.cancel()
            }
            activeJobs.clear()
            stopFlags.clear()
            liveSpeeds.clear()
            liveProgress.clear()
            liveNames.clear()

            val tasks = repository.getActiveAndQueuedTasks()
            tasks.forEach { task ->
                repository.updateTaskStatus(task.id, DownloadStatus.PAUSED, speed = 0L, eta = -1L)
            }
            refreshSummaryAndService()
        }
    }

    fun resumeAll() {
        scope.launch {
            resumeAllPaused()
        }
    }

    suspend fun resumeAllPaused() {
        val snapshot = repository.observeAllTasks().first()
        snapshot.filter {
            it.task.statusEnum == DownloadStatus.PAUSED || it.task.statusEnum == DownloadStatus.FAILED
        }.forEach {
            repository.updateTaskStatus(it.task.id, DownloadStatus.QUEUED, error = "")
        }
        scheduleNext()
    }

    private suspend fun scheduleNext() {
        jobsMutex.withLock {
            val settings = settingsRepository.getCurrentSettings()
            if (settings.wifiOnly && !_isOnWifi.value) {
                refreshSummaryAndService()
                return
            }

            val availableSlots = settings.maxConcurrentDownloads - activeJobs.size
            if (availableSlots <= 0) return

            val queued = repository.getActiveAndQueuedTasks()
                .filter { it.statusEnum == DownloadStatus.QUEUED && !activeJobs.containsKey(it.id) }
                .take(availableSlots)

            for (task in queued) {
                launchTaskJob(task, settings.maxRetries)
            }
            refreshSummaryAndService()
        }
    }

    private fun launchTaskJob(task: DownloadTaskEntity, maxRetries: Int) {
        val stopFlag = AtomicBoolean(false)
        stopFlags[task.id] = stopFlag
        liveNames[task.id] = task.fileName
        liveSpeeds[task.id] = 0L
        liveProgress[task.id] = task.downloadedBytes to task.totalBytes

        val job = scope.launch {
            try {
                repository.updateTaskStatus(task.id, DownloadStatus.CONNECTING)
                val workFile = if (task.localFilePath.isNotBlank() && File(task.localFilePath).exists()) {
                    File(task.localFilePath)
                } else {
                    repository.resolveWorkingFile(task.id, task.fileName, task.isVault)
                }

                // Persist working file path immediately so resume targets the same file
                repository.updateTask(
                    task.copy(
                        localFilePath = workFile.absolutePath,
                        status = DownloadStatus.CONNECTING.name,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )

                val existingSegments = repository.getSegments(task.id).map {
                    SegmentSpec(
                        segmentIndex = it.segmentIndex,
                        startByte = it.startByte,
                        endByte = it.endByte,
                        downloadedBytes = it.downloadedBytes,
                        isCompleted = it.isCompleted
                    )
                }

                val headers = buildMap {
                    if (task.referer.isNotBlank()) put("Referer", task.referer)
                    if (task.cookies.isNotBlank()) put("Cookie", task.cookies)
                    if (task.userAgent.isNotBlank()) put("User-Agent", task.userAgent)
                }

                var currentFileName = task.fileName
                var currentMime = task.mimeType
                var currentCategory = task.categoryEnum

                val result = downloader.download(
                    request = DownloadEngineRequest(
                        url = task.url,
                        fileName = task.fileName,
                        targetFile = workFile,
                        totalBytes = task.totalBytes,
                        supportsRange = task.supportsRange,
                        segmentCount = task.segmentCount,
                        maxRetries = maxRetries,
                        expectedChecksum = task.expectedChecksum,
                        headers = headers,
                        existingSegments = existingSegments
                    ),
                    listener = object : DownloadProgressListener {
                        override suspend fun onMetadataResolved(
                            totalBytes: Long,
                            supportsRange: Boolean,
                            mimeType: String,
                            finalUrl: String
                        ) {
                            currentMime = mimeType
                            currentCategory = FileCategoryDetector.detectCategory(currentFileName, mimeType)
                            val latest = repository.getTaskById(task.id) ?: return
                            repository.updateTask(
                                latest.copy(
                                    finalUrl = finalUrl,
                                    mimeType = mimeType,
                                    category = currentCategory.name,
                                    totalBytes = totalBytes,
                                    supportsRange = supportsRange,
                                    status = DownloadStatus.DOWNLOADING.name,
                                    updatedAtMillis = System.currentTimeMillis()
                                )
                            )
                        }

                        override suspend fun onSegmentsInitialized(segments: List<SegmentSpec>) {
                            repository.replaceSegments(
                                task.id,
                                segments.map {
                                    DownloadSegmentEntity(
                                        taskId = task.id,
                                        segmentIndex = it.segmentIndex,
                                        startByte = it.startByte,
                                        endByte = it.endByte,
                                        downloadedBytes = it.downloadedBytes,
                                        isCompleted = it.isCompleted
                                    )
                                }
                            )
                        }

                        override suspend fun onProgress(
                            downloadedBytes: Long,
                            totalBytes: Long,
                            speedBytesPerSec: Long,
                            etaSeconds: Long,
                            segments: List<SegmentSpec>
                        ) {
                            liveSpeeds[task.id] = speedBytesPerSec
                            liveProgress[task.id] = downloadedBytes to totalBytes
                            repository.updateTaskProgress(
                                taskId = task.id,
                                downloaded = downloadedBytes,
                                total = totalBytes,
                                speed = speedBytesPerSec,
                                eta = etaSeconds,
                                supportsRange = segments.size > 1
                            )
                            repository.replaceSegments(
                                task.id,
                                segments.map {
                                    DownloadSegmentEntity(
                                        taskId = task.id,
                                        segmentIndex = it.segmentIndex,
                                        startByte = it.startByte,
                                        endByte = it.endByte,
                                        downloadedBytes = it.downloadedBytes,
                                        isCompleted = it.isCompleted
                                    )
                                }
                            )
                            refreshSummaryAndService()
                        }

                        override suspend fun onVerifying() {
                            liveSpeeds[task.id] = 0L
                            repository.updateTaskStatus(task.id, DownloadStatus.VERIFYING, speed = 0L, eta = 0L)
                            refreshSummaryAndService()
                        }
                    },
                    shouldStop = stopFlag
                )

                val (finalPath, publicUri) = if (task.isVault) {
                    Pair(workFile.absolutePath, "")
                } else {
                    repository.exportToPublicDownloads(
                        workingFile = workFile,
                        fileName = currentFileName,
                        mimeType = currentMime,
                        category = currentCategory
                    )
                }

                val latest = repository.getTaskById(task.id) ?: task
                val now = System.currentTimeMillis()
                val completedTask = latest.copy(
                    status = DownloadStatus.COMPLETED.name,
                    totalBytes = result.totalBytes,
                    downloadedBytes = result.totalBytes,
                    speedBytesPerSec = 0L,
                    etaSeconds = 0L,
                    supportsRange = result.supportsRange,
                    localFilePath = finalPath,
                    publicContentUri = publicUri,
                    md5Hash = result.md5Hash,
                    sha256Hash = result.sha256Hash,
                    checksumMatched = result.checksumMatched,
                    errorMessage = "",
                    completedAtMillis = now,
                    updatedAtMillis = now
                )
                repository.updateTask(completedTask)
                DownloadForegroundService.showCompletedNotification(context, completedTask)
            } catch (ce: CancellationException) {
                if (!stopFlag.get()) {
                    // External pause
                    repository.updateTaskStatus(task.id, DownloadStatus.PAUSED, speed = 0L, eta = -1L)
                }
            } catch (t: Throwable) {
                val msg = t.message ?: t.javaClass.simpleName
                repository.updateTaskStatus(
                    task.id,
                    DownloadStatus.FAILED,
                    speed = 0L,
                    eta = -1L,
                    error = msg
                )
                val failedTask = repository.getTaskById(task.id)
                if (failedTask != null) {
                    DownloadForegroundService.showFailedNotification(context, failedTask, msg)
                }
            } finally {
                activeJobs.remove(task.id)
                stopFlags.remove(task.id)
                liveSpeeds.remove(task.id)
                liveProgress.remove(task.id)
                liveNames.remove(task.id)
                refreshSummaryAndService()
                scheduleNext()
            }
        }

        activeJobs[task.id] = job
    }

    private fun refreshSummaryAndService() {
        val activeCount = activeJobs.size
        val totalSpeed = liveSpeeds.values.sum()
        val totals = liveProgress.values
        val sumDone = totals.sumOf { it.first }
        val sumTotal = totals.filter { it.second > 0L }.sumOf { it.second }
        val pct = if (sumTotal > 0L) ((sumDone * 100L) / sumTotal).toInt().coerceIn(0, 100) else 0
        val currentTitle = liveNames.values.firstOrNull().orEmpty()

        val newSummary = ActiveTransferSummary(
            activeCount = activeCount,
            totalSpeedBytesPerSec = totalSpeed,
            overallProgressPercent = pct,
            currentTitle = currentTitle
        )
        _summary.value = newSummary

        if (activeCount > 0) {
            DownloadForegroundService.startOrUpdate(context, newSummary)
        } else {
            DownloadForegroundService.stop(context)
        }
    }
}
