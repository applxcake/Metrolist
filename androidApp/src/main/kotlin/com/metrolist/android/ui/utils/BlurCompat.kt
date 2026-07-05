package com.metrolist.android.ui.utils

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer

internal fun supportsNativeBlur(reduceVisualEffects: Boolean = false): Boolean =
    !reduceVisualEffects && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

internal fun Modifier.nativeBlurCompat(
    radiusPx: Float,
    offscreen: Boolean = false,
    enabled: Boolean = true,
): Modifier =
    if (enabled && supportsNativeBlur() && radiusPx > 0f) {
        graphicsLayer {
            renderEffect = RenderEffect
                .createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
            if (offscreen) {
                compositingStrategy = CompositingStrategy.Offscreen
            }
        }
    } else {
        this
    }

internal fun Modifier.offscreenCompat(): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
