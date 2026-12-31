package com.amrreda.swiftgrab.ui.theme

import androidx.compose.ui.graphics.Color
import com.amrreda.swiftgrab.data.model.DownloadCategory

// Deep sapphire + electric cyan pro palette
val BrandPrimary = Color(0xFF38BDF8)
val BrandPrimaryDark = Color(0xFF0284C7)
val BrandSecondary = Color(0xFF818CF8)
val BrandAccent = Color(0xFF34D399)
val BrandWarning = Color(0xFFFBBF24)
val BrandDanger = Color(0xFFF87171)

// Dark surfaces
val DarkBg = Color(0xFF0B1120)
val DarkSurface = Color(0xFF111827)
val DarkSurfaceHigh = Color(0xFF1E293B)
val DarkOutline = Color(0xFF334155)
val DarkOnSurface = Color(0xFFF1F5F9)
val DarkOnSurfaceMuted = Color(0xFF94A3B8)

// Light surfaces
val LightBg = Color(0xFFF4F7FC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceHigh = Color(0xFFE8EEF8)
val LightOutline = Color(0xFFCBD5E1)
val LightOnSurface = Color(0xFF0F172A)
val LightOnSurfaceMuted = Color(0xFF64748B)

fun categoryColor(category: DownloadCategory): Color = when (category) {
    DownloadCategory.VIDEO -> Color(0xFFF43F5E)
    DownloadCategory.AUDIO -> Color(0xFF10B981)
    DownloadCategory.DOCUMENT -> Color(0xFF3B82F6)
    DownloadCategory.ARCHIVE -> Color(0xFFF59E0B)
    DownloadCategory.APK -> Color(0xFF14B8A6)
    DownloadCategory.IMAGE -> Color(0xFFA855F7)
    DownloadCategory.OTHER -> Color(0xFF64748B)
}
