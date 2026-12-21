package com.ntrwxqzk.bumperboatlagoon

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.URLUtil
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.ntrwxqzk.bumperboatlagoon.data.PageDownloadClient
import com.ntrwxqzk.bumperboatlagoon.data.PageDownloadRequest
import com.ntrwxqzk.bumperboatlagoon.data.secureAddress
import java.io.IOException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull

@Composable
internal fun rememberPageDownloads(cookies: CookieManager, pageAddress: () -> String?): DownloadListener {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentPage by rememberUpdatedState(pageAddress)
    val client = remember(cookies) { PageDownloadClient(cookiesFor = { cookies.getCookie(it.toString()) }) }
    var pending by remember { mutableStateOf<PageDownloadRequest?>(null) }
    var task by remember { mutableStateOf<Job?>(null) }
    val picker = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        val file = pending
        pending = null
        val target = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && file != null &&
            target?.scheme == ContentResolver.SCHEME_CONTENT
        ) {
            val resolver = context.contentResolver
            task = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                var saved = false
                try {
                    client.save(file) {
                        resolver.openOutputStream(target, "wt") ?: throw IOException("Unable to open the document")
                    }
                    saved = true
                    Toast.makeText(context, "File saved", Toast.LENGTH_SHORT).show()
                } catch (_: IOException) {
                    Toast.makeText(context, "Unable to save the file", Toast.LENGTH_SHORT).show()
                } catch (_: SecurityException) {
                    Toast.makeText(context, "Unable to save the file", Toast.LENGTH_SHORT).show()
                } catch (_: IllegalArgumentException) {
                    Toast.makeText(context, "Unable to save the file", Toast.LENGTH_SHORT).show()
                } finally {
                    if (!saved) removePartialDocument(resolver, target)
                    task = null
                }
            }
        }
    }

    DisposableEffect(client) {
        onDispose { client.cancel() }
    }
    if (task != null) {
        val cancel = {
            task?.cancel()
            client.cancel()
        }
        AlertDialog(
            onDismissRequest = cancel,
            containerColor = Color.White,
            title = { Text("Saving file") },
            text = {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.Black)
                }
            },
            confirmButton = { TextButton(onClick = cancel) { Text("Cancel") } },
        )
    }

    return remember(context, picker) {
        DownloadListener { address, agent, disposition, mediaType, _ ->
            if (pending == null && task == null) {
                val target = address?.let(::secureAddress)?.toHttpUrlOrNull()
                if (target == null) {
                    Toast.makeText(context, "This download address is unsupported", Toast.LENGTH_SHORT).show()
                } else {
                    val type = mediaType?.toMediaTypeOrNull()?.let { "${it.type}/${it.subtype}" }
                        ?: "application/octet-stream"
                    val name = URLUtil.guessFileName(target.toString(), disposition, type)
                        .substringAfterLast('/').substringAfterLast('\\')
                        .filterNot(Char::isISOControl).ifBlank { "download" }
                    val page = currentPage()?.let(::secureAddress)?.toHttpUrlOrNull()
                    pending = PageDownloadRequest(target, page, agent)
                    val save = Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType(type)
                        .putExtra(Intent.EXTRA_TITLE, name)
                    try {
                        picker.launch(save)
                    } catch (_: ActivityNotFoundException) {
                        pending = null
                        Toast.makeText(context, "No file picker is available", Toast.LENGTH_SHORT).show()
                    } catch (_: SecurityException) {
                        pending = null
                        Toast.makeText(context, "Unable to open the file picker", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}

private suspend fun removePartialDocument(resolver: ContentResolver, target: Uri): Unit =
    withContext(NonCancellable + Dispatchers.IO) {
        runCatching { DocumentsContract.deleteDocument(resolver, target) }
    }
