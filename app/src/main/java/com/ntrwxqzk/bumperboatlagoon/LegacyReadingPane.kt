package com.ntrwxqzk.bumperboatlagoon

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ntrwxqzk.bumperboatlagoon.data.secureAddress
import com.ntrwxqzk.bumperboatlagoon.ui.FeatureStatus
import java.io.File
import kotlinx.coroutines.delay
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.NavigationDelegate.LoadRequest
import org.mozilla.geckoview.GeckoSession.PromptDelegate.FilePrompt
import org.mozilla.geckoview.GeckoSession.PromptDelegate.PromptResponse
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebRequestError

@Composable
internal fun LegacyReadingPane(address: String) {
    val target = remember(address) { secureAddress(address) }
    val appContext = LocalContext.current.applicationContext
    val files = remember(appContext) { LegacyFileChoice(appContext) }
    val pickOne = rememberLauncherForActivityResult(OpenDocument()) { files.finish(listOfNotNull(it)) }
    val pickMany = rememberLauncherForActivityResult(OpenMultipleDocuments(), files::finish)
    var activeReader by remember(target) { mutableStateOf<GeckoSession?>(null) }
    var hasHistory by remember(target) { mutableStateOf(false) }
    var loading by remember(target) { mutableStateOf(target != null) }
    var problem by remember(target) { mutableStateOf(if (target == null) "This page address is unsupported." else null) }
    var attempt by remember(target) { mutableIntStateOf(0) }

    fun reportProblem(detail: String) {
        loading = false
        problem = detail
    }

    BackHandler {
        if (hasHistory) {
            problem = null
            activeReader?.goBack()
        }
    }

    LaunchedEffect(activeReader, loading) {
        val current = activeReader ?: return@LaunchedEffect
        if (!loading) return@LaunchedEffect
        delay(40_000L)
        if (activeReader === current && loading) {
            reportProblem("The site took too long to respond.")
            current.stop()
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color.White)
            .windowInsetsPadding(WindowInsets.ime.only(WindowInsetsSides.Bottom))
            .clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        if (target != null) {
            key(target, attempt) {
                AndroidView(
                    modifier = Modifier.matchParentSize(),
                    factory = { context ->
                        GeckoView(context).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            isFocusableInTouchMode = true
                            try {
                                val runtime = readingRuntime(appContext)
                                val settings = GeckoSessionSettings.Builder().usePrivateMode(false).build()
                                val current = GeckoSession(settings)
                                current.navigationDelegate = object : GeckoSession.NavigationDelegate {
                                    override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                                        if (activeReader === session) hasHistory = canGoBack
                                    }

                                    override fun onLoadRequest(
                                        session: GeckoSession,
                                        request: LoadRequest,
                                    ): GeckoResult<AllowOrDeny>? {
                                        if (activeReader !== session) return GeckoResult.deny()
                                        if (secureAddress(request.uri) != null) return null
                                        if (request.uri != "about:blank") {
                                            reportProblem("The site tried to open an unsupported address.")
                                        }
                                        return GeckoResult.deny()
                                    }

                                    override fun onSubframeLoadRequest(
                                        session: GeckoSession,
                                        request: LoadRequest,
                                    ): GeckoResult<AllowOrDeny>? =
                                        if (activeReader === session && secureAddress(request.uri) != null) null
                                        else GeckoResult.deny()

                                    override fun onLoadError(
                                        session: GeckoSession,
                                        uri: String?,
                                        error: WebRequestError,
                                    ): GeckoResult<String>? {
                                        if (activeReader === session && problem == null) {
                                            reportProblem("Check your connection and try again.")
                                        }
                                        return null
                                    }
                                }
                                current.progressDelegate = object : GeckoSession.ProgressDelegate {
                                    override fun onPageStart(session: GeckoSession, pageAddress: String) {
                                        if (activeReader === session && secureAddress(pageAddress) != null) {
                                            files.dismiss()
                                            problem = null
                                            loading = true
                                        }
                                    }

                                    override fun onPageStop(session: GeckoSession, success: Boolean) {
                                        if (activeReader === session) loading = false
                                    }
                                }
                                current.contentDelegate = object : GeckoSession.ContentDelegate {
                                    override fun onCrash(session: GeckoSession) = showStoppedPage(session)
                                    override fun onKill(session: GeckoSession) = showStoppedPage(session)

                                    private fun showStoppedPage(session: GeckoSession) {
                                        if (activeReader !== session) return
                                        files.dismiss()
                                        hasHistory = false
                                        reportProblem("The page stopped responding.")
                                    }
                                }
                                current.promptDelegate = object : GeckoSession.PromptDelegate {
                                    override fun onFilePrompt(
                                        session: GeckoSession,
                                        prompt: FilePrompt,
                                    ): GeckoResult<PromptResponse> {
                                        if (activeReader !== session) return GeckoResult.fromValue(prompt.dismiss())
                                        return files.open(prompt) { types ->
                                            if (prompt.type == FilePrompt.Type.MULTIPLE) {
                                                pickMany.launch(types)
                                            } else {
                                                pickOne.launch(types)
                                            }
                                        }
                                    }
                                }
                                activeReader = current
                                current.open(runtime)
                                setSession(current)
                                current.loadUri(target)
                            } catch (_: IllegalStateException) {
                                reportProblem("The page reader could not start.")
                            }
                        }
                    },
                    onRelease = { view ->
                        if (activeReader === view.session) {
                            files.dismiss()
                            activeReader = null
                        }
                        val released = view.releaseSession()
                        released?.let {
                            it.navigationDelegate = null
                            it.progressDelegate = null
                            it.contentDelegate = null
                            it.promptDelegate = null
                            if (it.isOpen) it.close()
                        }
                    },
                )
            }
        }

        val detail = problem
        if (detail != null) {
            Box(Modifier.matchParentSize().background(Color.White), contentAlignment = Alignment.Center) {
                FeatureStatus(
                    title = "Unable to load the page",
                    detail = detail,
                    modifier = Modifier.padding(24.dp),
                    onRetry = target?.let { validTarget ->
                        {
                            problem = null
                            loading = true
                            val current = activeReader
                            if (current?.isOpen == true) current.loadUri(validTarget) else attempt++
                        }
                    },
                )
            }
        } else if (loading) {
            Box(Modifier.matchParentSize().background(Color.White), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.Black)
            }
        }
    }
}

private var savedReadingRuntime: GeckoRuntime? = null

private fun readingRuntime(context: Context): GeckoRuntime {
    savedReadingRuntime?.let { return it }
    val profile = File(context.noBackupFilesDir, "reading-profile")
    check(profile.isDirectory || profile.mkdirs())
    val settings = GeckoRuntimeSettings.Builder()
        .arguments(arrayOf("-profile", profile.absolutePath))
        .allowInsecureConnections(GeckoRuntimeSettings.HTTPS_ONLY)
        .build()
    return GeckoRuntime.create(context, settings).also { savedReadingRuntime = it }
}

private class LegacyFileChoice(private val context: Context) {
    private var pickerOpen = false
    private var choice: Pair<FilePrompt, GeckoResult<PromptResponse>>? = null

    fun open(prompt: FilePrompt, launch: (Array<String>) -> Unit): GeckoResult<PromptResponse> {
        val supported = prompt.type == FilePrompt.Type.SINGLE || prompt.type == FilePrompt.Type.MULTIPLE
        if (pickerOpen || !supported) return GeckoResult.fromValue(prompt.dismiss())

        val result = GeckoResult<PromptResponse>()
        choice = prompt to result
        pickerOpen = true
        try {
            launch(acceptedTypes(prompt.mimeTypes ?: emptyArray()))
        } catch (_: ActivityNotFoundException) {
            finish(emptyList())
        } catch (_: SecurityException) {
            finish(emptyList())
        }
        return result
    }

    fun finish(uris: List<Uri>) {
        pickerOpen = false
        complete(uris.filter { it.scheme == ContentResolver.SCHEME_CONTENT }.distinct())
    }

    fun dismiss() {
        // Keep the picker reserved until its result arrives, even if the current page navigated away.
        complete(emptyList())
    }

    private fun complete(uris: List<Uri>) {
        val (prompt, result) = choice ?: return
        choice = null
        if (prompt.isComplete) {
            result.complete(null)
            return
        }
        val response = if (uris.isEmpty()) {
            prompt.dismiss()
        } else {
            try {
                prompt.confirm(context, uris.toTypedArray())
            } catch (_: SecurityException) {
                prompt.dismiss()
            } catch (_: IllegalArgumentException) {
                prompt.dismiss()
            }
        }
        result.complete(response)
    }
}
