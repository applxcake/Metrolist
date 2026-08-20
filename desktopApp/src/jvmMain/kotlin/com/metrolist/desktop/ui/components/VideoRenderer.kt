package com.metrolist.desktop.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.layout.ContentScale
import com.metrolist.desktop.state.PlayerState
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import kotlin.math.roundToInt

/**
 * Renders video frames directly to native Skia Canvas in the GPU draw phase via [drawBehind],
 * bypassing Compose Recomposition, Layout, and Canvas abstractions entirely.
 */
@Composable
fun VideoRenderer(
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    frameProvider: () -> Bitmap? = { PlayerState.videoFrame },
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
                    Image.makeFromBitmap(frame).use { image ->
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
            },
    )
}
