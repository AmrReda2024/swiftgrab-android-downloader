package com.amrreda.swiftgrab.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.amrreda.swiftgrab.data.local.BrowserBookmarkEntity
import com.amrreda.swiftgrab.engine.FileCategoryDetector
import com.amrreda.swiftgrab.engine.MediaSniffer
import com.amrreda.swiftgrab.engine.SniffedMediaItem
import com.amrreda.swiftgrab.ui.components.categoryIcon
import com.amrreda.swiftgrab.ui.i18n.LocalAppStrings
import com.amrreda.swiftgrab.ui.theme.BrandPrimary
import com.amrreda.swiftgrab.ui.theme.BrandWarning
import com.amrreda.swiftgrab.ui.theme.categoryColor
import org.json.JSONArray
import java.net.URLEncoder

private const val DEFAULT_HOME_URL = "https://archive.org/details/opensource_movies"
private const val DESKTOP_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    bookmarks: List<BrowserBookmarkEntity>,
    onToggleBookmark: (title: String, url: String) -> Unit,
    onGrabDownload: (item: SniffedMediaItem, toVault: Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var addressInput by remember { mutableStateOf(DEFAULT_HOME_URL) }
    var currentUrl by remember { mutableStateOf(DEFAULT_HOME_URL) }
    var currentTitle by remember { mutableStateOf("Internet Archive") }
    var pageProgress by remember { mutableIntStateOf(0) }
    var desktopMode by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var showSniffedSheet by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val sniffedItems = remember { mutableStateListOf<SniffedMediaItem>() }
    val isBookmarked = bookmarks.any { it.url == currentUrl }

    fun addCandidate(
        url: String,
        mimeType: String? = null,
        referer: String = currentUrl,
        forceAccept: Boolean = false
    ) {
        val cookies = runCatching { CookieManager.getInstance().getCookie(url).orEmpty() }.getOrDefault("")
        val ua = webViewRef?.settings?.userAgentString.orEmpty()
        val item = MediaSniffer.evaluateCandidate(
            url = url,
            mimeType = mimeType,
            pageReferer = referer,
            cookies = cookies,
            userAgent = ua,
            forceAccept = forceAccept
        ) ?: return
        if (sniffedItems.none { it.url == item.url }) {
            sniffedItems.add(0, item)
        }
    }

    fun scanDom(webView: WebView?) {
        webView ?: return
        webView.evaluateJavascript(MediaSniffer.DOM_SCAN_SCRIPT) { jsonRaw ->
            runCatching {
                val cleaned = jsonRaw?.trim()?.let {
                    if (it.startsWith("\"") && it.endsWith("\"")) {
                        it.substring(1, it.length - 1).replace("\\\"", "\"").replace("\\\\", "\\")
                    } else it
                } ?: return@runCatching
                val arr = JSONArray(cleaned)
                for (i in 0 until arr.length()) {
                    val foundUrl = arr.optString(i)
                    if (foundUrl.isNotBlank()) addCandidate(foundUrl, referer = webView.url ?: currentUrl)
                }
            }
        }
    }

    fun navigateTo(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val target = when {
            trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${URLEncoder.encode(trimmed, "UTF-8")}"
        }
        addressInput = target
        sniffedItems.clear()
        webViewRef?.loadUrl(target)
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.destroy()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Address bar & controls
            Surface(
                tonalElevation = 2.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TextField(
                            value = addressInput,
                            onValueChange = { addressInput = it },
                            placeholder = { Text(strings.browserUrlHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = TextFieldDefaults.colors(
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { navigateTo(addressInput) }),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            onToggleBookmark(currentTitle, currentUrl)
                            onShowMessage(if (isBookmarked) strings.bookmarkRemoved else strings.bookmarkSaved)
                        }) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = "Bookmark",
                                tint = if (isBookmarked) BrandWarning else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { webViewRef?.reload() }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reload")
                        }
                    }

                    // Mini navigation + bookmarks strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(onClick = { webViewRef?.goBack() }, enabled = canGoBack, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { webViewRef?.goForward() }, enabled = canGoForward, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Forward", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { navigateTo(DEFAULT_HOME_URL) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Home, contentDescription = "Home", modifier = Modifier.size(18.dp))
                        }
                        AssistChip(
                            onClick = {
                                desktopMode = !desktopMode
                                webViewRef?.let { wv ->
                                    wv.settings.userAgentString = if (desktopMode) DESKTOP_UA else null
                                    wv.settings.useWideViewPort = desktopMode
                                    wv.reload()
                                }
                            },
                            label = { Text(if (desktopMode) strings.desktopMode else strings.mobileMode, style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Icon(
                                    if (desktopMode) Icons.Rounded.Computer else Icons.Rounded.PhoneAndroid,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        )
                        bookmarks.forEach { bm ->
                            AssistChip(
                                onClick = { navigateTo(bm.url) },
                                label = { Text(bm.title, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            )
                        }
                    }

                    if (pageProgress in 1..99) {
                        LinearProgressIndicator(
                            progress = { pageProgress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp),
                            color = BrandPrimary
                        )
                    }
                }
            }

            // Embedded WebView with Sniffer
            AndroidView(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.setSupportZoom(true)
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.mediaPlaybackRequiresUserGesture = true
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                pageProgress = newProgress
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                if (!title.isNullOrBlank()) currentTitle = title
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                if (!url.isNullOrBlank()) {
                                    currentUrl = url
                                    addressInput = url
                                    canGoBack = view?.canGoBack() ?: false
                                    canGoForward = view?.canGoForward() ?: false
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (!url.isNullOrBlank()) {
                                    currentUrl = url
                                    addressInput = url
                                }
                                canGoBack = view?.canGoBack() ?: false
                                canGoForward = view?.canGoForward() ?: false
                                scanDom(view)
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val reqUrl = request?.url?.toString().orEmpty()
                                if (FileCategoryDetector.isHttpUrl(reqUrl)) {
                                    view?.post { addCandidate(reqUrl, referer = currentUrl) }
                                }
                                return super.shouldInterceptRequest(view, request)
                            }
                        }

                        setDownloadListener(DownloadListener { dlUrl, userAgent, _, mimetype, _ ->
                            val cookies = runCatching { CookieManager.getInstance().getCookie(dlUrl).orEmpty() }.getOrDefault("")
                            val candidate = MediaSniffer.evaluateCandidate(
                                url = dlUrl,
                                mimeType = mimetype,
                                pageReferer = currentUrl,
                                cookies = cookies,
                                userAgent = userAgent.orEmpty(),
                                forceAccept = true
                            )
                            if (candidate != null) {
                                if (sniffedItems.none { it.url == candidate.url }) {
                                    sniffedItems.add(0, candidate)
                                }
                                showSniffedSheet = true
                            }
                        })

                        webViewRef = this
                        loadUrl(DEFAULT_HOME_URL)
                    }
                }
            )
        }

        // Floating Sniffer Action Button
        ExtendedFloatingActionButton(
            onClick = {
                scanDom(webViewRef)
                showSniffedSheet = true
            },
            icon = { Icon(Icons.Rounded.Radar, contentDescription = null) },
            text = { Text("${strings.sniffedFabLabel} (${sniffedItems.size})") },
            containerColor = if (sniffedItems.isNotEmpty()) BrandPrimary else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (sniffedItems.isNotEmpty()) Color(0xFF001E2E) else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        )
    }

    if (showSniffedSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSniffedSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.sniffedSheetTitle, style = MaterialTheme.typography.titleLarge)
                    OutlinedButton(onClick = { scanDom(webViewRef) }, shape = RoundedCornerShape(10.dp)) {
                        Text(strings.scanPageNow, style = MaterialTheme.typography.labelSmall)
                    }
                }

                AnimatedVisibility(visible = sniffedItems.isEmpty()) {
                    Text(
                        text = strings.sniffedEmpty,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                }

                if (sniffedItems.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sniffedItems, key = { it.url }) { media ->
                            val cColor = categoryColor(media.category)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onGrabDownload(media, false)
                                        showSniffedSheet = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = categoryIcon(media.category),
                                        contentDescription = null,
                                        tint = cColor,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = media.fileName,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${strings.categoryLabel(media.category)} • ${FileCategoryDetector.extractHost(media.url)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = {
                                        onGrabDownload(media, true)
                                        showSniffedSheet = false
                                    }) {
                                        Icon(Icons.Rounded.Lock, contentDescription = strings.saveToVault, tint = BrandWarning)
                                    }
                                    IconButton(onClick = {
                                        onGrabDownload(media, false)
                                        showSniffedSheet = false
                                    }) {
                                        Icon(Icons.Rounded.Download, contentDescription = strings.downloadNow, tint = BrandPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
