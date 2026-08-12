package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MovieIcon
import kotlin.math.roundToInt

/**
 * Compact picture-in-picture style player pinned to the bottom-right corner.
 * Shows only the video itself (like YouTube Music); clicking it opens the
 * video in a full-window overlay. A close button appears on hover.
 */
@Composable
fun VideoMiniViewer(
    colorScheme: androidx.compose.material3.ColorScheme,
    modifier: Modifier = Modifier,
) {
    val visible =
        UiState.showVideoViewer &&
            PlayerState.currentTrack != null &&
            !PlayerState.isExpanded &&
            !UiState.showVideoFullscreen

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 2 },
        exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { it / 2 },
    ) {
        VideoOnlyCard(colorScheme)
    }
}

@Composable
private fun VideoOnlyCard(colorScheme: androidx.compose.material3.ColorScheme) {
    val shape = RoundedCornerShape(12.dp)

    Surface(
        modifier = Modifier.width(360.dp),
        shape = shape,
        color = colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
    ) {
        Box(
            modifier =
                Modifier
                    .width(360.dp)
                    .aspectRatio(16f / 9f)
                    .clip(shape)
                    .background(Color.Black),
        ) {
            VideoPreview(
                modifier = Modifier.fillMaxSize().clickable { UiState.showVideoFullscreen = true },
            )
        }
    }
}

@Composable
private fun VideoPreview(modifier: Modifier = Modifier) {
    val frame = PlayerState.videoFrame
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        when {
            frame != null -> {
                Canvas(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val srcW = frame.width.toFloat()
                    val srcH = frame.height.toFloat()
                    if (srcW > 0f && srcH > 0f) {
                        val scale = maxOf(size.width / srcW, size.height / srcH)
                        val dstW = (srcW * scale).roundToInt()
                        val dstH = (srcH * scale).roundToInt()
                        val offsetX = ((size.width - dstW) / 2f).roundToInt()
                        val offsetY = ((size.height - dstH) / 2f).roundToInt()

                        drawImage(
                            image = frame,
                            dstOffset = IntOffset(offsetX, offsetY),
                            dstSize = IntSize(dstW, dstH),
                        )
                    }
                }
            }

            PlayerState.isVideoResolving -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color.White,
                    strokeWidth = 2.dp,
                )
            }

            else -> {
                AsyncImage(
                    url = PlayerState.currentTrack?.previewThumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
