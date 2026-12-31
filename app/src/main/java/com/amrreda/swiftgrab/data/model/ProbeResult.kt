package com.amrreda.swiftgrab.data.model

data class ProbeResult(
    val url: String,
    val finalUrl: String,
    val fileName: String,
    val totalBytes: Long,
    val mimeType: String,
    val supportsRange: Boolean,
    val category: DownloadCategory,
    val statusCode: Int
)
