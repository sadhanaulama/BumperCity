package com.ntrwxqzk.bumperboatlagoon

import android.annotation.SuppressLint
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView as BrowserPane
import android.webkit.WebViewClient as BrowserClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun Startup(onOpenSite: (String) -> Unit, content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    val cache = remember { File(context.noBackupFilesDir, "entry") }
    var attempt by remember { mutableIntStateOf(0) }
    var entry by remember { mutableStateOf<Entry?>(null) }
    LaunchedEffect(attempt) {
        entry = withContext(Dispatchers.IO) {
            val service by lazy { EntryService(readEntryDevice(context)) }
            resolveEntry(cache) { service.fetch(it) }
        }
    }
    when (val current = entry) {
        Entry.Native -> content()
        is Entry.Site -> {
            LoadingPane()
            LaunchedEffect(current.address) { onOpenSite(current.address) }
        }
        null -> {
            BackHandler {}
            LoadingPane()
        }
        Entry.Offline -> {
            BackHandler {}
            Box(Modifier.fillMaxSize().background(Color.White).safeDrawingPadding(), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text("Unable to reach the service")
                    Button(onClick = { entry = null; attempt++ }) { Text("Try again") }
                }
            }
        }
    }
}

@Composable
private fun LoadingPane(modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier.background(Color.White), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Color.Black, trackColor = Color.Transparent)
    }
}

@Composable
internal fun SitePane(
    address: String,
    chrome: WebChromeClient? = null,
    onClose: (() -> Unit)? = null,
) {
    val isPolicy = onClose != null
    var pane by remember(address) { mutableStateOf<BrowserPane?>(null) }
    var loading by remember(address) { mutableStateOf(true) }
    var failed by remember(address) { mutableStateOf(false) }
    BackHandler {
        val current = pane
        when {
            onClose != null -> onClose()
            current?.canGoBack() == true -> current.goBack()
        }
    }
    Box(Modifier.fillMaxSize().background(Color.White).safeDrawingPadding()) {
        Column(Modifier.fillMaxSize()) {
            if (onClose != null && (!loading || failed)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onClose) { Text("Back") }
                    Text("Privacy Policy", style = MaterialTheme.typography.titleMedium)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (failed) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (isPolicy) "Unable to load the privacy policy" else "Unable to load this page")
                        Button(onClick = { loading = true; failed = false }) { Text("Try again") }
                    }
                } else {
                    key(address) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { context ->
                                BrowserPane(context).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    )
                                    configurePane(isPolicy)
                                    if (chrome != null) webChromeClient = chrome
                                    webViewClient = object : BrowserClient() {
                                        override fun shouldOverrideUrlLoading(view: BrowserPane, request: WebResourceRequest) =
                                            !isSecureAddress(request.url.toString())

                                        override fun onPageFinished(view: BrowserPane, address: String) {
                                            if (isPolicy) {
                                                loading = false
                                                return
                                            }

                                            CookieManager.getInstance().flush()
                                            // The navigation callback can arrive before the first frame is ready.
                                            view.postVisualStateCallback(0L, object : BrowserPane.VisualStateCallback() {
                                                override fun onComplete(requestId: Long) {
                                                    if (pane === view) loading = false
                                                }
                                            })
                                        }

                                        override fun onReceivedError(view: BrowserPane, request: WebResourceRequest, error: WebResourceError) {
                                            if (request.isForMainFrame) failed = true
                                        }

                                        override fun onReceivedHttpError(view: BrowserPane, request: WebResourceRequest, response: WebResourceResponse) {
                                            if (request.isForMainFrame) failed = true
                                        }
                                    }
                                    pane = this
                                    // Start navigation once the browser has a measured viewport.
                                    doOnLayout { loadUrl(address) }
                                }
                            },
                            onRelease = {
                                if (pane === it) pane = null
                                it.stopLoading()
                                it.destroy()
                            },
                        )
                    }
                    if (loading) LoadingPane(Modifier.matchParentSize())
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
private fun BrowserPane.configurePane(isPolicy: Boolean) {
    setBackgroundColor(android.graphics.Color.WHITE)
    settings.apply {
        allowFileAccess = false
        allowContentAccess = false
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        builtInZoomControls = isPolicy
        displayZoomControls = false
        setSupportZoom(isPolicy)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) safeBrowsingEnabled = true
        if (!isPolicy) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadWithOverviewMode = false
            useWideViewPort = true
            javaScriptCanOpenWindowsAutomatically = true
            cacheMode = WebSettings.LOAD_NO_CACHE
            mediaPlaybackRequiresUserGesture = false
            loadsImagesAutomatically = true
            blockNetworkImage = false
            setSupportMultipleWindows(false)
            userAgentString = userAgentString.replace("; wv", "").replace("Version/4.0 ", "")
        }
    }
    if (!isPolicy) {
        isFocusable = true
        isFocusableInTouchMode = true
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(this@configurePane, true)
        }
    }
}
