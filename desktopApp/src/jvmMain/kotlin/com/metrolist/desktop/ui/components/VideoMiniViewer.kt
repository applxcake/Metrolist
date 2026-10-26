@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.playback.PlayerState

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
            PlayerState.isVideoAvailable &&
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
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun VideoPreview(modifier: Modifier = Modifier) {
    var showContextMenu by remember { mutableStateOf(false) }
    var menuOffset by remember { mutableStateOf(DpOffset.Zero) }
    val density = LocalDensity.current
    var windowOrigin by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier =
            modifier
                .onGloballyPositioned { coordinates ->
                    windowOrigin = coordinates.localToWindow(Offset.Zero)
                }.pointerInput(density, windowOrigin) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Press) {
                                val change = event.changes.firstOrNull() ?: continue
                                if (event.buttons.isSecondaryPressed) {
                                    menuOffset =
                                        with(density) {
                                            DpOffset(
                                                (windowOrigin.x + change.position.x).toDp(),
                                                (windowOrigin.y + change.position.y).toDp(),
                                            )
                                        }
                                    showContextMenu = true
                                } else if (event.buttons.isPrimaryPressed) {
                                    UiState.showVideoFullscreen = true
                                }
                            }
                        }
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        VideoRenderer(
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            onViewportSizeChanged = PlayerState::setVideoCropTargetSize,
        )

        if (PlayerState.isVideoResolving) {
            LoadingIndicator(
                modifier = Modifier.size(28.dp),
                color = Color.White,
            )
        }

        VideoContextMenu(
            expanded = showContextMenu,
            offset = menuOffset,
            onDismiss = { showContextMenu = false },
        )
    }
}
