/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Performance optimized MiniPlayer - prevents unnecessary recomposition
 */

package com.metrolist.music.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.koin.compose.viewmodel.koinViewModel
import coil3.compose.AsyncImage
import com.metrolist.music.viewmodels.PlayerViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Stable
@Composable
fun MiniPlayer(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val currentSong = uiState.currentSong
    val isPlaying = uiState.isPlaying
    val progress = uiState.progress

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    // Swipe gesture state
    var offsetX by remember { mutableFloatStateOf(0f) }
    val swipeThreshold = with(density) { 80.dp.toPx() }

    // Performance: Only show when there's actually a song
    AnimatedVisibility(
        visible = currentSong != null,
        enter = fadeIn() + androidx.compose.animation.slideInVertically { it },
        exit = fadeOut() + androidx.compose.animation.slideOutVertically { it },
    ) {
        Surface(
            modifier =
                modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                scope.launch {
                                    if (offsetX > swipeThreshold) {
                                        viewModel.previous()
                                    } else if (offsetX < -swipeThreshold) {
                                        viewModel.next()
                                    }
                                    // Animate back to center
                                    val animatable = Animatable(offsetX)
                                    animatable.animateTo(
                                        targetValue = 0f,
                                        animationSpec =
                                            spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessLow,
                                            ),
                                    ) {
                                        offsetX = value
                                    }
                                }
                            },
                        ) { _, dragAmount ->
                            offsetX += dragAmount
                            // Limit the drag distance
                            offsetX = offsetX.coerceIn(-swipeThreshold * 1.5f, swipeThreshold * 1.5f)
                        }
                    }.offset { IntOffset(offsetX.roundToInt(), 0) }
                    .clickable { onClick() },
            shape =
                RoundedCornerShape(
                    topStart = 12.dp,
                    topEnd = 12.dp,
                ),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shadowElevation = 8.dp,
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Album Art with circular progress
                Box(
                    modifier = Modifier.size(56.dp),
                ) {
                    AsyncImage(
                        model = currentSong?.thumbnail,
                        contentDescription = null,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop,
                    )

                    // Circular progress indicator
                    CircularProgressIndicator(
                        progress = progress,
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.primary,
                        backgroundColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Song info
                Column(
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = currentSong?.title ?: "Unknown",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            if ((currentSong?.title?.length ?: 0) > 20) {
                                Modifier.basicMarquee()
                            } else {
                                Modifier
                            },
                    )
                    Text(
                        text = currentSong?.artists?.firstOrNull()?.name ?: "Unknown Artist",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            if ((
                                    currentSong
                                        ?.artists
                                        ?.firstOrNull()
                                        ?.name
                                        ?.length ?: 0
                                ) > 25
                            ) {
                                Modifier.basicMarquee()
                            } else {
                                Modifier
                            },
                    )
                }

                // Control buttons
                val miniSpatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val backInteractionSource = remember { MutableInteractionSource() }
                    val isBackPressed by backInteractionSource.collectIsPressedAsState()
                    val backScale by animateFloatAsState(
                        targetValue = if (isBackPressed) 0.88f else 1f,
                        animationSpec = miniSpatialSpec,
                        label = "miniBackScale",
                    )
                    IconButton(
                        onClick = { viewModel.previous() },
                        modifier = Modifier
                            .size(40.dp)
                            .graphicsLayer {
                                scaleX = backScale
                                scaleY = backScale
                                transformOrigin = TransformOrigin.Center
                            },
                        interactionSource = backInteractionSource,
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = "Previous",
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    // Play/Pause button with enhanced visual feedback
                    val playPauseInteractionSource = remember { MutableInteractionSource() }
                    val isPlayPausePressed by playPauseInteractionSource.collectIsPressedAsState()
                    val playPauseScale by animateFloatAsState(
                        targetValue = if (isPlayPausePressed) 0.88f else 1f,
                        animationSpec = miniSpatialSpec,
                        label = "miniPlayPauseScale",
                    )
                    IconButton(
                        onClick = { viewModel.togglePlayPause() },
                        modifier =
                            Modifier
                                .size(48.dp)
                                .background(
                                    MaterialTheme.colorScheme.primary,
                                    CircleShape,
                                )
                                .graphicsLayer {
                                    scaleX = playPauseScale
                                    scaleY = playPauseScale
                                    transformOrigin = TransformOrigin.Center
                                },
                        interactionSource = playPauseInteractionSource,
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }

                    val nextInteractionSource = remember { MutableInteractionSource() }
                    val isNextPressed by nextInteractionSource.collectIsPressedAsState()
                    val nextScale by animateFloatAsState(
                        targetValue = if (isNextPressed) 0.88f else 1f,
                        animationSpec = miniSpatialSpec,
                        label = "miniNextScale",
                    )
                    IconButton(
                        onClick = { viewModel.next() },
                        modifier = Modifier
                            .size(40.dp)
                            .graphicsLayer {
                                scaleX = nextScale
                                scaleY = nextScale
                                transformOrigin = TransformOrigin.Center
                            },
                        interactionSource = nextInteractionSource,
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Next",
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CircularProgressIndicator(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    backgroundColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
    strokeWidth: Float = 3.dp.value,
) {
    Box(
        modifier =
            modifier
                .drawWithContent {
                    drawContent()

                    val stroke =
                        Stroke(
                            width = strokeWidth * density,
                            cap = StrokeCap.Round,
                        )

                    val radius = (size.minDimension - stroke.width) / 2
                    val center = Offset(size.width / 2, size.height / 2)

                    // Background circle
                    drawCircle(
                        color = backgroundColor,
                        radius = radius,
                        center = center,
                        style = stroke,
                    )

                    // Progress arc
                    if (progress > 0f) {
                        drawArc(
                            color = color,
                            startAngle = -90f,
                            sweepAngle = 360f * progress.coerceIn(0f, 1f),
                            useCenter = false,
                            size = Size(radius * 2, radius * 2),
                            topLeft =
                                Offset(
                                    center.x - radius,
                                    center.y - radius,
                                ),
                            style = stroke,
                        )
                    }
                },
    )
}
