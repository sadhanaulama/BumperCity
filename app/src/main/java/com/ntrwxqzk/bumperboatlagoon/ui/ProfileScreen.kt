package com.ntrwxqzk.bumperboatlagoon.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ntrwxqzk.bumperboatlagoon.R
import com.ntrwxqzk.bumperboatlagoon.data.MatchPicks
import com.ntrwxqzk.bumperboatlagoon.ui.theme.Ink
import com.ntrwxqzk.bumperboatlagoon.ui.theme.Sky

@Composable
internal fun ProfileScreen(onOpenPolicy: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val picks = remember(context) { MatchPicks(context).all() }
    val points = picks.sumOf { it.points ?: 0 }
    val savedLabel = if (picks.size == 1) "1 saved pick" else "${picks.size} saved picks"
    val pointsLabel = if (points == 1) "1\u00A0point" else "$points\u00A0points"

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Profile", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))) {
            Image(
                painterResource(R.drawable.stadium_hero),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
            )
            Row(
                Modifier.fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(Ink, Ink.copy(alpha = 0.62f))))
                    .padding(horizontal = 18.dp, vertical = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AppIcon(size = 52.dp)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Text("$savedLabel  ·  $pointsLabel", style = MaterialTheme.typography.bodyMedium, color = Sky)
                }
            }
        }
        Button(
            onClick = onOpenPolicy,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp),
        ) {
            Icon(painterResource(R.drawable.ic_privacy_shield), contentDescription = null, modifier = Modifier.size(30.dp))
            Text(
                "Privacy Policy",
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            FeatureIcon(FeatureMark.Forward, tint = Color.White)
        }
    }
}
