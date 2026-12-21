package com.ntrwxqzk.bumperboatlagoon

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color as PlatformColor
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ntrwxqzk.bumperboatlagoon.data.POLICY_ADDRESS
import com.ntrwxqzk.bumperboatlagoon.data.PageLanguage
import com.ntrwxqzk.bumperboatlagoon.data.secureAddress
import com.ntrwxqzk.bumperboatlagoon.ui.FeatureIcon
import com.ntrwxqzk.bumperboatlagoon.ui.FeatureMark
import com.ntrwxqzk.bumperboatlagoon.ui.FeatureStatus
import com.ntrwxqzk.bumperboatlagoon.ui.useWhiteSystemBars
import com.ntrwxqzk.bumperboatlagoon.ui.theme.BumperCityTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor

class PolicyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useWhiteSystemBars()
        setContent {
            BumperCityTheme {
                ReadingPane(POLICY_ADDRESS, onClosePolicy = ::finish)
            }
        }
    }
}

private fun CookieManager.saveChanges() {
    Dispatchers.IO.asExecutor().execute { flush() }
}

private val languageLinks = """
    Array.from(document.querySelectorAll('head link[rel~="alternate"][hreflang]'))
        .slice(0, 128).map(link => [link.hreflang, link.href])
""".trimIndent()

@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
@Composable
internal fun ReadingPane(address: String, onClosePolicy: (() -> Unit)? = null) {
    val policy = onClosePolicy != null
    var reader by remember(address) { mutableStateOf<WebView?>(null) }
    var loading by remember(address) { mutableStateOf(true) }
    var failed by remember(address) { mutableStateOf(false) }
    val attachments = if (policy) null else rememberPageAttachments()
    val cookies = remember { CookieManager.getInstance().apply { setAcceptCookie(true) } }
    val downloads = if (policy) null else rememberPageDownloads(cookies) { reader?.url }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                cookies.saveChanges()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    BackHandler {
        val current = reader
        when {
            onClosePolicy != null -> onClosePolicy()
            current != null && current.canGoBack() -> current.goBack()
        }
    }
    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            if (onClosePolicy != null) {
                Row(
                    Modifier.fillMaxWidth().background(Color.White).zIndex(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onClosePolicy,
                        modifier = Modifier.semantics { contentDescription = "Back" },
                    ) {
                        FeatureIcon(FeatureMark.Back)
                    }
                    Text(
                        text = "Privacy Policy",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                HorizontalDivider(Modifier.zIndex(1f))
            }
            Box(Modifier.fillMaxWidth().weight(1f).clipToBounds(), contentAlignment = Alignment.Center) {
                if (failed) {
                    FeatureStatus(
                        title = "Unable to load the page",
                        detail = "Check your connection and try again.",
                        modifier = Modifier.padding(24.dp),
                        onRetry = {
                            loading = true
                            failed = false
                        },
                    )
                } else {
                    AndroidView(
                        modifier = Modifier.matchParentSize(),
                        factory = { context ->
                            val pageLanguage = if (policy) null else PageLanguage(context, address)
                            WebView(context).apply {
                                reader = this
                                setBackgroundColor(PlatformColor.WHITE)
                                isFocusable = true
                                isFocusableInTouchMode = true
                                settings.apply {
                                    useWideViewPort = !policy
                                    loadWithOverviewMode = false
                                    setSupportZoom(policy)
                                    builtInZoomControls = policy
                                    displayZoomControls = false
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                    setSupportMultipleWindows(false)
                                    mediaPlaybackRequiresUserGesture = policy
                                    loadsImagesAutomatically = true
                                    blockNetworkImage = false
                                    allowFileAccess = false
                                    allowContentAccess = false
                                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    safeBrowsingEnabled = true
                                    javaScriptEnabled = !policy
                                    javaScriptCanOpenWindowsAutomatically = !policy
                                    domStorageEnabled = !policy
                                    databaseEnabled = !policy
                                }
                                cookies.setAcceptThirdPartyCookies(this, !policy)
                                webChromeClient = attachments
                                if (downloads != null) {
                                    setDownloadListener { address, agent, disposition, type, length ->
                                        loading = false
                                        downloads.onDownloadStart(address, agent, disposition, type, length)
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                                        secureAddress(request.url.toString()) == null

                                    override fun onPageStarted(view: WebView, address: String, icon: Bitmap?) {
                                        attachments?.cancel()
                                    }

                                    override fun onPageFinished(view: WebView, address: String) {
                                        loading = false
                                        cookies.saveChanges()
                                        if (pageLanguage != null && !failed) {
                                            val current = view.url ?: return
                                            view.evaluateJavascript(languageLinks) { links ->
                                                if (links != null && reader === view && view.url == current && !failed) {
                                                    pageLanguage.saveAddress(current, links)
                                                }
                                            }
                                        }
                                    }

                                    override fun doUpdateVisitedHistory(view: WebView, address: String, isReload: Boolean) {
                                        super.doUpdateVisitedHistory(view, address, isReload)
                                        cookies.saveChanges()
                                    }
                                    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                                        if (request.isForMainFrame) failed = true
                                    }

                                    override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                                        if (request.isForMainFrame) failed = true
                                    }

                                    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                                        if (reader === view) {
                                            reader = null
                                            failed = true
                                        }
                                        return true
                                    }
                                }
                                loadUrl(pageLanguage?.restoreAddress() ?: address)
                            }
                        },
                        onRelease = {
                            attachments?.cancel()
                            cookies.saveChanges()
                            reader = null
                            it.destroy()
                        },
                    )
                    if (loading) {
                        Box(
                            Modifier.matchParentSize().background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = Color.Black)
                        }
                    }
                }
            }
        }
    }
}
