package com.metrolist.shared.ui.components

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.metrolist.shared.ui.design.expressive.theme.ExpressiveMiniPlayerShape

@Composable
fun PlayerSheetSurface(
    modifier: Modifier = Modifier,
    color: Color,
    cornerRadius: Dp,
    elevation: Dp,
    border: BorderStroke? = null,
    expressive: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape =
        remember(cornerRadius, expressive) {
            if (expressive) ExpressiveMiniPlayerShape(cornerRadius) else RoundedCornerShape(cornerRadius)
        }
    if (onClick == null) {
        Surface(
            modifier = modifier,
            shape = shape,
            color = color,
            shadowElevation = elevation,
            border = border,
            content = content,
        )
    } else {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = color,
            shadowElevation = elevation,
            border = border,
            content = content,
        )
    }
}

// Compensate for the sheet's travel so the mini player moves only half its own height.
internal fun playerMiniPlayerTranslation(
    progress: Float,
    sheetTravel: Float,
    miniPlayerHeight: Float,
): Float = progress.coerceIn(0f, 1f) * (sheetTravel - miniPlayerHeight / 2f)

internal class PlayerSheetMotion(
    scheme: MotionScheme,
) {
    private val effects = TargetBasedAnimation(scheme.fastEffectsSpec(), Float.VectorConverter, 0f, 1f)

    // Sample the effects spring so a drag or reversal follows the same motion as a tap.
    private fun alpha(phase: Float): Float =
        effects.getValueFromNanos((phase.coerceIn(0f, 1f) * effects.durationNanos).toLong()).coerceIn(0f, 1f)

    fun expandedAlpha(progress: Float): Float = alpha(progress * 5f)

    fun collapsedAlpha(progress: Float): Float = 1f - alpha((progress - 0.15f) * 5f)
}
