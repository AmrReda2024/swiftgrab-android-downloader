package com.amrreda.swiftgrab.data.model

enum class DownloadStatus {
    QUEUED,
    CONNECTING,
    DOWNLOADING,
    PAUSED,
    SCHEDULED,
    VERIFYING,
    COMPLETED,
    FAILED,
    CANCELED;

    val isActive: Boolean
        get() = this == QUEUED || this == CONNECTING || this == DOWNLOADING || this == VERIFYING
}
