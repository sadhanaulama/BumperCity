package com.ntrwxqzk.bumperboatlagoon.data

import android.content.Context
import java.io.IOException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

enum class MatchPickState { PENDING, FINISHED, VOID }

data class MatchPick(
    val fixtureId: Long,
    val dateKey: String,
    val timestamp: Long,
    val leagueName: String,
    val homeName: String,
    val awayName: String,
    val homeLogo: String,
    val awayLogo: String,
    val homeGoals: Int,
    val awayGoals: Int,
    val statusShort: String,
    val state: MatchPickState = MatchPickState.PENDING,
    val resultHomeGoals: Int? = null,
    val resultAwayGoals: Int? = null,
) {
    val editable: Boolean
        get() = state == MatchPickState.PENDING && statusShort == Scheduled && timestamp > epochSeconds()

    val points: Int?
        get() {
            if (state != MatchPickState.FINISHED) return null
            val officialHome = resultHomeGoals ?: return null
            val officialAway = resultAwayGoals ?: return null
            return when {
                homeGoals == officialHome && awayGoals == officialAway -> 3
                homeGoals.compareTo(awayGoals) == officialHome.compareTo(officialAway) -> 1
                else -> 0
            }
        }

    internal fun withFixture(fixture: FixtureItem, requestedDate: String?): MatchPick {
        val latestDate = requestedDate ?: if (fixture.timestamp != timestamp) {
            fixture.date.take(10).ifBlank { dateKey }
        } else {
            dateKey
        }
        val updated = copy(dateKey = latestDate, timestamp = fixture.timestamp, statusShort = fixture.statusShort)
        return when {
            fixture.statusShort in FullTime && fixture.homeGoals != null && fixture.awayGoals != null -> {
                updated.copy(
                    state = MatchPickState.FINISHED,
                    resultHomeGoals = fixture.homeGoals,
                    resultAwayGoals = fixture.awayGoals,
                )
            }
            fixture.statusShort in VoidStatuses -> {
                updated.copy(state = MatchPickState.VOID, resultHomeGoals = null, resultAwayGoals = null)
            }
            state == MatchPickState.FINISHED -> this
            else -> updated
        }
    }
}

val FixtureItem.isPickable: Boolean
    get() = statusShort == Scheduled && timestamp > epochSeconds()

class MatchPicks(context: Context) {
    private val preferences = context.getSharedPreferences("match_picks", Context.MODE_PRIVATE)

    fun all(): List<MatchPick> {
        val stored = preferences.getString(PicksKey, null) ?: return emptyList()
        val rows = try {
            JSONArray(stored)
        } catch (_: JSONException) {
            return emptyList()
        }
        return (0 until rows.length()).mapNotNull { index ->
            rows.optJSONObject(index)?.toMatchPick()
        }.sortedByDescending(MatchPick::timestamp)
    }

    fun save(fixture: FixtureItem, dateKey: String, homeGoals: Int, awayGoals: Int): Boolean =
        synchronized(PicksLock) {
            if (!fixture.isPickable || !isValidScore(homeGoals, awayGoals)) return@synchronized false
            val current = all().associateBy(MatchPick::fixtureId)
            val existing = current[fixture.fixtureId]
            if (existing != null &&
                (existing.state != MatchPickState.PENDING || !existing.editable && fixture.timestamp <= existing.timestamp)
            ) return@synchronized false

            val pick = MatchPick(
                fixtureId = fixture.fixtureId,
                dateKey = dateKey,
                timestamp = fixture.timestamp,
                leagueName = fixture.leagueName,
                homeName = fixture.homeName,
                awayName = fixture.awayName,
                homeLogo = fixture.homeLogo,
                awayLogo = fixture.awayLogo,
                homeGoals = homeGoals,
                awayGoals = awayGoals,
                statusShort = fixture.statusShort,
            )
            persist((current + (pick.fixtureId to pick)).values)
            true
        }

    fun revise(pick: MatchPick, homeGoals: Int, awayGoals: Int): Boolean = synchronized(PicksLock) {
        if (!isValidScore(homeGoals, awayGoals)) return@synchronized false
        val current = all().associateBy(MatchPick::fixtureId)
        val existing = current[pick.fixtureId] ?: return@synchronized false
        if (!existing.editable) return@synchronized false

        val revision = existing.copy(homeGoals = homeGoals, awayGoals = awayGoals)
        persist((current + (revision.fixtureId to revision)).values)
        true
    }

    fun updateResults(fixtures: List<FixtureItem>, dateKey: String? = null) {
        if (fixtures.isEmpty()) return
        synchronized(PicksLock) {
            val current = all()
            if (current.isEmpty()) return
            val byId = fixtures.associateBy(FixtureItem::fixtureId)
            val updated = current.map { pick ->
                byId[pick.fixtureId]?.let { pick.withFixture(it, dateKey) } ?: pick
            }
            if (updated != current) persist(updated)
        }
    }

    suspend fun refreshResults(data: FootballData) {
        val now = epochSeconds()
        val pendingDates = all()
            .filter { it.state == MatchPickState.PENDING && it.timestamp <= now }
            .map(MatchPick::dateKey)
            .distinct()
        var anySuccess = false
        var failure: IOException? = null
        for (date in pendingDates) {
            try {
                updateResults(data.fixturesByDate(date), date)
                anySuccess = true
            } catch (error: IOException) {
                failure = error
            }
        }
        if (!anySuccess) failure?.let { throw it }
    }

    private fun persist(picks: Collection<MatchPick>) {
        val rows = JSONArray()
        picks.forEach { rows.put(it.toJson()) }
        preferences.edit().putString(PicksKey, rows.toString()).apply()
    }
}

private const val Scheduled = "NS"
private const val PicksKey = "predictions"
private val FullTime = setOf("FT", "AET", "PEN")
private val VoidStatuses = setOf("CANC", "ABD", "AWD", "WO")
private val PicksLock = Any()

private fun epochSeconds(): Long = System.currentTimeMillis() / 1_000

private fun isValidScore(homeGoals: Int, awayGoals: Int): Boolean = homeGoals in 0..20 && awayGoals in 0..20

private fun JSONObject.toMatchPick(): MatchPick? = try {
    MatchPick(
        fixtureId = getLong("fixtureId"),
        dateKey = getString("dateKey"),
        timestamp = getLong("timestamp"),
        leagueName = getString("leagueName"),
        homeName = getString("homeName"),
        awayName = getString("awayName"),
        homeLogo = optString("homeLogo"),
        awayLogo = optString("awayLogo"),
        homeGoals = getInt("homeGoals"),
        awayGoals = getInt("awayGoals"),
        statusShort = getString("statusShort"),
        state = MatchPickState.valueOf(getString("state")),
        resultHomeGoals = if (isNull("resultHomeGoals")) null else getInt("resultHomeGoals"),
        resultAwayGoals = if (isNull("resultAwayGoals")) null else getInt("resultAwayGoals"),
    )
} catch (_: JSONException) {
    null
} catch (_: IllegalArgumentException) {
    null
}

private fun MatchPick.toJson(): JSONObject = JSONObject()
    .put("fixtureId", fixtureId)
    .put("dateKey", dateKey)
    .put("timestamp", timestamp)
    .put("leagueName", leagueName)
    .put("homeName", homeName)
    .put("awayName", awayName)
    .put("homeLogo", homeLogo)
    .put("awayLogo", awayLogo)
    .put("homeGoals", homeGoals)
    .put("awayGoals", awayGoals)
    .put("statusShort", statusShort)
    .put("state", state.name)
    .put("resultHomeGoals", resultHomeGoals)
    .put("resultAwayGoals", resultAwayGoals)
