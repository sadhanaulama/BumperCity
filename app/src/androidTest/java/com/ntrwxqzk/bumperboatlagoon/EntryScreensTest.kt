package com.ntrwxqzk.bumperboatlagoon

import com.ntrwxqzk.bumperboatlagoon.arrival.LandingPage
import com.ntrwxqzk.bumperboatlagoon.arrival.parseLanding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EntryScreensTest {
    @Test fun parsesServerFormatsInWireOrder() {
        val address = "https://example.org/landing"
        val expected = LandingPage(address)
        assertEquals(expected, parseLanding("""{"status":"ok"} [{"data":{"rdstr":" $address "}}]"""))
        assertEquals(expected, parseLanding("""[{"rdstr":"$address"},{"rdstr":"https://example.org/next"}]"""))
        assertEquals(expected, parseLanding("""{"rdstr":"$address"} trailing"""))
        assertNull(parseLanding("""[{"status":"ok"}]"""))
        assertNull(parseLanding("""{"incomplete": """))
    }
}
