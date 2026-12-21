package com.ntrwxqzk.bumperboatlagoon

import kotlinx.coroutines.runBlocking
import okio.ByteString.Companion.decodeBase64
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class EntryServiceTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun siteIsRemembered() = runBlocking {
        val file = folder.newFile()
        val address = "https://example.net:8443/entry?ref=mobile#details"
        val expected = Entry.Site(address)
        assertEquals(expected, resolveEntry(file) { "key#$address\n" })
        assertEquals(expected, resolveEntry(file) { error("Unexpected request") })
    }

    @Test fun nativeResponsesAreNotRemembered() = runBlocking {
        val file = folder.newFile()
        file.writeText("key#http://example.net/")
        for (body in listOf(
            "native",
            "#$POLICY",
            "key#",
            "key#http://example.net/",
            "key#https://example.net@other.org/",
            "key#https:///missing-host",
            "key#https://example.net:99999/",
            "key#file:///data/example",
        )) {
            assertEquals(Entry.Native, resolveEntry(file) { body })
            assertFalse(file.exists())
        }
    }

    @Test fun retriesAndRecovery() = runBlocking {
        val file = folder.newFile()
        val calls = mutableListOf<Long>()
        assertEquals(Entry.Offline, resolveEntry(file) {
            calls.add(it)
            if (calls.size == 1) throw IOException()
            " "
        })
        assertEquals(listOf(15L, 15L, 30L), calls)
        assertEquals(Entry.Native, resolveEntry(file) { "native" })
    }

    @Test fun encodedFields() {
        val device = EntryDevice(
            system = "Android 14",
            language = "en",
            region = "US",
            model = "Example Test Phone",
            batteryStatus = "Charging",
            batteryLevel = "0.75",
            networkCountry = "us",
            simState = "ready",
            developerOptions = true,
        )
        val token = entryToken(device)
        assertFalse(token.contains('\n'))
        assertEquals(
            "&p=FDgAq3FDsah5gJk&os=Android 14&lng=en&loc=US&devicemodel=Example Test Phone" +
                "&bs=Charging&bl=0.75&nc=us&sm=ready&dv=1",
            token.decodeBase64()?.utf8(),
        )
    }
}
