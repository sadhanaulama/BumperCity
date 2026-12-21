package com.ntrwxqzk.bumperboatlagoon

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color as PlatformColor
import android.net.http.SslError
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import kotlinx.coroutines.delay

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

private val emptyDocument = """
    document.readyState === 'complete' && document.body && !document.body.textContent.trim() && (
        document.contentType === 'text/plain' ||
        (document.contentType === 'text/html' && document.head && document.head.childElementCount === 0 &&
            document.body.childElementCount === 0 && !document.body.hasAttributes())
    )
""".trimIndent()

@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
@Composable
internal fun ReadingPane(address: String, onClosePolicy: (() -> Unit)? = null) {
    val policy = onClosePolicy != null
    val context = LocalContext.current
    val pageLanguage = remember(context, address, policy) {
        if (policy) null else PageLanguage(context, address)
    }
    val entryAddress = remember(address, pageLanguage) { pageLanguage?.restoreAddress() ?: address }
    var reader by remember(address) { mutableStateOf<WebView?>(null) }
    var loading by remember(address) { mutableStateOf(true) }
    var problem by remember(address) { mutableStateOf<String?>(null) }
    var retryAddress by remember(address) { mutableStateOf(entryAddress) }
    var navigation by remember(address) { mutableStateOf(0) }
    var rendererAvailable by remember(address) { mutableStateOf(true) }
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

    LaunchedEffect(reader, loading, navigation) {
        val current = reader ?: return@LaunchedEffect
        if (!loading) return@LaunchedEffect
        delay(40_000L)
        if (reader === current && loading) {
            retryAddress = address
            problem = "The site took too long to respond."
            loading = false
            current.stopLoading()
        }
    }

    BackHandler {
        val current = reader
        when {
            onClosePolicy != null -> onClosePolicy()
            current != null && current.canGoBack() -> {
                problem = null
                current.goBack()
            }
        }
    }
    Box(Modifier.fillMaxSize().background(Color.White)) {
        val insets = if (policy) WindowInsets.safeDrawing else WindowInsets.ime
        Column(Modifier.fillMaxSize().windowInsetsPadding(insets)) {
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
                if (rendererAvailable) {
                    AndroidView(
                        modifier = Modifier.matchParentSize(),
                        factory = { readingContext ->
                            WebView(readingContext).apply {
                                // The renderer reads these parameters when sizing the CSS viewport.
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                var requestedAddress = retryAddress
                                var downloadStarted = false
                                reader = this

                                fun reportProblem(detail: String, requestAddress: String = requestedAddress) {
                                    if (reader !== this || problem != null) return
                                    retryAddress = if (requestAddress == entryAddress) {
                                        address
                                    } else {
                                        secureAddress(requestAddress) ?: address
                                    }
                                    problem = detail
                                    loading = false
                                }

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
                                        downloadStarted = true
                                        loading = false
                                        downloads.onDownloadStart(address, agent, disposition, type, length)
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                        if (secureAddress(request.url.toString()) != null) return false
                                        if (request.isForMainFrame && (loading || request.url.scheme.equals("http", ignoreCase = true))) {
                                            reportProblem("The site tried to open an unsupported address.")
                                        }
                                        return true
                                    }

                                    override fun onPageStarted(view: WebView, address: String, icon: Bitmap?) {
                                        if (reader !== view || problem != null || secureAddress(address) == null) return
                                        attachments?.cancel()
                                        requestedAddress = address
                                        downloadStarted = false
                                        navigation++
                                        loading = true
                                    }

                                    override fun onPageCommitVisible(view: WebView, address: String) {
                                        if (reader === view && requestedAddress == address && problem == null) loading = false
                                    }

                                    override fun onPageFinished(view: WebView, address: String) {
                                        cookies.saveChanges()
                                        if (reader !== view || problem != null || view.url != address) return
                                        loading = false
                                        if (pageLanguage != null && !downloadStarted) {
                                            val completedNavigation = navigation
                                            view.evaluateJavascript(languageLinks) { links ->
                                                if (links != null && reader === view && navigation == completedNavigation &&
                                                    view.url == address && problem == null
                                                ) {
                                                    pageLanguage.saveAddress(address, links)
                                                }
                                            }
                                            view.postDelayed({
                                                if (reader === view && navigation == completedNavigation &&
                                                    view.url == address && problem == null && !downloadStarted
                                                ) {
                                                    view.evaluateJavascript(emptyDocument) { empty ->
                                                        if (empty == "true" && reader === view &&
                                                            navigation == completedNavigation && view.url == address && !downloadStarted
                                                        ) {
                                                            reportProblem("The site returned an empty page.", address)
                                                        }
                                                    }
                                                }
                                            }, 2_500L)
                                        }
                                    }

                                    override fun doUpdateVisitedHistory(view: WebView, address: String, isReload: Boolean) {
                                        super.doUpdateVisitedHistory(view, address, isReload)
                                        cookies.saveChanges()
                                    }
                                    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                                        if (!request.isForMainFrame || downloadStarted) return
                                        val detail = when (error.errorCode) {
                                            ERROR_FAILED_SSL_HANDSHAKE -> "A secure connection to the site could not be established."
                                            ERROR_HOST_LOOKUP -> "The site address could not be found."
                                            ERROR_TIMEOUT -> "The site took too long to respond."
                                            else -> "Could not connect to the site. Check your connection and try again."
                                        }
                                        reportProblem(detail, request.url.toString())
                                    }

                                    override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                                        if (request.isForMainFrame) {
                                            reportProblem("The site returned HTTP ${response.statusCode}.", request.url.toString())
                                        }
                                    }

                                    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                                        handler.cancel()
                                        if (error.url == requestedAddress) {
                                            reportProblem("The site's security certificate could not be verified.", error.url)
                                        }
                                    }

                                    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                                        if (reader === view) {
                                            reportProblem("The page stopped responding.")
                                            reader = null
                                            rendererAvailable = false
                                        }
                                        return true
                                    }
                                }
                                loadUrl(requestedAddress)
                            }
                        },
                        update = { it.visibility = if (problem == null) View.VISIBLE else View.INVISIBLE },
                        onRelease = {
                            attachments?.cancel()
                            cookies.saveChanges()
                            if (reader === it) reader = null
                            it.destroy()
                        },
                    )
                }
                val detail = problem
                if (detail != null) {
                    FeatureStatus(
                        title = "Unable to load the page",
                        detail = detail,
                        modifier = Modifier.padding(24.dp),
                        onRetry = {
                            problem = null
                            loading = true
                            val current = reader
                            if (current == null) {
                                rendererAvailable = true
                            } else {
                                current.loadUrl(retryAddress)
                            }
                        },
                    )
                } else if (loading) {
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
