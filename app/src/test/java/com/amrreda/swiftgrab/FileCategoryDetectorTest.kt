package com.amrreda.swiftgrab

import com.amrreda.swiftgrab.data.model.DownloadCategory
import com.amrreda.swiftgrab.engine.FileCategoryDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileCategoryDetectorTest {

    @Test
    fun parseContentDisposition_handlesRfc5987AndQuoted() {
        assertEquals(
            "Arabic Book.pdf",
            FileCategoryDetector.parseContentDisposition("attachment; filename*=UTF-8''Arabic%20Book.pdf")
        )
        assertEquals(
            "setup_v2.apk",
            FileCategoryDetector.parseContentDisposition("attachment; filename=\"setup_v2.apk\"")
        )
    }

    @Test
    fun extractFileName_infersExtensionFromMimeWhenMissing() {
        val name = FileCategoryDetector.extractFileName(
            url = "https://example.com/download/item",
            contentDisposition = null,
            mimeType = "application/pdf"
        )
        assertEquals("item.pdf", name)
    }

    @Test
    fun detectCategory_mapsExtensionsAndMimeTypes() {
        assertEquals(DownloadCategory.VIDEO, FileCategoryDetector.detectCategory("movie.mkv"))
        assertEquals(DownloadCategory.AUDIO, FileCategoryDetector.detectCategory("track.flac"))
        assertEquals(DownloadCategory.DOCUMENT, FileCategoryDetector.detectCategory("guide.pdf"))
        assertEquals(DownloadCategory.ARCHIVE, FileCategoryDetector.detectCategory("backup.tar.gz"))
        assertEquals(DownloadCategory.APK, FileCategoryDetector.detectCategory("app.apk"))
        assertEquals(DownloadCategory.IMAGE, FileCategoryDetector.detectCategory("photo.webp"))
        assertEquals(DownloadCategory.VIDEO, FileCategoryDetector.detectCategory("stream", "video/mp4"))
    }

    @Test
    fun isHttpUrl_validatesProperly() {
        assertTrue(FileCategoryDetector.isHttpUrl("https://example.com/file.zip"))
        assertFalse(FileCategoryDetector.isHttpUrl("not a url"))
        assertFalse(FileCategoryDetector.isHttpUrl("ftp://example.com/file.zip"))
    }
}
