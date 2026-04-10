/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOn
import androidx.compose.material.icons.outlined.RepeatOneOn
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.ShuffleOn
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.koin.compose.viewmodel.koinViewModel
import coil3.compose.AsyncImage
import com.metrolist.music.R
import com.metrolist.music.playback.LocalPlayerConnection
import com.metrolist.music.ui.menu.PlayerMenu
import com.metrolist.music.viewmodels.PlayerViewModel
import kotlinx.coroutines.launch

enum class PlayerBackgroundStyle {
    DEFAULT,
    GRADIENT,
    BLUR,
}

@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel = koinViewModel(),
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
) {
    val playerConnection = LocalPlayerConnection.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val uiState by viewModel.uiState.collectAsState()
    val currentSong = uiState.currentSong
    val isPlaying = uiState.isPlaying
    val progress = uiState.progress
    val duration = uiState.duration
    val repeatMode = uiState.repeatMode
    val isShuffleOn = uiState.isShuffleOn
    val isLiked = uiState.isLiked
    val dominantColor = uiState.dominantColor
    val gradientColors = uiState.gradientColors

    var showPlayerMenu by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var sliderValue by remember { mutableFloatStateOf(0f) }
    var isDraggingSlider by remember { mutableStateOf(false) }

    val isSystemInDarkTheme = isSystemInDarkTheme()
    /* TODO: do not hardcode this */
    val playerBackground = PlayerBackgroundStyle.DEFAULT

    val textBackgroundColor by animateColorAsState(
        targetValue =
            when (playerBackground) {
                PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.onBackground
                PlayerBackgroundStyle.BLUR -> Color.White
                PlayerBackgroundStyle.GRADIENT -> Color.White
            },
        label = "TextBackgroundColor",
    )

    val (textButtonColor, iconButtonColor) =
        when (playerBackground) {
            PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT -> Pair(Color.White, Color.Black)
            PlayerBackgroundStyle.DEFAULT -> if (isSystemInDarkTheme) Pair(Color.White, Color.Black) else Pair(Color.Black, Color.White)
        }

    val (sideButtonContainerColor, sideButtonContentColor) =
        when (playerBackground) {
            PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT -> Pair(Color.White.copy(alpha = 0.2f), Color.White)
            PlayerBackgroundStyle.DEFAULT -> Pair(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface)
        }

    LaunchedEffect(progress, isDraggingSlider) {
        if (!isDraggingSlider) sliderValue = progress
    }

    val backgroundColor =
        when (playerBackground) {
            PlayerBackgroundStyle.BLUR, PlayerBackgroundStyle.GRADIENT -> MaterialTheme.colorScheme.surfaceContainer
            PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.surface
        }

    val gradientColorStops =
        remember(gradientColors) {
            if (gradientColors.size >= 3) {
                arrayOf(
                    0.0f to gradientColors[0],
                    0.5f to gradientColors[1],
                    1.0f to gradientColors[2],
                )
            } else if (gradientColors.isNotEmpty()) {
                arrayOf(
                    0.0f to gradientColors[0],
                    0.6f to gradientColors[0].copy(alpha = 0.7f),
                    1.0f to Color.Black,
                )
            } else {
                emptyArray()
            }
        }

    val backgroundAlpha by animateFloatAsState(
        targetValue = if (currentSong != null) 1f else 0f,
        animationSpec = tween(durationMillis = 800),
        label = "backgroundAlpha",
    )

    var dragOffset by remember { mutableFloatStateOf(0f) }
    val dismissThreshold = 200f

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(backgroundColor)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragOffset > dismissThreshold) onClose()
                            dragOffset = 0f
                        },
                        onVerticalDrag = { _, dragAmount ->
                            dragOffset += dragAmount
                        },
                    )
                },
    ) {
        if (gradientColorStops.isNotEmpty()) {
            AnimatedContent(
                targetState = gradientColorStops,
                transitionSpec = { fadeIn(tween(800)) togetherWith fadeOut(tween(800)) },
                label = "gradientBackground",
            ) { stops ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .alpha(backgroundAlpha)
                        .background(Brush.verticalGradient(colorStops = stops))
                        .background(Color.Black.copy(alpha = 0.2f)),
                )
            }
        }

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(horizontal = 24.dp)
                    .padding(top = 16.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                if (currentSong?.thumbnail != null) {
                    AsyncImage(
                        model = currentSong.thumbnail,
                        contentDescription = "Album Art",
                        modifier =
                            Modifier
                                .size(300.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .then(
                                    with(sharedTransitionScope) {
                                        Modifier.sharedElement(
                                            sharedContentState = rememberSharedContentState(key = "album_art"),
                                            animatedVisibilityScope = animatedVisibilityScope,
                                        )
                                    }
                                ),
                        contentScale = ContentScale.Crop,
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = currentSong?.title ?: "Unknown",
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "titleAnimation",
                    ) { title ->
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = textBackgroundColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .basicMarquee()
                                .then(
                                    with(sharedTransitionScope) {
                                        Modifier.sharedElement(
                                            sharedContentState = rememberSharedContentState(key = "song_title"),
                                            animatedVisibilityScope = animatedVisibilityScope,
                                        )
                                    }
                                ),
                        )
                    }
                    Text(
                        text = currentSong?.artists?.joinToString(", ") { it.name } ?: "Unknown Artist",
                        style = MaterialTheme.typography.titleMedium,
                        color = textBackgroundColor.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = with(sharedTransitionScope) {
                            Modifier.sharedElement(
                                sharedContentState = rememberSharedContentState(key = "artist_name"),
                                animatedVisibilityScope = animatedVisibilityScope,
                            )
                        },
                    )
                }

                /* TODO: make these work */
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledIconButton(
                        onClick = { viewModel.shareSong() },
                        shape = RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp, topEnd = 3.dp, bottomEnd = 3.dp),
                        colors =
                            IconButtonDefaults.filledIconButtonColors(
                                containerColor = textButtonColor,
                                contentColor = iconButtonColor,
                            ),
                        modifier = Modifier.size(42.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Share,
                            contentDescription = "Share",
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    FilledIconButton(
                        onClick = { viewModel.toggleLike() },
                        shape = RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 50.dp, bottomEnd = 50.dp),
                        colors =
                            IconButtonDefaults.filledIconButtonColors(
                                containerColor = textButtonColor,
                                contentColor = iconButtonColor,
                            ),
                        modifier = Modifier.size(42.dp),
                    ) {
                        Icon(
                            if (isLiked) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isLiked) "Unlike" else "Like",
                            modifier = Modifier.size(24.dp),
                            tint = if (isLiked) MaterialTheme.colorScheme.error else iconButtonColor,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Slider(
                value = sliderValue,
                onValueChange = { newValue ->
                    if (!isDraggingSlider) isDraggingSlider = true
                    sliderValue = newValue
                },
                onValueChangeFinished = {
                    viewModel.seekTo(sliderValue)
                    isDraggingSlider = false
                },
                modifier = Modifier.fillMaxWidth(),
                colors =
                    SliderDefaults.colors(
                        thumbColor = textBackgroundColor,
                        activeTrackColor = textBackgroundColor,
                        inactiveTrackColor = textBackgroundColor.copy(alpha = 0.3f),
                    ),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatTime((sliderValue * duration).toLong()),
                    style = MaterialTheme.typography.labelMedium,
                    color = textBackgroundColor,
                )
                Text(
                    text = formatTime(duration),
                    style = MaterialTheme.typography.labelMedium,
                    color = textBackgroundColor,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Playback controls - previous/play/next with animated weights
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val playPauseInteractionSource = remember { MutableInteractionSource() }
                val backInteractionSource = remember { MutableInteractionSource() }
                val nextInteractionSource = remember { MutableInteractionSource() }

                val isPlayPausePressed by playPauseInteractionSource.collectIsPressedAsState()
                val isBackPressed by backInteractionSource.collectIsPressedAsState()
                val isNextPressed by nextInteractionSource.collectIsPressedAsState()

                val playPauseWeight by animateFloatAsState(
                    targetValue =
                        if (isPlayPausePressed) {
                            1.9f
                        } else if (isBackPressed || isNextPressed) {
                            1.1f
                        } else {
                            1.3f
                        },
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                    label = "playPauseWeight",
                )
                val backButtonWeight by animateFloatAsState(
                    targetValue =
                        if (isBackPressed) {
                            0.65f
                        } else if (isPlayPausePressed) {
                            0.35f
                        } else {
                            0.45f
                        },
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                    label = "backButtonWeight",
                )
                val nextButtonWeight by animateFloatAsState(
                    targetValue =
                        if (isNextPressed) {
                            0.65f
                        } else if (isPlayPausePressed) {
                            0.35f
                        } else {
                            0.45f
                        },
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                    label = "nextButtonWeight",
                )

                FilledIconButton(
                    onClick = { viewModel.previous() },
                    shape = RoundedCornerShape(50),
                    interactionSource = backInteractionSource,
                    colors =
                        IconButtonDefaults.filledIconButtonColors(
                            containerColor = sideButtonContainerColor,
                            contentColor = sideButtonContentColor,
                        ),
                    modifier = Modifier.height(68.dp).weight(backButtonWeight),
                ) {
                    Icon(
                        Icons.Outlined.SkipPrevious,
                        contentDescription = "Previous",
                        modifier = Modifier.size(32.dp),
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                FilledIconButton(
                    onClick = { viewModel.togglePlayPause() },
                    shape = RoundedCornerShape(50),
                    interactionSource = playPauseInteractionSource,
                    colors =
                        IconButtonDefaults.filledIconButtonColors(
                            containerColor = textButtonColor,
                            contentColor = iconButtonColor,
                        ),
                    modifier = Modifier.height(68.dp).weight(playPauseWeight),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Image(
                            if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(iconButtonColor),
                            modifier = Modifier.size(32.dp),
                        )

                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isPlaying) "Pause" else "Play",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                FilledIconButton(
                    onClick = { viewModel.next() },
                    shape = RoundedCornerShape(50),
                    interactionSource = nextInteractionSource,
                    colors =
                        IconButtonDefaults.filledIconButtonColors(
                            containerColor = sideButtonContainerColor,
                            contentColor = sideButtonContentColor,
                        ),
                    modifier = Modifier.height(68.dp).weight(nextButtonWeight),
                ) {
                    Icon(
                        Icons.Outlined.SkipNext,
                        contentDescription = "Next",
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Bottom button group: queue, sleep timer, shuffle, lyrics, repeat + three dot menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Grouped buttons (queue, sleep timer, shuffle, lyrics, repeat)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Queue button - transparent bg, fills white when selected
                    Box(
                        modifier =
                            Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(if (showQueue) textButtonColor else Color.Transparent)
                                .clickable { showQueue = !showQueue },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.QueueMusic,
                            contentDescription = "Queue",
                            modifier = Modifier.size(24.dp),
                            tint = if (showQueue) iconButtonColor else textBackgroundColor,
                        )
                    }

                    // Sleep timer button
                    Box(
                        modifier =
                            Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(if (showSleepTimer) textButtonColor else Color.Transparent)
                                .clickable { showSleepTimer = !showSleepTimer },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.Timer,
                            contentDescription = "Sleep Timer",
                            modifier = Modifier.size(24.dp),
                            tint = if (showSleepTimer) iconButtonColor else textBackgroundColor,
                        )
                    }

                    // Shuffle button
                    Box(
                        modifier =
                            Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(if (isShuffleOn) textButtonColor else Color.Transparent)
                                .clickable { viewModel.toggleShuffle() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (isShuffleOn) Icons.Outlined.ShuffleOn else Icons.Outlined.Shuffle,
                            contentDescription = "Shuffle",
                            modifier = Modifier.size(24.dp),
                            tint = if (isShuffleOn) iconButtonColor else textBackgroundColor,
                        )
                    }

                    // Lyrics button
                    Box(
                        modifier =
                            Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(if (showLyrics) textButtonColor else Color.Transparent)
                                .clickable { showLyrics = !showLyrics },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.Lyrics,
                            contentDescription = "Lyrics",
                            modifier = Modifier.size(24.dp),
                            tint = if (showLyrics) iconButtonColor else textBackgroundColor,
                        )
                    }

                    // Repeat button
                    Box(
                        modifier =
                            Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(if (repeatMode > 0) textButtonColor else Color.Transparent)
                                .clickable { viewModel.toggleRepeat() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            when (repeatMode) {
                                1 -> Icons.Outlined.RepeatOneOn
                                2 -> Icons.Outlined.RepeatOn
                                else -> Icons.Outlined.Repeat
                            },
                            contentDescription = "Repeat",
                            modifier = Modifier.size(24.dp),
                            tint = if (repeatMode > 0) iconButtonColor else textBackgroundColor,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Three dot menu (vertical, spaced out from grouped buttons) - transparent, filled on hover
                Box(
                    modifier =
                        Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.Transparent)
                            .clickable { showPlayerMenu = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        Icons.Outlined.MoreVert,
                        contentDescription = "More",
                        colorFilter = ColorFilter.tint(textBackgroundColor),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        if (showPlayerMenu) {
            PlayerMenu(
                playerViewModel = viewModel,
                onDismiss = { showPlayerMenu = false },
            )
        }
    }
}

private fun formatTime(timeMs: Long): String {
    val totalSeconds = (timeMs / 1000).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
