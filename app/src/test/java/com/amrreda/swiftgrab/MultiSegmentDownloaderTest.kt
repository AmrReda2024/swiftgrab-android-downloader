package com.amrreda.swiftgrab

import com.amrreda.swiftgrab.engine.ChecksumCalculator
import com.amrreda.swiftgrab.engine.DownloadEngineRequest
import com.amrreda.swiftgrab.engine.DownloadProgressListener
import com.amrreda.swiftgrab.engine.MultiSegmentDownloader
import com.amrreda.swiftgrab.engine.SegmentSpec
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.security.MessageDigest
import java.util.Random
import java.util.concurrent.atomic.AtomicInteger

class MultiSegmentDownloaderTest {

    private lateinit var server: MockWebServer
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        tempDir = Files.createTempDirectory("swiftgrab_test").toFile()
    }

    @After
    fun tearDown() {
        server.shutdown()
        tempDir.deleteRecursively()
    }

    private fun makeRandomBytes(size: Int, seed: Long = 42L): ByteArray {
        val bytes = ByteArray(size)
        Random(seed).nextBytes(bytes)
        return bytes
    }

    private fun sha256(bytes: ByteArray): String {
        return MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }

    private fun md5(bytes: ByteArray): String {
        return MessageDigest.getInstance("MD5").digest(bytes).joinToString("") { "%02x".format(it) }
    }

    @Test
    fun multiSegmentRangeDownload_matchesBytesAndChecksums() = runBlocking {
        val payload = makeRandomBytes(600 * 1024)
        val expectedSha = sha256(payload)
        val expectedMd5 = md5(payload)
        val rangeCalls = AtomicInteger(0)

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.method == "HEAD") {
                    return MockResponse()
                        .setResponseCode(200)
                        .addHeader("Content-Length", payload.size.toString())
                        .addHeader("Accept-Ranges", "bytes")
                        .addHeader("Content-Type", "application/zip")
                        .addHeader("Content-Disposition", "attachment; filename=\"bundle.zip\"")
                }
                val range = request.getHeader("Range")
                if (range != null && range.startsWith("bytes=")) {
                    rangeCalls.incrementAndGet()
                    val bounds = range.removePrefix("bytes=").split("-")
                    val start = bounds[0].toInt()
                    val end = if (bounds.size > 1 && bounds[1].isNotBlank()) bounds[1].toInt() else payload.lastIndex
                    val len = end - start + 1
                    val slice = Buffer().write(payload, start, len)
                    return MockResponse()
                        .setResponseCode(206)
                        .addHeader("Content-Range", "bytes $start-$end/${payload.size}")
                        .addHeader("Content-Length", len.toString())
                        .addHeader("Accept-Ranges", "bytes")
                        .setBody(slice)
                }
                return MockResponse().setResponseCode(200).setBody(Buffer().write(payload))
            }
        }

        val url = server.url("/bundle.zip").toString()
        val downloader = MultiSegmentDownloader()
        val targetFile = File(tempDir, "bundle.zip")

        val probe = downloader.probe(url).getOrThrow()
        assertTrue(probe.supportsRange)
        assertEquals(payload.size.toLong(), probe.totalBytes)
        assertEquals("bundle.zip", probe.fileName)

        var sawMultipleSegments = false
        val listener = object : DownloadProgressListener {
            override suspend fun onMetadataResolved(totalBytes: Long, supportsRange: Boolean, mimeType: String, finalUrl: String) {}
            override suspend fun onSegmentsInitialized(segments: List<SegmentSpec>) {
                if (segments.size == 4) sawMultipleSegments = true
            }
            override suspend fun onProgress(downloadedBytes: Long, totalBytes: Long, speedBytesPerSec: Long, etaSeconds: Long, segments: List<SegmentSpec>) {}
            override suspend fun onVerifying() {}
        }

        val result = downloader.download(
            DownloadEngineRequest(
                url = url,
                fileName = "bundle.zip",
                targetFile = targetFile,
                totalBytes = probe.totalBytes,
                supportsRange = probe.supportsRange,
                segmentCount = 4,
                expectedChecksum = expectedSha
            ),
            listener
        )

        assertTrue("Expected 4 parallel segments", sawMultipleSegments)
        assertTrue("Expected at least 4 HTTP Range requests, got ${rangeCalls.get()}", rangeCalls.get() >= 4)
        assertEquals(expectedMd5, result.md5Hash)
        assertEquals(expectedSha, result.sha256Hash)
        assertEquals(true, result.checksumMatched)
        assertArrayEquals(payload, targetFile.readBytes())
    }

    @Test
    fun resumeFromPartialSegments_downloadsOnlyRemainingBytes() = runBlocking {
        val payload = makeRandomBytes(400 * 1024, seed = 99L)
        val requestedStarts = mutableListOf<Long>()

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.method == "HEAD") {
                    return MockResponse()
                        .setResponseCode(200)
                        .addHeader("Content-Length", payload.size.toString())
                        .addHeader("Accept-Ranges", "bytes")
                }
                val range = request.getHeader("Range") ?: return MockResponse().setResponseCode(200).setBody(Buffer().write(payload))
                val bounds = range.removePrefix("bytes=").split("-")
                val start = bounds[0].toInt()
                val end = bounds[1].toInt()
                synchronized(requestedStarts) { requestedStarts.add(start.toLong()) }
                return MockResponse()
                    .setResponseCode(206)
                    .addHeader("Content-Range", "bytes $start-$end/${payload.size}")
                    .setBody(Buffer().write(payload, start, end - start + 1))
            }
        }

        val half = payload.size / 2
        val targetFile = File(tempDir, "resumed.bin")
        RandomAccessFile(targetFile, "rw").use { raf ->
            raf.setLength(payload.size.toLong())
            raf.seek(0L)
            raf.write(payload, 0, 100 * 1024)
            raf.seek(half.toLong())
            raf.write(payload, half, payload.size - half)
        }

        val existingSegments = listOf(
            SegmentSpec(0, 0L, half - 1L, downloadedBytes = 100L * 1024L, isCompleted = false),
            SegmentSpec(1, half.toLong(), payload.lastIndex.toLong(), downloadedBytes = (payload.size - half).toLong(), isCompleted = true)
        )

        val downloader = MultiSegmentDownloader()
        val result = downloader.download(
            DownloadEngineRequest(
                url = server.url("/resumed.bin").toString(),
                fileName = "resumed.bin",
                targetFile = targetFile,
                totalBytes = payload.size.toLong(),
                supportsRange = true,
                segmentCount = 2,
                existingSegments = existingSegments
            ),
            object : DownloadProgressListener {
                override suspend fun onMetadataResolved(totalBytes: Long, supportsRange: Boolean, mimeType: String, finalUrl: String) {}
                override suspend fun onSegmentsInitialized(segments: List<SegmentSpec>) {}
                override suspend fun onProgress(downloadedBytes: Long, totalBytes: Long, speedBytesPerSec: Long, etaSeconds: Long, segments: List<SegmentSpec>) {}
                override suspend fun onVerifying() {}
            }
        )

        assertTrue("Expected Range start 102400, got $requestedStarts", requestedStarts.contains(100L * 1024L))
        assertTrue("Segment 1 should not be re-requested, got $requestedStarts", requestedStarts.none { it >= half })
        assertEquals(sha256(payload), result.sha256Hash)
        assertArrayEquals(payload, targetFile.readBytes())
    }

    @Test
    fun singleStreamFallback_whenServerIgnoresRange() = runBlocking {
        val payload = makeRandomBytes(300 * 1024, seed = 7L)

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.method == "HEAD") {
                    return MockResponse()
                        .setResponseCode(200)
                        .addHeader("Content-Length", payload.size.toString())
                        .addHeader("Content-Type", "application/pdf")
                }
                return MockResponse()
                    .setResponseCode(200)
                    .addHeader("Content-Length", payload.size.toString())
                    .setBody(Buffer().write(payload))
            }
        }

        val targetFile = File(tempDir, "doc.pdf")
        val downloader = MultiSegmentDownloader()
        val result = downloader.download(
            DownloadEngineRequest(
                url = server.url("/doc.pdf").toString(),
                fileName = "doc.pdf",
                targetFile = targetFile,
                segmentCount = 8,
                expectedChecksum = md5(payload)
            ),
            object : DownloadProgressListener {
                override suspend fun onMetadataResolved(totalBytes: Long, supportsRange: Boolean, mimeType: String, finalUrl: String) {}
                override suspend fun onSegmentsInitialized(segments: List<SegmentSpec>) {}
                override suspend fun onProgress(downloadedBytes: Long, totalBytes: Long, speedBytesPerSec: Long, etaSeconds: Long, segments: List<SegmentSpec>) {}
                override suspend fun onVerifying() {}
            }
        )

        assertEquals(1, result.segments.size)
        assertEquals(true, result.checksumMatched)
        assertArrayEquals(payload, targetFile.readBytes())
        assertNotNull(ChecksumCalculator.computeHashes(targetFile).md5)
    }
}
