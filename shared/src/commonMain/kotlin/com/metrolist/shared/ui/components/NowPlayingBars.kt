package com.metrolist.shared.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.icons.MetrolistIcons

@Composable
fun NowPlayingBars(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    playbackStateDescription: String? = null,
) {
    if (!isPlaying) {
        Icon(
            MetrolistIcons.Default.Pause,
            contentDescription = playbackStateDescription,
            tint = color,
            modifier = modifier.size(20.dp),
        )
        return
    }
    val infiniteTransition = if (animated) rememberInfiniteTransition(label = "bars") else null
    val bar1 =
        infiniteTransition?.animateFloat(
            0.3f,
            1f,
            infiniteRepeatable(tween(400), androidx.compose.animation.core.RepeatMode.Reverse),
            label = "b1",
        )
    val bar2 =
        infiniteTransition?.animateFloat(
            1f,
            0.3f,
            infiniteRepeatable(tween(500, easing = FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse),
            label = "b2",
        )
    val bar3 =
        infiniteTransition?.animateFloat(
            0.5f,
            1f,
            infiniteRepeatable(tween(350, easing = LinearEasing), androidx.compose.animation.core.RepeatMode.Reverse),
            label = "b3",
        )

    Canvas(
        modifier =
            modifier
                .size(20.dp)
                .semantics { playbackStateDescription?.let { contentDescription = it } },
    ) {
        val totalW = size.width
        val totalH = size.height
        val barW = totalW * 0.2f
        val gap = (totalW - barW * 3f) / 4f
        val radius = CornerRadius(barW / 2f, barW / 2f)

        val h1 = (bar1?.value ?: 0.45f) * totalH
        val h2 = (bar2?.value ?: 1f) * totalH
        val h3 = (bar3?.value ?: 0.7f) * totalH

        drawRoundRect(
            color = color,
            topLeft = Offset(gap, totalH - h1),
            size = Size(barW, h1),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(gap * 2f + barW, totalH - h2),
            size = Size(barW, h2),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(gap * 3f + barW * 2f, totalH - h3),
            size = Size(barW, h3),
            cornerRadius = radius,
        )
    }
}
