package com.ntrwxqzk.bumperboatlagoon.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody

@Composable
fun TeamBadge(name: String, address: String, modifier: Modifier = Modifier) {
    val bitmap = remember(address) { mutableStateOf(TeamBadgeImages.cached(address)) }
    LaunchedEffect(address) {
        if (bitmap.value == null) bitmap.value = TeamBadgeImages.load(address)
    }

    val image = bitmap.value
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clearAndSetSemantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        if (image == null) {
            val initials = remember(name) {
                name.trim().split(Regex("\\s+"))
                    .take(2)
                    .joinToString("") { it.take(1).uppercase() }
            }
            Text(
                text = initials,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                softWrap = false,
            )
        } else {
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(3.dp),
                contentScale = ContentScale.Fit,
            )
        }
    }
}

private object TeamBadgeImages {
    private const val CACHE_BYTES = 2 * 1024 * 1024
    private const val DOWNLOAD_LIMIT_BYTES = 512 * 1024L
    private const val MAX_DECODED_EDGE = 192

    private val cache = object : LruCache<String, ImageBitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    private val http = OkHttpClient.Builder()
        .callTimeout(10, TimeUnit.SECONDS)
        .followSslRedirects(false)
        .build()

    fun cached(address: String): ImageBitmap? = cache.get(address)

    suspend fun load(address: String): ImageBitmap? {
        cached(address)?.let { return it }
        val requestAddress = address.toHttpUrlOrNull()?.takeIf { it.isHttps } ?: return null
        return suspendCancellableCoroutine { continuation ->
            val call = http.newCall(Request.Builder().url(requestAddress).build())
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resume(null)
                }

                override fun onResponse(call: Call, response: Response) {
                    val image = try {
                        response.use {
                            if (it.isSuccessful && continuation.isActive) it.body?.let(::decode) else null
                        }
                    } catch (_: IOException) {
                        null
                    }
                    if (image != null) cache.put(address, image)
                    continuation.resume(image)
                }
            })
        }
    }

    private fun decode(body: ResponseBody): ImageBitmap? {
        if (body.contentLength() > DOWNLOAD_LIMIT_BYTES) return null
        val source = body.source()
        if (source.request(DOWNLOAD_LIMIT_BYTES + 1)) return null
        val bytes = source.readByteArray()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val longestEdge = maxOf(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (longestEdge / sampleSize > MAX_DECODED_EDGE) sampleSize *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
    }
}
