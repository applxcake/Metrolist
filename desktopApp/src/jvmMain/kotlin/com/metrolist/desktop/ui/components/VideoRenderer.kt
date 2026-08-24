package com.metrolist.desktop.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.layout.ContentScale
import com.metrolist.desktop.state.PlayerState
import com.metrolist.shared.playback.VideoColorRange
import com.metrolist.shared.playback.VideoColorSpace
import com.metrolist.shared.playback.VideoFrame
import com.metrolist.shared.playback.VideoPixelFormat
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import kotlin.math.roundToInt

private const val YUV420P_SKSL = """
uniform shader yTex;
uniform shader uTex;
uniform shader vTex;
uniform int colorSpace;
uniform int colorRange;

half4 main(vec2 coord) {
    float y = yTex.eval(coord).r;
    float u = uTex.eval(coord * 0.5).r;
    float v = vTex.eval(coord * 0.5).r;

    if (colorRange == 0) {
        y = (y - 0.062745098) * 1.164383562;
        u = (u - 0.501960784) * 1.138392857;
        v = (v - 0.501960784) * 1.138392857;
    } else {
        u = u - 0.5;
        v = v - 0.5;
    }

    vec3 rgb;
    if (colorSpace == 1) {
        rgb.r = y + 1.402 * v;
        rgb.g = y - 0.344136 * u - 0.714136 * v;
        rgb.b = y + 1.772 * u;
    } else if (colorSpace == 2) {
        rgb.r = y + 1.4746 * v;
        rgb.g = y - 0.164553 * u - 0.571353 * v;
        rgb.b = y + 1.8814 * u;
    } else {
        rgb.r = y + 1.5748 * v;
        rgb.g = y - 0.187324 * u - 0.468124 * v;
        rgb.b = y + 1.8556 * u;
    }

    return half4(clamp(rgb, 0.0, 1.0), 1.0);
}
"""

private const val NV12_SKSL = """
uniform shader yTex;
uniform shader uvTex;
uniform int colorSpace;
uniform int colorRange;

half4 main(vec2 coord) {
    float y = yTex.eval(coord).r;
    vec2 uv = uvTex.eval(coord * 0.5).rg;
    float u = uv.r;
    float v = uv.g;

    if (colorRange == 0) {
        y = (y - 0.062745098) * 1.164383562;
        u = (u - 0.501960784) * 1.138392857;
        v = (v - 0.501960784) * 1.138392857;
    } else {
        u = u - 0.5;
        v = v - 0.5;
    }

    vec3 rgb;
    if (colorSpace == 1) {
        rgb.r = y + 1.402 * v;
        rgb.g = y - 0.344136 * u - 0.714136 * v;
        rgb.b = y + 1.772 * u;
    } else if (colorSpace == 2) {
        rgb.r = y + 1.4746 * v;
        rgb.g = y - 0.164553 * u - 0.571353 * v;
        rgb.b = y + 1.8814 * u;
    } else {
        rgb.r = y + 1.5748 * v;
        rgb.g = y - 0.187324 * u - 0.468124 * v;
        rgb.b = y + 1.8556 * u;
    }

    return half4(clamp(rgb, 0.0, 1.0), 1.0);
}
"""

private val yuv420pEffect by lazy {
    RuntimeEffect.makeForShader(YUV420P_SKSL)
}

private val nv12Effect by lazy {
    RuntimeEffect.makeForShader(NV12_SKSL)
}

/**
 * Renders video frames directly to native Skia Canvas in the GPU draw phase via [drawBehind],
 * using GPU SkSL fragment shaders for zero-copy planar YUV/NV12 color conversion and scaling.
 */
@Composable
fun VideoRenderer(
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    frameProvider: () -> VideoFrame? = { PlayerState.videoFrame },
) {
    Spacer(
        modifier =
            modifier.drawBehind {
                val frame = frameProvider() ?: return@drawBehind
                val srcW = frame.width.toFloat()
                val srcH = frame.height.toFloat()
                if (srcW <= 0f || srcH <= 0f) return@drawBehind

                val scale =
                    if (contentScale == ContentScale.Crop) {
                        maxOf(size.width / srcW, size.height / srcH)
                    } else {
                        minOf(size.width / srcW, size.height / srcH)
                    }

                val dstW = (srcW * scale).roundToInt()
                val dstH = (srcH * scale).roundToInt()
                val offsetX = ((size.width - dstW) / 2f).roundToInt()
                val offsetY = ((size.height - dstH) / 2f).roundToInt()

                drawIntoCanvas { canvas ->
                    val skia = canvas.skiaCanvas
                    val csUniform =
                        when (frame.colorSpace) {
                            VideoColorSpace.BT601 -> 1
                            VideoColorSpace.BT2020 -> 2
                            VideoColorSpace.BT709 -> 0
                        }
                    val crUniform = if (frame.colorRange == VideoColorRange.FULL) 1 else 0

                    try {
                        when (frame.format) {
                            VideoPixelFormat.NV12 -> {
                                val py = frame.planeY ?: return@drawIntoCanvas
                                val puv = frame.planeUV ?: return@drawIntoCanvas
                                Image.makeFromBitmap(py).use { yImg ->
                                    Image.makeFromBitmap(puv).use { uvImg ->
                                        val filterClamp = FilterTileMode.CLAMP
                                        val linearSampling = SamplingMode.LINEAR
                                        yImg.makeShader(filterClamp, filterClamp, linearSampling).use { yShader ->
                                            uvImg.makeShader(filterClamp, filterClamp, linearSampling).use { uvShader ->
                                                val builder = RuntimeShaderBuilder(nv12Effect)
                                                builder.child("yTex", yShader)
                                                builder.child("uvTex", uvShader)
                                                builder.uniform("colorSpace", csUniform)
                                                builder.uniform("colorRange", crUniform)
                                                builder.makeShader().use { shader ->
                                                    Paint().use { paint ->
                                                        paint.shader = shader
                                                        val count = skia.save()
                                                        try {
                                                            skia.translate(offsetX.toFloat(), offsetY.toFloat())
                                                            skia.scale(scale, scale)
                                                            skia.drawRect(Rect.makeWH(srcW, srcH), paint)
                                                        } finally {
                                                            skia.restoreToCount(count)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            VideoPixelFormat.YUV420P -> {
                                val py = frame.planeY ?: return@drawIntoCanvas
                                val pu = frame.planeU ?: return@drawIntoCanvas
                                val pv = frame.planeV ?: return@drawIntoCanvas
                                Image.makeFromBitmap(py).use { yImg ->
                                    Image.makeFromBitmap(pu).use { uImg ->
                                        Image.makeFromBitmap(pv).use { vImg ->
                                            val filterClamp = FilterTileMode.CLAMP
                                            val linearSampling = SamplingMode.LINEAR
                                            yImg.makeShader(filterClamp, filterClamp, linearSampling).use { yShader ->
                                                uImg.makeShader(filterClamp, filterClamp, linearSampling).use { uShader ->
                                                    vImg.makeShader(filterClamp, filterClamp, linearSampling).use { vShader ->
                                                        val builder = RuntimeShaderBuilder(yuv420pEffect)
                                                        builder.child("yTex", yShader)
                                                        builder.child("uTex", uShader)
                                                        builder.child("vTex", vShader)
                                                        builder.uniform("colorSpace", csUniform)
                                                        builder.uniform("colorRange", crUniform)
                                                        builder.makeShader().use { shader ->
                                                            Paint().use { paint ->
                                                                paint.shader = shader
                                                                val count = skia.save()
                                                                try {
                                                                    skia.translate(offsetX.toFloat(), offsetY.toFloat())
                                                                    skia.scale(scale, scale)
                                                                    skia.drawRect(Rect.makeWH(srcW, srcH), paint)
                                                                } finally {
                                                                    skia.restoreToCount(count)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            VideoPixelFormat.BGRA -> {
                                val bgra = frame.bgraBitmap ?: return@drawIntoCanvas
                                Image.makeFromBitmap(bgra).use { image ->
                                    skia.drawImageRect(
                                        image,
                                        Rect.makeWH(srcW, srcH),
                                        Rect.makeXYWH(offsetX.toFloat(), offsetY.toFloat(), dstW.toFloat(), dstH.toFloat()),
                                        SamplingMode.LINEAR,
                                        null,
                                        true,
                                    )
                                }
                            }
                        }
                    } catch (_: Throwable) {
                        // Ignore transient frame bitmap exceptions during stream recovery / reallocation
                    }
                }
            },
    )
}
