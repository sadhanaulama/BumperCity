package com.ntrwxqzk.bumperboatlagoon

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.os.LocaleList
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ntrwxqzk.bumperboatlagoon.data.FixtureItem
import com.ntrwxqzk.bumperboatlagoon.data.StartService
import com.ntrwxqzk.bumperboatlagoon.ui.AppIcon
import com.ntrwxqzk.bumperboatlagoon.ui.CompetitionScreen
import com.ntrwxqzk.bumperboatlagoon.ui.FixtureDetailScreen
import com.ntrwxqzk.bumperboatlagoon.ui.MatchPicksScreen
import com.ntrwxqzk.bumperboatlagoon.ui.ProfileScreen
import com.ntrwxqzk.bumperboatlagoon.ui.ScoreFeed
import com.ntrwxqzk.bumperboatlagoon.ui.ScoresScreen
import com.ntrwxqzk.bumperboatlagoon.ui.hideSystemBars
import com.ntrwxqzk.bumperboatlagoon.ui.useWhiteSystemBars
import com.ntrwxqzk.bumperboatlagoon.ui.theme.Blue
import com.ntrwxqzk.bumperboatlagoon.ui.theme.BumperCityTheme
import com.ntrwxqzk.bumperboatlagoon.ui.theme.Ink
import com.ntrwxqzk.bumperboatlagoon.ui.theme.Line
import com.ntrwxqzk.bumperboatlagoon.ui.theme.Muted
import com.ntrwxqzk.bumperboatlagoon.ui.theme.Sky
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val english = Configuration().apply { setLocales(LocaleList(Locale.US)) }
        super.attachBaseContext(newBase.createConfigurationContext(english))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useWhiteSystemBars()
        window.hideSystemBars()
        val service = StartService(applicationContext)
        setContent {
            BumperCityTheme {
                Box(
                    Modifier.fillMaxSize().background(Color.White)
                        .windowInsetsPadding(WindowInsets.displayCutout),
                ) {
                    StartScreen(
                        load = service::resolve,
                        onOpenPolicy = ::openPolicy,
                        onOpenPage = ::openPage,
                    )
                }
            }
        }
    }

    private fun openPolicy() {
        startActivity(Intent(this, PolicyActivity::class.java))
    }

    private fun openPage(address: String) {
        startActivity(ReadingActivity.createIntent(this, address))
        finish()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window.hideSystemBars()
    }
}

private enum class Destination(val title: String) {
    Scores("Scores"), Competitions("Leagues"), Picks("Match Picks"), Profile("Profile")
}

@Composable
internal fun BumperCityApp(onOpenPolicy: () -> Unit) {
    var destination by rememberSaveable { mutableStateOf(Destination.Scores) }
    var fixture by remember { mutableStateOf<FixtureItem?>(null) }
    val saveableState = rememberSaveableStateHolder()
    val scoreFeed = remember { ScoreFeed() }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    BackHandler {
        when {
            landscape -> Unit
            fixture != null -> fixture = null
            else -> destination = Destination.Scores
        }
    }

    if (landscape) {
        Scaffold { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                AppIcon(size = 52.dp)
                Text(
                    "Rotate your device",
                    modifier = Modifier.padding(top = 16.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text("Bumper City uses portrait orientation.", textAlign = TextAlign.Center, color = Muted)
            }
        }
        return
    }

    Scaffold(
        bottomBar = {
            Column {
                HorizontalDivider(color = Line)
                NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                    val itemColors = NavigationBarItemDefaults.colors(
                        indicatorColor = Sky,
                        selectedIconColor = Blue,
                        selectedTextColor = Ink,
                        unselectedIconColor = Muted,
                        unselectedTextColor = Muted,
                    )
                    Destination.entries.forEach { item ->
                        NavigationBarItem(
                            selected = item == destination,
                            onClick = {
                                fixture = null
                                destination = item
                            },
                            icon = { DestinationGlyph(item, if (item == destination) Blue else Muted) },
                            label = { MenuLabel(item.title, selected = item == destination) },
                            colors = itemColors,
                        )
                    }
                    NavigationBarItem(
                        selected = false,
                        onClick = onOpenPolicy,
                        icon = { Icon(painterResource(R.drawable.ic_privacy_shield), contentDescription = null) },
                        label = { MenuLabel("Privacy") },
                        colors = itemColors,
                    )
                }
            }
        },
    ) { padding ->
        val page = Modifier.fillMaxSize().padding(padding)
        Box(page) {
            val selectedFixture = fixture
            if (selectedFixture != null) {
                FixtureDetailScreen(fixture = selectedFixture, onBack = { fixture = null }, modifier = Modifier.fillMaxSize())
            } else {
                saveableState.SaveableStateProvider(destination.name) {
                    when (destination) {
                        Destination.Scores -> ScoresScreen(feed = scoreFeed, onOpenFixture = { fixture = it })
                        Destination.Competitions -> CompetitionScreen(onOpenFixture = { fixture = it })
                        Destination.Picks -> MatchPicksScreen()
                        Destination.Profile -> ProfileScreen(onOpenPolicy)
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuLabel(title: String, selected: Boolean = false) {
    Text(
        text = title,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.sp,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun DestinationGlyph(destination: Destination, color: Color) {
    Canvas(Modifier.size(24.dp)) {
        val unit = size.width / 24f
        val line = Stroke(width = 1.8f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun point(x: Float, y: Float) = Offset(x * unit, y * unit)
        when (destination) {
            Destination.Scores -> {
                drawRoundRect(color, point(3f, 4f), Size(18f * unit, 16f * unit), CornerRadius(3f * unit), style = line)
                drawLine(color, point(12f, 4.5f), point(12f, 19.5f), line.width, StrokeCap.Round)
                drawCircle(color, 2.4f * unit, point(12f, 12f), style = line)
            }
            Destination.Competitions -> {
                val cup = Path().apply {
                    moveTo(7f * unit, 4f * unit)
                    lineTo(17f * unit, 4f * unit)
                    lineTo(17f * unit, 10f * unit)
                    quadraticTo(17f * unit, 15f * unit, 12f * unit, 15f * unit)
                    quadraticTo(7f * unit, 15f * unit, 7f * unit, 10f * unit)
                    close()
                }
                drawPath(cup, color, style = line)
                drawLine(color, point(12f, 15f), point(12f, 20f), line.width, StrokeCap.Round)
                drawLine(color, point(8f, 20f), point(16f, 20f), line.width, StrokeCap.Round)
                val handles = Path().apply {
                    moveTo(7f * unit, 6f * unit)
                    lineTo(3f * unit, 6f * unit)
                    quadraticTo(3f * unit, 12f * unit, 7.5f * unit, 12f * unit)
                    moveTo(17f * unit, 6f * unit)
                    lineTo(21f * unit, 6f * unit)
                    quadraticTo(21f * unit, 12f * unit, 16.5f * unit, 12f * unit)
                }
                drawPath(handles, color, style = line)
            }
            Destination.Picks -> {
                drawArc(color, 2f, 321f, false, point(3.2f, 4.1f), Size(16.7f * unit, 16.7f * unit), style = line)
                drawArc(color, 2f, 319f, false, point(7.5f, 8.4f), Size(8.1f * unit, 8.1f * unit), style = line)
                drawLine(color, point(11.6f, 12.5f), point(21f, 3f), line.width, StrokeCap.Round)
                drawLine(color, point(16.5f, 3f), point(21f, 3f), line.width, StrokeCap.Round)
                drawLine(color, point(21f, 3f), point(21f, 7.5f), line.width, StrokeCap.Round)
            }
            Destination.Profile -> {
                drawCircle(color, 3.8f * unit, point(12f, 7f), style = line)
                drawArc(color, 180f, 180f, false, point(4f, 14f), Size(16f * unit, 12f * unit), style = line)
            }
        }
    }
}
