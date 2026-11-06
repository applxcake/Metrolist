package com.metrolist.shared.ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal expect val renderEffectBlurSupported: Boolean

fun supportsNativeBlur(): Boolean = renderEffectBlurSupported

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

internal const val PROGRESSIVE_BLUR_H_SKSL = """
uniform shader content;
uniform float blurRadius;
uniform float4 crop;
uniform float startY;
uniform float endY;

float getIntensity(float y) {
    float fraction = clamp((y - startY) / max(endY - startY, 1.0), 0.0, 1.0);
    return fraction * fraction * (3.0 - 2.0 * fraction);
}

float4 blurH(float2 coord, float radius) {
    if (radius <= 0.001) {
        return content.eval(coord);
    }

    float4 result = content.eval(coord);
    float stepDist = radius / 10.0;

    for (float k = 1.0; k <= 10.0; k += 1.0) {
        float weight = exp(-k * k * 0.03462604);
        float2 offset = float2(k * stepDist, 0.0);
        float2 coord1 = clamp(coord - offset, crop.xy, crop.zw);
        float2 coord2 = clamp(coord + offset, crop.xy, crop.zw);
        result += (content.eval(coord1) + content.eval(coord2)) * weight;
    }

    return result / 9.47198;
}

half4 main(float2 coord) {
    float radius = blurRadius * getIntensity(coord.y);
    return half4(blurH(coord, radius));
}
"""

internal const val PROGRESSIVE_BLUR_V_SKSL = """
uniform shader content;
uniform float blurRadius;
uniform float4 crop;
uniform float startY;
uniform float endY;

float getIntensity(float y) {
    float fraction = clamp((y - startY) / max(endY - startY, 1.0), 0.0, 1.0);
    return fraction * fraction * (3.0 - 2.0 * fraction);
}

float4 blurV(float2 coord, float radius) {
    if (radius <= 0.001) {
        return content.eval(coord);
    }

    float4 result = content.eval(coord);
    float stepDist = radius / 10.0;

    for (float k = 1.0; k <= 10.0; k += 1.0) {
        float weight = exp(-k * k * 0.03462604);
        float2 offset = float2(0.0, k * stepDist);
        float2 coord1 = clamp(coord - offset, crop.xy, crop.zw);
        float2 coord2 = clamp(coord + offset, crop.xy, crop.zw);
        result += (content.eval(coord1) + content.eval(coord2)) * weight;
    }

    return result / 9.47198;
}

half4 main(float2 coord) {
    float radius = blurRadius * getIntensity(coord.y);
    return half4(blurV(coord, radius));
}
"""

internal const val PROGRESSIVE_BLUR_HORIZONTAL_H_SKSL = """
uniform shader content;
uniform float blurRadius;
uniform float4 crop;
uniform float leftStartX;
uniform float leftEndX;
uniform float rightStartX;
uniform float rightEndX;

float getIntensity(float2 coord) {
    float h = max(crop.w - crop.y, 1.0);
    float dy = 2.0 * ((coord.y - crop.y) / h - 0.5);
    float curve = h * 0.11 * max(0.0, 1.0 - dy * dy);

    float left = 0.0;
    float curLeftEndX = leftEndX + curve;
    if (curLeftEndX > leftStartX) {
        float f = clamp((curLeftEndX - coord.x) / max(curLeftEndX - leftStartX, 1.0), 0.0, 1.0);
        left = f * f * (3.0 - 2.0 * f);
    }
    float right = 0.0;
    float curRightStartX = rightStartX - curve;
    if (rightEndX > curRightStartX) {
        float f = clamp((coord.x - curRightStartX) / max(rightEndX - curRightStartX, 1.0), 0.0, 1.0);
        right = f * f * (3.0 - 2.0 * f);
    }
    return max(left, right);
}

float4 blurH(float2 coord, float radius) {
    if (radius <= 0.001) {
        return content.eval(coord);
    }

    float4 result = content.eval(coord);
    float stepDist = radius / 10.0;

    for (float k = 1.0; k <= 10.0; k += 1.0) {
        float weight = exp(-k * k * 0.03462604);
        float2 offset = float2(k * stepDist, 0.0);
        float2 coord1 = clamp(coord - offset, crop.xy, crop.zw);
        float2 coord2 = clamp(coord + offset, crop.xy, crop.zw);
        result += (content.eval(coord1) + content.eval(coord2)) * weight;
    }

    return result / 9.47198;
}

half4 main(float2 coord) {
    float radius = blurRadius * getIntensity(coord);
    return half4(blurH(coord, radius));
}
"""

internal const val PROGRESSIVE_BLUR_HORIZONTAL_V_SKSL = """
uniform shader content;
uniform float blurRadius;
uniform float4 crop;
uniform float leftStartX;
uniform float leftEndX;
uniform float rightStartX;
uniform float rightEndX;

float getIntensity(float2 coord) {
    float h = max(crop.w - crop.y, 1.0);
    float dy = 2.0 * ((coord.y - crop.y) / h - 0.5);
    float curve = h * 0.11 * max(0.0, 1.0 - dy * dy);

    float left = 0.0;
    float curLeftEndX = leftEndX + curve;
    if (curLeftEndX > leftStartX) {
        float f = clamp((curLeftEndX - coord.x) / max(curLeftEndX - leftStartX, 1.0), 0.0, 1.0);
        left = f * f * (3.0 - 2.0 * f);
    }
    float right = 0.0;
    float curRightStartX = rightStartX - curve;
    if (rightEndX > curRightStartX) {
        float f = clamp((coord.x - curRightStartX) / max(rightEndX - curRightStartX, 1.0), 0.0, 1.0);
        right = f * f * (3.0 - 2.0 * f);
    }
    return max(left, right);
}

float4 blurV(float2 coord, float radius) {
    if (radius <= 0.001) {
        return content.eval(coord);
    }

    float4 result = content.eval(coord);
    float stepDist = radius / 10.0;

    for (float k = 1.0; k <= 10.0; k += 1.0) {
        float weight = exp(-k * k * 0.03462604);
        float2 offset = float2(0.0, k * stepDist);
        float2 coord1 = clamp(coord - offset, crop.xy, crop.zw);
        float2 coord2 = clamp(coord + offset, crop.xy, crop.zw);
        result += (content.eval(coord1) + content.eval(coord2)) * weight;
    }

    return result / 9.47198;
}

half4 main(float2 coord) {
    float radius = blurRadius * getIntensity(coord);
    return half4(blurV(coord, radius));
}
"""

internal const val PROGRESSIVE_BLUR_VERTICAL_H_SKSL = """
uniform shader content;
uniform float blurRadius;
uniform float4 crop;
uniform float topStartY;
uniform float topEndY;
uniform float bottomStartY;
uniform float bottomEndY;

float getIntensity(float2 coord) {
    float w = max(crop.z - crop.x, 1.0);
    float dx = 2.0 * ((coord.x - crop.x) / w - 0.5);
    float curve = w * 0.11 * max(0.0, 1.0 - dx * dx);

    float top = 0.0;
    float curTopEndY = topEndY + curve;
    if (curTopEndY > topStartY) {
        float f = clamp((curTopEndY - coord.y) / max(curTopEndY - topStartY, 1.0), 0.0, 1.0);
        top = f * f * (3.0 - 2.0 * f);
    }
    float bottom = 0.0;
    float curBottomStartY = bottomStartY - curve;
    if (bottomEndY > curBottomStartY) {
        float f = clamp((coord.y - curBottomStartY) / max(bottomEndY - curBottomStartY, 1.0), 0.0, 1.0);
        bottom = f * f * (3.0 - 2.0 * f);
    }
    return max(top, bottom);
}

float4 blurH(float2 coord, float radius) {
    if (radius <= 0.001) {
        return content.eval(coord);
    }

    float4 result = content.eval(coord);
    float stepDist = radius / 10.0;

    for (float k = 1.0; k <= 10.0; k += 1.0) {
        float weight = exp(-k * k * 0.03462604);
        float2 offset = float2(k * stepDist, 0.0);
        float2 coord1 = clamp(coord - offset, crop.xy, crop.zw);
        float2 coord2 = clamp(coord + offset, crop.xy, crop.zw);
        result += (content.eval(coord1) + content.eval(coord2)) * weight;
    }

    return result / 9.47198;
}

half4 main(float2 coord) {
    float radius = blurRadius * getIntensity(coord);
    return half4(blurH(coord, radius));
}
"""

internal const val PROGRESSIVE_BLUR_VERTICAL_V_SKSL = """
uniform shader content;
uniform float blurRadius;
uniform float4 crop;
uniform float topStartY;
uniform float topEndY;
uniform float bottomStartY;
uniform float bottomEndY;

float getIntensity(float2 coord) {
    float w = max(crop.z - crop.x, 1.0);
    float dx = 2.0 * ((coord.x - crop.x) / w - 0.5);
    float curve = w * 0.11 * max(0.0, 1.0 - dx * dx);

    float top = 0.0;
    float curTopEndY = topEndY + curve;
    if (curTopEndY > topStartY) {
        float f = clamp((curTopEndY - coord.y) / max(curTopEndY - topStartY, 1.0), 0.0, 1.0);
        top = f * f * (3.0 - 2.0 * f);
    }
    float bottom = 0.0;
    float curBottomStartY = bottomStartY - curve;
    if (bottomEndY > curBottomStartY) {
        float f = clamp((coord.y - curBottomStartY) / max(bottomEndY - curBottomStartY, 1.0), 0.0, 1.0);
        bottom = f * f * (3.0 - 2.0 * f);
    }
    return max(top, bottom);
}

float4 blurV(float2 coord, float radius) {
    if (radius <= 0.001) {
        return content.eval(coord);
    }

    float4 result = content.eval(coord);
    float stepDist = radius / 10.0;

    for (float k = 1.0; k <= 10.0; k += 1.0) {
        float weight = exp(-k * k * 0.03462604);
        float2 offset = float2(0.0, k * stepDist);
        float2 coord1 = clamp(coord - offset, crop.xy, crop.zw);
        float2 coord2 = clamp(coord + offset, crop.xy, crop.zw);
        result += (content.eval(coord1) + content.eval(coord2)) * weight;
    }

    return result / 9.47198;
}

half4 main(float2 coord) {
    float radius = blurRadius * getIntensity(coord);
    return half4(blurV(coord, radius));
}
"""

@Composable
expect fun Modifier.queueVerticalBlur(
    blurHeight: Dp = 95.dp,
    maxRadius: Dp = 20.dp,
    enabled: Boolean = true,
): Modifier

@Composable
expect fun Modifier.artworkHorizontalProgressiveBlur(
    leftStartFraction: Float = 0f,
    leftEndFraction: Float = 0f,
    rightStartFraction: Float = 0.80f,
    rightEndFraction: Float = 1.0f,
    maxRadius: Dp = 36.dp,
    enabled: Boolean = true,
): Modifier

@Composable
expect fun Modifier.artworkVerticalProgressiveBlur(
    topStartFraction: Float = 0f,
    topEndFraction: Float = 0f,
    bottomStartFraction: Float = 0.55f,
    bottomEndFraction: Float = 0.70f,
    maxRadius: Dp = 56.dp,
    enabled: Boolean = true,
): Modifier
