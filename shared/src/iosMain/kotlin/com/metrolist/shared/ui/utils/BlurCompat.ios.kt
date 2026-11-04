package com.metrolist.shared.ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.blur.BlurStop
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal actual val renderEffectBlurSupported: Boolean = true

@Composable
actual fun Modifier.queueVerticalBlur(
    blurHeight: Dp,
    maxRadius: Dp,
    enabled: Boolean,
): Modifier =
    if (enabled) {
        this.blur {
            val h = size.height
            if (h > 0.dp) {
                val startFraction = (1f - (blurHeight.value / h.value)).coerceIn(0.5f, 0.95f)
                val midFraction = (startFraction + 1f) / 2f
                blurRadiusSpec =
                    BlurRadiusSpec.verticalGradient(
                        stops =
                            listOf(
                                BlurStop(fraction = startFraction, radius = 0.dp),
                                BlurStop(fraction = (startFraction + midFraction) / 2f, radius = maxRadius * 0.35f),
                                BlurStop(fraction = midFraction, radius = maxRadius * 0.65f),
                                BlurStop(fraction = 1.00f, radius = maxRadius),
                            ),
                    )
                edgeTreatment = BlurredEdgeTreatment.Unbounded
            }
        }
    } else {
        this
    }
