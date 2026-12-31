package com.amrreda.swiftgrab.ui.screens

import android.app.TimePickerDialog
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amrreda.swiftgrab.data.preferences.AppSettings
import com.amrreda.swiftgrab.data.preferences.ThemeMode
import com.amrreda.swiftgrab.engine.ChecksumCalculator
import com.amrreda.swiftgrab.engine.FileHashes
import com.amrreda.swiftgrab.ui.components.formatTimeMinutes
import com.amrreda.swiftgrab.ui.i18n.LocalAppStrings
import com.amrreda.swiftgrab.ui.theme.BrandAccent
import com.amrreda.swiftgrab.ui.theme.BrandDanger
import com.amrreda.swiftgrab.ui.theme.BrandPrimary

@Composable
fun SettingsScreen(
    settings: AppSettings,
    standaloneHashLoading: Boolean,
    standaloneHashes: Pair<String, FileHashes>?,
    onSetLanguage: (String) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetDefaultSegments: (Int) -> Unit,
    onSetMaxConcurrent: (Int) -> Unit,
    onSetSpeedLimitKbps: (Int) -> Unit,
    onSetWifiOnly: (Boolean) -> Unit,
    onSetMaxRetries: (Int) -> Unit,
    onSetClipboardMonitor: (Boolean) -> Unit,
    onSetNightSchedule: (Boolean, Int, Int) -> Unit,
    onSetVaultBiometric: (Boolean) -> Unit,
    onPickFileForHash: (Uri, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var expectedVerifyHash by remember { mutableStateOf("") }
    var verifyResult by remember { mutableStateOf<Boolean?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            var displayName = uri.lastPathSegment ?: "file"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) {
                    displayName = cursor.getString(nameIndex) ?: displayName
                }
            }
            verifyResult = null
            onPickFileForHash(uri, displayName)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Engine & Performance
        item {
            SectionCard(title = strings.settingsEngine, icon = Icons.Rounded.Bolt) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.defaultConnections, style = MaterialTheme.typography.bodyMedium)
                    Text("${settings.defaultSegments}x", color = BrandPrimary, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = settings.defaultSegments.toFloat(),
                    onValueChange = { onSetDefaultSegments(it.toInt().coerceIn(1, 16)) },
                    valueRange = 1f..16f,
                    steps = 14
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.maxConcurrent, style = MaterialTheme.typography.bodyMedium)
                    Text("${settings.maxConcurrentDownloads}", color = BrandPrimary, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = settings.maxConcurrentDownloads.toFloat(),
                    onValueChange = { onSetMaxConcurrent(it.toInt().coerceIn(1, 5)) },
                    valueRange = 1f..5f,
                    steps = 3
                )

                Text(strings.speedLimit, style = MaterialTheme.typography.bodyMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val presets = listOf(
                        0 to strings.unlimited,
                        512 to "512 KB/s",
                        1024 to "1 MB/s",
                        2048 to "2 MB/s",
                        5120 to "5 MB/s",
                        10240 to "10 MB/s"
                    )
                    presets.forEach { (kbps, label) ->
                        FilterChip(
                            selected = settings.speedLimitKbps == kbps,
                            onClick = { onSetSpeedLimitKbps(kbps) },
                            label = { Text(label) }
                        )
                    }
                }

                HorizontalDivider()

                SwitchRow(
                    title = strings.wifiOnlyTitle,
                    subtitle = strings.wifiOnlyDesc,
                    checked = settings.wifiOnly,
                    onCheckedChange = onSetWifiOnly
                )
                SwitchRow(
                    title = strings.clipboardMonitorTitle,
                    subtitle = strings.clipboardMonitorDesc,
                    checked = settings.clipboardMonitor,
                    onCheckedChange = onSetClipboardMonitor
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.maxRetries, style = MaterialTheme.typography.bodyMedium)
                    Text("${settings.maxRetries}", color = BrandPrimary, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = settings.maxRetries.toFloat(),
                    onValueChange = { onSetMaxRetries(it.toInt().coerceIn(0, 10)) },
                    valueRange = 0f..10f,
                    steps = 9
                )
            }
        }

        // Scheduler & Night Queue
        item {
            SectionCard(title = strings.settingsSchedule, icon = Icons.Rounded.Schedule) {
                SwitchRow(
                    title = strings.nightScheduleTitle,
                    subtitle = strings.nightScheduleDesc,
                    checked = settings.nightScheduleEnabled,
                    onCheckedChange = { enabled ->
                        onSetNightSchedule(enabled, settings.nightStartMinutes, settings.nightEndMinutes)
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, h, m -> onSetNightSchedule(settings.nightScheduleEnabled, h * 60 + m, settings.nightEndMinutes) },
                                settings.nightStartMinutes / 60,
                                settings.nightStartMinutes % 60,
                                true
                            ).show()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("${strings.nightStartLabel}: ${formatTimeMinutes(settings.nightStartMinutes)}")
                    }
                    OutlinedButton(
                        onClick = {
                            TimePickerDialog(
                                context,
                                { _, h, m -> onSetNightSchedule(settings.nightScheduleEnabled, settings.nightStartMinutes, h * 60 + m) },
                                settings.nightEndMinutes / 60,
                                settings.nightEndMinutes % 60,
                                true
                            ).show()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("${strings.nightEndLabel}: ${formatTimeMinutes(settings.nightEndMinutes)}")
                    }
                }
            }
        }

        // Standalone File Integrity Verifier Tool
        item {
            SectionCard(title = strings.settingsChecksumTool, icon = Icons.Rounded.VerifiedUser) {
                Button(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(strings.pickFileToHash)
                }

                if (standaloneHashLoading) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(strings.computingHash, style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (standaloneHashes != null) {
                    val (fileName, hashes) = standaloneHashes
                    Text(fileName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    HashRowCompact("MD5", hashes.md5) {
                        clipboard.setText(AnnotatedString(hashes.md5))
                        onShowMessage(strings.copied)
                    }
                    HashRowCompact("SHA-256", hashes.sha256) {
                        clipboard.setText(AnnotatedString(hashes.sha256))
                        onShowMessage(strings.copied)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = expectedVerifyHash,
                            onValueChange = {
                                expectedVerifyHash = it
                                verifyResult = null
                            },
                            placeholder = { Text(strings.verifyHashHint) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Button(
                            onClick = { verifyResult = ChecksumCalculator.verifyExpected(hashes, expectedVerifyHash) },
                            enabled = expectedVerifyHash.isNotBlank(),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text(strings.verifyHashBtn) }
                    }
                    if (verifyResult != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (verifyResult == true) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = if (verifyResult == true) BrandAccent else BrandDanger,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (verifyResult == true) strings.verifiedOk else strings.verifiedFail,
                                color = if (verifyResult == true) BrandAccent else BrandDanger,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }

        // Appearance, Language & Security
        item {
            SectionCard(title = strings.settingsAppearance, icon = Icons.Rounded.Palette) {
                Text(strings.languageLabel, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = settings.language == "ar",
                        onClick = { onSetLanguage("ar") },
                        label = { Text("العربية (RTL)") }
                    )
                    FilterChip(
                        selected = settings.language == "en",
                        onClick = { onSetLanguage("en") },
                        label = { Text("English (LTR)") }
                    )
                }

                Text(strings.themeLabel, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.themeMode == ThemeMode.DARK,
                        onClick = { onSetThemeMode(ThemeMode.DARK) },
                        label = { Text(strings.themeDark) }
                    )
                    FilterChip(
                        selected = settings.themeMode == ThemeMode.LIGHT,
                        onClick = { onSetThemeMode(ThemeMode.LIGHT) },
                        label = { Text(strings.themeLight) }
                    )
                    FilterChip(
                        selected = settings.themeMode == ThemeMode.SYSTEM,
                        onClick = { onSetThemeMode(ThemeMode.SYSTEM) },
                        label = { Text(strings.themeSystem) }
                    )
                }

                SwitchRow(
                    title = strings.dynamicColorTitle,
                    subtitle = strings.dynamicColorDesc,
                    checked = settings.dynamicColor,
                    onCheckedChange = onSetDynamicColor
                )

                HorizontalDivider()

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = BrandAccent, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.biometricSettingTitle, style = MaterialTheme.typography.bodyMedium)
                        Text(strings.biometricSettingDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = settings.vaultBiometricEnabled, onCheckedChange = onSetVaultBiometric)
                }
            }
        }

        // About
        item {
            SectionCard(title = strings.aboutTitle, icon = Icons.Rounded.Info) {
                Text(strings.aboutDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun HashRowCompact(label: String, hash: String, onCopy: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text(
                    hash,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onCopy) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}
