package com.amrreda.swiftgrab.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.amrreda.swiftgrab.data.local.TaskWithSegments
import com.amrreda.swiftgrab.ui.components.AddDownloadSheet
import com.amrreda.swiftgrab.ui.components.BatchDownloadSheet
import com.amrreda.swiftgrab.ui.components.TaskDetailsSheet
import com.amrreda.swiftgrab.ui.i18n.LocalAppStrings
import com.amrreda.swiftgrab.ui.viewmodel.MainViewModel
import com.amrreda.swiftgrab.ui.viewmodel.VaultViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwiftGrabRoot(
    mainViewModel: MainViewModel,
    vaultViewModel: VaultViewModel
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val settings by mainViewModel.settings.collectAsState()
    val filteredTasks by mainViewModel.filteredTasks.collectAsState()
    val allPublicTasks by mainViewModel.publicTasksRaw.collectAsState()
    val summary by mainViewModel.transferSummary.collectAsState()
    val storageStats by mainViewModel.storageStats.collectAsState()
    val statusFilter by mainViewModel.statusFilter.collectAsState()
    val categoryFilter by mainViewModel.categoryFilter.collectAsState()
    val searchQuery by mainViewModel.searchQuery.collectAsState()
    val sortOption by mainViewModel.sortOption.collectAsState()
    val clipboardUrl by mainViewModel.clipboardUrl.collectAsState()
    val isOnWifi by mainViewModel.isOnWifi.collectAsState()
    val probeState by mainViewModel.probeState.collectAsState()
    val bookmarks by mainViewModel.bookmarks.collectAsState()
    val pendingIncomingUrl by mainViewModel.pendingIncomingUrl.collectAsState()
    val standaloneHashLoading by mainViewModel.standaloneHashLoading.collectAsState()
    val standaloneHashes by mainViewModel.standaloneHashes.collectAsState()

    val vaultTasks by vaultViewModel.vaultTasks.collectAsState()
    val isVaultUnlocked by vaultViewModel.isUnlocked.collectAsState()
    val isChangingPin by vaultViewModel.isChangingPin.collectAsState()
    val vaultAuthError by vaultViewModel.authError.collectAsState()

    var currentTab by remember { mutableIntStateOf(0) }
    var showAddSheet by remember { mutableStateOf(false) }
    var addSheetInitialUrl by remember { mutableStateOf("") }
    var addSheetInitialVault by remember { mutableStateOf(false) }
    var showBatchSheet by remember { mutableStateOf(false) }
    var selectedTaskForDetails by remember { mutableStateOf<TaskWithSegments?>(null) }

    fun toast(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    fun openTaskFile(item: TaskWithSegments) {
        val intent = mainViewModel.repository.createOpenIntent(item.task)
        if (intent == null) {
            toast(strings.noAppFound)
            return
        }
        runCatching { context.startActivity(intent) }
            .onFailure { toast(strings.noAppFound) }
    }

    fun shareTaskFile(item: TaskWithSegments) {
        val intent = mainViewModel.repository.createShareIntent(item.task)
        if (intent == null) {
            toast(strings.noAppFound)
            return
        }
        runCatching { context.startActivity(Intent.createChooser(intent, strings.share)) }
            .onFailure { toast(strings.noAppFound) }
    }

    // Auto-lock Vault whenever app moves to background
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                vaultViewModel.lock()
            } else if (event == Lifecycle.Event.ON_RESUME) {
                mainViewModel.refreshStorageStats()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Open Add Download sheet automatically when a shared/clicked URL arrives
    LaunchedEffect(pendingIncomingUrl) {
        if (!pendingIncomingUrl.isNullOrBlank()) {
            addSheetInitialUrl = mainViewModel.consumeIncomingUrl().orEmpty()
            addSheetInitialVault = false
            currentTab = 0
            showAddSheet = true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(strings.appTitle, fontWeight = FontWeight.Bold)
                        Text(
                            strings.appSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        onClick = {
                            mainViewModel.setLanguage(if (settings.language == "ar") "en" else "ar")
                        },
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text(
                            text = strings.langToggleLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            if (currentTab == 0) {
                FloatingActionButton(
                    onClick = {
                        addSheetInitialUrl = ""
                        addSheetInitialVault = false
                        showAddSheet = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = strings.newDownload)
                }
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    icon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                    label = { Text(strings.tabDownloads) }
                )
                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    icon = { Icon(Icons.Rounded.Language, contentDescription = null) },
                    label = { Text(strings.tabBrowser) }
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    icon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                    label = { Text(strings.tabVault) }
                )
                NavigationBarItem(
                    selected = currentTab == 3,
                    onClick = { currentTab = 3 },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    label = { Text(strings.tabSettings) }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (currentTab) {
                0 -> DownloadsScreen(
                    tasks = filteredTasks,
                    allPublicTasks = allPublicTasks,
                    summary = summary,
                    storageStats = storageStats,
                    statusFilter = statusFilter,
                    categoryFilter = categoryFilter,
                    searchQuery = searchQuery,
                    sortOption = sortOption,
                    clipboardUrl = clipboardUrl,
                    wifiPaused = settings.wifiOnly && !isOnWifi,
                    onStatusFilterChange = mainViewModel::setStatusFilter,
                    onCategoryFilterChange = mainViewModel::setCategoryFilter,
                    onSearchQueryChange = mainViewModel::setSearchQuery,
                    onSortOptionChange = mainViewModel::setSortOption,
                    onNewDownload = {
                        addSheetInitialUrl = ""
                        addSheetInitialVault = false
                        showAddSheet = true
                    },
                    onBatchDownload = { showBatchSheet = true },
                    onQuickVaultDownload = {
                        addSheetInitialUrl = ""
                        addSheetInitialVault = true
                        showAddSheet = true
                    },
                    onAcceptClipboard = {
                        addSheetInitialUrl = mainViewModel.consumeClipboardUrl().orEmpty()
                        addSheetInitialVault = false
                        showAddSheet = true
                    },
                    onDismissClipboard = mainViewModel::dismissClipboardBanner,
                    onPauseAll = mainViewModel::pauseAll,
                    onResumeAll = mainViewModel::resumeAll,
                    onClearCompleted = mainViewModel::clearCompleted,
                    onPauseTask = mainViewModel::pauseTask,
                    onResumeTask = mainViewModel::resumeTask,
                    onOpenTask = ::openTaskFile,
                    onDetailsTask = { selectedTaskForDetails = it }
                )
                1 -> BrowserScreen(
                    bookmarks = bookmarks,
                    onToggleBookmark = mainViewModel::toggleBookmark,
                    onGrabDownload = { media, toVault ->
                        mainViewModel.enqueueDownload(
                            url = media.url,
                            fileName = media.fileName,
                            segmentCount = settings.defaultSegments,
                            isVault = toVault,
                            referer = media.pageReferer,
                            cookies = media.cookies,
                            userAgent = media.userAgent
                        )
                        toast("${strings.startDownload}: ${media.fileName}")
                    },
                    onShowMessage = ::toast
                )
                2 -> VaultScreen(
                    hasPin = settings.hasVaultPin,
                    isUnlocked = isVaultUnlocked,
                    isChangingPin = isChangingPin,
                    biometricEnabled = settings.vaultBiometricEnabled,
                    authError = vaultAuthError,
                    vaultTasks = vaultTasks,
                    onVerifyPin = vaultViewModel::verifyPin,
                    onSaveNewPin = vaultViewModel::saveNewPin,
                    onUnlockBiometric = vaultViewModel::unlockWithBiometrics,
                    onLockNow = vaultViewModel::lock,
                    onStartChangePin = vaultViewModel::startChangePin,
                    onCancelChangePin = vaultViewModel::cancelChangePin,
                    onNewVaultDownload = {
                        addSheetInitialUrl = ""
                        addSheetInitialVault = true
                        showAddSheet = true
                    },
                    onLoadPublicCompleted = vaultViewModel::getCompletedPublicTasks,
                    onImportPublicTask = { id ->
                        vaultViewModel.importTaskToVault(id) { ok ->
                            if (ok) toast(strings.movedToVault)
                        }
                    },
                    onPauseTask = mainViewModel::pauseTask,
                    onResumeTask = mainViewModel::resumeTask,
                    onOpenTask = ::openTaskFile,
                    onDetailsTask = { selectedTaskForDetails = it },
                    onShowMessage = ::toast
                )
                3 -> SettingsScreen(
                    settings = settings,
                    standaloneHashLoading = standaloneHashLoading,
                    standaloneHashes = standaloneHashes,
                    onSetLanguage = mainViewModel::setLanguage,
                    onSetThemeMode = mainViewModel::setThemeMode,
                    onSetDynamicColor = mainViewModel::setDynamicColor,
                    onSetDefaultSegments = mainViewModel::setDefaultSegments,
                    onSetMaxConcurrent = mainViewModel::setMaxConcurrent,
                    onSetSpeedLimitKbps = mainViewModel::setSpeedLimitKbps,
                    onSetWifiOnly = mainViewModel::setWifiOnly,
                    onSetMaxRetries = mainViewModel::setMaxRetries,
                    onSetClipboardMonitor = mainViewModel::setClipboardMonitor,
                    onSetNightSchedule = mainViewModel::setNightSchedule,
                    onSetVaultBiometric = mainViewModel::setVaultBiometricEnabled,
                    onPickFileForHash = mainViewModel::computeStandaloneHash,
                    onShowMessage = ::toast
                )
            }
        }
    }

    if (showAddSheet) {
        AddDownloadSheet(
            initialUrl = addSheetInitialUrl,
            initialVault = addSheetInitialVault,
            defaultSegments = settings.defaultSegments,
            probeState = probeState,
            onProbe = { u, ref, ua -> mainViewModel.probeUrl(u, ref, ua) },
            onClearProbe = mainViewModel::resetProbe,
            onDismiss = { showAddSheet = false },
            onConfirm = { url, name, segs, vault, hash, ref, ua, delayMins, nightOnly ->
                mainViewModel.enqueueDownload(
                    url = url,
                    fileName = name,
                    segmentCount = segs,
                    isVault = vault,
                    expectedChecksum = hash,
                    referer = ref,
                    userAgent = ua,
                    delayMinutes = delayMins,
                    nightQueueOnly = nightOnly
                )
                toast(strings.startDownload)
            }
        )
    }

    if (showBatchSheet) {
        BatchDownloadSheet(
            defaultSegments = settings.defaultSegments,
            onDismiss = { showBatchSheet = false },
            onConfirmBatch = { urls, segs, vault ->
                mainViewModel.enqueueBatch(urls, segs, vault)
                toast("${urls.size} — ${strings.startDownload}")
            }
        )
    }

    selectedTaskForDetails?.let { selected ->
        // Keep details reactive to database updates
        val liveItem = allPublicTasks.find { it.task.id == selected.task.id }
            ?: vaultTasks.find { it.task.id == selected.task.id }
            ?: selected
        TaskDetailsSheet(
            item = liveItem,
            onDismiss = { selectedTaskForDetails = null },
            onOpen = { openTaskFile(liveItem) },
            onShare = { shareTaskFile(liveItem) },
            onToggleVault = {
                if (liveItem.task.isVault) {
                    mainViewModel.exportTaskFromVault(liveItem.task.id) { ok ->
                        if (ok) toast(strings.exportedFromVault)
                    }
                } else {
                    mainViewModel.moveTaskToVault(liveItem.task.id) { ok ->
                        if (ok) toast(strings.movedToVault)
                    }
                }
            },
            onDelete = { deleteFile ->
                mainViewModel.deleteTask(liveItem.task.id, deleteFile)
            },
            onShowMessage = ::toast
        )
    }
}
