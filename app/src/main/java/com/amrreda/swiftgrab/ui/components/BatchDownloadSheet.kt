package com.amrreda.swiftgrab.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amrreda.swiftgrab.engine.BatchUrlGenerator
import com.amrreda.swiftgrab.ui.i18n.LocalAppStrings
import com.amrreda.swiftgrab.ui.theme.BrandWarning

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchDownloadSheet(
    defaultSegments: Int = 8,
    onDismiss: () -> Unit,
    onConfirmBatch: (urls: List<String>, segments: Int, isVault: Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedTab by remember { mutableIntStateOf(0) }
    var rawText by remember { mutableStateOf("") }
    var patternText by remember { mutableStateOf("") }
    var isVault by remember { mutableStateOf(false) }

    val extractedUrls = remember { mutableStateListOf<String>() }
    val selectedUrls = remember { mutableStateListOf<String>() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = strings.batchTitle, style = MaterialTheme.typography.titleLarge)

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(strings.batchTabText) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(strings.batchTabPattern) }
                )
            }

            if (selectedTab == 0) {
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    placeholder = { Text(strings.batchTextHint) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedButton(
                    onClick = {
                        val found = BatchUrlGenerator.extractUrlsFromText(rawText)
                        extractedUrls.clear()
                        extractedUrls.addAll(found)
                        selectedUrls.clear()
                        selectedUrls.addAll(found)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(strings.extractLinks)
                }
            } else {
                OutlinedTextField(
                    value = patternText,
                    onValueChange = { patternText = it },
                    label = { Text(strings.batchPatternHint) },
                    placeholder = { Text(strings.batchPatternExample) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedButton(
                    onClick = {
                        val found = BatchUrlGenerator.expandPattern(patternText)
                        extractedUrls.clear()
                        extractedUrls.addAll(found)
                        selectedUrls.clear()
                        selectedUrls.addAll(found)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(strings.generateLinks)
                }
            }

            if (extractedUrls.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${strings.previewCount}: ${selectedUrls.size}/${extractedUrls.size}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row {
                        TextButton(onClick = {
                            selectedUrls.clear()
                            selectedUrls.addAll(extractedUrls)
                        }) { Text(strings.selectAll) }
                        TextButton(onClick = { selectedUrls.clear() }) { Text(strings.clearSelection) }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(extractedUrls) { itemUrl ->
                        val checked = itemUrl in selectedUrls
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (it && itemUrl !in selectedUrls) selectedUrls.add(itemUrl)
                                    if (!it) selectedUrls.remove(itemUrl)
                                }
                            )
                            Text(
                                text = itemUrl,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = BrandWarning)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.saveToVault, style = MaterialTheme.typography.bodyMedium)
                }
                Switch(checked = isVault, onCheckedChange = { isVault = it })
            }

            Button(
                onClick = {
                    onConfirmBatch(selectedUrls.toList(), defaultSegments, isVault)
                    onDismiss()
                },
                enabled = selectedUrls.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("${strings.downloadSelected} (${selectedUrls.size})")
            }
        }
    }
}
