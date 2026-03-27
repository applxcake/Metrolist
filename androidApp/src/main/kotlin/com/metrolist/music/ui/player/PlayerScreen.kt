/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Material 3 Expressive Player Screen
 * Strictly follows design mockups with springy animations
 */

package com.metrolist.music.ui.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.metrolist.music.viewmodels.PlayerViewModel
import kotlinx.coroutines.launch

// Material 3 Expressive Colors
private val LightTeal = Color(0xFFB2EBF2)
private val DarkTeal = Color(0xFF00838F)
private val ProgressTeal = Color(0xFF00BCD4)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel = hiltViewModel(),
    onClose: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    val currentSong = uiState.currentSong
    val isPlaying = uiState.isPlaying
    val progress = uiState.progress
    val duration = uiState.duration
    val lyrics = uiState.lyrics
    val currentLyricLine = uiState.currentLyricLine
    val isLiked = uiState.isLiked
    val repeatMode = uiState.repeatMode
    val isShuffleOn = uiState.isShuffleOn

    var showLyrics by remember { mutableStateOf(false) }
    val lyricsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)

    Box(modifier = Modifier.fillMaxSize()) {
        // Full screen blurred background - album art
        currentSong?.thumbnail?.let { thumbnailUrl ->
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .blur(
                            radiusX = 120.dp,
                            radiusY = 120.dp,
                            edgeTreatment = BlurredEdgeTreatment.Rectangle,
                        ),
            )
        }

        // Gradient overlay - darker at bottom
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(
                        brush =
                            Brush.verticalGradient(
                                colors =
                                    listOf(
                                        Color.Transparent,
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.4f),
                                        Color.Black.copy(alpha = 0.75f),
                                    ),
                                startY = 0f,
                                endY = Float.POSITIVE_INFINITY,
                            ),
                    ),
        )

        // Content
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
        ) {
            // Top bar with "Now Playing" and artist
            TopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Now Playing",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                        )
                        currentSong?.let { song ->
                            Text(
                                text = song.artists.firstOrNull()?.name ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f),
                            )
                        }
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = Color.White,
                    ),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.weight(0.3f))

            // Album art - positioned higher up, smaller than before
            currentSong?.let { song ->
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth(0.75f)
                            .aspectRatio(1f)
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(24.dp))
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = { viewModel.togglePlayPause() })
                            },
                ) {
                    AsyncImage(
                        model = song.thumbnail,
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.4f))

            // Song info and controls container
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Song title row with like/share buttons
                currentSong?.let { song ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .pointerInput(Unit) {
                                    detectHorizontalDragGestures { change, dragAmount ->
                                        change.consume()
                                        if (dragAmount < -50) {
                                            viewModel.next()
                                        } else if (dragAmount > 50) {
                                            viewModel.previous()
                                        }
                                    }
                                },
                        verticalAlignment = Alignment.Top,
                    ) {
                        // Song info - left side
                        Column(
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = song.title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = song.artists.joinToString(", ") { it.name },
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                // Verified badge
                                Box(
                                    modifier =
                                        Modifier
                                            .padding(start = 6.dp)
                                            .size(14.dp)
                                            .background(Color.White.copy(alpha = 0.9f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "✓",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.Black,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.sp,
                                    )
                                }
                            }
                        }

                        // Action buttons - right side
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            SpringyIconButton(
                                onClick = { viewModel.toggleLike() },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = if (isLiked) "Unlike" else "Like",
                                    tint = if (isLiked) ProgressTeal else Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }

                            SpringyIconButton(
                                onClick = { viewModel.shareSong() },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Share",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Material 3 Expressive Wave Progress Bar
                ExpressiveProgressBar(
                    progress = progress,
                    duration = duration,
                    isPlaying = isPlaying,
                    onSeek = { viewModel.seekTo(it) },
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Playback controls - Material 3 Expressive style
                ExpressivePlaybackControls(
                    isPlaying = isPlaying,
                    isShuffleOn = isShuffleOn,
                    repeatMode = repeatMode,
                    onPlayPause = { viewModel.togglePlayPause() },
                    onNext = { viewModel.next() },
                    onPrevious = { viewModel.previous() },
                    onShuffleToggle = { viewModel.toggleShuffle() },
                    onRepeatToggle = { viewModel.toggleRepeat() },
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Segmented bottom action bar
                SegmentedActionBar(
                    onQueueClick = { /* Show queue */ },
                    onLyricsClick = {
                        coroutineScope.launch {
                            showLyrics = true
                            lyricsSheetState.show()
                        }
                    },
                    onMoreClick = { /* Show more options */ },
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        // Lyrics bottom sheet
        if (showLyrics) {
            ModalBottomSheet(
                onDismissRequest = { showLyrics = false },
                sheetState = lyricsSheetState,
                containerColor = Color.Black.copy(alpha = 0.95f),
                modifier = Modifier.fillMaxSize(),
            ) {
                LyricsContent(
                    lyrics = lyrics,
                    currentLineIndex = currentLyricLine,
                    onDismiss = {
                        coroutineScope.launch {
                            lyricsSheetState.hide()
                            showLyrics = false
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun SpringyIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.85f else 1f,
        animationSpec =
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow,
            ),
        label = "springy_scale",
    )

    Box(
        modifier =
            modifier
                .scale(scale)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun ExpressiveProgressBar(
    progress: Float,
    duration: Long,
    isPlaying: Boolean,
    onSeek: (Float) -> Unit,
) {
    var sliderPosition by remember { mutableFloatStateOf(progress) }
    var isDragging by remember { mutableStateOf(false) }
    var wavePhase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(progress) {
        if (!isDragging) sliderPosition = progress
    }

    // Animate wave when playing
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            while (true) {
                wavePhase += 0.15f
                kotlinx.coroutines.delay(16) // ~60fps
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Wave progress bar
        androidx.compose.foundation.Canvas(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            val newProgress = (sliderPosition + dragAmount / size.width).coerceIn(0f, 1f)
                            sliderPosition = newProgress
                            isDragging = true
                        }
                    }.pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val newProgress = (offset.x / size.width).coerceIn(0f, 1f)
                            sliderPosition = newProgress
                            onSeek(newProgress)
                        }
                    },
        ) {
            val width = size.width
            val height = size.height
            val centerY = height / 2
            val progressWidth = width * sliderPosition

            // Draw background line
            drawLine(
                color = Color.White.copy(alpha = 0.3f),
                start =
                    androidx.compose.ui.geometry
                        .Offset(0f, centerY),
                end =
                    androidx.compose.ui.geometry
                        .Offset(width, centerY),
                strokeWidth = 3f,
            )

            // Draw wave progress
            if (progressWidth > 0) {
                val path =
                    androidx.compose.ui.graphics
                        .Path()
                path.moveTo(0f, centerY)

                for (x in 0..progressWidth.toInt() step 4) {
                    val waveY =
                        if (isPlaying) {
                            centerY + kotlin.math.sin((x * 0.05f) + wavePhase) * 4f
                        } else {
                            centerY
                        }
                    path.lineTo(x.toFloat(), waveY)
                }
                path.lineTo(progressWidth, centerY)

                drawPath(
                    path = path,
                    color = ProgressTeal,
                    style =
                        androidx.compose.ui.graphics.drawscope
                            .Stroke(width = 4f),
                )

                // Draw progress head
                drawCircle(
                    color = ProgressTeal,
                    radius = 6f,
                    center =
                        androidx.compose.ui.geometry
                            .Offset(progressWidth, centerY),
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Time labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatDuration((sliderPosition * duration).toLong()),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.9f),
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = formatDuration(duration),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.9f),
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun ExpressivePlaybackControls(
    isPlaying: Boolean,
    isShuffleOn: Boolean,
    repeatMode: Int,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onShuffleToggle: () -> Unit,
    onRepeatToggle: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Shuffle button (small)
        SpringyIconButton(
            onClick = onShuffleToggle,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Shuffle,
                contentDescription = "Shuffle",
                tint = if (isShuffleOn) ProgressTeal else Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp),
            )
        }

        // Previous button - circular, light teal
        SpringyControlButton(
            onClick = onPrevious,
            backgroundColor = LightTeal,
            contentColor = Color.Black,
            modifier = Modifier.size(64.dp),
        ) {
            Icon(
                imageVector = Icons.Default.SkipPrevious,
                contentDescription = "Previous",
                modifier = Modifier.size(28.dp),
            )
        }

        // Play/Pause button - large pill, dark teal
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (isPressed) 0.92f else 1f,
            animationSpec =
                spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                ),
            label = "play_button_scale",
        )

        Box(
            modifier =
                Modifier
                    .scale(scale)
                    .height(64.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .background(DarkTeal)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onPlayPause,
                    ).padding(horizontal = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = if (isPlaying) "Pause" else "Play",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Next button - circular, light teal
        SpringyControlButton(
            onClick = onNext,
            backgroundColor = LightTeal,
            contentColor = Color.Black,
            modifier = Modifier.size(64.dp),
        ) {
            Icon(
                imageVector = Icons.Default.SkipNext,
                contentDescription = "Next",
                modifier = Modifier.size(28.dp),
            )
        }

        // Repeat button (small)
        SpringyIconButton(
            onClick = onRepeatToggle,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector =
                    when (repeatMode) {
                        1 -> Icons.Default.RepeatOne
                        else -> Icons.Default.Repeat
                    },
                contentDescription = "Repeat",
                tint = if (repeatMode != 0) ProgressTeal else Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SpringyControlButton(
    onClick: () -> Unit,
    backgroundColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec =
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow,
            ),
        label = "control_button_scale",
    )

    Box(
        modifier =
            modifier
                .scale(scale)
                .clip(CircleShape)
                .background(backgroundColor)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.ProvideTextStyle(
            value = MaterialTheme.typography.bodyLarge.copy(color = contentColor),
        ) {
            content()
        }
    }
}

@Composable
private fun SegmentedActionBar(
    onQueueClick: () -> Unit,
    onLyricsClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left segmented buttons
        Row(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White.copy(alpha = 0.15f)),
        ) {
            // Queue button
            Box(
                modifier =
                    Modifier
                        .size(44.dp)
                        .clickable(onClick = onQueueClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = "Queue",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(22.dp),
                )
            }

            // Divider
            Box(
                modifier =
                    Modifier
                        .width(1.dp)
                        .height(24.dp)
                        .background(Color.White.copy(alpha = 0.2f))
                        .align(Alignment.CenterVertically),
            )

            // Lyrics button
            Box(
                modifier =
                    Modifier
                        .size(44.dp)
                        .clickable(onClick = onLyricsClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lyrics,
                    contentDescription = "Lyrics",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        // More options button - circular
        SpringyIconButton(
            onClick = onMoreClick,
            modifier = Modifier.size(44.dp),
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "More",
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun LyricsContent(
    lyrics: List<PlayerViewModel.LyricLineUiModel>,
    currentLineIndex: Int,
    onDismiss: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(24.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Lyrics",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )

            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Back",
                    tint = Color.White,
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Lyrics content
        if (lyrics.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No lyrics available",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.6f),
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                lyrics.forEachIndexed { index, line ->
                    val isCurrentLine = index == currentLineIndex
                    val alpha =
                        when {
                            isCurrentLine -> 1f
                            index < currentLineIndex -> 0.3f
                            else -> 0.6f
                        }

                    val scale by animateFloatAsState(
                        targetValue = if (isCurrentLine) 1.05f else 1f,
                        animationSpec =
                            spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessLow,
                            ),
                        label = "lyric_scale",
                    )

                    Text(
                        text = line.text,
                        style =
                            if (isCurrentLine) {
                                MaterialTheme.typography.titleLarge
                            } else {
                                MaterialTheme.typography.bodyLarge
                            },
                        color = Color.White.copy(alpha = alpha),
                        fontWeight = if (isCurrentLine) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Start,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                },
                    )
                }
            }
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
