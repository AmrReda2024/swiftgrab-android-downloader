package com.amrreda.swiftgrab

import com.amrreda.swiftgrab.engine.BatchUrlGenerator
import org.junit.Assert.assertEquals
import org.junit.Test

class BatchUrlGeneratorTest {

    @Test
    fun extractUrlsFromText_findsDistinctHttpUrls() {
        val text = """
            Check these files:
            https://example.com/a.zip, and http://cdn.example.org/b.pdf.
            Duplicate: https://example.com/a.zip
            Not a link: ftp://ignored.com/x
        """.trimIndent()

        val result = BatchUrlGenerator.extractUrlsFromText(text)
        assertEquals(
            listOf("https://example.com/a.zip", "http://cdn.example.org/b.pdf"),
            result
        )
    }

    @Test
    fun expandPattern_numericWithZeroPadding() {
        val expanded = BatchUrlGenerator.expandPattern("https://site.com/ep_[01-04].mp4")
        assertEquals(
            listOf(
                "https://site.com/ep_01.mp4",
                "https://site.com/ep_02.mp4",
                "https://site.com/ep_03.mp4",
                "https://site.com/ep_04.mp4"
            ),
            expanded
        )
    }

    @Test
    fun expandPattern_alphabeticRange() {
        val expanded = BatchUrlGenerator.expandPattern("https://site.com/part_[a-c].rar")
        assertEquals(
            listOf(
                "https://site.com/part_a.rar",
                "https://site.com/part_b.rar",
                "https://site.com/part_c.rar"
            ),
            expanded
        )
    }
}
