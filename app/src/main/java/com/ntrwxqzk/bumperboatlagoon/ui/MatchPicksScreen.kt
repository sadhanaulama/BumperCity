package com.ntrwxqzk.bumperboatlagoon.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ntrwxqzk.bumperboatlagoon.data.FixtureItem
import com.ntrwxqzk.bumperboatlagoon.data.FootballData
import com.ntrwxqzk.bumperboatlagoon.data.MatchPick
import com.ntrwxqzk.bumperboatlagoon.data.MatchPickState
import com.ntrwxqzk.bumperboatlagoon.data.MatchPicks
import com.ntrwxqzk.bumperboatlagoon.data.isPickable
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

private enum class PicksTab(val label: String) {
    Fixtures("Fixtures"), Saved("My Picks")
}

private data class PickDay(val date: String, val label: String, val shortDate: String)

private data class PickEditor(
    val fixture: FixtureItem?,
    val saved: MatchPick?,
    val dateKey: String,
    val league: String,
    val homeName: String,
    val homeLogo: String,
    val awayName: String,
    val awayLogo: String,
    val timestamp: Long,
)

private val picksLeagueOrder = FootballData.POPULAR_LEAGUES
    .mapIndexed { index, league -> league.id to index }
    .toMap()

@Composable
fun MatchPicksScreen(modifier: Modifier = Modifier) {
    val application = LocalContext.current.applicationContext
    val store = remember(application) { MatchPicks(application) }
    val football = remember { FootballData() }
    var now by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    val today = FootballData.todayDate()
    val days = remember(today) { pickDays() }
    var dayIndex by rememberSaveable { mutableIntStateOf(0) }
    var tab by rememberSaveable { mutableStateOf(PicksTab.Fixtures) }
    val day = days[dayIndex]
    var saved by remember(store) { mutableStateOf(store.all()) }
    var fixtures by remember(day) { mutableStateOf<List<FixtureItem>?>(null) }
    var fixturesFailed by remember(day) { mutableStateOf(false) }
    var resultsFailed by remember { mutableStateOf(false) }
    var fetchingResults by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var editor by remember { mutableStateOf<PickEditor?>(null) }
    var feedback by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(10_000)
            now = System.currentTimeMillis() / 1000
        }
    }

    LaunchedEffect(tab, day, attempt) {
        if (tab == PicksTab.Fixtures && fixtures == null) {
            fixturesFailed = false
            try {
                val matches = football.fixturesByDate(day.date)
                store.updateResults(matches, day.date)
                saved = store.all()
                fixtures = matches
            } catch (_: IOException) {
                fixturesFailed = true
            }
        } else if (tab == PicksTab.Saved && saved.isNotEmpty()) {
            fetchingResults = true
            resultsFailed = false
            try {
                store.refreshResults(football)
            } catch (_: IOException) {
                resultsFailed = true
            } finally {
                saved = store.all()
                fetchingResults = false
            }
        }
    }

    val target = editor
    if (target != null) {
        BackHandler { editor = null }
        val open = target.timestamp > now &&
            (target.fixture?.isPickable ?: target.saved?.editable ?: false)
        PickScoreEditor(target, open, onBack = { editor = null }, onSave = { home, away ->
            val fixture = target.fixture
            val knownPick = target.saved
            val wrote = if (fixture != null) {
                store.save(fixture, target.dateKey, home, away)
            } else {
                knownPick != null && store.revise(knownPick, home, away)
            }
            if (wrote) {
                saved = store.all()
                feedback = "Pick saved"
                tab = PicksTab.Saved
                editor = null
            }
            wrote
        }, modifier)
        return
    }

    val pickForFixture = remember(saved) { saved.associateBy { it.fixtureId } }
    val scheduledGroups = remember(fixtures, now) {
        fixtures.orEmpty()
            .filter { it.timestamp > now && it.isPickable }
            .sortedWith(compareBy({ picksLeagueOrder[it.leagueId] ?: Int.MAX_VALUE }, { it.leagueName }, { it.timestamp }))
            .groupBy { it.leagueId }
            .values
    }

    Column(modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Match Picks", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            PickPointsCard(saved.sumOf { it.points ?: 0 })
            PicksTabs(tab) {
                feedback = null
                tab = it
            }
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (tab) {
                PicksTab.Fixtures -> {
                    item("date picker") {
                        PicksDateStrip(days, dayIndex) { dayIndex = it }
                    }
                    when {
                        fixturesFailed -> item("load error") {
                            FeatureStatus("Fixtures unavailable", "Check your connection and try again.", onRetry = { attempt++ })
                        }
                        fixtures == null -> item("loading") {
                            FeatureStatus("Loading fixtures", "Finding matches you can pick.", isLoading = true)
                        }
                        scheduledGroups.isEmpty() -> item("empty fixtures") {
                            FeatureStatus("No matches to pick", "Try another date. Picks close at kickoff.")
                        }
                        else -> scheduledGroups.forEach { group ->
                            val first = group.first()
                            item("league ${first.leagueId}") {
                                Row(
                                    Modifier.padding(top = 3.dp, bottom = 1.dp),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    FootballBadge(first.leagueName, first.leagueLogo, Modifier.size(24.dp))
                                    Text(first.leagueName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                            items(group, key = { "fixture ${it.fixtureId}" }) { fixture ->
                                val pick = pickForFixture[fixture.fixtureId]
                                PickMatchCard(
                                    home = fixture.homeName,
                                    homeLogo = fixture.homeLogo,
                                    away = fixture.awayName,
                                    awayLogo = fixture.awayLogo,
                                    caption = FootballData.formatTime(fixture.date) + " kickoff",
                                    badge = pick?.let { "${it.homeGoals}–${it.awayGoals}" } ?: "Pick score",
                                    onClick = {
                                        editor = PickEditor(
                                            fixture, pick, day.date, fixture.leagueName, fixture.homeName,
                                            fixture.homeLogo, fixture.awayName, fixture.awayLogo, fixture.timestamp,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
                PicksTab.Saved -> {
                    feedback?.let { message ->
                        item("confirmation") {
                            Text(
                                message,
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                    .background(FeaturePale)
                                    .semantics { liveRegion = LiveRegionMode.Polite }
                                    .padding(horizontal = 13.dp, vertical = 10.dp),
                                color = FeatureBlue,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    if (saved.isEmpty()) {
                        item("empty picks") {
                            FeatureStatus(
                                "Your picks go here",
                                "Choose a fixture and save your predicted score.",
                            )
                        }
                    } else {
                        item("results refresh") {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    if (resultsFailed) "Couldn’t refresh results" else "${saved.size} saved",
                                    Modifier.weight(1f),
                                    color = FeatureMuted,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                if (fetchingResults) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.Black)
                                } else {
                                    TextButton(onClick = { attempt++ }) { Text("Refresh results") }
                                }
                            }
                        }
                        items(saved, key = { "saved ${it.fixtureId}" }) { pick ->
                            val editable = pick.timestamp > now && pick.editable
                            PickMatchCard(
                                home = pick.homeName,
                                homeLogo = pick.homeLogo,
                                away = pick.awayName,
                                awayLogo = pick.awayLogo,
                                caption = pickCaption(pick, editable),
                                badge = "Pick ${pick.homeGoals}–${pick.awayGoals}",
                                detail = pick.leagueName,
                                onClick = if (editable) {
                                    {
                                        editor = PickEditor(
                                            null, pick, pick.dateKey, pick.leagueName, pick.homeName,
                                            pick.homeLogo, pick.awayName, pick.awayLogo, pick.timestamp,
                                        )
                                    }
                                } else null,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickPointsCard(points: Int) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF0F4283), FeatureBlue)))
            .padding(horizontal = 18.dp, vertical = 15.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (points == 1) "1 point" else "$points points",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                "Exact score +3  •  Correct outcome +1",
                color = Color(0xFFEDF6FF),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Box(
            Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.19f)),
            contentAlignment = Alignment.Center,
        ) {
            FeatureIcon(FeatureMark.Trophy, Modifier.size(22.dp), tint = Color.White)
        }
    }
}

@Composable
private fun PicksTabs(selected: PicksTab, onSelect: (PicksTab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(FeaturePale).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PicksTab.entries.forEach { tab ->
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                    .background(if (tab == selected) FeatureBlue else Color.Transparent)
                    .selectable(selected = tab == selected, role = Role.Tab, onClick = { onSelect(tab) })
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    tab.label,
                    color = if (tab == selected) Color.White else FeatureMuted,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun PicksDateStrip(days: List<PickDay>, selected: Int, onDate: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        days.forEachIndexed { index, day ->
            val active = index == selected
            val shape = RoundedCornerShape(13.dp)
            Column(
                Modifier.weight(1f).clip(shape).background(if (active) FeaturePale else Color.White)
                    .border(1.dp, if (active) Color(0xFFACD2F9) else FeatureBorder, shape)
                    .selectable(selected = active, role = Role.Tab, onClick = { onDate(index) })
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(day.label, color = if (active) FeatureBlue else FeatureInk, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(day.shortDate, color = FeatureMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun PickMatchCard(
    home: String,
    homeLogo: String,
    away: String,
    awayLogo: String,
    caption: String,
    badge: String,
    detail: String? = null,
    onClick: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(17.dp)
    val action = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Color.White).border(1.dp, FeatureBorder, shape)
            .then(action).padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (detail != null) {
            Text(detail, color = FeatureMuted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PickCardClub(home, homeLogo)
                PickCardClub(away, awayLogo)
            }
            Text(
                badge,
                modifier = Modifier.clip(CircleShape).background(FeaturePale).padding(horizontal = 10.dp, vertical = 6.dp),
                color = FeatureBlue,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(caption, color = FeatureMuted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun PickCardClub(name: String, logo: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        FootballBadge(name, logo, Modifier.size(20.dp))
        Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PickScoreEditor(
    editor: PickEditor,
    open: Boolean,
    onBack: () -> Unit,
    onSave: (Int, Int) -> Boolean,
    modifier: Modifier,
) {
    var home by remember { mutableIntStateOf(editor.saved?.homeGoals ?: 0) }
    var away by remember { mutableIntStateOf(editor.saved?.awayGoals ?: 0) }
    var saveFailed by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize()) {
        FeatureBackHeader(if (editor.saved == null) "Pick the score" else "Edit your pick", onBack, Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            item {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFD8EAFF), FeaturePale)))
                        .padding(horizontal = 16.dp, vertical = 21.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(editor.league, color = FeatureBlue, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(
                        pickKickoff(editor.timestamp),
                        color = FeatureMuted,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        PickEditorClub(editor.homeName, editor.homeLogo, Modifier.weight(1f))
                        Text(
                            "vs", Modifier.padding(top = 20.dp, start = 10.dp, end = 10.dp),
                            color = FeatureMuted, style = MaterialTheme.typography.labelMedium,
                        )
                        PickEditorClub(editor.awayName, editor.awayLogo, Modifier.weight(1f))
                    }
                }
            }
            item {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(Color.White)
                        .border(1.dp, FeatureBorder, RoundedCornerShape(17.dp)).padding(horizontal = 13.dp, vertical = 7.dp),
                ) {
                    GoalStepper(editor.homeName, home, open) { home = it }
                    HorizontalDivider(color = FeatureBorder)
                    GoalStepper(editor.awayName, away, open) { away = it }
                }
            }
            item {
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { saveFailed = !onSave(home, away) },
                    enabled = open && !saveFailed,
                    contentPadding = PaddingValues(vertical = 12.dp),
                ) {
                    Text(if (editor.saved == null) "Save pick" else "Save changes", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (saveFailed || !open) "Picks are closed for this match." else "You can change your pick until kickoff.",
                    Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                    color = FeatureMuted,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun PickEditorClub(name: String, logo: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        FootballBadge(name, logo, Modifier.size(57.dp))
        Text(name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
    }
}

@Composable
private fun GoalStepper(team: String, score: Int, open: Boolean, onChange: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(team, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        FilledTonalIconButton(
            onClick = { onChange(score - 1) },
            enabled = open && score > 0,
            modifier = Modifier.semantics { contentDescription = "Decrease $team score" },
        ) { Text("−", fontSize = 21.sp) }
        Box(Modifier.size(37.dp), contentAlignment = Alignment.Center) {
            Text(score.toString(), fontSize = 23.sp, fontWeight = FontWeight.Bold)
        }
        FilledTonalIconButton(
            onClick = { onChange(score + 1) },
            enabled = open && score < 20,
            modifier = Modifier.semantics { contentDescription = "Increase $team score" },
        ) { Text("+", fontSize = 21.sp) }
    }
}

private fun pickCaption(pick: MatchPick, editable: Boolean): String = when (pick.state) {
    MatchPickState.FINISHED -> {
        val points = pick.points ?: 0
        val label = if (points == 1) "point" else "points"
        "Final ${pick.resultHomeGoals}–${pick.resultAwayGoals}  •  $points $label"
    }
    MatchPickState.VOID -> "Match void"
    MatchPickState.PENDING -> if (editable) "Kickoff ${pickKickoff(pick.timestamp)}" else "Awaiting result"
}

private fun pickKickoff(timestamp: Long) =
    SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(timestamp * 1_000))

private fun pickDays(): List<PickDay> {
    val first = Calendar.getInstance()
    return (0..2).map { offset ->
        val date = (first.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }.time
        val label = when (offset) {
            0 -> "Today"
            1 -> "Tomorrow"
            else -> SimpleDateFormat("EEEE", Locale.US).format(date)
        }
        PickDay(
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date),
            label,
            SimpleDateFormat("MMM d", Locale.US).format(date),
        )
    }
}
