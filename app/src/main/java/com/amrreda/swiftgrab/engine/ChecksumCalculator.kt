package com.amrreda.swiftgrab.engine

import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest

data class FileHashes(
    val md5: String,
    val sha256: String
)

object ChecksumCalculator {

    private const val BUFFER_SIZE = 64 * 1024

    fun computeHashes(file: File, onProgress: (Long) -> Unit = {}): FileHashes {
        FileInputStream(file).use { input ->
            return computeHashes(input, onProgress)
        }
    }

    fun computeHashes(inputStream: InputStream, onProgress: (Long) -> Unit = {}): FileHashes {
        val md5Digest = MessageDigest.getInstance("MD5")
        val sha256Digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE)
        var totalRead = 0L

        while (true) {
            val read = inputStream.read(buffer)
            if (read <= 0) break
            md5Digest.update(buffer, 0, read)
            sha256Digest.update(buffer, 0, read)
            totalRead += read
            onProgress(totalRead)
        }

        return FileHashes(
            md5 = md5Digest.digest().toHex(),
            sha256 = sha256Digest.digest().toHex()
        )
    }

    fun verifyExpected(hashes: FileHashes, expected: String): Boolean {
        val normalized = expected.trim().lowercase().replace(":", "").replace(" ", "")
        if (normalized.isEmpty()) return true
        return when (normalized.length) {
            32 -> hashes.md5.equals(normalized, ignoreCase = true)
            64 -> hashes.sha256.equals(normalized, ignoreCase = true)
            else -> hashes.md5.equals(normalized, ignoreCase = true) ||
                hashes.sha256.equals(normalized, ignoreCase = true)
        }
    }

    private fun ByteArray.toHex(): String {
        val chars = "0123456789abcdef"
        val result = CharArray(size * 2)
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            result[i * 2] = chars[v ushr 4]
            result[i * 2 + 1] = chars[v and 0x0F]
        }
        return String(result)
    }
}
