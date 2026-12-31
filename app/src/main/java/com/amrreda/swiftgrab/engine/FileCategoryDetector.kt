package com.amrreda.swiftgrab.engine

import com.amrreda.swiftgrab.data.model.DownloadCategory
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

object FileCategoryDetector {

    private val videoExts = setOf("mp4", "mkv", "webm", "avi", "mov", "flv", "wmv", "3gp", "m4v", "ts")
    private val audioExts = setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "wma", "amr")
    private val documentExts = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "epub", "rtf", "md", "json", "xml")
    private val archiveExts = setOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "iso", "dmg")
    private val apkExts = setOf("apk", "xapk", "apks", "aab")
    private val imageExts = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "heic", "avif")

    private val mimeToExt = mapOf(
        "video/mp4" to "mp4",
        "video/x-matroska" to "mkv",
        "video/webm" to "webm",
        "audio/mpeg" to "mp3",
        "audio/mp4" to "m4a",
        "audio/ogg" to "ogg",
        "audio/flac" to "flac",
        "audio/wav" to "wav",
        "application/pdf" to "pdf",
        "application/zip" to "zip",
        "application/x-rar-compressed" to "rar",
        "application/vnd.rar" to "rar",
        "application/x-7z-compressed" to "7z",
        "application/gzip" to "gz",
        "application/x-tar" to "tar",
        "application/vnd.android.package-archive" to "apk",
        "image/jpeg" to "jpg",
        "image/png" to "png",
        "image/webp" to "webp",
        "image/gif" to "gif",
        "text/plain" to "txt",
        "application/json" to "json"
    )

    private val filenameStarRegex = Regex("""filename\*\s*=\s*(?:UTF-8|utf-8)''([^;\r\n]+)""")
    private val filenameRegex = Regex("""filename\s*=\s*(?:"([^"]+)"|([^;\r\n]+))""", RegexOption.IGNORE_CASE)

    fun extractFileName(
        url: String,
        contentDisposition: String? = null,
        mimeType: String? = null
    ): String {
        val fromHeader = contentDisposition?.let { parseContentDisposition(it) }
        val rawName = if (!fromHeader.isNullOrBlank()) {
            fromHeader
        } else {
            extractFromUrl(url)
        }

        val sanitized = sanitizeFileName(rawName).ifBlank { "download_${System.currentTimeMillis()}" }
        val cleanMime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()

        return if (!sanitized.contains('.') || sanitized.endsWith('.')) {
            val inferredExt = mimeToExt[cleanMime]
            if (inferredExt != null) {
                "${sanitized.trimEnd('.')}.$inferredExt"
            } else {
                sanitized.trimEnd('.')
            }
        } else {
            sanitized
        }
    }

    fun parseContentDisposition(header: String): String? {
        filenameStarRegex.find(header)?.groupValues?.getOrNull(1)?.let { encoded ->
            return runCatching {
                URLDecoder.decode(encoded.trim().trim('"'), StandardCharsets.UTF_8.name())
            }.getOrDefault(encoded.trim().trim('"'))
        }

        filenameRegex.find(header)?.let { match ->
            val candidate = match.groupValues[1].ifBlank { match.groupValues[2] }.trim().trim('"')
            if (candidate.isNotBlank()) {
                return runCatching {
                    URLDecoder.decode(candidate, StandardCharsets.UTF_8.name())
                }.getOrDefault(candidate)
            }
        }
        return null
    }

    fun extractFromUrl(url: String): String {
        val decodedPath = runCatching {
            val uri = URI(url.trim())
            val path = uri.rawPath.orEmpty()
            val lastSegment = path.substringAfterLast('/').trim()
            if (lastSegment.isNotBlank()) {
                URLDecoder.decode(lastSegment, StandardCharsets.UTF_8.name())
            } else {
                ""
            }
        }.getOrElse {
            url.substringBefore('?').substringBefore('#').substringAfterLast('/')
        }
        return decodedPath.ifBlank { "file_${System.currentTimeMillis()}" }
    }

    fun sanitizeFileName(name: String): String {
        return name
            .replace(Regex("""[\\/:*?"<>|\x00-\x1F]"""), "_")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('.')
            .take(140)
    }

    fun detectCategory(fileName: String, mimeType: String? = null): DownloadCategory {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        when {
            ext in apkExts -> return DownloadCategory.APK
            ext in videoExts -> return DownloadCategory.VIDEO
            ext in audioExts -> return DownloadCategory.AUDIO
            ext in documentExts -> return DownloadCategory.DOCUMENT
            ext in archiveExts -> return DownloadCategory.ARCHIVE
            ext in imageExts -> return DownloadCategory.IMAGE
        }

        val cleanMime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        return when {
            cleanMime == "application/vnd.android.package-archive" -> DownloadCategory.APK
            cleanMime.startsWith("video/") -> DownloadCategory.VIDEO
            cleanMime.startsWith("audio/") -> DownloadCategory.AUDIO
            cleanMime.startsWith("image/") -> DownloadCategory.IMAGE
            cleanMime == "application/pdf" ||
                cleanMime.startsWith("text/") ||
                cleanMime.contains("word") ||
                cleanMime.contains("excel") ||
                cleanMime.contains("spreadsheet") ||
                cleanMime.contains("presentation") -> DownloadCategory.DOCUMENT
            cleanMime.contains("zip") ||
                cleanMime.contains("rar") ||
                cleanMime.contains("7z") ||
                cleanMime.contains("tar") ||
                cleanMime.contains("gzip") -> DownloadCategory.ARCHIVE
            else -> DownloadCategory.OTHER
        }
    }

    fun guessMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "avi" -> "video/x-msvideo"
            "mov" -> "video/quicktime"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "ogg", "opus" -> "audio/ogg"
            "pdf" -> "application/pdf"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "ppt" -> "application/vnd.ms-powerpoint"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "txt", "md", "log" -> "text/plain"
            "csv" -> "text/csv"
            "json" -> "application/json"
            "epub" -> "application/epub+zip"
            "zip" -> "application/zip"
            "rar" -> "application/vnd.rar"
            "7z" -> "application/x-7z-compressed"
            "tar" -> "application/x-tar"
            "gz", "tgz" -> "application/gzip"
            "apk" -> "application/vnd.android.package-archive"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "svg" -> "image/svg+xml"
            else -> "application/octet-stream"
        }
    }

    fun extractHost(url: String): String {
        return runCatching { URI(url).host.orEmpty().removePrefix("www.") }.getOrDefault("")
    }

    fun isHttpUrl(value: String?): Boolean {
        val trimmed = value?.trim() ?: return false
        return (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)) &&
            trimmed.length > 10 &&
            !trimmed.contains(' ')
    }
}
