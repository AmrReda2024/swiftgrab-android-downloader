package com.amrreda.swiftgrab.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amrreda.swiftgrab.data.local.TaskWithSegments
import com.amrreda.swiftgrab.data.model.DownloadStatus
import com.amrreda.swiftgrab.engine.FileCategoryDetector
import com.amrreda.swiftgrab.ui.i18n.LocalAppStrings
import com.amrreda.swiftgrab.ui.theme.BrandAccent
import com.amrreda.swiftgrab.ui.theme.BrandDanger
import com.amrreda.swiftgrab.ui.theme.BrandPrimary
import com.amrreda.swiftgrab.ui.theme.BrandWarning
import com.amrreda.swiftgrab.ui.theme.categoryColor

@Composable
fun DownloadTaskCard(
    item: TaskWithSegments,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onOpen: () -> Unit,
    onDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val task = item.task
    val status = task.statusEnum
    val catColor = categoryColor(task.categoryEnum)
    val segments = item.sortedSegments
    var expandSegments by remember(task.id) { mutableStateOf(false) }

    val animatedProgress by animateFloatAsState(
        targetValue = if (status == DownloadStatus.COMPLETED) 1f else task.progressFraction,
        label = "taskProgress"
    )

    val statusColor = when (status) {
        DownloadStatus.DOWNLOADING, DownloadStatus.CONNECTING -> MaterialTheme.colorScheme.primary
        DownloadStatus.VERIFYING -> BrandSecondaryColor
        DownloadStatus.COMPLETED -> BrandAccent
        DownloadStatus.PAUSED -> BrandWarning
        DownloadStatus.SCHEDULED -> Color(0xFF818CF8)
        DownloadStatus.FAILED, DownloadStatus.CANCELED -> BrandDanger
        DownloadStatus.QUEUED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onDetails() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Category icon badge
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(catColor.copy(alpha = 0.16f))
                ) {
                    Icon(
                        imageVector = categoryIcon(task.categoryEnum),
                        contentDescription = null,
                        tint = catColor,
                        modifier = Modifier.size(25.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (task.isVault) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = BrandWarning,
                                modifier = Modifier
                                    .size(14.dp)
                                    .padding(end = 3.dp)
                            )
                        }
                        Text(
                            text = task.fileName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val host = remember(task.url) { FileCategoryDetector.extractHost(task.url) }
                        if (host.isNotBlank()) {
                            Text(
                                text = host,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }

                        // Status pill
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = statusColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = strings.statusLabel(status),
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        if (segments.size > 1) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = BrandPrimary.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = null,
                                        tint = BrandPrimary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "${segments.size}x",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrandPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Primary action button
                when (status) {
                    DownloadStatus.DOWNLOADING, DownloadStatus.CONNECTING, DownloadStatus.QUEUED -> {
                        FilledTonalIconButton(onClick = onPause, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Rounded.Pause, contentDescription = strings.pause, modifier = Modifier.size(20.dp))
                        }
                    }
                    DownloadStatus.PAUSED, DownloadStatus.SCHEDULED -> {
                        FilledTonalIconButton(onClick = onResume, modifier = Modifier.size(38.dp)) {
                            Icon(
                                if (status == DownloadStatus.SCHEDULED) Icons.Rounded.Schedule else Icons.Rounded.PlayArrow,
                                contentDescription = strings.resume,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    DownloadStatus.FAILED, DownloadStatus.CANCELED -> {
                        FilledTonalIconButton(onClick = onResume, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = strings.retry, tint = BrandDanger, modifier = Modifier.size(20.dp))
                        }
                    }
                    DownloadStatus.COMPLETED -> {
                        FilledTonalIconButton(onClick = onOpen, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = strings.open, tint = BrandAccent, modifier = Modifier.size(19.dp))
                        }
                    }
                    DownloadStatus.VERIFYING -> {
                        IconButton(onClick = onDetails, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Rounded.Info, contentDescription = strings.details)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Main progress bar
            if (status == DownloadStatus.CONNECTING || status == DownloadStatus.VERIFYING ||
                (status == DownloadStatus.DOWNLOADING && task.totalBytes <= 0L)
            ) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            } else {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Size / Percentage / Speed / ETA / Segment Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val sizeText = if (task.totalBytes > 0L) {
                    "${formatBytes(task.downloadedBytes)} / ${formatBytes(task.totalBytes)}"
                } else {
                    "${formatBytes(task.downloadedBytes)} • ${strings.sizeUnknown}"
                }
                Text(
                    text = sizeText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (status == DownloadStatus.DOWNLOADING) {
                        Text(
                            text = formatBytesPerSec(task.speedBytesPerSec),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = formatEta(task.etaSeconds, strings.etaUnknown),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (status == DownloadStatus.COMPLETED && task.checksumMatched != null) {
                        Icon(
                            imageVector = if (task.checksumMatched) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (task.checksumMatched) BrandAccent else BrandDanger,
                            modifier = Modifier.size(16.dp)
                        )
                    } else if (task.totalBytes > 0L) {
                        Text(
                            text = "${(task.progressFraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (segments.size > 1) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { expandSegments = !expandSegments }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (expandSegments) strings.hideSegments else strings.showSegments,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = if (expandSegments) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            if (status == DownloadStatus.FAILED && task.errorMessage.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = task.errorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = BrandDanger,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Expandable per-segment live grid
            AnimatedVisibility(visible = expandSegments && segments.size > 1) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    val chunked = segments.chunked(2)
                    chunked.forEach { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { seg ->
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${strings.segmentPrefix} ${seg.segmentIndex + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${(seg.progressFraction * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (seg.isCompleted) BrandAccent else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    LinearProgressIndicator(
                                        progress = { seg.progressFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(CircleShape),
                                        color = if (seg.isCompleted) BrandAccent else BrandPrimary,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

private val BrandSecondaryColor = Color(0xFF818CF8)
