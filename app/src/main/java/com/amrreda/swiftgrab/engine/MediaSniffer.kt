package com.amrreda.swiftgrab.engine

import com.amrreda.swiftgrab.data.model.DownloadCategory

data class SniffedMediaItem(
    val url: String,
    val fileName: String,
    val category: DownloadCategory,
    val mimeType: String,
    val pageReferer: String = "",
    val cookies: String = "",
    val userAgent: String = ""
)

object MediaSniffer {

    private val downloadableExtensions = setOf(
        "mp4", "mkv", "webm", "avi", "mov", "m4v", "flv", "3gp",
        "mp3", "m4a", "aac", "flac", "wav", "ogg", "opus",
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "epub", "csv",
        "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "iso",
        "apk", "xapk", "apks",
        "jpg", "jpeg", "png", "webp", "gif", "svg"
    )

    private val ignoredExtensions = setOf(
        "css", "js", "mjs", "woff", "woff2", "ttf", "otf", "ico", "map", "html", "htm", "php"
    )

    fun evaluateCandidate(
        url: String,
        mimeType: String? = null,
        pageReferer: String = "",
        cookies: String = "",
        userAgent: String = "",
        forceAccept: Boolean = false
    ): SniffedMediaItem? {
        val cleanUrl = url.trim()
        if (!FileCategoryDetector.isHttpUrl(cleanUrl)) return null
        if (cleanUrl.startsWith("blob:") || cleanUrl.startsWith("data:")) return null

        val pathWithoutQuery = cleanUrl.substringBefore('?').substringBefore('#')
        val ext = pathWithoutQuery.substringAfterLast('/', "")
            .substringAfterLast('.', "")
            .lowercase()

        if (!forceAccept && ext in ignoredExtensions) return null

        val cleanMime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        val isMediaMime = cleanMime.startsWith("video/") ||
            cleanMime.startsWith("audio/") ||
            cleanMime == "application/pdf" ||
            cleanMime == "application/zip" ||
            cleanMime == "application/vnd.android.package-archive" ||
            cleanMime == "application/octet-stream" ||
            cleanMime == "application/x-rar-compressed" ||
            cleanMime == "application/x-7z-compressed"

        val isDownloadableExt = ext in downloadableExtensions
        if (!forceAccept && !isDownloadableExt && !isMediaMime) return null

        // Filter out tiny tracking pixels / favicons by common patterns unless forced
        val lowerUrl = cleanUrl.lowercase()
        if (!forceAccept && ext in setOf("png", "jpg", "jpeg", "gif", "svg", "webp")) {
            if (lowerUrl.contains("favicon") || lowerUrl.contains("sprite") ||
                lowerUrl.contains("logo") || lowerUrl.contains("analytics") ||
                lowerUrl.contains("pixel") || lowerUrl.contains("tracker")
            ) {
                return null
            }
        }

        val fileName = FileCategoryDetector.extractFileName(cleanUrl, null, cleanMime)
        val detectedMime = cleanMime.ifBlank { FileCategoryDetector.guessMimeType(fileName) }
        val category = FileCategoryDetector.detectCategory(fileName, detectedMime)

        return SniffedMediaItem(
            url = cleanUrl,
            fileName = fileName,
            category = category,
            mimeType = detectedMime,
            pageReferer = pageReferer,
            cookies = cookies,
            userAgent = userAgent
        )
    }

    /**
     * Lightweight DOM scan injected after page load to capture HTML5 video/audio sources and direct file links.
     */
    const val DOM_SCAN_SCRIPT: String = """
        (function() {
            var found = [];
            var seen = {};
            function add(raw) {
                if (!raw || typeof raw !== 'string') return;
                if (raw.indexOf('http://') === 0 || raw.indexOf('https://') === 0) {
                    if (!seen[raw] && found.length < 60) {
                        seen[raw] = true;
                        found.push(raw);
                    }
                }
            }
            document.querySelectorAll('video, audio, source').forEach(function(el) {
                add(el.currentSrc);
                add(el.src);
                var ds = el.getAttribute('data-src');
                if (ds) add(ds);
            });
            var extRe = /\.(mp4|mkv|webm|mov|m4v|mp3|m4a|flac|wav|ogg|pdf|zip|rar|7z|tar|gz|apk|iso|epub|docx|xlsx|pptx)(\?|#|$)/i;
            document.querySelectorAll('a[href]').forEach(function(a) {
                var href = a.href;
                if (href && (extRe.test(href) || a.hasAttribute('download'))) {
                    add(href);
                }
            });
            return JSON.stringify(found);
        })();
    """
}
