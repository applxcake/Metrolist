package com.metrolist.shared.ui.components.lyrics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.WavyCircularProgressIndicator
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
internal fun IntervalIndicator(
    gapStartMs: Long,
    gapEndMs: Long,
    currentPositionMs: () -> Long,
    visible: Boolean,
    animateClose: Boolean = true,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val animAlpha = remember { Animatable(0f) }
    var open by remember { mutableStateOf(visible) }

    LaunchedEffect(visible, animateClose) {
        if (visible) {
            open = true
            animAlpha.animateTo(1f, tween(200))
        } else if (animateClose) {
            animAlpha.animateTo(0f, tween(300))
            delay(550L.milliseconds)
            open = false
        } else {
            animAlpha.snapTo(0f)
            open = false
        }
    }

    val targetHeightDp = 72.dp
    val rowFactor = if (open) 1f else 0f

    val progress =
        if (gapEndMs > gapStartMs) {
            ((currentPositionMs() - gapStartMs).toFloat() / (gapEndMs - gapStartMs).toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 100, easing = LinearEasing),
        label = "intervalProgress",
    )

    Box(
        modifier =
            modifier
                .height(targetHeightDp * rowFactor)
                .padding(bottom = 16.dp * rowFactor)
                .graphicsLayer {
                    this.alpha = animAlpha.value
                    this.clip = true
                },
        contentAlignment = Alignment.Center,
    ) {
        WavyCircularProgressIndicator(
            progress = { animatedProgress },
            modifier =
                Modifier
                    .size(36.dp)
                    .graphicsLayer {
                        this.alpha = animAlpha.value
                        val scale = 0.6f + 0.4f * animAlpha.value
                        scaleX = scale
                        scaleY = scale
                    },
            color = color,
            trackColor = color.copy(alpha = 0.4f),
        )
    }
}
