/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Player Screen - Exact Android app reference design with dynamic background
 */

package com.metrolist.music.ui.player

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.metrolist.music.ui.component.*
import com.metrolist.music.ui.menu.PlayerMenu
import com.metrolist.music.viewmodels.PlayerViewModel
import kotlin.math.sin

enum class SliderType {
    DEFAULT, WAVY, SQUIGGLY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel = hiltViewModel(),
    onClose: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val currentSong = uiState.currentSong
    val isPlaying = uiState.isPlaying
    val progress = uiState.progress
    val duration = uiState.duration
    val repeatMode = uiState.repeatMode
    val isShuffleOn = uiState.isShuffleOn
    val isLiked = uiState.isLiked
    val dominantColor = uiState.dominantColor

    var showPlayerMenu by remember { mutableStateOf(false) }
    var sliderType by remember { mutableStateOf(SliderType.SQUIGGLY) }

    val backgroundBrush = remember(dominantColor, isPlaying) {
        if (isPlaying && currentSong != null) {
            // Proper solid gradient without transparency issues
            Brush.radialGradient(
                colors = listOf(
                    Color(
                        red = (dominantColor.red * 0.3f).coerceAtMost(0.15f),
                        green = (dominantColor.green * 0.3f).coerceAtMost(0.15f),
                        blue = (dominantColor.blue * 0.3f).coerceAtMost(0.15f),
                        alpha = 1f
                    ),
                    Color.Black
                ),
                radius = 400f
            )
        } else {
            // Solid black background when paused
            Brush.linearGradient(
                colors = listOf(Color.Black, Color.Black)
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
        ) {
            // Top row - Just close button and title
            TopPlayerRow(
                onClose = onClose,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Large album art with dynamic effects
            AlbumArtSection(
                currentSong = currentSong,
                dominantColor = dominantColor,
                isPlaying = isPlaying,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 24.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Song info with share and heart buttons
            SongInfoWithActions(
                currentSong = currentSong,
                isLiked = isLiked,
                onLikeToggle = { viewModel.toggleLike() },
                onShare = { viewModel.shareSong() },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Progress slider
            ProgressSliderSection(
                progress = progress,
                duration = duration,
                sliderType = sliderType,
                isPlaying = isPlaying,
                onSeek = { newProgress ->
                    viewModel.seekTo(newProgress)
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Main playback controls - Desktop-style FilledTonalButtons
            MainPlaybackControls(
                isPlaying = isPlaying,
                onPlayPause = { viewModel.togglePlayPause() },
                onPrevious = { viewModel.previous() },
                onNext = { viewModel.next() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp) // Match the height of the tallest button
                    .padding(horizontal = 16.dp) // Add some padding for better appearance
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Bottom controls row - separate from main playback
            BottomControlsRow(
                isShuffleOn = isShuffleOn,
                repeatMode = repeatMode,
                onShuffleToggle = { viewModel.toggleShuffle() },
                onRepeatToggle = { viewModel.toggleRepeat() },
                onQueueClick = { /* Navigate to queue */ },
                onSleepTimerClick = { /* Show sleep timer */ },
                onLyricsClick = { /* Show lyrics */ },
                onMoreClick = { showPlayerMenu = true },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Player menu
        if (showPlayerMenu) {
            PlayerMenu(
                playerViewModel = viewModel,
                onDismiss = { showPlayerMenu = false }
            )
        }
    }
}

@Composable
private fun TopPlayerRow(
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ResizableIconButton(
            onClick = onClose,
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Close",
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Now Playing",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.9f),
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "MONDAY Mix",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f)
            )
        }

        // Empty spacer to balance the layout
        Spacer(modifier = Modifier.size(44.dp))
    }
}

@Composable
private fun SongInfoWithActions(
    currentSong: PlayerViewModel.SongUiModel?,
    isLiked: Boolean,
    onLikeToggle: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Song info takes most of the space
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = currentSong?.title ?: "Unknown Title",
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = currentSong?.artists?.joinToString(", ") { it.name } ?: "Unknown Artist",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Share and heart buttons on the right
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ResizableIconButton(
                onClick = onShare,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    Icons.Rounded.Share,
                    contentDescription = "Share",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(24.dp)
                )
            }

            ResizableIconButton(
                onClick = onLikeToggle,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isLiked) "Unlike" else "Like",
                    tint = if (isLiked) Color.Red else Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun AlbumArtSection(
    currentSong: PlayerViewModel.SongUiModel?,
    dominantColor: Color,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (isPlaying) 1.02f else 1f,
        animationSpec = tween(300),
        label = "album_art_scale"
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .aspectRatio(1f) // Force square aspect ratio
                .fillMaxWidth()
                .scale(scale),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 16.dp)
        ) {
            Box {
                // Album art with proper thumbnail URL
                if (currentSong?.thumbnail != null) {
                    AsyncImage(
                        model = currentSong.thumbnail,
                        contentDescription = "Album Art",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    // Fallback for no thumbnail
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.MusicNote,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Subtle overlay for text readability
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.1f))
                )
            }
        }
    }
}

@Composable
private fun SongInfoSection(
    currentSong: PlayerViewModel.SongUiModel?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = currentSong?.title ?: "Unknown Title",
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp),
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = currentSong?.artists?.joinToString(", ") { it.name } ?: "Unknown Artist",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProgressSliderSection(
    progress: Float,
    duration: Long,
    sliderType: SliderType,
    isPlaying: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentPosition = (progress * duration).toLong()
    var isDragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(progress) }
    var sliderSize by remember { mutableStateOf(IntSize.Zero) }

    val displayProgress = if (isDragging) dragPosition else progress

    val colors = SliderDefaults.colors(
        activeTrackColor = Color.White,
        inactiveTrackColor = Color.White.copy(alpha = 0.3f),
        thumbColor = Color.White
    )

    Column(modifier = modifier) {
        // Time labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDuration(if (isDragging) (dragPosition * duration).toLong() else currentPosition),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f)
            )
            Text(
                text = formatDuration(duration),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Slider with proper gesture handling
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .onSizeChanged { sliderSize = it }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val newPosition = (offset.x / sliderSize.width).coerceIn(0f, 1f)
                            dragPosition = newPosition
                        },
                        onDrag = { change, _ ->
                            val totalOffset = change.position.x
                            val newPosition = (totalOffset / sliderSize.width).coerceIn(0f, 1f)
                            dragPosition = newPosition
                            change.consume()
                        },
                        onDragEnd = {
                            onSeek(dragPosition)
                            isDragging = false
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val newPosition = (offset.x / sliderSize.width).coerceIn(0f, 1f)
                        onSeek(newPosition)
                    }
                }
        ) {
            // Slider based on type
            when (sliderType) {
                SliderType.SQUIGGLY -> {
                    SquigglySlider(
                        value = displayProgress,
                        onValueChange = { newValue ->
                            if (!isDragging) {
                                onSeek(newValue)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = colors,
                        isPlaying = isPlaying
                    )
                }
                SliderType.WAVY -> {
                    WavySlider(
                        value = displayProgress,
                        onValueChange = { newValue ->
                            if (!isDragging) {
                                onSeek(newValue)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = colors,
                        isPlaying = isPlaying
                    )
                }
                SliderType.DEFAULT -> {
                    Slider(
                        value = displayProgress,
                        onValueChange = { newValue ->
                            if (!isDragging) {
                                onSeek(newValue)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = colors
                    )
                }
            }
        }
    }
}

@Composable
private fun MainPlaybackControls(
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Track which button is being pressed - based on desktop implementation
    var pressedButton by remember { mutableStateOf<String?>(null) }

    // Animated weight values with exact desktop specifications
    val previousWeight by animateFloatAsState(
        targetValue = when (pressedButton) {
            "previous" -> 0.65f  // Button pressed
            "playpause" -> 0.35f // Other button pressed (shrink)
            "next" -> 0.35f      // Other button pressed (shrink)
            else -> 0.45f        // Default state
        },
        animationSpec = spring(
            dampingRatio = 0.6f,
            stiffness = 500f
        ),
        label = "previous_weight"
    )

    val playPauseWeight by animateFloatAsState(
        targetValue = when (pressedButton) {
            "playpause" -> 2.2f  // Button pressed
            "previous" -> 1.6f   // Other button pressed (shrink)
            "next" -> 1.6f       // Other button pressed (shrink)
            else -> 1.8f         // Default state
        },
        animationSpec = spring(
            dampingRatio = 0.6f,
            stiffness = 500f
        ),
        label = "playpause_weight"
    )

    val nextWeight by animateFloatAsState(
        targetValue = when (pressedButton) {
            "next" -> 0.65f      // Button pressed
            "playpause" -> 0.35f // Other button pressed (shrink)
            "previous" -> 0.35f  // Other button pressed (shrink)
            else -> 0.45f        // Default state
        },
        animationSpec = spring(
            dampingRatio = 0.6f,
            stiffness = 500f
        ),
        label = "next_weight"
    )

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Previous button with weight animation
        FilledTonalButton(
            onClick = onPrevious,
            modifier = Modifier
                .weight(previousWeight)
                .height(52.dp),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            interactionSource = remember { MutableInteractionSource() }.also { interactionSource ->
                LaunchedEffect(interactionSource) {
                    interactionSource.interactions.collect { interaction ->
                        when (interaction) {
                            is PressInteraction.Press -> {
                                pressedButton = "previous"
                            }
                            is PressInteraction.Release,
                            is PressInteraction.Cancel -> {
                                pressedButton = null
                            }
                        }
                    }
                }
            }
        ) {
            Icon(
                Icons.Rounded.SkipPrevious,
                contentDescription = "Previous",
                modifier = Modifier.size(24.dp)
            )
        }

        // Play/Pause button with weight animation
        FilledTonalButton(
            onClick = onPlayPause,
            modifier = Modifier
                .weight(playPauseWeight)
                .height(56.dp),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 0.dp),
            interactionSource = remember { MutableInteractionSource() }.also { interactionSource ->
                LaunchedEffect(interactionSource) {
                    interactionSource.interactions.collect { interaction ->
                        when (interaction) {
                            is PressInteraction.Press -> {
                                pressedButton = "playpause"
                            }
                            is PressInteraction.Release,
                            is PressInteraction.Cancel -> {
                                pressedButton = null
                            }
                        }
                    }
                }
            }
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = if (isPlaying) "Pause" else "Play",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Next button with weight animation
        FilledTonalButton(
            onClick = onNext,
            modifier = Modifier
                .weight(nextWeight)
                .height(52.dp),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            interactionSource = remember { MutableInteractionSource() }.also { interactionSource ->
                LaunchedEffect(interactionSource) {
                    interactionSource.interactions.collect { interaction ->
                        when (interaction) {
                            is PressInteraction.Press -> {
                                pressedButton = "next"
                            }
                            is PressInteraction.Release,
                            is PressInteraction.Cancel -> {
                                pressedButton = null
                            }
                        }
                    }
                }
            }
        ) {
            Icon(
                Icons.Rounded.SkipNext,
                contentDescription = "Next",
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun BottomControlsRow(
    isShuffleOn: Boolean,
    repeatMode: Int, // RepeatMode enum
    onShuffleToggle: () -> Unit,
    onRepeatToggle: () -> Unit,
    onQueueClick: () -> Unit,
    onSleepTimerClick: () -> Unit,
    onLyricsClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left side controls in EXACT order: Queue, Sleep Timer, Shuffle, Lyrics, Repeat
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp), // Tighter spacing
            verticalAlignment = Alignment.CenterVertically
        ) {
            ResizableIconButton(
                onClick = onQueueClick,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    Icons.Rounded.QueueMusic,
                    contentDescription = "Queue",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(24.dp)
                )
            }

            ResizableIconButton(
                onClick = onSleepTimerClick,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    Icons.Rounded.Schedule,
                    contentDescription = "Sleep Timer",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(24.dp)
                )
            }

            ResizableIconButton(
                onClick = onShuffleToggle,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (isShuffleOn) Color.White else Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(24.dp)
                )
            }

            ResizableIconButton(
                onClick = onLyricsClick,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    Icons.Rounded.Lyrics,
                    contentDescription = "Lyrics",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(24.dp)
                )
            }

            ResizableIconButton(
                onClick = onRepeatToggle,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    when (repeatMode) {
                        1 -> Icons.Rounded.Repeat
                        2 -> Icons.Rounded.RepeatOne
                        else -> Icons.Rounded.Repeat
                    },
                    contentDescription = "Repeat",
                    tint = if (repeatMode > 0) Color.White else Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // More options (three dots menu) on the right
        ResizableIconButton(
            onClick = onMoreClick,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                Icons.Rounded.MoreVert,
                contentDescription = "More Options",
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun ParticleBackground(
    particlePhase: Float,
    dominantColor: Color,
    modifier: Modifier = Modifier
) {
    // Enhanced animated overlay to simulate particle effect with multiple layers
    val density = LocalDensity.current

    Box(modifier = modifier) {
        // Primary particle layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.3f)
                .graphicsLayer {
                    translationY = sin(particlePhase * 2 * Math.PI).toFloat() * 50f
                    rotationZ = particlePhase * 5f
                }
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            dominantColor.copy(alpha = 0.1f),
                            Color.Transparent
                        ),
                        radius = 300f
                    )
                )
        )

        // Secondary particle layer with different movement
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.2f)
                .graphicsLayer {
                    translationX = sin(particlePhase * 1.5 * Math.PI).toFloat() * 30f
                    translationY = -sin(particlePhase * 3 * Math.PI).toFloat() * 40f
                    rotationZ = -particlePhase * 3f
                }
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            dominantColor.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        radius = 400f
                    )
                )
        )

        // Tertiary subtle glow layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.15f)
                .graphicsLayer {
                    scaleX = 1f + sin(particlePhase * Math.PI).toFloat() * 0.05f
                    scaleY = 1f + sin(particlePhase * Math.PI * 1.3).toFloat() * 0.05f
                }
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            dominantColor.copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        radius = 600f
                    )
                )
        )
    }
}

private fun formatDuration(durationMs: Long): String {
    if (durationMs <= 0) return "0:00"

    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}