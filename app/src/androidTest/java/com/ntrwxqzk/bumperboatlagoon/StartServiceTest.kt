package com.ntrwxqzk.bumperboatlagoon

import android.content.Context
import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ntrwxqzk.bumperboatlagoon.data.StartResult
import com.ntrwxqzk.bumperboatlagoon.data.StartService
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StartServiceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val storage = context.getSharedPreferences("start_test", Context.MODE_PRIVATE)
    private val requests = mutableListOf<Request>()
    private val deadlines = mutableListOf<Long>()

    @Before
    @After
    fun reset() {
        storage.edit().clear().commit()
    }

    private fun service(reply: (Int) -> Pair<Int, String>): StartService {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            requests.add(request)
            deadlines.add(TimeUnit.NANOSECONDS.toSeconds(chain.call().timeout().timeoutNanos()))
            val (code, body) = reply(requests.size)
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("Test response")
                .body(body.toResponseBody())
                .build()
        }.build()
        return StartService(context, storage, client)
    }

    @Test
    fun nativeChoiceUsesOneEncodedParameterAndChecksAgainNextTime() = runBlocking {
        val service = service { 200 to "native" }
        assertEquals(StartResult.Native, service.resolve())
        assertEquals(StartResult.Native, service.resolve())
        assertEquals(2, requests.size)
        for (request in requests) {
            assertEquals("GET", request.method)
            assertTrue(request.url.isHttps)
            assertNull(request.body)
            assertEquals("no-cache, no-store, must-revalidate", request.header("Cache-Control"))
            assertEquals("no-cache", request.header("Pragma"))
            assertEquals("0", request.header("Expires"))
        }
        val address = requests.first().url
        assertEquals("gtappinfo.top", address.host)
        assertEquals("/a-vdm-30/otp.php", address.encodedPath)
        assertEquals(setOf("token"), address.queryParameterNames)
        val token = requireNotNull(address.queryParameter("token"))
        assertFalse(token.contains('\n'))
        val fields = String(Base64.decode(token, Base64.NO_WRAP), Charsets.UTF_8)
            .removePrefix("&").split('&').map { it.substringBefore('=') }
        assertEquals(listOf("p", "os", "lng", "loc", "devicemodel", "bs", "bl", "nc", "sm", "dv"), fields)
    }

    @Test
    fun redirectAfterOtpIsRestoredWithoutAnotherRequest() = runBlocking {
        val combined = """{"status":"otp"}{"status":"rd","rdstr":"https\://convertio.co/jpg-png/"}"""
        val expected = StartResult.Page("https://convertio.co/jpg-png/")
        storage.edit().putString("key", "incomplete").commit()
        assertEquals(expected, service { 200 to combined }.resolve())
        assertNull(storage.getString("key", null))
        assertEquals(expected, service { 200 to """{"status":"otp"}""" }.resolve())
        assertEquals(1, requests.size)
    }

    @Test
    fun redirectAllowsEscapedSlashesAndPreservesFragments() = runBlocking {
        val redirect = """{"rdstr":"https:\/\/example.test\/guide?q=1#topic","status":"rd"}"""
        val expected = StartResult.Page("https://example.test/guide?q=1#topic")
        assertEquals(expected, service { 200 to redirect }.resolve())
        assertEquals(expected, service { 200 to "native" }.resolve())
        assertEquals(1, requests.size)
        storage.edit().clear().commit()
        val spaced = """{"status":"otp"}""" + "\n  " + redirect + "\n"
        assertEquals(expected, service { 200 to spaced }.resolve())
        assertEquals(2, requests.size)
    }

    @Test
    fun domainOnlyRedirectsAreSavedAsHttps() = runBlocking {
        val first = StartResult.Page("https://google.com/")
        val redirect = """{"status":"otp"}{"status":"rd","rdstr":"google.com"}"""
        assertEquals(first, service { 200 to redirect }.resolve())
        assertEquals(first.address, storage.getString("redirect", null))
        assertEquals(first, service { 503 to "" }.resolve())
        assertEquals(1, requests.size)

        storage.edit().clear().commit()
        val second = StartResult.Page("https://ya.ru/")
        assertEquals(second, service { 200 to "chosen#ya.ru" }.resolve())
        assertEquals("chosen", storage.getString("key", null))
        assertEquals(second.address, storage.getString("address", null))
    }

    @Test
    fun tokenAndAddressInRedirectAreRestoredAsAPair() = runBlocking {
        val combined = """{"status":"otp"}{"status":"rd","rdstr":"chosen#https://example.test/start#part"}"""
        val expected = StartResult.Page("https://example.test/start#part")
        assertEquals(expected, service { 200 to combined }.resolve())
        assertEquals("chosen", storage.getString("key", null))
        assertEquals(expected.address, storage.getString("address", null))
        assertEquals(expected, service { 503 to "" }.resolve())
        assertEquals(1, requests.size)
    }

    @Test
    fun partialAddressAndOtpDoNotPreventTheNextRequest() = runBlocking {
        storage.edit().putString("address", "https://example.test/incomplete").commit()
        assertEquals(StartResult.Native, service { 200 to """{"status":"otp"}""" }.resolve())
        val token = """{"status":"otp"}"""
        val page = StartResult.Page("https://example.test/new#part")
        assertEquals(page, service { 200 to "$token#${page.address}" }.resolve())
        assertEquals(token, storage.getString("key", null))
        assertEquals(page, service { 200 to "native" }.resolve())
        assertEquals(2, requests.size)
    }

    @Test
    fun invalidOrMissingRedirectKeepsNativeScreen() = runBlocking {
        val replies = listOf(
            """{"status":"otp","rdstr":"https://example.test"}""",
            """{"status":"otp"}{"status":"rd"}""",
            """{"status":"rd","rdstr":null}""",
            """{"status":"rd","rdstr":"http://example.test"}""",
            """{"status":"rd","rdstr":"https://user@example.test"}""",
            """{"status":"rd","rdstr":"user@example.test"}""",
            """{"status":"rd","rdstr":"example.test/path"}""",
            """{"status":"rd","rdstr":"http://example.test/#https://example.test/other"}""",
            """https://example.test/guide#https://example.test/other""",
            """{"status":"otp"}{"status":"rd","rdstr":"https://example.test"}{}""",
            """{"status":"otp"}{"status":"rd","rdstr":"https://example.test" """,
        )
        for (reply in replies) {
            assertEquals(StartResult.Native, service { 200 to reply }.resolve())
        }
        assertTrue(storage.all.isEmpty())
    }

    @Test
    fun incompleteSelectionChecksAgainAndSavesBothPartsIncludingPageFragment() = runBlocking {
        storage.edit().putString("key", "incomplete").commit()
        val address = "https://example.test/guide#topic"
        val first = service { 200 to "chosen#$address" }
        assertEquals(StartResult.Page(address), first.resolve())
        assertEquals("chosen", storage.getString("key", null))
        assertEquals(address, storage.getString("address", null))
        val next = service { 200 to "native" }
        assertEquals(StartResult.Page(address), next.resolve())
        assertEquals(1, requests.size)
    }

    @Test
    fun unsupportedAddressesAreNeverOpenedOrPersisted() = runBlocking {
        val invalid = listOf("key#file:///example", "key#javascript:alert(1)", "#https://example.test", "key# ")
        for (reply in invalid) {
            assertEquals(StartResult.Native, service { 200 to reply }.resolve())
        }
        assertNull(storage.getString("address", null))
    }

    @Test
    fun transportFailureAndBlankReplyRetryUntilSuccess() = runBlocking {
        val service = service { attempt ->
            when (attempt) {
                1 -> throw IOException("offline")
                2 -> 200 to " "
                else -> 200 to "native"
            }
        }
        assertEquals(StartResult.Native, service.resolve())
        assertEquals(listOf(15L, 15L, 30L), deadlines)
        assertTrue(requests.all { it.url == requests.first().url })
    }

    @Test
    fun stopsAfterThreeFailedRequests() = runBlocking {
        assertEquals(StartResult.Unavailable, service { 503 to "unavailable" }.resolve())
        assertEquals(listOf(15L, 15L, 30L), deadlines)
    }
}
