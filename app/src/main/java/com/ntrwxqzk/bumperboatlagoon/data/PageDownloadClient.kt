package com.ntrwxqzk.bumperboatlagoon.data

import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

internal data class PageDownloadRequest(
    val address: HttpUrl,
    val page: HttpUrl?,
    val agent: String?,
)

internal class PageDownloadClient(
    private val cookiesFor: (HttpUrl) -> String?,
    baseClient: OkHttpClient = OkHttpClient(),
) {
    private val client = baseClient.newBuilder()
        .cookieJar(CookieJar.NO_COOKIES)
        .followRedirects(false)
        .followSslRedirects(false)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val activeCall = AtomicReference<Call?>()

    fun cancel() {
        activeCall.get()?.cancel()
    }

    suspend fun save(file: PageDownloadRequest, outputStream: () -> OutputStream): Unit =
        withContext(Dispatchers.IO) {
            var address = file.address
            // Once a transfer leaves the page's origin it stops using the page's cookies.
            var sendCookies = file.page?.isSameOrigin(address) == true
            for (hop in 0..10) {
                if (secureAddress(address.toString()) == null) throw IOException("Invalid download address")
                val request = Request.Builder().url(address).apply {
                    file.agent?.takeIf { it.isNotBlank() && it.all { c -> c in ' '..'~' } }
                        ?.let { header("User-Agent", it) }
                    if (sendCookies) {
                        cookiesFor(address)?.takeIf(String::isNotBlank)?.let { header("Cookie", it) }
                    }
                }.build()
                val call = client.newCall(request)
                activeCall.set(call)
                try {
                    ensureActive()
                    call.execute().use { response ->
                        if (response.isRedirect) {
                            val next = response.header("Location")?.let(address::resolve)
                                ?: throw IOException("Missing download destination")
                            sendCookies = sendCookies && address.isSameOrigin(next)
                            address = next
                        } else {
                            if (!response.isSuccessful) throw IOException("Download failed")
                            val body = response.body ?: throw IOException("Missing download content")
                            ensureActive()
                            body.byteStream().use { source ->
                                outputStream().use { destination ->
                                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                                    while (true) {
                                        ensureActive()
                                        val bytesRead = source.read(buffer)
                                        if (bytesRead < 0) break
                                        ensureActive()
                                        destination.write(buffer, 0, bytesRead)
                                    }
                                }
                            }
                            return@withContext
                        }
                    }
                } finally {
                    activeCall.compareAndSet(call, null)
                }
            }
            throw IOException("Too many download redirects")
        }
}
