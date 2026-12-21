package com.ntrwxqzk.bumperboatlagoon.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.Dp
import androidx.core.graphics.drawable.toBitmap
import com.ntrwxqzk.bumperboatlagoon.R

@Composable
internal fun AppIcon(size: Dp, contentDescription: String? = null) {
    val resources = LocalResources.current
    val configuration = LocalConfiguration.current
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    val icon = remember(resources, configuration, pixels) {
        // Ask Android to resolve the launcher resource, including its adaptive layers.
        resources.getDrawable(R.mipmap.ic_launcher, null)
            .toBitmap(width = pixels, height = pixels)
            .asImageBitmap()
    }

    Image(bitmap = icon, contentDescription = contentDescription, modifier = Modifier.size(size))
}
