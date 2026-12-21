package com.ntrwxqzk.bumperboatlagoon.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchPicksTest {
    @Test
    fun `exact score earns three points and correct outcome earns one`() {
        assertEquals(3, pick().withFixture(fixture("FT", 2, 1), null).points)
        assertEquals(1, pick().withFixture(fixture("AET", 3, 1), null).points)
        assertEquals(1, pick(1, 1).withFixture(fixture("PEN", 2, 2), null).points)
        assertEquals(0, pick().withFixture(fixture("FT", 1, 2), null).points)
    }

    @Test
    fun `live and incomplete results stay pending and cancelled fixtures are void`() {
        val live = pick().withFixture(fixture("2H", 2, 1), null)
        assertEquals(MatchPickState.PENDING, live.state)
        assertFalse(live.editable)
        assertNull(live.points)

        val noScore = pick().withFixture(fixture("FT", null, null), null)
        assertEquals(MatchPickState.PENDING, noScore.state)
        assertNull(noScore.points)

        val cancelled = pick().withFixture(fixture("CANC", null, null), null)
        assertEquals(MatchPickState.VOID, cancelled.state)
        assertFalse(cancelled.editable)
        assertNull(cancelled.points)
    }

    @Test
    fun `edits close at kickoff and settled results survive a stale fixture`() {
        assertTrue(pick().editable)
        assertFalse(pick().copy(timestamp = 1L).editable)
        assertTrue(fixture("NS", null, null).isPickable)
        assertFalse(fixture("NS", null, null).copy(timestamp = 1L).isPickable)

        val settled = pick().withFixture(fixture("FT", 2, 1), null)
        assertFalse(settled.editable)
        assertEquals(settled, settled.withFixture(fixture("NS", null, null), null))
    }

    private fun pick(homeGoals: Int = 2, awayGoals: Int = 1) = MatchPick(
        fixtureId = 32L,
        dateKey = "2039-09-10",
        timestamp = 2_199_225_600L,
        leagueName = "Premier League",
        homeName = "Home",
        awayName = "Away",
        homeLogo = "",
        awayLogo = "",
        homeGoals = homeGoals,
        awayGoals = awayGoals,
        statusShort = "NS",
    )

    private fun fixture(status: String, homeGoals: Int?, awayGoals: Int?) = FixtureItem(
        fixtureId = 32L,
        date = "2039-09-10T12:00:00+00:00",
        timestamp = 2_199_225_600L,
        statusShort = status,
        statusLong = status,
        elapsed = null,
        leagueId = 39,
        leagueName = "Premier League",
        leagueLogo = "",
        homeId = 1,
        homeName = "Home",
        homeLogo = "",
        awayId = 2,
        awayName = "Away",
        awayLogo = "",
        homeGoals = homeGoals,
        awayGoals = awayGoals,
        venue = null,
    )
}
