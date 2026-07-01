package com.metrolist.android.ui.utils

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer

internal fun supportsNativeBlur(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

internal fun Modifier.nativeBlurCompat(
    radiusPx: Float,
    offscreen: Boolean = false,
): Modifier =
    if (supportsNativeBlur() && radiusPx > 0f) {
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
