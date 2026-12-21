package com.ntrwxqzk.bumperboatlagoon

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ntrwxqzk.bumperboatlagoon.data.StartResult
import com.ntrwxqzk.bumperboatlagoon.ui.AppIcon
import com.ntrwxqzk.bumperboatlagoon.ui.FeatureStatus
import com.ntrwxqzk.bumperboatlagoon.ui.theme.Canvas

@Composable
internal fun StartScreen(
    load: suspend () -> StartResult,
    onOpenPolicy: () -> Unit,
    onOpenPage: (String) -> Unit,
) {
    var native by rememberSaveable { mutableStateOf(false) }
    var failed by rememberSaveable { mutableStateOf(false) }
    if (native) {
        BumperCityApp(onOpenPolicy)
        return
    }

    BackHandler {}
    Surface(Modifier.fillMaxSize(), color = Canvas) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            if (failed) {
                FeatureStatus(
                    title = "Unable to reach the service",
                    detail = "Check your connection and try again.",
                    onRetry = { failed = false },
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    AppIcon(size = 88.dp, contentDescription = stringResource(R.string.app_name))
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp, color = Color.Black)
                }
                LaunchedEffect(Unit) {
                    when (val result = load()) {
                        StartResult.Native -> native = true
                        StartResult.Unavailable -> failed = true
                        is StartResult.Page -> onOpenPage(result.address)
                    }
                }
            }
        }
    }
}
