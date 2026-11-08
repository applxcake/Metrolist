package com.metrolist.shared.ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal expect val renderEffectBlurSupported: Boolean

fun supportsNativeBlur(): Boolean = renderEffectBlurSupported

@Composable
expect fun rememberBlurredBackdropImage(artwork: ImageBitmap?): ImageBitmap?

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
    float curve = h * 0.08 * max(0.0, 1.0 - dy * dy);

    float left = 0.0;
    float curLeftEndX = leftEndX + curve;
    if (curLeftEndX > leftStartX) {
        float f = clamp((curLeftEndX - coord.x) / max(curLeftEndX - leftStartX, 1.0), 0.0, 1.0);
        left = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    }
    float right = 0.0;
    float curRightStartX = rightStartX - curve;
    if (rightEndX > curRightStartX) {
        float f = clamp((coord.x - curRightStartX) / max(rightEndX - curRightStartX, 1.0), 0.0, 1.0);
        right = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    }
    return max(left, right);
}

float4 blurH(float2 coord, float radius) {
    if (radius <= 0.001) {
        return content.eval(coord);
    }

    float4 result = content.eval(coord);
    float totalWeight = 1.0;
    float stepDist = radius / 32.0;

    for (float k = 1.0; k <= 32.0; k += 1.0) {
        float weight = exp(-0.5 * (k / 11.0) * (k / 11.0));
        float dist = k * stepDist;
        float2 c1 = float2(clamp(coord.x - dist, crop.x, crop.z), coord.y);
        float2 c2 = float2(clamp(coord.x + dist, crop.x, crop.z), coord.y);
        result += (content.eval(c1) + content.eval(c2)) * weight;
        totalWeight += 2.0 * weight;
    }

    return result / totalWeight;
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
    float curve = h * 0.08 * max(0.0, 1.0 - dy * dy);

    float left = 0.0;
    float curLeftEndX = leftEndX + curve;
    if (curLeftEndX > leftStartX) {
        float f = clamp((curLeftEndX - coord.x) / max(curLeftEndX - leftStartX, 1.0), 0.0, 1.0);
        left = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    }
    float right = 0.0;
    float curRightStartX = rightStartX - curve;
    if (rightEndX > curRightStartX) {
        float f = clamp((coord.x - curRightStartX) / max(rightEndX - curRightStartX, 1.0), 0.0, 1.0);
        right = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    }
    return max(left, right);
}

float4 blurV(float2 coord, float radius) {
    float vRadius = min(radius * 0.4, 20.0);
    if (vRadius <= 0.001) {
        return content.eval(coord);
    }

    float4 result = content.eval(coord);
    float totalWeight = 1.0;
    float stepDist = vRadius / 20.0;

    for (float k = 1.0; k <= 20.0; k += 1.0) {
        float weight = exp(-0.5 * (k / 7.0) * (k / 7.0));
        float dist = k * stepDist;
        float2 c1 = float2(coord.x, clamp(coord.y - dist, crop.y, crop.w));
        float2 c2 = float2(coord.x, clamp(coord.y + dist, crop.y, crop.w));
        result += (content.eval(c1) + content.eval(c2)) * weight;
        totalWeight += 2.0 * weight;
    }

    return result / totalWeight;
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
    float top = 0.0;
    if (topEndY > topStartY) {
        if (coord.y < topEndY) {
            float f = clamp((topEndY - coord.y) / max(topEndY - topStartY, 1.0), 0.0, 1.0);
            top = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
        }
    }

    float bottom = 0.0;
    if (bottomEndY > bottomStartY) {
        float w = max(crop.z - crop.x, 1.0);
        float dx = 2.0 * ((coord.x - crop.x) / w - 0.5);
        float curve = w * 0.04 * max(0.0, 1.0 - dx * dx);
        float curBottomStartY = bottomStartY + curve;
        float curBottomEndY = bottomEndY + curve;
        if (coord.y > curBottomStartY) {
            float f = clamp((coord.y - curBottomStartY) / max(curBottomEndY - curBottomStartY, 1.0), 0.0, 1.0);
            bottom = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
        }
    }

    return min(1.0, max(top, bottom));
}

float sampleY(float y) {
    if (crop.w <= crop.y) {
        return y;
    }
    if (y < crop.y) {
        return crop.y;
    }
    if (y <= crop.w) {
        return y;
    }
    return crop.w;
}

float4 blurH(float2 coord, float radius) {
    float hRadius = min(radius * 0.4, 20.0);
    if (hRadius <= 0.001) {
        return content.eval(coord);
    }

    float sy = sampleY(coord.y);
    float4 result = content.eval(float2(clamp(coord.x, crop.x, crop.z), sy));
    float totalWeight = 1.0;
    float stepDist = hRadius / 20.0;

    for (float k = 1.0; k <= 20.0; k += 1.0) {
        float weight = exp(-0.5 * (k / 7.0) * (k / 7.0));
        float dist = k * stepDist;
        float2 c1 = float2(clamp(coord.x - dist, crop.x, crop.z), sy);
        float2 c2 = float2(clamp(coord.x + dist, crop.x, crop.z), sy);
        result += (content.eval(c1) + content.eval(c2)) * weight;
        totalWeight += 2.0 * weight;
    }

    return result / totalWeight;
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
    float top = 0.0;
    if (topEndY > topStartY) {
        if (coord.y < topEndY) {
            float f = clamp((topEndY - coord.y) / max(topEndY - topStartY, 1.0), 0.0, 1.0);
            top = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
        }
    }

    float bottom = 0.0;
    if (bottomEndY > bottomStartY) {
        float w = max(crop.z - crop.x, 1.0);
        float dx = 2.0 * ((coord.x - crop.x) / w - 0.5);
        float curve = w * 0.04 * max(0.0, 1.0 - dx * dx);
        float curBottomStartY = bottomStartY + curve;
        float curBottomEndY = bottomEndY + curve;
        if (coord.y > curBottomStartY) {
            float f = clamp((coord.y - curBottomStartY) / max(curBottomEndY - curBottomStartY, 1.0), 0.0, 1.0);
            bottom = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
        }
    }

    return min(1.0, max(top, bottom));
}

float4 blurV(float2 coord, float radius) {
    float2 sc = float2(clamp(coord.x, crop.x, crop.z), coord.y);
    if (radius <= 0.001) {
        return content.eval(sc);
    }

    float4 result = content.eval(sc);
    float totalWeight = 1.0;
    float stepDist = radius / 32.0;

    for (float k = 1.0; k <= 32.0; k += 1.0) {
        float weight = exp(-0.5 * (k / 11.0) * (k / 11.0));
        float dist = k * stepDist;
        float2 c1 = float2(sc.x, clamp(coord.y - dist, crop.y, crop.w));
        float2 c2 = float2(sc.x, clamp(coord.y + dist, crop.y, crop.w));
        result += (content.eval(c1) + content.eval(c2)) * weight;
        totalWeight += 2.0 * weight;
    }

    return result / totalWeight;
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
    maxRadius: Dp = 48.dp,
    cropTop: Float? = null,
    cropBottom: Float? = null,
    enabled: Boolean = true,
): Modifier
