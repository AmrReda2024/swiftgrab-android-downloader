package com.amrreda.swiftgrab.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.amrreda.swiftgrab.engine.FileCategoryDetector
import com.amrreda.swiftgrab.ui.i18n.LocalAppStrings
import com.amrreda.swiftgrab.ui.theme.BrandAccent
import com.amrreda.swiftgrab.ui.theme.BrandPrimary
import com.amrreda.swiftgrab.ui.theme.BrandWarning
import com.amrreda.swiftgrab.ui.viewmodel.ProbeUiState
import kotlinx.coroutines.delay

private data class SampleLink(val label: String, val url: String, val suggestedName: String)

private val QuickSamples = listOf(
    SampleLink(
        label = "PDF (W3C)",
        url = "https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf",
        suggestedName = "w3c_sample.pdf"
    ),
    SampleLink(
        label = "1MB BIN",
        url = "https://proof.ovh.net/files/1Mb.dat",
        suggestedName = "test_1mb.bin"
    ),
    SampleLink(
        label = "10MB BIN",
        url = "https://proof.ovh.net/files/10Mb.dat",
        suggestedName = "test_10mb.bin"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDownloadSheet(
    initialUrl: String = "",
    initialVault: Boolean = false,
    defaultSegments: Int = 8,
    probeState: ProbeUiState,
    onProbe: (String, String, String) -> Unit,
    onClearProbe: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (
        url: String,
        fileName: String,
        segments: Int,
        isVault: Boolean,
        expectedChecksum: String,
        referer: String,
        userAgent: String,
        delayMinutes: Int,
        nightQueueOnly: Boolean
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var url by remember { mutableStateOf(initialUrl) }
    var fileName by remember {
        mutableStateOf(
            if (initialUrl.isNotBlank()) FileCategoryDetector.extractFileName(initialUrl) else ""
        )
    }
    var segments by remember { mutableIntStateOf(defaultSegments.coerceIn(1, 16)) }
    var isVault by remember { mutableStateOf(initialVault) }
    var showAdvanced by remember { mutableStateOf(false) }
    var scheduleEnabled by remember { mutableStateOf(false) }
    var delayMinutes by remember { mutableIntStateOf(15) }
    var nightQueueOnly by remember { mutableStateOf(false) }
    var expectedChecksum by remember { mutableStateOf("") }
    var customReferer by remember { mutableStateOf("") }
    var customUa by remember { mutableStateOf("") }

    // Auto-fill filename when probe completes
    LaunchedEffect(probeState.result) {
        val result = probeState.result
        if (result != null && result.fileName.isNotBlank()) {
            fileName = result.fileName
        }
    }

    // Debounced auto-probe when a valid URL is entered
    LaunchedEffect(url) {
        if (FileCategoryDetector.isHttpUrl(url)) {
            delay(650)
            if (probeState.result?.url != url.trim()) {
                onProbe(url.trim(), customReferer, customUa)
            }
        }
    }

    val isValidUrl = FileCategoryDetector.isHttpUrl(url)

    ModalBottomSheet(
        onDismissRequest = {
            onClearProbe()
            onDismiss()
        },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.addDownloadTitle,
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = url,
                onValueChange = {
                    url = it
                    if (fileName.isBlank() && FileCategoryDetector.isHttpUrl(it)) {
                        fileName = FileCategoryDetector.extractFileName(it)
                    }
                },
                label = { Text(strings.urlLabel) },
                placeholder = { Text(strings.urlPlaceholder) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                trailingIcon = {
                    IconButton(onClick = {
                        val pasted = clipboard.getText()?.text?.trim().orEmpty()
                        if (pasted.isNotBlank()) {
                            url = pasted
                            if (FileCategoryDetector.isHttpUrl(pasted)) {
                                fileName = FileCategoryDetector.extractFileName(pasted)
                            }
                        }
                    }) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = strings.paste)
                    }
                }
            )

            // Quick Sample chips for immediate testing
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.quickSamplesTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickSamples.forEach { sample ->
                        FilterChip(
                            selected = url == sample.url,
                            onClick = {
                                url = sample.url
                                fileName = sample.suggestedName
                                onProbe(sample.url, "", "")
                            },
                            label = { Text(sample.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            // Probe action & status card
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { onProbe(url.trim(), customReferer, customUa) },
                    enabled = isValidUrl && !probeState.isLoading,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (probeState.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.probing)
                    } else {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.probe)
                    }
                }
            }

            val probe = probeState.result
            if (probe != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${strings.probeSuccess} • ${strings.categoryLabel(probe.category)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (probe.totalBytes > 0L) formatBytes(probe.totalBytes) else strings.sizeUnknown,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (probe.supportsRange) strings.resumeSupported else strings.singleStream,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (probe.supportsRange) BrandAccent else BrandWarning
                            )
                        }
                    }
                }
            } else if (!probeState.error.isNullOrBlank()) {
                Text(
                    text = "${strings.probeFailed} (${probeState.error})",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrandWarning
                )
            }

            OutlinedTextField(
                value = fileName,
                onValueChange = { fileName = it },
                label = { Text(strings.fileNameLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            // Parallel connections slider + presets
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = BrandPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.connectionsLabel, style = MaterialTheme.typography.labelLarge)
                    }
                    Text(
                        text = "$segments ${strings.threadsLabel}",
                        style = MaterialTheme.typography.labelLarge,
                        color = BrandPrimary
                    )
                }
                Slider(
                    value = segments.toFloat(),
                    onValueChange = { segments = it.toInt().coerceIn(1, 16) },
                    valueRange = 1f..16f,
                    steps = 14
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 4, 8, 16).forEach { count ->
                        FilterChip(
                            selected = segments == count,
                            onClick = { segments = count },
                            label = { Text("${count}x") }
                        )
                    }
                }
            }

            // Vault toggle
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = BrandWarning, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.saveToVault, style = MaterialTheme.typography.labelLarge)
                        Text(
                            strings.saveToVaultHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = isVault, onCheckedChange = { isVault = it })
                }
            }

            // Advanced collapsible section
            TextButton(
                onClick = { showAdvanced = !showAdvanced },
                modifier = Modifier.align(Alignment.Start)
            ) {
                Icon(
                    if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.advancedOptions)
            }

            AnimatedVisibility(visible = showAdvanced) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.scheduleDownload, style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = scheduleEnabled, onCheckedChange = { scheduleEnabled = it })
                    }
                    if (scheduleEnabled) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            listOf(5, 15, 30, 60, 180).forEach { mins ->
                                FilterChip(
                                    selected = delayMinutes == mins && !nightQueueOnly,
                                    onClick = {
                                        delayMinutes = mins
                                        nightQueueOnly = false
                                    },
                                    label = { Text("$mins m") }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.nightQueueOnly, style = MaterialTheme.typography.bodySmall)
                            Switch(checked = nightQueueOnly, onCheckedChange = { nightQueueOnly = it })
                        }
                    }

                    OutlinedTextField(
                        value = expectedChecksum,
                        onValueChange = { expectedChecksum = it },
                        label = { Text(strings.expectedChecksumLabel) },
                        placeholder = { Text(strings.expectedChecksumHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = customReferer,
                        onValueChange = { customReferer = it },
                        label = { Text(strings.customRefererLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = customUa,
                        onValueChange = { customUa = it },
                        label = { Text(strings.customUaLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    onConfirm(
                        url.trim(),
                        fileName.trim(),
                        segments,
                        isVault,
                        expectedChecksum.trim(),
                        customReferer.trim(),
                        customUa.trim(),
                        if (scheduleEnabled && !nightQueueOnly) delayMinutes else 0,
                        scheduleEnabled && nightQueueOnly
                    )
                    onClearProbe()
                    onDismiss()
                },
                enabled = isValidUrl,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.startDownload, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
