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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ntrwxqzk.bumperboatlagoon.data.FixtureItem
import com.ntrwxqzk.bumperboatlagoon.data.FootballData
import com.ntrwxqzk.bumperboatlagoon.data.LeagueInfo
import com.ntrwxqzk.bumperboatlagoon.data.StandingRow
import com.ntrwxqzk.bumperboatlagoon.data.TopScorer
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

private enum class LeagueTab(val label: String) {
    Fixtures("Fixtures"), Table("Table"), Scorers("Scorers")
}

private sealed interface LeagueContent {
    data object Failed : LeagueContent
    data class Fixtures(val upcoming: List<FixtureItem>?, val results: List<FixtureItem>?) : LeagueContent
    data class Table(val rows: List<StandingRow>) : LeagueContent
    data class Scorers(val rows: List<TopScorer>) : LeagueContent
}

@Composable
fun CompetitionScreen(
    modifier: Modifier = Modifier,
    data: FootballData = remember { FootballData() },
    onOpenFixture: ((FixtureItem) -> Unit)? = null
) {
    val leagues = FootballData.POPULAR_LEAGUES
    var leagueId by rememberSaveable { mutableIntStateOf(leagues.first().id) }
    var tab by rememberSaveable { mutableStateOf(LeagueTab.Fixtures) }
    var showResults by rememberSaveable { mutableStateOf(false) }
    var choosingLeague by rememberSaveable { mutableStateOf(false) }
    var selectedMatch by remember { mutableStateOf<FixtureItem?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    val league = leagues.firstOrNull { it.id == leagueId } ?: leagues.first()
    val season = FootballData.currentSeason()
    var content by remember(league.id, season, tab, attempt, data) { mutableStateOf<LeagueContent?>(null) }

    LaunchedEffect(league.id, season, tab, attempt, data) {
        content = try {
            when (tab) {
                LeagueTab.Fixtures -> coroutineScope {
                    val upcoming = async {
                        try {
                            data.upcomingByLeague(league.id, season).sortedBy { it.timestamp }
                        } catch (_: IOException) {
                            null
                        }
                    }
                    val results = async {
                        try {
                            data.fixturesByLeague(league.id, season).sortedByDescending { it.timestamp }
                        } catch (_: IOException) {
                            null
                        }
                    }
                    LeagueContent.Fixtures(upcoming.await(), results.await())
                }
                LeagueTab.Table -> LeagueContent.Table(data.standings(league.id, season))
                LeagueTab.Scorers -> LeagueContent.Scorers(data.topScorers(league.id, season))
            }
        } catch (_: IOException) {
            LeagueContent.Failed
        }
    }

    val detail = selectedMatch
    if (detail != null) {
        FixtureDetailScreen(detail, onBack = { selectedMatch = null }, modifier = modifier)
        return
    }

    if (choosingLeague) {
        BackHandler { choosingLeague = false }
        LeaguePicker(leagues, league.id, { choosingLeague = false }, onSelect = {
            leagueId = it.id
            choosingLeague = false
        }, modifier = modifier)
        return
    }

    Column(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Competitions", color = FeatureInk, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            LeagueHeader(league, season, onChoose = { choosingLeague = true })
        }
        LazyRow(
            modifier = Modifier.padding(vertical = 12.dp),
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            items(leagues, key = { it.id }) { item ->
                LeagueChip(item.name, item.id == league.id) { leagueId = item.id }
            }
        }

        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(FeaturePale)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            LeagueTab.entries.forEach { entry ->
                val selected = entry == tab
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (selected) FeatureBlue else Color.Transparent)
                        .selectable(selected, role = Role.Tab) { tab = entry }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        entry.label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) Color.White else FeatureMuted
                    )
                }
            }
        }

        if (tab == LeagueTab.Fixtures) {
            Row(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 13.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                LeagueChip("Upcoming", !showResults) { showResults = false }
                LeagueChip("Results", showResults) { showResults = true }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            when (val current = content) {
                null -> item { FeatureStatus("Loading ${tab.label.lowercase(Locale.ENGLISH)}", league.name, isLoading = true) }
                LeagueContent.Failed -> item {
                    FeatureStatus("League data unavailable", "Check your connection and try again.", onRetry = { attempt++ })
                }
                is LeagueContent.Fixtures -> {
                    val matches = if (showResults) current.results else current.upcoming
                    when {
                        matches == null -> item {
                            FeatureStatus("Fixtures unavailable", "Check your connection and try again.", onRetry = { attempt++ })
                        }
                        matches.isEmpty() -> item {
                            val title = if (showResults) "No recent results" else "No upcoming matches"
                            FeatureStatus(title, "There are no matches in this view for ${league.name}.")
                        }
                        else -> items(matches, key = { it.fixtureId }) { fixture ->
                            LeagueFixtureCard(fixture, onClick = {
                                if (onOpenFixture == null) selectedMatch = fixture else onOpenFixture(fixture)
                            })
                        }
                    }
                }
                is LeagueContent.Table -> {
                    if (current.rows.isEmpty()) {
                        item { FeatureStatus("No standings yet", "The league has no table for this season.") }
                    } else {
                        item {
                            Column(Modifier.clip(RoundedCornerShape(17.dp)).background(Color.White)) {
                                TableHeader()
                                current.rows.forEachIndexed { index, row ->
                                    if (index > 0) HorizontalDivider(color = FeatureBorder.copy(alpha = 0.62f))
                                    TableRow(row)
                                }
                            }
                        }
                    }
                }
                is LeagueContent.Scorers -> {
                    if (current.rows.isEmpty()) {
                        item { FeatureStatus("No scorers yet", "Scoring records are unavailable for this season.") }
                    } else {
                        items(current.rows, key = { it.rank }) { ScorerCard(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeagueHeader(info: LeagueInfo, season: Int, onChoose: () -> Unit) {
    val shape = RoundedCornerShape(23.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xFFD8EAFF), Color(0xFFEAF5FF))))
            .clickable(role = Role.Button, onClickLabel = "Choose a competition", onClick = onChoose)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(46.dp).background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
            FootballBadge(info.name, info.logo, Modifier.size(35.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                info.country,
                style = MaterialTheme.typography.labelMedium,
                color = FeatureBlue,
                fontWeight = FontWeight.Bold
            )
            Text(
                info.name,
                style = MaterialTheme.typography.titleLarge,
                color = FeatureInk,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${season}–${(season + 1).toString().takeLast(2)} season",
                style = MaterialTheme.typography.bodySmall,
                color = FeatureMuted
            )
        }
        FeatureIcon(FeatureMark.Down, Modifier.size(17.dp))
    }
}

@Composable
private fun LeagueChip(label: String, selected: Boolean, onSelect: () -> Unit) {
    val shape = RoundedCornerShape(100.dp)
    Text(
        label,
        Modifier
            .clip(shape)
            .background(if (selected) FeaturePale else Color.White)
            .border(1.dp, if (selected) Color(0xFFB7D7FC) else FeatureBorder, shape)
            .selectable(selected, role = Role.Tab, onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        color = if (selected) FeatureBlue else FeatureMuted,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1
    )
}

@Composable
private fun LeaguePicker(
    leagues: List<LeagueInfo>,
    selectedId: Int,
    onBack: () -> Unit,
    onSelect: (LeagueInfo) -> Unit,
    modifier: Modifier
) {
    Column(modifier.fillMaxSize()) {
        FeatureBackHeader("Choose a league", onBack, Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            items(leagues, key = { it.id }) { item ->
                val selected = item.id == selectedId
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(17.dp))
                        .background(if (selected) FeaturePale else Color.White)
                        .selectable(selected, role = Role.RadioButton) { onSelect(item) }
                        .padding(13.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(40.dp).background(if (selected) Color.White else FeaturePale, RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                        FootballBadge(item.name, item.logo, Modifier.size(33.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(item.name, color = FeatureInk, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(item.country, color = FeatureMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    if (selected) {
                        Text("Selected", color = FeatureBlue, style = MaterialTheme.typography.labelSmall)
                    } else {
                        FeatureIcon(FeatureMark.Forward, Modifier.size(17.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun LeagueFixtureCard(item: FixtureItem, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        color = Color.White,
        shape = RoundedCornerShape(17.dp)
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    matchDate(item, "EEE, d MMM · HH:mm"),
                    color = FeatureMuted,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium
                )
                Text(matchStatus(item), color = FeatureBlue, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            FixtureTeamRow(item.homeName, item.homeLogo, item.homeGoals)
            FixtureTeamRow(item.awayName, item.awayLogo, item.awayGoals)
        }
    }
}

@Composable
private fun FixtureTeamRow(name: String, crest: String, goals: Int?) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FootballBadge(name, crest, Modifier.size(26.dp))
        Text(name, Modifier.weight(1f), color = FeatureInk, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(goals?.toString() ?: "–", color = FeatureInk, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TableHeader() {
    Row(
        Modifier.fillMaxWidth().background(FeaturePale).padding(horizontal = 9.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TableNumber("#", width = 24)
        Text("Club", Modifier.weight(1f), color = FeatureInk, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        listOf("P", "W", "D", "L", "GD", "Pts").forEach { label ->
            TableNumber(label, width = if (label == "Pts") 38 else 27, emphasized = label == "Pts")
        }
    }
}

@Composable
private fun TableRow(row: StandingRow) {
    val difference = row.goalsFor - row.goalsAgainst
    Row(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        TableNumber(row.rank.toString(), width = 24, emphasized = row.rank <= 4)
        Text(
            row.teamName,
            Modifier.weight(1f).padding(end = 4.dp),
            color = FeatureInk,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        listOf(row.played, row.win, row.draw, row.lose).forEach { value -> TableNumber(value.toString(), width = 27) }
        TableNumber(if (difference > 0) "+$difference" else difference.toString(), width = 27)
        TableNumber(row.points.toString(), width = 38, emphasized = true)
    }
}

@Composable
private fun TableNumber(label: String, width: Int, emphasized: Boolean = false) {
    Text(
        label,
        Modifier.width(width.dp),
        color = if (emphasized) FeatureBlue else FeatureMuted,
        style = MaterialTheme.typography.labelMedium,
        textAlign = TextAlign.Center,
        fontWeight = if (emphasized) FontWeight.ExtraBold else FontWeight.Medium
    )
}

@Composable
private fun ScorerCard(row: TopScorer) {
    Row(
        Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(17.dp)).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(34.dp).background(FeaturePale, CircleShape), contentAlignment = Alignment.Center) {
            Text(row.rank.toString(), color = FeatureBlue, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f)) {
            Text(row.playerName, color = FeatureInk, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(row.teamName, color = FeatureMuted, style = MaterialTheme.typography.bodySmall)
        }
        ScorerMetric(row.goals, "Goals")
        ScorerMetric(row.assists, "Assists")
    }
}

@Composable
private fun ScorerMetric(value: Int, label: String) {
    Column(Modifier.width(42.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), color = FeatureBlue, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, color = FeatureMuted, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun FixtureDetailScreen(
    fixture: FixtureItem,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
        FeatureBackHeader("Match details", onBack)
        Spacer(Modifier.height(15.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xFFD8EAFF), FeaturePale)), RoundedCornerShape(25.dp))
                .padding(horizontal = 15.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(fixture.leagueName, color = FeatureBlue, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(21.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    DetailTeam(fixture.homeName, fixture.homeLogo, "Home")
                }
                Column(Modifier.width(106.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val kickoff = matchDate(fixture, "HH:mm")
                    val score = if (fixture.homeGoals == null && fixture.awayGoals == null) kickoff
                        else "${fixture.homeGoals ?: "–"} : ${fixture.awayGoals ?: "–"}"
                    Text(score, color = FeatureInk, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(4.dp))
                    Text(matchStatus(fixture), textAlign = TextAlign.Center, color = FeatureBlue, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    DetailTeam(fixture.awayName, fixture.awayLogo, "Away")
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Match information", color = FeatureInk, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(19.dp)).padding(horizontal = 14.dp)) {
            DetailFact("Kickoff", matchDate(fixture, "EEEE, d MMM yyyy · HH:mm"))
            HorizontalDivider(color = FeatureBorder)
            DetailFact("Competition", fixture.leagueName)
            val venue = fixture.venue
            if (!venue.isNullOrBlank()) {
                HorizontalDivider(color = FeatureBorder)
                DetailFact("Venue", venue)
            }
        }
    }
}

@Composable
internal fun FeatureBackHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, Modifier.semantics { contentDescription = "Back" }) {
            FeatureIcon(FeatureMark.Back)
        }
        Text(title, color = FeatureInk, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DetailTeam(name: String, crest: String, side: String) {
    FootballBadge(name, crest, Modifier.size(45.dp))
    Spacer(Modifier.height(7.dp))
    Text(name, textAlign = TextAlign.Center, color = FeatureInk, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    Text(side, color = FeatureMuted, style = MaterialTheme.typography.labelSmall)
}

@Composable
private fun DetailFact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        Text(label, color = FeatureMuted, style = MaterialTheme.typography.bodyMedium)
        Text(value, Modifier.weight(1f), textAlign = TextAlign.End, color = FeatureInk, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

private fun matchDate(item: FixtureItem, pattern: String): String {
    if (item.timestamp > 0) {
        return SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(item.timestamp * 1000))
    }
    return item.date.takeIf { it.isNotBlank() }?.take(10) ?: "TBD"
}

private fun matchStatus(item: FixtureItem): String = when (item.statusShort) {
    "NS" -> "Scheduled"
    "1H", "2H", "ET", "P", "LIVE" -> item.elapsed?.let { "Live · $it′" } ?: "Live"
    "HT" -> "Half-time"
    "FT" -> "Full-time"
    "AET" -> "After extra time"
    "PEN" -> "After penalties"
    "PST" -> "Postponed"
    "CANC" -> "Cancelled"
    else -> item.statusLong.ifBlank { item.statusShort.ifBlank { "TBD" } }
}
