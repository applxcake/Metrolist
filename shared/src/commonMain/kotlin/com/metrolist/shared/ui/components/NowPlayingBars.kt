package com.metrolist.shared.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    val heights =
        if (animated) {
            val infiniteTransition = rememberInfiniteTransition(label = "bars")
            val bar1 by infiniteTransition.animateFloat(
                0.3f,
                1f,
                infiniteRepeatable(tween(400), androidx.compose.animation.core.RepeatMode.Reverse),
                label = "b1",
            )
            val bar2 by infiniteTransition.animateFloat(
                1f,
                0.3f,
                infiniteRepeatable(tween(500, easing = FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse),
                label = "b2",
            )
            val bar3 by infiniteTransition.animateFloat(
                0.5f,
                1f,
                infiniteRepeatable(tween(350, easing = LinearEasing), androidx.compose.animation.core.RepeatMode.Reverse),
                label = "b3",
            )
            listOf(bar1, bar2, bar3)
        } else {
            listOf(0.45f, 1f, 0.7f)
        }

    Row(
        modifier
            .size(20.dp)
            .semantics { playbackStateDescription?.let { contentDescription = it } },
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        heights.forEach { h ->
            Box(
                modifier =
                    Modifier
                        .width(4.dp)
                        .fillMaxHeight(h)
                        .background(color, RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)),
            )
        }
    }
}
