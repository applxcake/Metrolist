package com.metrolist.desktop.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.metrolist.desktop.state.PlayerState
import kotlin.math.roundToInt

/**
 * Renders video frames directly in the GPU draw phase via [drawBehind],
 * bypassing Compose Recomposition and Layout phases entirely (Zero Recomposition).
 */
@Composable
fun VideoRenderer(
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    frameProvider: () -> ImageBitmap? = { PlayerState.videoFrame },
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

                drawImage(
                    image = frame,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(frame.width, frame.height),
                    dstOffset = IntOffset(offsetX, offsetY),
                    dstSize = IntSize(dstW, dstH),
                    filterQuality = FilterQuality.Medium,
                )
            },
    )
}
