package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.metrolist.shared.ui.components.lyrics.words.FixedMotionDurationScale
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.LocalContentObscured
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val motionEnabled = animated && lifecycleState == Lifecycle.State.RESUMED && !LocalContentObscured.current
    val bar1 = remember { Animatable(0.45f) }
    val bar2 = remember { Animatable(1f) }
    val bar3 = remember { Animatable(0.7f) }
    // A zero system duration scale (iOS Reduce Motion) would end the infinite loop at its target and freeze the bars.
    LaunchedEffect(motionEnabled) {
        if (!motionEnabled) return@LaunchedEffect
        withContext(FixedMotionDurationScale) {
            launch { bar1.animateTo(1f, infiniteRepeatable(tween(400), RepeatMode.Reverse)) }
            launch { bar2.animateTo(0.3f, infiniteRepeatable(tween(500, easing = FastOutSlowInEasing), RepeatMode.Reverse)) }
            launch { bar3.animateTo(1f, infiniteRepeatable(tween(350, easing = LinearEasing), RepeatMode.Reverse)) }
        }
    }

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

        val h1 = bar1.value * totalH
        val h2 = bar2.value * totalH
        val h3 = bar3.value * totalH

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
