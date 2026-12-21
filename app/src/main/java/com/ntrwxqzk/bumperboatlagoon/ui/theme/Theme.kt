package com.ntrwxqzk.bumperboatlagoon.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BumperColors = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = Sky,
    onPrimaryContainer = Ink,
    secondary = Muted,
    secondaryContainer = Sky,
    onSecondaryContainer = Ink,
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color.White,
    onSurface = Ink,
    surfaceVariant = Sky,
    onSurfaceVariant = Muted,
    outline = Color(0xFF7188A3),
    outlineVariant = Line,
    surfaceTint = Color.White
)

@Composable
fun BumperCityTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = BumperColors, typography = Typography, content = content)
}
