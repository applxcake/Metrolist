package com.metrolist.shared.ui.components.lyrics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.WavyCircularProgressIndicator

@Composable
internal fun IntervalIndicator(
    gapStartMs: Long,
    gapEndMs: Long,
    currentPositionMs: Long,
    visible: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val targetHeightDp = 72.dp

    val progress =
        if (gapEndMs > gapStartMs) {
            ((currentPositionMs - gapStartMs).toFloat() / (gapEndMs - gapStartMs).toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 100, easing = LinearEasing),
        label = "intervalProgress",
    )

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = expandVertically(tween(200)) + fadeIn(tween(200, delayMillis = 200)),
        exit = fadeOut(tween(200)) + shrinkVertically(tween(200, delayMillis = 200)),
    ) {
        Box(
            modifier =
                Modifier
                    .height(targetHeightDp)
                    .padding(top = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            WavyCircularProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.size(36.dp),
                color = color,
                trackColor = color.copy(alpha = 0.2f),
            )
        }
    }
}
