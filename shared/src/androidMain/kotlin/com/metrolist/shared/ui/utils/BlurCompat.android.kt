package com.metrolist.shared.ui.utils

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.blur.BlurStop
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal actual val renderEffectBlurSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
actual fun Modifier.queueVerticalBlur(
    blurHeight: Dp,
    maxRadius: Dp,
    enabled: Boolean,
): Modifier {
    if (!enabled) return this

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        return queueVerticalBlurTiramisu(blurHeight, maxRadius)
    }

    return this.blur {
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
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun Modifier.queueVerticalBlurTiramisu(
    blurHeight: Dp,
    maxRadius: Dp,
): Modifier {
    val density = LocalDensity.current
    val shaderH = remember { runCatching { RuntimeShader(PROGRESSIVE_BLUR_H_SKSL) }.getOrNull() }
    val shaderV = remember { runCatching { RuntimeShader(PROGRESSIVE_BLUR_V_SKSL) }.getOrNull() }

    if (shaderH == null || shaderV == null) {
        return this
    }

    return this.graphicsLayer {
        val w = size.width
        val h = size.height
        if (w > 0f && h > 0f) {
            val maxRadiusPx = with(density) { maxRadius.toPx() }
            val blurHeightPx = with(density) { blurHeight.toPx() }
            val startY = (h - blurHeightPx).coerceAtLeast(0f)
            val endY = h - with(density) { 6.dp.toPx() }

            shaderH.setFloatUniform("blurRadius", maxRadiusPx)
            shaderH.setFloatUniform("crop", 0f, 0f, w, h)
            shaderH.setFloatUniform("startY", startY)
            shaderH.setFloatUniform("endY", endY)

            val effectH = RenderEffect.createRuntimeShaderEffect(shaderH, "content")

            shaderV.setFloatUniform("blurRadius", maxRadiusPx)
            shaderV.setFloatUniform("crop", 0f, 0f, w, h)
            shaderV.setFloatUniform("startY", startY)
            shaderV.setFloatUniform("endY", endY)

            val effectV = RenderEffect.createRuntimeShaderEffect(shaderV, "content")
            val chained = RenderEffect.createChainEffect(effectV, effectH)

            renderEffect = chained.asComposeRenderEffect()
        }
    }
}
