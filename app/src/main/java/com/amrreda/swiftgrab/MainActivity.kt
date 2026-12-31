package com.amrreda.swiftgrab

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import com.amrreda.swiftgrab.engine.BatchUrlGenerator
import com.amrreda.swiftgrab.engine.FileCategoryDetector
import com.amrreda.swiftgrab.ui.screens.SwiftGrabRoot
import com.amrreda.swiftgrab.ui.theme.SwiftGrabTheme
import com.amrreda.swiftgrab.ui.viewmodel.MainViewModel
import com.amrreda.swiftgrab.ui.viewmodel.VaultViewModel

class MainActivity : AppCompatActivity() {

    private val mainViewModel: MainViewModel by viewModels()
    private val vaultViewModel: VaultViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* handled gracefully */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()
        handleIncomingIntent(intent)

        setContent {
            val settings by mainViewModel.settings.collectAsState()
            SwiftGrabTheme(
                language = settings.language,
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor
            ) {
                SwiftGrabRoot(
                    mainViewModel = mainViewModel,
                    vaultViewModel = vaultViewModel
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            checkClipboardForUrl()
        }
    }

    private fun checkClipboardForUrl() {
        runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            val clip = cm.primaryClip ?: return
            if (clip.itemCount <= 0) return
            val text = clip.getItemAt(0)?.coerceToText(this)?.toString()
            mainViewModel.onClipboardTextChecked(text)
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        intent ?: return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                val firstUrl = BatchUrlGenerator.extractUrlsFromText(sharedText).firstOrNull()
                    ?: if (FileCategoryDetector.isHttpUrl(sharedText)) sharedText else null
                if (!firstUrl.isNullOrBlank()) {
                    mainViewModel.setIncomingUrl(firstUrl)
                }
            }
            Intent.ACTION_VIEW -> {
                val dataUrl = intent.data?.toString()
                if (FileCategoryDetector.isHttpUrl(dataUrl)) {
                    mainViewModel.setIncomingUrl(dataUrl!!)
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
