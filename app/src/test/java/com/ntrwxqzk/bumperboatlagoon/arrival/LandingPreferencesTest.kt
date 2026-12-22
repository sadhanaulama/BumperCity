package com.ntrwxqzk.bumperboatlagoon.arrival

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LandingPreferencesTest {
    @get:Rule val folder = TemporaryFolder()
    private val settings by lazy {
        LandingPreferences(PreferenceDataStoreFactory.create { folder.root.resolve("landing.preferences_pb") })
    }

    @Test fun savesAddressAndSkipsSubsequentRequests() = runBlocking {
        val expected = LaunchRoute.Web("http://example.org/landing")
        assertEquals(expected, settings.resolve { "ticket#http://example.org/landing" })
        assertEquals(expected, settings.resolve { error("Unexpected request") })
    }

    @Test fun blankAndNonLandingResponsesFollowSourceRouting() = runBlocking {
        assertEquals(LaunchRoute.Retry, settings.resolve { " " })
        assertEquals(LaunchRoute.Game, settings.resolve { "native" })
        assertEquals(LaunchRoute.Web("file:///page"), settings.resolve { "ticket#file:///page" })
    }
}
