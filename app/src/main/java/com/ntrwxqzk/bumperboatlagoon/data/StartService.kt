package com.ntrwxqzk.bumperboatlagoon.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener

internal const val POLICY_ADDRESS = "https://gdwshest.top/app-bc/privacy.php"
private const val START_ADDRESS = "https://gdwshest.top/app-bc/"

internal sealed interface StartResult {
    data object Native : StartResult
    data object Unavailable : StartResult
    data class Page(val address: String) : StartResult
}

internal fun secureAddress(text: String): String? {
    val parsed = text.toHttpUrlOrNull() ?: return null
    if (!parsed.isHttps || parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) return null
    return parsed.toString()
}

private val domainName = Regex(
    """(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}""",
    RegexOption.IGNORE_CASE,
)

private fun launchAddress(text: String): String? {
    secureAddress(text)?.let { return it }
    if (text.length > 253 || !domainName.matches(text)) return null
    return secureAddress("https://$text")
}

internal class StartService(
    private val context: Context,
    private val storage: SharedPreferences = context.getSharedPreferences("start_page", Context.MODE_PRIVATE),
    private val client: OkHttpClient = OkHttpClient(),
) {
    suspend fun resolve(): StartResult = withContext(Dispatchers.IO) {
        val saved = storage.all
        val key = saved["key"] as? String
        val savedAddress = if (key.isNullOrBlank()) saved["redirect"] else saved["address"]
        (savedAddress as? String)?.let(::secureAddress)?.let { return@withContext StartResult.Page(it) }

        val destination = START_ADDRESS.toHttpUrl().newBuilder()
            .addQueryParameter("token", startToken(context))
            .build()
        val request = Request.Builder()
            .url(destination)
            .header("Cache-Control", "no-cache, no-store, must-revalidate")
            .header("Pragma", "no-cache")
            .header("Expires", "0")
            .build()

        for (seconds in listOf(15L, 15L, 30L)) {
            currentCoroutineContext().ensureActive()
            val reply = requestOnce(request, seconds)
            if (!reply.isNullOrBlank()) return@withContext selectScreen(reply)
        }
        StartResult.Unavailable
    }

    private fun selectScreen(reply: String): StartResult {
        val body = reply.trim()
        if (!body.startsWith('{')) return selectPair(body)

        // The service can send an otp object immediately followed by a redirect.
        val input = JSONTokener(body)
        val action = try {
            val first = input.nextValue() as? JSONObject ?: return StartResult.Native
            if (input.more()) {
                // nextClean() treats '#' as a comment in the Android JSON parser.
                var separator = input.next()
                while (separator.isWhitespace()) separator = input.next()
                if (separator == '#') return selectPair(body)
                input.back()
                if (first.opt("status") != "otp") return StartResult.Native
                input.nextValue() as? JSONObject ?: return StartResult.Native
            } else {
                first
            }
        } catch (_: JSONException) {
            return StartResult.Native
        }
        if (input.more() || action.opt("status") != "rd") return StartResult.Native
        val target = (action.opt("rdstr") as? String)?.trim() ?: return StartResult.Native
        // A fragment in an ordinary address belongs to the page, not to the token.
        val address = launchAddress(target) ?: return selectPair(target)
        return savePage(address, key = null)
    }

    private fun selectPair(body: String): StartResult {
        val separator = body.indexOf('#')
        if (separator <= 0 || body.toHttpUrlOrNull() != null) return StartResult.Native
        val key = body.substring(0, separator).trim()
        val address = launchAddress(body.substring(separator + 1).trim())
        if (key.isEmpty() || address == null) return StartResult.Native
        return savePage(address, key)
    }

    private fun savePage(address: String, key: String?): StartResult.Page {
        // Finish the disk write on Dispatchers.IO before showing the page.
        // An address-only redirect must never complete an old, partial token pair.
        storage.edit(commit = true) {
            putString("key", key)
            putString("address", if (key != null) address else null)
            putString("redirect", if (key == null) address else null)
        }
        return StartResult.Page(address)
    }

    private suspend fun requestOnce(request: Request, seconds: Long): String? =
        suspendCancellableCoroutine { continuation ->
            val call = client.newBuilder()
                .connectionPool(ConnectionPool())
                .cache(null)
                .retryOnConnectionFailure(false)
                .followRedirects(true)
                .followSslRedirects(false)
                .callTimeout(seconds, TimeUnit.SECONDS)
                .connectTimeout(seconds, TimeUnit.SECONDS)
                .readTimeout(seconds, TimeUnit.SECONDS)
                .writeTimeout(seconds, TimeUnit.SECONDS)
                .build()
                .newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resume(null)
                }

                override fun onResponse(call: Call, response: Response) {
                    val result = try {
                        response.use { if (it.isSuccessful) it.body?.string() else null }
                    } catch (_: IOException) {
                        null
                    }
                    continuation.resume(result)
                }
            })
        }
}
