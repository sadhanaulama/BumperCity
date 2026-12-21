package com.ntrwxqzk.bumperboatlagoon.data

import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.Random
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class FixtureItem(
    val fixtureId: Long,
    val date: String,
    val timestamp: Long,
    val statusShort: String,
    val statusLong: String,
    val elapsed: Int?,
    val leagueId: Int,
    val leagueName: String,
    val leagueLogo: String,
    val homeId: Int,
    val homeName: String,
    val homeLogo: String,
    val awayId: Int,
    val awayName: String,
    val awayLogo: String,
    val homeGoals: Int?,
    val awayGoals: Int?,
    val venue: String?,
) {
    val isLive: Boolean get() = statusShort in LIVE_STATUSES
}

data class StandingRow(
    val rank: Int,
    val teamId: Int,
    val teamName: String,
    val teamLogo: String,
    val played: Int,
    val win: Int,
    val draw: Int,
    val lose: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val points: Int,
    val form: String?,
)

data class TopScorer(
    val rank: Int,
    val playerName: String,
    val teamName: String,
    val photo: String,
    val goals: Int,
    val assists: Int,
)

data class LeagueInfo(
    val id: Int,
    val name: String,
    val country: String,
    val logo: String,
    val flag: String?,
)

private const val ApiSportsHost = "v3.football.api-sports.io"

class MatchData(serviceAddress: String = "https://$ApiSportsHost/") {
    private val baseAddress = (serviceAddress.trimEnd('/') + "/").toHttpUrl()

    suspend fun fixturesByDate(date: String): List<FixtureItem> =
        get("fixtures", "date" to date, parse = ::parseFixtures)

    suspend fun fixturesByLeague(leagueId: Int, season: Int): List<FixtureItem> =
        get(
            "fixtures",
            "league" to leagueId.toString(),
            "season" to season.toString(),
            "last" to "12",
            parse = ::parseFixtures,
        )

    suspend fun upcomingByLeague(leagueId: Int, season: Int): List<FixtureItem> =
        get(
            "fixtures",
            "league" to leagueId.toString(),
            "season" to season.toString(),
            "next" to "12",
            parse = ::parseFixtures,
        )

    suspend fun standings(leagueId: Int, season: Int): List<StandingRow> =
        get("standings", "league" to leagueId.toString(), "season" to season.toString()) { response ->
            val league = response.optJSONObject(0)?.getJSONObject("league")
            val table = league?.getJSONArray("standings")?.optJSONArray(0)
            if (table == null) return@get emptyList()

            List(table.length()) { index ->
                val row = table.getJSONObject(index)
                val team = row.getJSONObject("team")
                val totals = row.getJSONObject("all")
                val goals = totals.getJSONObject("goals")
                StandingRow(
                    rank = row.getInt("rank"),
                    teamId = team.getInt("id"),
                    teamName = team.getString("name"),
                    teamLogo = team.optionalString("logo").orEmpty(),
                    played = totals.getInt("played"),
                    win = totals.getInt("win"),
                    draw = totals.getInt("draw"),
                    lose = totals.getInt("lose"),
                    goalsFor = goals.getInt("for"),
                    goalsAgainst = goals.getInt("against"),
                    points = row.getInt("points"),
                    form = row.optionalString("form"),
                )
            }
        }

    suspend fun topScorers(leagueId: Int, season: Int): List<TopScorer> =
        get("players/topscorers", "league" to leagueId.toString(), "season" to season.toString()) { response ->
            List(response.length()) { index ->
                val row = response.getJSONObject(index)
                val player = row.getJSONObject("player")
                val statistics = row.getJSONArray("statistics").getJSONObject(0)
                val goals = statistics.getJSONObject("goals")
                TopScorer(
                    rank = index + 1,
                    playerName = player.getString("name"),
                    teamName = statistics.getJSONObject("team").getString("name"),
                    photo = player.optionalString("photo").orEmpty(),
                    goals = goals.optInt("total"),
                    assists = goals.optInt("assists"),
                )
            }
        }

    private suspend fun <T> get(
        path: String,
        vararg parameters: Pair<String, String>,
        parse: (JSONArray) -> T,
    ): T = suspendCancellableCoroutine { continuation ->
        val address = baseAddress.newBuilder().addPathSegments(path).apply {
            for ((key, value) in parameters) addQueryParameter(key, value)
        }.build()
        val request = Request.Builder()
            .url(address)
            .cacheControl(CacheControl.Builder().noCache().noStore().build())
            .header("Cache-Control", "no-cache, no-store, must-revalidate")
            .header("Pragma", "no-cache")
            .header("Expires", "0")
            .apply {
                if (address.isHttps && address.host == ApiSportsHost && address.port == 443) {
                    header("x-apisports-key", restoreApiSportsKey())
                }
            }
            .get()
            .build()
        val call = http.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val value = try {
                    response.use {
                        if (!it.isSuccessful) throw IOException("Match service returned HTTP ${it.code}")
                        val payload = it.body?.string() ?: throw IOException("Match service sent an empty response")
                        val json = JSONObject(payload)
                        val errors = json.opt("errors")
                        if ((errors is JSONArray && errors.length() > 0) ||
                            (errors is JSONObject && errors.length() > 0)
                        ) {
                            throw IOException("Match service could not return these results")
                        }
                        parse(json.getJSONArray("response"))
                    }
                } catch (e: IOException) {
                    continuation.resumeWithException(e)
                    return
                } catch (e: JSONException) {
                    continuation.resumeWithException(IOException("Match service sent an invalid response", e))
                    return
                }
                continuation.resume(value)
            }
        })
    }

    companion object {
        private val maskedApiSportsKey = intArrayOf(
            223, 252, 125, 91, 140, 42, 21, 42,
            202, 56, 140, 31, 134, 146, 30, 124,
            145, 253, 221, 170, 172, 218, 237, 119,
            243, 54, 99, 24, 170, 224, 182, 172,
        )

        private fun restoreApiSportsKey(): String {
            val mask = Random(15L)
            return buildString(maskedApiSportsKey.size) {
                for (value in maskedApiSportsKey) {
                    append((value xor mask.nextInt(256)).toChar())
                }
            }
        }

        private val http = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()

        val POPULAR_LEAGUES = listOf(
            league(39, "Premier League", "England", "gb"),
            league(140, "La Liga", "Spain", "es"),
            league(135, "Serie A", "Italy", "it"),
            league(78, "Bundesliga", "Germany", "de"),
            league(61, "Ligue 1", "France", "fr"),
            league(2, "UEFA Champions League", "International"),
            league(3, "UEFA Europa League", "International"),
            league(88, "Eredivisie", "Netherlands", "nl"),
            league(94, "Primeira Liga", "Portugal", "pt"),
            league(203, "Super Lig", "Turkey", "tr"),
        )

        fun currentSeason(): Int {
            val calendar = Calendar.getInstance()
            val year = calendar.get(Calendar.YEAR)
            return if (calendar.get(Calendar.MONTH) >= Calendar.JULY) year else year - 1
        }

        fun todayDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        fun formatTime(iso: String): String = formatFixtureDate(iso, "HH:mm")

        fun formatDate(iso: String): String = formatFixtureDate(iso, "MMM d, HH:mm")
    }
}

private val LIVE_STATUSES = setOf("1H", "2H", "HT", "ET", "P", "LIVE")

private fun league(id: Int, name: String, country: String, flagCode: String? = null): LeagueInfo =
    LeagueInfo(
        id = id,
        name = name,
        country = country,
        logo = "https://media.api-sports.io/matchData/leagues/$id.png",
        flag = flagCode?.let { "https://media.api-sports.io/flags/$it.svg" },
    )

private fun formatFixtureDate(iso: String, pattern: String): String = try {
    val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US)
    parser.parse(iso)?.let { SimpleDateFormat(pattern, Locale.US).format(it) } ?: iso
} catch (_: java.text.ParseException) {
    iso
}

private fun parseFixtures(response: JSONArray): List<FixtureItem> = List(response.length()) { index ->
    val row = response.getJSONObject(index)
    val fixture = row.getJSONObject("fixture")
    val status = fixture.getJSONObject("status")
    val league = row.getJSONObject("league")
    val teams = row.getJSONObject("teams")
    val home = teams.getJSONObject("home")
    val away = teams.getJSONObject("away")
    val goals = row.optJSONObject("goals")
    FixtureItem(
        fixtureId = fixture.getLong("id"),
        date = fixture.getString("date"),
        timestamp = fixture.getLong("timestamp"),
        statusShort = status.getString("short"),
        statusLong = status.getString("long"),
        elapsed = status.optionalInt("elapsed"),
        leagueId = league.getInt("id"),
        leagueName = league.getString("name"),
        leagueLogo = league.optionalString("logo").orEmpty(),
        homeId = home.getInt("id"),
        homeName = home.getString("name"),
        homeLogo = home.optionalString("logo").orEmpty(),
        awayId = away.getInt("id"),
        awayName = away.getString("name"),
        awayLogo = away.optionalString("logo").orEmpty(),
        homeGoals = goals?.optionalInt("home"),
        awayGoals = goals?.optionalInt("away"),
        venue = fixture.optJSONObject("venue")?.optionalString("name"),
    )
}

private fun JSONObject.optionalInt(key: String): Int? = if (isNull(key)) null else getInt(key)

private fun JSONObject.optionalString(key: String): String? =
    if (isNull(key)) null else optString(key).takeIf(String::isNotBlank)
