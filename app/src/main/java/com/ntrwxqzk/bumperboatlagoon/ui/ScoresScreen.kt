package com.ntrwxqzk.bumperboatlagoon.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ntrwxqzk.bumperboatlagoon.R
import com.ntrwxqzk.bumperboatlagoon.data.FixtureItem
import com.ntrwxqzk.bumperboatlagoon.data.MatchData
import com.ntrwxqzk.bumperboatlagoon.ui.theme.Blue
import com.ntrwxqzk.bumperboatlagoon.ui.theme.Ink
import com.ntrwxqzk.bumperboatlagoon.ui.theme.Line
import com.ntrwxqzk.bumperboatlagoon.ui.theme.Live
import com.ntrwxqzk.bumperboatlagoon.ui.theme.Muted
import com.ntrwxqzk.bumperboatlagoon.ui.theme.Sky
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

private val leaguePriority = MatchData.POPULAR_LEAGUES.mapIndexed { index, league -> league.id to index }.toMap()

internal class ScoreFeed {
    private val source = MatchData()
    private var latest: Pair<String, List<FixtureItem>>? = null

    fun lastLoaded(date: String): List<FixtureItem>? = latest?.takeIf { it.first == date }?.second

    suspend fun load(date: String): List<FixtureItem> = source.fixturesByDate(date).also {
        latest = date to it
    }
}

@Composable
internal fun ScoresScreen(feed: ScoreFeed, onOpenFixture: (FixtureItem) -> Unit, modifier: Modifier = Modifier) {
    val today = MatchData.todayDate()
    var date by rememberSaveable { mutableStateOf(today) }
    var liveOnly by rememberSaveable { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var matches by remember(date, feed) { mutableStateOf(feed.lastLoaded(date)) }
    var hasError by remember(date) { mutableStateOf(false) }
    var loading by remember(date) { mutableStateOf(true) }
    val context = LocalContext.current

    LaunchedEffect(date, refresh) {
        do {
            loading = true
            try {
                matches = feed.load(date)
                hasError = false
            } catch (_: IOException) {
                hasError = true
            } finally {
                loading = false
            }
            if (date != MatchData.todayDate()) break
            delay(60_000)
        } while (true)
    }

    val liveCount = matches?.count(FixtureItem::isLive) ?: 0
    val groups = remember(matches, liveOnly) {
        matches.orEmpty()
            .asSequence()
            .filter { !liveOnly || it.isLive }
            .sortedWith(compareBy({ leaguePriority[it.leagueId] ?: Int.MAX_VALUE }, { it.leagueName }, { it.timestamp }))
            .groupBy(FixtureItem::leagueId)
            .values
    }

    Column(modifier.fillMaxSize()) {
        ScoreHeader(loading = loading, onRefresh = { refresh++ })
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, bottom = 12.dp),
        ) {
            item("hero") { MatchdayHero(date, matches?.size, liveCount) }
            item("dates") {
                ScoreDates(date, today, onDate = { date = it }) {
                    val selected = dayOf(date)
                    DatePickerDialog(context, { _, year, month, day ->
                        selected.set(year, month, day)
                        date = datePattern("yyyy-MM-dd").format(selected.time)
                    }, selected.get(Calendar.YEAR), selected.get(Calendar.MONTH), selected.get(Calendar.DAY_OF_MONTH)).apply {
                        window?.hideSystemBars()
                        setOnShowListener { window?.hideSystemBars() }
                    }.show()
                }
            }
            item("filters") {
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MatchFilter("All matches", !liveOnly) { liveOnly = false }
                    MatchFilter("Live  $liveCount", liveOnly) { liveOnly = true }
                }
            }
            if (hasError && matches != null) {
                item("refresh error") {
                    TextButton(onClick = { refresh++ }) { Text("Refresh failed. Try again") }
                }
            }
            if (groups.isEmpty()) {
                item("message") {
                    Surface(shape = RoundedCornerShape(18.dp), color = Color.White) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            when {
                                loading && matches == null -> {
                                    Text("Loading fixtures…", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Getting matches for the selected date.", color = Muted, style = MaterialTheme.typography.bodySmall)
                                }
                                hasError && matches == null -> {
                                    Text("Scores are unavailable", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Check your connection and try again.", color = Muted, style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = { refresh++ }) { Text("Try again") }
                                }
                                liveOnly -> {
                                    Text("No live matches", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Browse all matches for this date.", color = Muted, style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = { liveOnly = false }) { Text("See all matches") }
                                }
                                else -> {
                                    Text("No fixtures for this date", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Choose another day to browse matches.", color = Muted, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
            groups.forEach { group ->
                val league = group.first()
                item("league-${league.leagueId}") {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TeamBadge(league.leagueName, league.leagueLogo, Modifier.size(26.dp))
                        Text(league.leagueName, Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(group.size.toString(), color = Muted, style = MaterialTheme.typography.labelMedium)
                    }
                }
                items(group, key = { "fixture-${it.fixtureId}" }) { match ->
                    ScoreCard(match) { onOpenFixture(match) }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun ScoreHeader(loading: Boolean, onRefresh: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp, top = 7.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painterResource(R.drawable.bumper_mark),
            contentDescription = null,
            modifier = Modifier.size(37.dp).clip(RoundedCornerShape(11.dp)),
        )
        Text("Bumper City", Modifier.weight(1f), fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.55).sp)
        IconButton(onClick = onRefresh, enabled = !loading, modifier = Modifier.semantics { contentDescription = "Refresh scores" }) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.Black)
            } else {
                Canvas(Modifier.size(22.dp)) {
                    val stroke = 1.8.dp.toPx()
                    drawArc(Blue, -45f, 290f, false, Offset(size.width * .18f, size.height * .18f), Size(size.width * .64f, size.height * .64f), style = Stroke(stroke, cap = StrokeCap.Round))
                    drawLine(Blue, Offset(size.width * .82f, size.height * .17f), Offset(size.width * .82f, size.height * .40f), stroke, StrokeCap.Round)
                    drawLine(Blue, Offset(size.width * .60f, size.height * .40f), Offset(size.width * .82f, size.height * .40f), stroke, StrokeCap.Round)
                }
            }
        }
    }
}

@Composable
private fun MatchdayHero(date: String, matches: Int?, liveCount: Int) {
    Box(Modifier.fillMaxWidth().heightIn(min = 170.dp).clip(RoundedCornerShape(24.dp))) {
        Image(
            painter = painterResource(R.drawable.stadium_hero),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.horizontalGradient(
                    0f to Color(0xDC091B37),
                    0.62f to Color(0xB3091B37),
                    1f to Color(0x1A091B37),
                ),
            ),
        )
        Column(
            Modifier.align(Alignment.CenterStart).padding(horizontal = 19.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text("Matchday", color = Color.White, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)
            Text(datePattern("EEEE, MMMM d").format(dayOf(date).time), color = Color(0xFFDCEFFF), style = MaterialTheme.typography.bodyMedium)
            if (matches != null) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                    HeroPill(if (matches == 1) "1 match" else "$matches matches", Color(0xFFDEEEFF))
                    if (liveCount > 0) HeroPill("$liveCount live", Color(0xFFB7F5DB))
                }
            }
        }
    }
}

@Composable
private fun HeroPill(text: String, tint: Color) {
    Box(Modifier.background(Color.White.copy(alpha = 0.16f), CircleShape).padding(horizontal = 10.dp, vertical = 5.dp)) {
        Text(text, color = tint, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ScoreDates(date: String, today: String, onDate: (String) -> Unit, onCalendar: () -> Unit) {
    val day = remember(date) { dayOf(date) }
    val nearby = remember(date) { (-2..2).map { offset -> (day.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }.time } }
    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        nearby.forEach { value ->
            val key = datePattern("yyyy-MM-dd").format(value)
            ScoreDateButton(value, key == date, key == today, Modifier.weight(1f)) { onDate(key) }
        }
        IconButton(onClick = onCalendar, modifier = Modifier.size(44.dp).semantics { contentDescription = "Choose match date" }) {
            Canvas(Modifier.size(20.dp)) {
                val stroke = 1.65.dp.toPx()
                drawRoundRect(Blue, Offset(size.width * .12f, size.height * .21f), Size(size.width * .76f, size.height * .67f), CornerRadius(2.dp.toPx()), style = Stroke(stroke))
                for (x in listOf(.34f, .66f)) {
                    drawLine(Blue, Offset(size.width * x, size.height * .10f), Offset(size.width * x, size.height * .33f), stroke, StrokeCap.Round)
                }
                drawLine(Blue, Offset(size.width * .13f, size.height * .45f), Offset(size.width * .87f, size.height * .45f), stroke)
            }
        }
    }
}

@Composable
private fun ScoreDateButton(value: Date, isSelected: Boolean, isToday: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.clip(shape)
            .background(if (isSelected) Blue else Color.White)
            .border(1.dp, if (isSelected) Blue else Line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { selected = isSelected }
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(if (isToday) "Today" else datePattern("EEE").format(value), color = if (isSelected) Color.White else Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        Text(datePattern("d").format(value), color = if (isSelected) Color.White else Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MatchFilter(label: String, active: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = active,
        onClick = onClick,
        label = { Text(label, fontWeight = FontWeight.SemiBold) },
        shape = RoundedCornerShape(22.dp),
        colors = FilterChipDefaults.filterChipColors(containerColor = Color.White, selectedContainerColor = Sky, selectedLabelColor = Blue),
    )
}

@Composable
private fun ScoreCard(fixture: FixtureItem, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Color.White).border(1.dp, Line, shape)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val status = when {
            fixture.isLive && fixture.statusShort == "HT" -> "HT"
            fixture.isLive -> fixture.elapsed?.let { "$it′" } ?: "LIVE"
            fixture.statusShort in setOf("NS", "TBD") -> MatchData.formatTime(fixture.date)
            else -> fixture.statusShort
        }
        Box(Modifier.width(54.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.clip(RoundedCornerShape(9.dp)).background(if (fixture.isLive) Color(0xFFDCF6EA) else Sky).padding(horizontal = 6.dp, vertical = 5.dp)) {
                Text(status, color = if (fixture.isLive) Live else Blue, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            ScoreTeam(fixture.homeName, fixture.homeLogo, fixture.homeGoals)
            HorizontalDivider(color = Line.copy(alpha = .55f))
            ScoreTeam(fixture.awayName, fixture.awayLogo, fixture.awayGoals)
        }
    }
}

@Composable
private fun ScoreTeam(name: String, badge: String, goals: Int?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TeamBadge(name, badge, Modifier.size(23.dp))
        Text(name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(goals?.toString() ?: "–", Modifier.padding(horizontal = 3.dp), color = if (goals == null) Muted else Ink, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
    }
}

private fun dayOf(date: String): Calendar = Calendar.getInstance().apply {
    datePattern("yyyy-MM-dd").parse(date)?.let { time = it }
}

private fun datePattern(pattern: String) = SimpleDateFormat(pattern, Locale.US)
