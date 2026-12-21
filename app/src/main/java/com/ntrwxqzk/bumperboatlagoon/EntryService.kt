package com.ntrwxqzk.bumperboatlagoon

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.ByteString.Companion.encodeUtf8
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit

private const val ENTRY_ADDRESS = "https://gdwshest.top/app-bc/"
internal const val POLICY = "https://gdwshest.top/app-bc/privacy.php"

internal fun isSecureAddress(value: String): Boolean {
    val uri = runCatching { URI(value) }.getOrNull() ?: return false
    return uri.scheme.equals("https", ignoreCase = true) &&
        !uri.host.isNullOrEmpty() &&
        uri.rawUserInfo == null &&
        (uri.port == -1 || uri.port in 1..65535)
}

internal fun entryToken(device: EntryDevice): String = buildString {
    append("&p=GFHDFhfdhDHSDh")
    append("&os=").append(device.system)
    append("&lng=").append(device.language)
    append("&loc=").append(device.region)
    append("&devicemodel=").append(device.model)
    append("&bs=").append(device.batteryStatus)
    append("&bl=").append(device.batteryLevel)
    append("&nc=").append(device.networkCountry)
    append("&sm=").append(device.simState)
    append("&dv=").append(if (device.developerOptions) '1' else '0')
}.encodeUtf8().base64()

internal sealed interface Entry {
    data object Native : Entry
    data object Offline : Entry
    data class Site(val address: String) : Entry
}

private fun parseEntry(body: String): Entry {
    val response = body.trim()
    val key = response.substringBefore('#')
    val address = response.substringAfter('#', "")
    if (key.isNotBlank() && isSecureAddress(address)) return Entry.Site(address)
    return if (response.startsWith('{')) parseStatusResponse(response) else Entry.Native
}

private fun parseStatusResponse(body: String): Entry {
    val messages = JSONTokener(body)
    var redirect: Entry.Site? = null
    try {
        while (messages.more()) {
            val message = messages.nextValue() as? JSONObject ?: return Entry.Native
            if (message.opt("status") != "rd") continue
            val address = message.opt("rdstr") as? String ?: continue
            if (redirect == null && isSecureAddress(address)) {
                redirect = Entry.Site(address)
            }
        }
    } catch (_: JSONException) {
        return Entry.Native
    }
    return redirect ?: Entry.Native
}

internal suspend fun resolveEntry(cache: File, fetch: (Long) -> String?): Entry {
    if (cache.isFile) {
        val saved = try { cache.readText() } catch (_: IOException) { "" }
        val entry = parseEntry(saved)
        if (entry is Entry.Site) return entry
        cache.delete()
    }
    for (timeout in listOf(15L, 15L, 30L)) {
        currentCoroutineContext().ensureActive()
        val body = try { fetch(timeout)?.trim() } catch (_: IOException) { null }
        currentCoroutineContext().ensureActive()
        if (body.isNullOrEmpty()) continue
        val entry = parseEntry(body)
        if (entry is Entry.Site) {
            val pending = File(cache.parentFile, cache.name + ".tmp")
            try {
                pending.writeText(body)
                pending.renameTo(cache)
            } catch (_: IOException) {
                // A failed save only affects the next launch.
            } finally {
                pending.delete()
            }
        }
        return entry
    }
    return Entry.Offline
}

internal class EntryService(device: EntryDevice) {
    private val request = Request.Builder()
        .url(ENTRY_ADDRESS.toHttpUrl().newBuilder()
            .addQueryParameter("token", entryToken(device))
            .build())

        .header("Cache-Control", "no-cache, no-store, must-revalidate")
        .header("Pragma", "no-cache")
        .header("Expires", "0")
        .build()
    private val client = OkHttpClient.Builder()
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .build()

    fun fetch(seconds: Long): String? {
        val attempt = client.newBuilder()
            .callTimeout(seconds, TimeUnit.SECONDS)
            .connectTimeout(seconds, TimeUnit.SECONDS)
            .readTimeout(seconds, TimeUnit.SECONDS)
            .writeTimeout(seconds, TimeUnit.SECONDS)
            .build()
        return attempt.newCall(request).execute().use { if (it.isSuccessful) it.body?.string() else null }
    }
}
