package com.metrolist.shared.ui.components.images

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.clearAndSetSemantics

@Composable
internal fun ImageLoadingPlaceholder(
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    if (!animated) {
        Box(modifier = modifier.clearAndSetSemantics { }.background(base))
        return
    }
    val transition = rememberInfiniteTransition(label = "artworkShimmer")
    val progress =
        transition.animateFloat(
            initialValue = -1f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(tween(1_100), RepeatMode.Restart),
            label = "artworkShimmerProgress",
        )
    val highlight = MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier =
            modifier
                .clearAndSetSemantics { }
                .drawBehind {
                    val p = progress.value
                    drawRect(
                        Brush.linearGradient(
                            colors = listOf(base, highlight, base),
                            start = Offset(p * 360f, 0f),
                            end = Offset(p * 360f + 240f, 240f),
                        ),
                    )
                },
    )
}
