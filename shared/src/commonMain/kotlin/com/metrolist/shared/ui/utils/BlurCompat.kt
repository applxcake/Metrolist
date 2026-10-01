package com.metrolist.shared.ui.utils

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer

/** Whether the platform can apply a render-effect blur (Android needs API 31). */
internal expect val renderEffectBlurSupported: Boolean

fun supportsNativeBlur(
    reduceVisualEffects: Boolean = false,
    allowReducedQuality: Boolean = false,
): Boolean = (!reduceVisualEffects || allowReducedQuality) && renderEffectBlurSupported

fun Modifier.nativeBlurCompat(
    radiusPx: Float,
    offscreen: Boolean = false,
    enabled: Boolean = true,
): Modifier =
    if (enabled && supportsNativeBlur() && radiusPx > 0f) {
        graphicsLayer {
            renderEffect = BlurEffect(radiusPx, radiusPx, TileMode.Clamp)
            if (offscreen) {
                compositingStrategy = CompositingStrategy.Offscreen
            }
        }
    } else {
        this
    }

fun Modifier.offscreenCompat(): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
