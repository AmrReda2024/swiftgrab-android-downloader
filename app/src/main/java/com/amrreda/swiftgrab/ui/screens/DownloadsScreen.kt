package com.amrreda.swiftgrab.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Queue
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amrreda.swiftgrab.data.local.TaskWithSegments
import com.amrreda.swiftgrab.data.model.DownloadCategory
import com.amrreda.swiftgrab.data.model.DownloadStatus
import com.amrreda.swiftgrab.engine.ActiveTransferSummary
import com.amrreda.swiftgrab.ui.components.DownloadTaskCard
import com.amrreda.swiftgrab.ui.components.formatBytes
import com.amrreda.swiftgrab.ui.components.formatBytesPerSec
import com.amrreda.swiftgrab.ui.i18n.LocalAppStrings
import com.amrreda.swiftgrab.ui.theme.BrandAccent
import com.amrreda.swiftgrab.ui.theme.BrandPrimary
import com.amrreda.swiftgrab.ui.theme.BrandWarning
import com.amrreda.swiftgrab.ui.viewmodel.SortOption
import com.amrreda.swiftgrab.ui.viewmodel.StatusFilter
import com.amrreda.swiftgrab.ui.viewmodel.StorageStats

@Composable
fun DownloadsScreen(
    tasks: List<TaskWithSegments>,
    allPublicTasks: List<TaskWithSegments>,
    summary: ActiveTransferSummary,
    storageStats: StorageStats,
    statusFilter: StatusFilter,
    categoryFilter: DownloadCategory?,
    searchQuery: String,
    sortOption: SortOption,
    clipboardUrl: String?,
    wifiPaused: Boolean,
    onStatusFilterChange: (StatusFilter) -> Unit,
    onCategoryFilterChange: (DownloadCategory?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSortOptionChange: (SortOption) -> Unit,
    onNewDownload: () -> Unit,
    onBatchDownload: () -> Unit,
    onQuickVaultDownload: () -> Unit,
    onAcceptClipboard: () -> Unit,
    onDismissClipboard: () -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onClearCompleted: () -> Unit,
    onPauseTask: (Long) -> Unit,
    onResumeTask: (Long) -> Unit,
    onOpenTask: (TaskWithSegments) -> Unit,
    onDetailsTask: (TaskWithSegments) -> Unit
) {
    val strings = LocalAppStrings.current
    var showSortMenu by remember { mutableStateOf(false) }
    var showBulkMenu by remember { mutableStateOf(false) }

    val activeTotal = allPublicTasks.count { it.task.statusEnum == DownloadStatus.DOWNLOADING || it.task.statusEnum == DownloadStatus.CONNECTING }
    val queuedTotal = allPublicTasks.count { it.task.statusEnum == DownloadStatus.QUEUED }
    val doneTotal = allPublicTasks.count { it.task.statusEnum == DownloadStatus.COMPLETED }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Speed & Storage Dashboard
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
                tonalElevation = 4.dp
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF0F172A),
                                    Color(0xFF1E3A8A),
                                    Color(0xFF0369A1)
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = strings.globalSpeed,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Speed,
                                        contentDescription = null,
                                        tint = BrandPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = formatBytesPerSec(summary.totalSpeedBytesPerSec),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MiniStatBadge(strings.activeCount, activeTotal.toString(), BrandPrimary)
                                MiniStatBadge(strings.queuedCount, queuedTotal.toString(), BrandWarning)
                                MiniStatBadge(strings.completedCount, doneTotal.toString(), BrandAccent)
                            }
                        }

                        // Storage bar
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Storage,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.75f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = strings.freeStorage,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.78f)
                                    )
                                }
                                Text(
                                    text = "${formatBytes(storageStats.freeBytes)} ${strings.ofTotal} ${formatBytes(storageStats.totalBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                            LinearProgressIndicator(
                                progress = { storageStats.usedFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CircleShape),
                                color = BrandPrimary,
                                trackColor = Color.White.copy(alpha = 0.2f)
                            )
                        }

                        // Quick action buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onNewDownload,
                                modifier = Modifier.weight(1.3f),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrandPrimary,
                                    contentColor = Color(0xFF001E2E)
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Rounded.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(strings.newDownload, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                            }
                            FilledTonalButton(
                                onClick = onBatchDownload,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.16f),
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Rounded.Queue, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.batchDownload, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                            }
                            FilledTonalButton(
                                onClick = onQuickVaultDownload,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.16f),
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.quickVault, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        // Wi-Fi Only Paused Banner
        if (wifiPaused) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = BrandWarning.copy(alpha = 0.15f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = BrandWarning)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.wifiPausedBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = BrandWarning,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Clipboard Detection Banner
        item {
            AnimatedVisibility(visible = !clipboardUrl.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.clipboardDetected, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = clipboardUrl.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDismissClipboard) { Text(strings.dismiss) }
                            Spacer(modifier = Modifier.width(6.dp))
                            Button(
                                onClick = onAcceptClipboard,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text(strings.downloadNow)
                            }
                        }
                    }
                }
            }
        }

        // Search + Sort + Bulk Actions
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(strings.searchHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = null)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )

                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort")
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        SortOption.entries.forEach { option ->
                            val label = when (option) {
                                SortOption.NEWEST -> strings.sortNewest
                                SortOption.SIZE -> strings.sortSize
                                SortOption.NAME -> strings.sortName
                                SortOption.SPEED -> strings.sortSpeed
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (option == sortOption) "✓ $label" else label,
                                        fontWeight = if (option == sortOption) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onSortOptionChange(option)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }

                Box {
                    IconButton(onClick = { showBulkMenu = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Actions")
                    }
                    DropdownMenu(expanded = showBulkMenu, onDismissRequest = { showBulkMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(strings.pauseAll) },
                            leadingIcon = { Icon(Icons.Rounded.PauseCircle, contentDescription = null) },
                            onClick = {
                                showBulkMenu = false
                                onPauseAll()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.resumeAll) },
                            leadingIcon = { Icon(Icons.Rounded.PlayCircle, contentDescription = null) },
                            onClick = {
                                showBulkMenu = false
                                onResumeAll()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.clearCompleted) },
                            leadingIcon = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null) },
                            onClick = {
                                showBulkMenu = false
                                onClearCompleted()
                            }
                        )
                    }
                }
            }
        }

        // Status filter chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusFilter.entries.forEach { filter ->
                    val label = when (filter) {
                        StatusFilter.ALL -> strings.filterAll
                        StatusFilter.ACTIVE -> strings.filterActive
                        StatusFilter.SCHEDULED -> strings.filterScheduled
                        StatusFilter.COMPLETED -> strings.filterCompleted
                        StatusFilter.FAILED -> strings.filterFailed
                    }
                    FilterChip(
                        selected = statusFilter == filter,
                        onClick = { onStatusFilterChange(filter) },
                        label = { Text(label) }
                    )
                }
            }
        }

        // Category chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = categoryFilter == null,
                    onClick = { onCategoryFilterChange(null) },
                    label = { Text(strings.filterAll) }
                )
                DownloadCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = {
                            onCategoryFilterChange(if (categoryFilter == cat) null else cat)
                        },
                        label = { Text(strings.categoryLabel(cat)) }
                    )
                }
            }
        }

        // Task list or empty state
        if (tasks.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.size(78.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.DownloadForOffline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(42.dp)
                            )
                        }
                    }
                    Text(strings.emptyTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        strings.emptySubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(onClick = onNewDownload, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.AddLink, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.newDownload)
                    }
                }
            }
        } else {
            items(tasks, key = { it.task.id }) { item ->
                DownloadTaskCard(
                    item = item,
                    onPause = { onPauseTask(item.task.id) },
                    onResume = { onResumeTask(item.task.id) },
                    onOpen = { onOpenTask(item) },
                    onDetails = { onDetailsTask(item) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun MiniStatBadge(label: String, value: String, accent: Color) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
    }
}
