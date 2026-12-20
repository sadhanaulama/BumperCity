package com.ntrwxqzk.bumperboatlagoon.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

internal val FeatureInk = Color(0xFF112A4D)
internal val FeatureBlue = Color(0xFF1765C1)
internal val FeaturePale = Color(0xFFE9F4FF)
internal val FeatureBorder = Color(0xFFDCE9F6)
internal val FeatureMuted = Color(0xFF4D6885)

internal enum class FeatureMark {
    Back, Forward, Down, Pitch, Trophy
}

@Composable
internal fun FeatureIcon(
    icon: FeatureMark,
    modifier: Modifier = Modifier,
    tint: Color = FeatureBlue
) {
    Canvas(modifier.size(24.dp)) {
        val scale = size.minDimension / 24f
        val thickness = 1.65f * scale
        fun p(x: Number, y: Number) = Offset(x.toFloat() * scale, y.toFloat() * scale)
        fun line(x1: Number, y1: Number, x2: Number, y2: Number) {
            drawLine(tint, p(x1, y1), p(x2, y2), thickness, StrokeCap.Round)
        }
        fun outline(points: List<Pair<Int, Int>>, close: Boolean = false) {
            val shape = Path()
            val (firstX, firstY) = points.first()
            shape.moveTo(firstX * scale, firstY * scale)
            points.drop(1).forEach { (x, y) -> shape.lineTo(x * scale, y * scale) }
            if (close) shape.close()
            drawPath(shape, tint, style = Stroke(thickness, cap = StrokeCap.Round))
        }
        val stroke = Stroke(thickness)
        when (icon) {
            FeatureMark.Back -> {
                line(20, 12, 4, 12)
                line(4, 12, 10, 6)
                line(4, 12, 10, 18)
            }
            FeatureMark.Forward -> {
                line(9, 6, 15, 12)
                line(15, 12, 9, 18)
            }
            FeatureMark.Down -> {
                line(6, 9, 12, 15)
                line(12, 15, 18, 9)
            }
            FeatureMark.Pitch -> {
                drawRect(tint, p(2, 5), Size(20 * scale, 14 * scale), style = stroke)
                drawCircle(tint, 3 * scale, p(12, 12), style = stroke)
                line(12, 5, 12, 19)
            }
            FeatureMark.Trophy -> {
                outline(listOf(7 to 4, 17 to 4, 17 to 10, 15 to 14, 12 to 15, 9 to 14, 7 to 10), close = true)
                outline(listOf(7 to 6, 3 to 6, 3 to 10, 5 to 12, 8 to 12))
                outline(listOf(17 to 6, 21 to 6, 21 to 10, 19 to 12, 16 to 12))
                line(12, 15, 12, 20)
                line(8, 20, 16, 20)
            }
        }
    }
}

@Composable
internal fun FeatureStatus(
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    onRetry: (() -> Unit)? = null
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Color.White, RoundedCornerShape(22.dp))
            .padding(horizontal = 24.dp, vertical = 29.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = FeatureBlue, strokeWidth = 2.dp)
        } else {
            Box(Modifier.size(42.dp).background(FeaturePale, CircleShape), contentAlignment = Alignment.Center) {
                FeatureIcon(FeatureMark.Pitch, Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(13.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = FeatureInk,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = detail,
            style = MaterialTheme.typography.bodyMedium,
            color = FeatureMuted,
            textAlign = TextAlign.Center
        )
        if (onRetry != null) {
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onRetry) { Text("Try again") }
        }
    }
}
