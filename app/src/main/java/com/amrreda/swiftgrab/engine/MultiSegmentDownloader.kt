package com.amrreda.swiftgrab.engine

import com.amrreda.swiftgrab.data.model.ProbeResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class SegmentSpec(
    val segmentIndex: Int,
    val startByte: Long,
    val endByte: Long, // -1 means unknown length single-stream download
    val downloadedBytes: Long = 0L,
    val isCompleted: Boolean = false
)

data class DownloadEngineRequest(
    val url: String,
    val fileName: String,
    val targetFile: File,
    val totalBytes: Long = -1L,
    val supportsRange: Boolean = false,
    val segmentCount: Int = 8,
    val maxRetries: Int = 3,
    val expectedChecksum: String = "",
    val headers: Map<String, String> = emptyMap(),
    val existingSegments: List<SegmentSpec> = emptyList()
)

data class DownloadEngineResult(
    val totalBytes: Long,
    val supportsRange: Boolean,
    val mimeType: String,
    val finalUrl: String,
    val md5Hash: String,
    val sha256Hash: String,
    val checksumMatched: Boolean?,
    val segments: List<SegmentSpec>
)

interface DownloadProgressListener {
    suspend fun onMetadataResolved(totalBytes: Long, supportsRange: Boolean, mimeType: String, finalUrl: String)
    suspend fun onSegmentsInitialized(segments: List<SegmentSpec>)
    suspend fun onProgress(
        downloadedBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
        etaSeconds: Long,
        segments: List<SegmentSpec>
    )
    suspend fun onVerifying()
}

class MultiSegmentDownloader(
    val okHttpClient: OkHttpClient = defaultClient(),
    private val bandwidthLimiter: BandwidthLimiter = BandwidthLimiter()
) {

    companion object {
        const val MIN_MULTI_SEGMENT_BYTES = 256L * 1024L // 256 KB
        private const val BUFFER_SIZE = 32 * 1024
        private const val PROGRESS_INTERVAL_MS = 250L
        const val DEFAULT_USER_AGENT = "Mozilla/5.0 (Linux; Android 14; SwiftGrabPro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        fun buildSegments(totalBytes: Long, supportsRange: Boolean, desiredSegments: Int): List<SegmentSpec> {
            val count = desiredSegments.coerceIn(1, 16)
            if (!supportsRange || totalBytes < MIN_MULTI_SEGMENT_BYTES || count <= 1) {
                return listOf(
                    SegmentSpec(
                        segmentIndex = 0,
                        startByte = 0L,
                        endByte = if (totalBytes > 0L) totalBytes - 1L else -1L,
                        downloadedBytes = 0L,
                        isCompleted = false
                    )
                )
            }

            val actualCount = minOf(count, (totalBytes / (64L * 1024L)).toInt().coerceAtLeast(1))
            if (actualCount <= 1) {
                return listOf(SegmentSpec(0, 0L, totalBytes - 1L, 0L, false))
            }

            val chunkSize = totalBytes / actualCount
            val list = ArrayList<SegmentSpec>(actualCount)
            for (i in 0 until actualCount) {
                val start = i * chunkSize
                val end = if (i == actualCount - 1) totalBytes - 1L else (start + chunkSize - 1L)
                list.add(SegmentSpec(i, start, end, 0L, false))
            }
            return list
        }
    }

    suspend fun probe(
        url: String,
        headers: Map<String, String> = emptyMap()
    ): Result<ProbeResult> = withContext(Dispatchers.IO) {
        runCatching {
            val headRequest = applyHeaders(Request.Builder().url(url).head(), headers).build()
            var headResult: ProbeResult? = null
            var needRangeFallback = true

            runCatching {
                okHttpClient.newCall(headRequest).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val contentLength = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                        val acceptRanges = resp.header("Accept-Ranges")?.lowercase().orEmpty()
                        val supportsRange = acceptRanges.contains("bytes")
                        val mime = resp.header("Content-Type")?.substringBefore(';')?.trim().orEmpty()
                            .ifBlank { "application/octet-stream" }
                        val disposition = resp.header("Content-Disposition")
                        val finalUrl = resp.request.url.toString()
                        val fileName = FileCategoryDetector.extractFileName(finalUrl, disposition, mime)
                        val category = FileCategoryDetector.detectCategory(fileName, mime)
                        headResult = ProbeResult(
                            url = url,
                            finalUrl = finalUrl,
                            fileName = fileName,
                            totalBytes = contentLength,
                            mimeType = if (mime == "application/octet-stream") FileCategoryDetector.guessMimeType(fileName) else mime,
                            supportsRange = supportsRange,
                            category = category,
                            statusCode = resp.code
                        )
                        if (contentLength > 0L && supportsRange) {
                            needRangeFallback = false
                        }
                    }
                }
            }

            if (!needRangeFallback && headResult != null) {
                return@runCatching headResult!!
            }

            // Fallback: GET with Range: bytes=0-0 to reliably verify Accept-Ranges and total size
            val rangeReqBuilder = applyHeaders(Request.Builder().url(url).get(), headers)
                .header("Range", "bytes=0-0")
            okHttpClient.newCall(rangeReqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 206) {
                    return@runCatching headResult ?: error("HTTP ${resp.code}: ${resp.message}")
                }
                val finalUrl = resp.request.url.toString()
                val mime = resp.header("Content-Type")?.substringBefore(';')?.trim().orEmpty()
                val disposition = resp.header("Content-Disposition")
                val fileName = FileCategoryDetector.extractFileName(finalUrl, disposition, mime)
                val resolvedMime = mime.ifBlank { FileCategoryDetector.guessMimeType(fileName) }
                val category = FileCategoryDetector.detectCategory(fileName, resolvedMime)

                val isPartial = resp.code == 206
                val contentRange = resp.header("Content-Range") // e.g. "bytes 0-0/123456"
                val totalFromRange = contentRange?.substringAfterLast('/')?.trim()?.toLongOrNull() ?: -1L
                val contentLength = if (totalFromRange > 0L) {
                    totalFromRange
                } else {
                    resp.header("Content-Length")?.toLongOrNull() ?: headResult?.totalBytes ?: -1L
                }
                val supportsRange = isPartial || (resp.header("Accept-Ranges")?.lowercase()?.contains("bytes") == true)

                ProbeResult(
                    url = url,
                    finalUrl = finalUrl,
                    fileName = fileName,
                    totalBytes = contentLength,
                    mimeType = resolvedMime,
                    supportsRange = supportsRange,
                    category = category,
                    statusCode = resp.code
                )
            }
        }
    }

    suspend fun download(
        request: DownloadEngineRequest,
        listener: DownloadProgressListener,
        shouldStop: AtomicBoolean = AtomicBoolean(false)
    ): DownloadEngineResult = withContext(Dispatchers.IO) {
        var totalBytes = request.totalBytes
        var supportsRange = request.supportsRange
        var mimeType = FileCategoryDetector.guessMimeType(request.fileName)
        var finalUrl = request.url

        // Probe server if metadata missing or resuming without known total size
        if (totalBytes <= 0L || request.existingSegments.isEmpty()) {
            val probe = probe(request.url, request.headers).getOrNull()
            if (probe != null) {
                if (totalBytes <= 0L) totalBytes = probe.totalBytes
                supportsRange = probe.supportsRange
                mimeType = probe.mimeType
                finalUrl = probe.finalUrl
            }
        }

        listener.onMetadataResolved(totalBytes, supportsRange, mimeType, finalUrl)

        request.targetFile.parentFile?.mkdirs()

        val initialSegments = if (request.existingSegments.isNotEmpty()) {
            // Ensure file exists; if lost on disk, restart cleanly from 0
            if (request.targetFile.exists()) {
                request.existingSegments.sortedBy { it.segmentIndex }
            } else {
                buildSegments(totalBytes, supportsRange, request.segmentCount)
            }
        } else {
            buildSegments(totalBytes, supportsRange, request.segmentCount)
        }

        listener.onSegmentsInitialized(initialSegments)

        val liveDownloaded = Array(initialSegments.size) { i -> AtomicLong(initialSegments[i].downloadedBytes) }
        val liveCompleted = Array(initialSegments.size) { i -> AtomicBoolean(initialSegments[i].isCompleted) }
        val lastEmitTime = AtomicLong(0L)
        val speedWindowBytes = AtomicLong(initialSegments.sumOf { it.downloadedBytes })
        val speedWindowTime = AtomicLong(System.currentTimeMillis())
        val smoothedSpeed = AtomicLong(0L)

        // Pre-allocate target file if total size is known and range downloading is used
        RandomAccessFile(request.targetFile, "rw").use { raf ->
            if (supportsRange && totalBytes > 0L && raf.length() != totalBytes) {
                raf.setLength(totalBytes)
            }
        }

        fun currentSnapshots(): List<SegmentSpec> = initialSegments.mapIndexed { idx, spec ->
            spec.copy(
                downloadedBytes = liveDownloaded[idx].get(),
                isCompleted = liveCompleted[idx].get()
            )
        }

        suspend fun emitProgress(force: Boolean = false) {
            val now = System.currentTimeMillis()
            val prev = lastEmitTime.get()
            if (!force && now - prev < PROGRESS_INTERVAL_MS) return
            if (!force && !lastEmitTime.compareAndSet(prev, now)) return
            if (force) lastEmitTime.set(now)

            val totalDone = liveDownloaded.sumOf { it.get() }
            val dt = (now - speedWindowTime.get()).coerceAtLeast(1L)
            if (dt >= 400L || force) {
                val deltaBytes = (totalDone - speedWindowBytes.get()).coerceAtLeast(0L)
                val instantSpeed = (deltaBytes * 1000L) / dt
                val oldSmooth = smoothedSpeed.get()
                val nextSmooth = if (oldSmooth == 0L) instantSpeed else ((oldSmooth * 6 + instantSpeed * 4) / 10)
                smoothedSpeed.set(nextSmooth)
                speedWindowBytes.set(totalDone)
                speedWindowTime.set(now)
            }
            val speed = smoothedSpeed.get()
            val eta = if (totalBytes > 0L && speed > 0L) {
                ((totalBytes - totalDone).coerceAtLeast(0L)) / speed
            } else {
                -1L
            }
            listener.onProgress(totalDone, totalBytes, speed, eta, currentSnapshots())
        }

        val canParallelRange = supportsRange && totalBytes > 0L && initialSegments.all { it.endByte >= it.startByte }

        if (canParallelRange) {
            coroutineScope {
                val jobs = initialSegments.mapIndexed { idx, spec ->
                    async(Dispatchers.IO) {
                        if (liveCompleted[idx].get()) return@async
                        downloadRangeSegment(
                            url = finalUrl,
                            headers = request.headers,
                            targetFile = request.targetFile,
                            segment = spec,
                            alreadyDownloaded = liveDownloaded[idx],
                            completedFlag = liveCompleted[idx],
                            maxRetries = request.maxRetries,
                            shouldStop = shouldStop,
                            onChunkWritten = { emitProgress(false) }
                        )
                    }
                }
                jobs.awaitAll()
            }
        } else {
            // Single-stream download (fallback when server does not support HTTP Range)
            val already = liveDownloaded[0]
            val completed = liveCompleted[0]
            already.set(0L)
            completed.set(false)
            downloadSingleStream(
                url = finalUrl,
                headers = request.headers,
                targetFile = request.targetFile,
                alreadyDownloaded = already,
                completedFlag = completed,
                maxRetries = request.maxRetries,
                shouldStop = shouldStop,
                onTotalResolved = { resolved ->
                    if (totalBytes <= 0L && resolved > 0L) totalBytes = resolved
                },
                onChunkWritten = { emitProgress(false) }
            )
            if (totalBytes <= 0L) {
                totalBytes = already.get()
            }
        }

        if (shouldStop.get()) {
            emitProgress(force = true)
            throw CancellationException("Download paused or canceled")
        }

        emitProgress(force = true)
        listener.onVerifying()

        val hashes = ChecksumCalculator.computeHashes(request.targetFile)
        val matched = if (request.expectedChecksum.isNotBlank()) {
            ChecksumCalculator.verifyExpected(hashes, request.expectedChecksum)
        } else {
            null
        }

        DownloadEngineResult(
            totalBytes = if (totalBytes > 0L) totalBytes else request.targetFile.length(),
            supportsRange = supportsRange,
            mimeType = mimeType,
            finalUrl = finalUrl,
            md5Hash = hashes.md5,
            sha256Hash = hashes.sha256,
            checksumMatched = matched,
            segments = currentSnapshots()
        )
    }

    private suspend fun downloadRangeSegment(
        url: String,
        headers: Map<String, String>,
        targetFile: File,
        segment: SegmentSpec,
        alreadyDownloaded: AtomicLong,
        completedFlag: AtomicBoolean,
        maxRetries: Int,
        shouldStop: AtomicBoolean,
        onChunkWritten: suspend () -> Unit
    ) {
        val segmentLength = segment.endByte - segment.startByte + 1L
        var attempt = 0

        while (true) {
            if (shouldStop.get()) throw CancellationException("Stopped")
            val currentOffset = alreadyDownloaded.get()
            if (currentOffset >= segmentLength) {
                completedFlag.set(true)
                return
            }

            val reqStart = segment.startByte + currentOffset
            val reqEnd = segment.endByte

            try {
                val req = applyHeaders(Request.Builder().url(url).get(), headers)
                    .header("Range", "bytes=$reqStart-$reqEnd")
                    .build()

                okHttpClient.newCall(req).execute().use { resp ->
                    if (resp.code != 206 && !(resp.code == 200 && reqStart == 0L)) {
                        error("Unexpected HTTP ${resp.code} for range $reqStart-$reqEnd")
                    }
                    val body = resp.body ?: error("Empty response body")
                    val input = body.byteStream()
                    val buffer = ByteArray(BUFFER_SIZE)
                    var filePos = reqStart

                    RandomAccessFile(targetFile, "rw").use { raf ->
                        val channel = raf.channel
                        while (true) {
                            if (shouldStop.get() || !kotlinx.coroutines.currentCoroutineContext().isActive) {
                                throw CancellationException("Stopped")
                            }
                            val remainingForSeg = (segmentLength - alreadyDownloaded.get()).coerceAtLeast(0L)
                            if (remainingForSeg <= 0L) break

                            val toRead = minOf(buffer.size.toLong(), remainingForSeg).toInt()
                            val read = input.read(buffer, 0, toRead)
                            if (read <= 0) break

                            bandwidthLimiter.throttle(read)

                            // Positional FileChannel write is thread-safe across parallel segment coroutines
                            val bb = ByteBuffer.wrap(buffer, 0, read)
                            var written = 0
                            while (bb.hasRemaining()) {
                                written += channel.write(bb, filePos + written)
                            }
                            filePos += read
                            alreadyDownloaded.addAndGet(read.toLong())
                            onChunkWritten()
                        }
                    }
                }

                if (alreadyDownloaded.get() >= segmentLength) {
                    completedFlag.set(true)
                    return
                } else {
                    error("Segment ${segment.segmentIndex} closed early (${alreadyDownloaded.get()}/$segmentLength bytes)")
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (shouldStop.get()) throw CancellationException("Stopped")
                if (attempt >= maxRetries) throw t
                attempt++
                delay(1000L * (1L shl (attempt - 1)).coerceAtMost(8L))
            }
        }
    }

    private suspend fun downloadSingleStream(
        url: String,
        headers: Map<String, String>,
        targetFile: File,
        alreadyDownloaded: AtomicLong,
        completedFlag: AtomicBoolean,
        maxRetries: Int,
        shouldStop: AtomicBoolean,
        onTotalResolved: (Long) -> Unit,
        onChunkWritten: suspend () -> Unit
    ) {
        var attempt = 0
        while (true) {
            if (shouldStop.get()) throw CancellationException("Stopped")
            try {
                alreadyDownloaded.set(0L)
                val req = applyHeaders(Request.Builder().url(url).get(), headers).build()
                okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("HTTP ${resp.code}: ${resp.message}")
                    }
                    val body = resp.body ?: error("Empty response body")
                    val len = body.contentLength()
                    if (len > 0L) onTotalResolved(len)

                    val buffer = ByteArray(BUFFER_SIZE)
                    targetFile.outputStream().buffered(BUFFER_SIZE).use { out ->
                        val input = body.byteStream()
                        while (true) {
                            if (shouldStop.get() || !kotlinx.coroutines.currentCoroutineContext().isActive) {
                                throw CancellationException("Stopped")
                            }
                            val read = input.read(buffer)
                            if (read <= 0) break
                            bandwidthLimiter.throttle(read)
                            out.write(buffer, 0, read)
                            alreadyDownloaded.addAndGet(read.toLong())
                            onChunkWritten()
                        }
                        out.flush()
                    }
                }
                completedFlag.set(true)
                return
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (shouldStop.get()) throw CancellationException("Stopped")
                if (attempt >= maxRetries) throw t
                attempt++
                delay(1000L * (1L shl (attempt - 1)).coerceAtMost(8L))
            }
        }
    }

    private fun applyHeaders(builder: Request.Builder, headers: Map<String, String>): Request.Builder {
        var hasUa = false
        headers.forEach { (key, value) ->
            if (value.isNotBlank()) {
                if (key.equals("User-Agent", ignoreCase = true)) hasUa = true
                builder.header(key, value)
            }
        }
        if (!hasUa) {
            builder.header("User-Agent", DEFAULT_USER_AGENT)
        }
        return builder
    }
}
