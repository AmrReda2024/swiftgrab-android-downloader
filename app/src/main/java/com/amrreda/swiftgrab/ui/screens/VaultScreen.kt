package com.amrreda.swiftgrab.ui.screens

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoveToInbox
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.amrreda.swiftgrab.data.local.DownloadTaskEntity
import com.amrreda.swiftgrab.data.local.TaskWithSegments
import com.amrreda.swiftgrab.ui.components.DownloadTaskCard
import com.amrreda.swiftgrab.ui.components.formatBytes
import com.amrreda.swiftgrab.ui.i18n.LocalAppStrings
import com.amrreda.swiftgrab.ui.theme.BrandAccent
import com.amrreda.swiftgrab.ui.theme.BrandDanger
import com.amrreda.swiftgrab.ui.theme.BrandWarning
import kotlinx.coroutines.launch

@Composable
fun VaultScreen(
    hasPin: Boolean,
    isUnlocked: Boolean,
    isChangingPin: Boolean,
    biometricEnabled: Boolean,
    authError: String?,
    vaultTasks: List<TaskWithSegments>,
    onVerifyPin: (pin: String, errorText: String) -> Unit,
    onSaveNewPin: (pin: String) -> Unit,
    onUnlockBiometric: () -> Unit,
    onLockNow: () -> Unit,
    onStartChangePin: () -> Unit,
    onCancelChangePin: () -> Unit,
    onNewVaultDownload: () -> Unit,
    onLoadPublicCompleted: suspend () -> List<DownloadTaskEntity>,
    onImportPublicTask: (Long) -> Unit,
    onPauseTask: (Long) -> Unit,
    onResumeTask: (Long) -> Unit,
    onOpenTask: (TaskWithSegments) -> Unit,
    onDetailsTask: (TaskWithSegments) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showImportDialog by remember { mutableStateOf(false) }
    var importCandidates by remember { mutableStateOf<List<DownloadTaskEntity>>(emptyList()) }

    val canUseBiometric = remember(context) {
        val bm = BiometricManager.from(context)
        bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    fun launchBiometricPrompt() {
        val activity = context as? FragmentActivity ?: return
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onUnlockBiometric()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(strings.vaultBiometricTitle)
            .setSubtitle(strings.vaultBiometricSubtitle)
            .setNegativeButtonText(strings.cancel)
            .build()
        prompt.authenticate(info)
    }

    when {
        !hasPin || isChangingPin -> {
            PinSetupView(
                isChanging = isChangingPin,
                onSave = onSaveNewPin,
                onCancel = if (isChangingPin) onCancelChangePin else null
            )
        }
        !isUnlocked -> {
            PinLockView(
                authError = authError,
                showBiometricButton = biometricEnabled && canUseBiometric,
                onSubmitPin = { onVerifyPin(it, strings.vaultWrongPin) },
                onBiometricClick = ::launchBiometricPrompt
            )
        }
        else -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(Color(0xFF1F2937), Color(0xFF451A03), Color(0xFF78350F))
                                    )
                                )
                                .padding(18.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = BrandWarning, modifier = Modifier.size(28.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(strings.vaultTitle, style = MaterialTheme.typography.titleLarge, color = Color.White)
                                            Text(strings.vaultSubtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                                        }
                                    }
                                    IconButton(onClick = onLockNow) {
                                        Icon(Icons.Rounded.Lock, contentDescription = strings.vaultLockNow, tint = Color.White)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onNewVaultDownload,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(strings.vaultAddDirect, maxLines = 1, style = MaterialTheme.typography.labelLarge)
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            scope.launch {
                                                val completed = onLoadPublicCompleted()
                                                if (completed.isEmpty()) {
                                                    onShowMessage(strings.vaultNoPublicCompleted)
                                                } else {
                                                    importCandidates = completed
                                                    showImportDialog = true
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.MoveToInbox, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    FilledTonalButton(
                                        onClick = onStartChangePin,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.Key, contentDescription = strings.vaultChangePin, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                if (vaultTasks.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = BrandWarning.copy(alpha = 0.7f),
                                modifier = Modifier.size(48.dp)
                            )
                            Text(strings.vaultEmptyTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                strings.vaultEmptySubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    items(vaultTasks, key = { it.task.id }) { item ->
                        DownloadTaskCard(
                            item = item,
                            onPause = { onPauseTask(item.task.id) },
                            onResume = { onResumeTask(item.task.id) },
                            onOpen = { onOpenTask(item) },
                            onDetails = { onDetailsTask(item) }
                        )
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text(strings.vaultImportCompleted) },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(importCandidates, key = { it.id }) { task ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onImportPublicTask(task.id)
                                    showImportDialog = false
                                }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(task.fileName, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                Text(
                                    formatBytes(if (task.totalBytes > 0L) task.totalBytes else task.downloadedBytes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showImportDialog = false }) { Text(strings.close) }
            }
        )
    }
}

@Composable
private fun PinSetupView(
    isChanging: Boolean,
    onSave: (String) -> Unit,
    onCancel: (() -> Unit)?
) {
    val strings = LocalAppStrings.current
    var stepConfirm by remember { mutableStateOf(false) }
    var firstPin by remember { mutableStateOf("") }
    var currentPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Rounded.Shield, contentDescription = null, tint = BrandWarning, modifier = Modifier.size(56.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = if (isChanging) strings.vaultChangePin else strings.vaultSetupTitle,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (stepConfirm) strings.vaultConfirmPin else strings.vaultSetupSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(22.dp))

        PinDotsRow(length = currentPin.length, maxLength = 6)

        if (!errorMsg.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(errorMsg!!, color = BrandDanger, style = MaterialTheme.typography.labelLarge)
        }

        Spacer(modifier = Modifier.height(24.dp))

        NumericPinPad(
            onDigit = { digit ->
                if (currentPin.length < 6) {
                    currentPin += digit
                    errorMsg = null
                }
            },
            onBackspace = {
                if (currentPin.isNotEmpty()) currentPin = currentPin.dropLast(1)
            },
            onSubmit = {
                if (currentPin.length < 4) return@NumericPinPad
                if (!stepConfirm) {
                    firstPin = currentPin
                    currentPin = ""
                    stepConfirm = true
                } else if (currentPin == firstPin) {
                    onSave(currentPin)
                } else {
                    errorMsg = strings.vaultPinMismatch
                    currentPin = ""
                    firstPin = ""
                    stepConfirm = false
                }
            },
            submitEnabled = currentPin.length >= 4
        )

        if (onCancel != null) {
            Spacer(modifier = Modifier.height(12.dp))
            TextButton(onClick = onCancel) { Text(strings.cancel) }
        }
    }
}

@Composable
private fun PinLockView(
    authError: String?,
    showBiometricButton: Boolean,
    onSubmitPin: (String) -> Unit,
    onBiometricClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    var enteredPin by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = BrandWarning.copy(alpha = 0.14f),
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = BrandWarning, modifier = Modifier.size(36.dp))
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(strings.vaultUnlockTitle, style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(4.dp))
        Text(strings.vaultUnlockHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(22.dp))

        PinDotsRow(length = enteredPin.length, maxLength = 6)

        if (!authError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(authError, color = BrandDanger, style = MaterialTheme.typography.labelLarge)
        }

        Spacer(modifier = Modifier.height(24.dp))

        NumericPinPad(
            onDigit = { if (enteredPin.length < 6) enteredPin += it },
            onBackspace = { if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1) },
            onSubmit = {
                if (enteredPin.length >= 4) {
                    onSubmitPin(enteredPin)
                    enteredPin = ""
                }
            },
            submitEnabled = enteredPin.length >= 4
        )

        if (showBiometricButton) {
            Spacer(modifier = Modifier.height(18.dp))
            OutlinedButton(
                onClick = onBiometricClick,
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = BrandAccent)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.vaultBiometricBtn)
            }
        }
    }
}

@Composable
private fun PinDotsRow(length: Int, maxLength: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        for (i in 0 until maxLength) {
            val filled = i < length
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(
                        if (filled) BrandWarning else MaterialTheme.colorScheme.surfaceVariant
                    )
            )
        }
    }
}

@Composable
private fun NumericPinPad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onSubmit: () -> Unit,
    submitEnabled: Boolean
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9")
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                row.forEach { digit ->
                    PinKeyButton(label = digit, onClick = { onDigit(digit) })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier
                    .size(66.dp)
                    .clip(CircleShape)
                    .clickable { onBackspace() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Delete")
                }
            }
            PinKeyButton(label = "0", onClick = { onDigit("0") })
            Surface(
                shape = CircleShape,
                color = if (submitEnabled) BrandAccent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier
                    .size(66.dp)
                    .clip(CircleShape)
                    .clickable(enabled = submitEnabled) { onSubmit() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = "OK",
                        tint = if (submitEnabled) Color(0xFF001E12) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PinKeyButton(label: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier
            .size(66.dp)
            .clip(CircleShape)
            .clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}
