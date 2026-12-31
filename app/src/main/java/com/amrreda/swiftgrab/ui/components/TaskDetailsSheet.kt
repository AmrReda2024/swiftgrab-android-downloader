package com.amrreda.swiftgrab.ui.components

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amrreda.swiftgrab.data.local.TaskWithSegments
import com.amrreda.swiftgrab.data.model.DownloadStatus
import com.amrreda.swiftgrab.engine.ChecksumCalculator
import com.amrreda.swiftgrab.engine.FileHashes
import com.amrreda.swiftgrab.ui.i18n.LocalAppStrings
import com.amrreda.swiftgrab.ui.theme.BrandAccent
import com.amrreda.swiftgrab.ui.theme.BrandDanger
import com.amrreda.swiftgrab.ui.theme.BrandPrimary
import com.amrreda.swiftgrab.ui.theme.BrandWarning

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailsSheet(
    item: TaskWithSegments,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onToggleVault: () -> Unit,
    onDelete: (deleteFile: Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val task = item.task
    val segments = item.sortedSegments

    var expectedInput by remember { mutableStateOf(task.expectedChecksum) }
    var manualMatchResult by remember { mutableStateOf<Boolean?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deleteAlsoFile by remember { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
            Text(text = strings.detailsTitle, style = MaterialTheme.typography.titleLarge)

            Text(
                text = task.fileName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailRow(strings.statusLabel, strings.statusLabel(task.statusEnum))
                    DetailRow(strings.categoryLabel, strings.categoryLabel(task.categoryEnum))
                    DetailRow(
                        strings.fileSizeLabel,
                        if (task.totalBytes > 0L) "${formatBytes(task.downloadedBytes)} / ${formatBytes(task.totalBytes)}"
                        else formatBytes(task.downloadedBytes)
                    )
                    DetailRow(strings.sourceUrl, task.url)
                }
            }

            if (segments.size > 1) {
                Text(
                    text = "${strings.connectionsLabel}: ${segments.size}",
                    style = MaterialTheme.typography.labelLarge
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    segments.forEach { seg ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "#${seg.segmentIndex + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.width(26.dp)
                            )
                            LinearProgressIndicator(
                                progress = { seg.progressFraction },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = if (seg.isCompleted) BrandAccent else BrandPrimary
                            )
                            Text(
                                text = "${(seg.progressFraction * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.width(34.dp)
                            )
                        }
                    }
                }
            }

            // Checksums section for completed downloads
            if (task.statusEnum == DownloadStatus.COMPLETED && (task.md5Hash.isNotBlank() || task.sha256Hash.isNotBlank())) {
                HorizontalDivider()
                Text(strings.checksumSection, style = MaterialTheme.typography.titleMedium)

                if (task.md5Hash.isNotBlank()) {
                    HashCopyRow(strings.md5Label, task.md5Hash) {
                        clipboard.setText(AnnotatedString(task.md5Hash))
                        onShowMessage(strings.copied)
                    }
                }
                if (task.sha256Hash.isNotBlank()) {
                    HashCopyRow(strings.sha256Label, task.sha256Hash) {
                        clipboard.setText(AnnotatedString(task.sha256Hash))
                        onShowMessage(strings.copied)
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = expectedInput,
                        onValueChange = {
                            expectedInput = it
                            manualMatchResult = null
                        },
                        placeholder = { Text(strings.verifyHashHint) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Button(
                        onClick = {
                            manualMatchResult = ChecksumCalculator.verifyExpected(
                                FileHashes(task.md5Hash, task.sha256Hash),
                                expectedInput
                            )
                        },
                        enabled = expectedInput.isNotBlank(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(strings.verifyHashBtn)
                    }
                }

                val matchStatus = manualMatchResult ?: task.checksumMatched
                if (matchStatus != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (matchStatus) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (matchStatus) BrandAccent else BrandDanger,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (matchStatus) strings.verifiedOk else strings.verifiedFail,
                            color = if (matchStatus) BrandAccent else BrandDanger,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            HorizontalDivider()

            // Primary action buttons
            if (task.statusEnum == DownloadStatus.COMPLETED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpen,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.open)
                    }
                    OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.share)
                    }
                }

                OutlinedButton(
                    onClick = {
                        onToggleVault()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        if (task.isVault) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = BrandWarning,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (task.isVault) strings.exportFromVault else strings.moveToVault)
                }
            }

            OutlinedButton(
                onClick = { showDeleteConfirm = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandDanger)
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.delete)
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.deleteConfirmTitle) },
            text = {
                Column {
                    Text(task.fileName, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = deleteAlsoFile, onCheckedChange = { deleteAlsoFile = it })
                        Text(strings.deleteAlsoFile, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(deleteAlsoFile)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandDanger)
                ) { Text(strings.confirmDelete) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HashCopyRow(label: String, hash: String, onCopy: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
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
                    text = hash,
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
