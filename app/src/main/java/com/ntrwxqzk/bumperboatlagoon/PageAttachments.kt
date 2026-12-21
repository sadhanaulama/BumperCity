package com.ntrwxqzk.bumperboatlagoon

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.net.Uri
import android.webkit.MimeTypeMap
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
internal fun rememberPageAttachments(): PageAttachments {
    val files = remember { PendingFiles() }
    val single = rememberLauncherForActivityResult(OpenDocument()) { files.finish(listOfNotNull(it)) }
    val multiple = rememberLauncherForActivityResult(OpenMultipleDocuments()) { files.finish(it) }
    return remember {
        PageAttachments(files) { types, many ->
            if (many) multiple.launch(types) else single.launch(types)
        }
    }
}

internal class PendingFiles {
    private var callback: ValueCallback<Array<Uri>>? = null
    private var picking = false

    fun begin(result: ValueCallback<Array<Uri>>): Boolean {
        if (picking) return false
        callback = result
        picking = true
        return true
    }

    fun cancel() {
        // Ignore the old picker's result even if the page navigates while it is open.
        val result = callback
        callback = null
        result?.onReceiveValue(null)
    }

    fun finish(files: List<Uri>) {
        picking = false
        val result = callback ?: return
        callback = null
        val documents = files.filter { it.scheme == ContentResolver.SCHEME_CONTENT }.distinct()
        result.onReceiveValue(documents.takeIf { it.isNotEmpty() }?.toTypedArray())
    }
}

internal class PageAttachments(
    private val files: PendingFiles,
    private val launch: (Array<String>, Boolean) -> Unit,
) : WebChromeClient() {
    override fun onShowFileChooser(
        view: WebView,
        callback: ValueCallback<Array<Uri>>,
        params: FileChooserParams,
    ): Boolean {
        val multiple = params.mode == FileChooserParams.MODE_OPEN_MULTIPLE
        if (!multiple && params.mode != FileChooserParams.MODE_OPEN) return false
        if (!files.begin(callback)) return false
        try {
            launch(acceptedTypes(params.acceptTypes), multiple)
        } catch (_: ActivityNotFoundException) {
            files.finish(emptyList())
        } catch (_: SecurityException) {
            files.finish(emptyList())
        }
        return true
    }

    fun cancel() = files.cancel()
}

internal fun acceptedTypes(types: Array<String>): Array<String> =
    types.flatMap { it.split(',') }
        .mapNotNull { item ->
            val type = item.trim().lowercase()
            when {
                type.startsWith('.') -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(type.drop(1))
                '/' in type -> type
                else -> null
            }
        }
        .distinct()
        .ifEmpty { listOf("*/*") }
        .toTypedArray()
