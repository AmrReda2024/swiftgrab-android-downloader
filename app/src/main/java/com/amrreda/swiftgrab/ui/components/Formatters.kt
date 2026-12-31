package com.amrreda.swiftgrab.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.ui.graphics.vector.ImageVector
import com.amrreda.swiftgrab.data.model.DownloadCategory
import java.util.Locale

fun formatBytes(bytes: Long): String {
    if (bytes < 0L) return "—"
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f GB", gb)
}

fun formatBytesPerSec(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return "0 KB/s"
    return "${formatBytes(bytesPerSec)}/s"
}

fun formatEta(seconds: Long, unknownLabel: String = "--"): String {
    if (seconds < 0L) return unknownLabel
    if (seconds == 0L) return "0s"
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return when {
        h > 0 -> String.format(Locale.US, "%dh %02dm", h, m)
        m > 0 -> String.format(Locale.US, "%dm %02ds", m, s)
        else -> "${s}s"
    }
}

fun formatTimeMinutes(minutesOfDay: Int): String {
    val h = (minutesOfDay / 60).coerceIn(0, 23)
    val m = (minutesOfDay % 60).coerceIn(0, 59)
    return String.format(Locale.US, "%02d:%02d", h, m)
}

fun categoryIcon(category: DownloadCategory): ImageVector = when (category) {
    DownloadCategory.VIDEO -> Icons.Rounded.VideoFile
    DownloadCategory.AUDIO -> Icons.Rounded.AudioFile
    DownloadCategory.DOCUMENT -> Icons.Rounded.Description
    DownloadCategory.ARCHIVE -> Icons.Rounded.FolderZip
    DownloadCategory.APK -> Icons.Rounded.Android
    DownloadCategory.IMAGE -> Icons.Rounded.Image
    DownloadCategory.OTHER -> Icons.AutoMirrored.Rounded.InsertDriveFile
}
