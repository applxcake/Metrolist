package com.metrolist.composeApp.ui.components

import com.metrolist.composeApp.state.PlayerState
import com.metrolist.composeApp.state.UiState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.theme.getGradientColors
import androidx.compose.animation.core.RepeatMode as AnimationRepeatMode

@Composable
fun FullscreenPlayerView(
    seedColor: Color,
    onMinimize: (() -> Unit)? = null,
    onMaximize: (() -> Unit)? = null,
    onFocus: (() -> Unit)? = null,
) {
    val playerBackgroundStyle = Settings.shared.playerBackgroundStyle
    val currentTrack = PlayerState.currentTrack
    val isPlaying = PlayerState.isPlaying
    var showPlayerMenu by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        UiState.showLyricsDrawer = true
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val maxW = maxWidth
            val maxH = maxHeight
            val isWide = maxW > 900.dp
            val artworkSize = (minOf(maxW, maxH) * 0.45f).coerceIn(320.dp, 600.dp)

            val content = @Composable {
                FullscreenContentLayout(
                    currentTrack = currentTrack,
                    isPlaying = isPlaying,
                    artworkSize = artworkSize,
                    isWide = isWide,
                    showPlayerMenu = { showPlayerMenu = true },
                )
            }

            val closeButton = @Composable {
                if (isWide) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(24.dp)
                            .size(32.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { PlayerState.isExpanded = false },
                            )
                            .padding(4.dp),
                        tint = Color.White.copy(alpha = 0.7f),
                    )
                }
            }

            when (playerBackgroundStyle) {
                PlayerBackgroundStyle.GRADIENT -> GradientBackground(seedColor) {
                    content()
                    closeButton()
                }

                PlayerBackgroundStyle.ANIMATED_GRADIENT -> AnimatedGradientBackground(seedColor) {
                    content()
                    closeButton()
                }

                PlayerBackgroundStyle.BLURRED_ARTWORK -> {
                    Box(modifier = Modifier.fillMaxSize().blur(60.dp).scale(1.2f)) {
                        AsyncImage(
                            url = currentTrack?.thumbnail ?: "",
                            modifier = Modifier.fillMaxSize(),
                            extractColor = true,
                        )
                    }
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)))
                    content()
                    closeButton()
                }
            }
        }

        if (showPlayerMenu) {
            PlayerMenuPanel(
                colorScheme = MaterialTheme.colorScheme,
                onDismiss = { showPlayerMenu = false },
                onShowAddToPlaylistDialog = {
                    PlayerState.currentTrack?.let { song ->
                        PlayerState.showAddToPlaylistSong = song
                        PlayerState.fetchUserPlaylists()
                    }
                    showPlayerMenu = false
                },
                onShowDetailsDialog = { showPlayerMenu = false },
                onShowSleepTimerDialog = { showPlayerMenu = false },
            )
        }
    }
}

@Composable
private fun GradientBackground(
    seedColor: Color,
    content: @Composable () -> Unit,
) {
    val colors = remember(seedColor) { getGradientColors(seedColor) }
    if (colors.isNotEmpty()) {
        val stops = if (colors.size >= 3) {
            arrayOf(0.0f to colors[0], 0.5f to colors[1], 1.0f to colors[2])
        } else {
            arrayOf(0.0f to colors[0], 0.6f to colors[0].copy(alpha = 0.7f), 1.0f to Color.Black)
        }
        Box(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(colorStops = stops))
        ) {
            content()
        }
    } else {
        content()
    }
}

@Composable
private fun AnimatedGradientBackground(
    seedColor: Color,
    content: @Composable () -> Unit,
) {
    val colors = remember(seedColor) { getGradientColors(seedColor) }
    if (colors.isNotEmpty()) {
        val transition = rememberInfiniteTransition(label = "animatedGradient")
        val phase by transition.animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(20000, easing = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)),
                AnimationRepeatMode.Reverse,
            ), label = "phase",
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to colors.getOrElse(0) { seedColor }.copy(alpha = 0.5f + phase * 0.5f),
                        0.5f to colors.getOrElse(1) { seedColor.copy(alpha = 0.7f) }.copy(alpha = 0.7f + phase * 0.3f),
                        1.0f to colors.getOrElse(2) { Color.Black },
                    )
                )
            )
        ) {
            content()
        }
    } else {
        content()
    }
}
