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
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.koin.compose.viewmodel.koinViewModel
import coil3.compose.AsyncImage
import com.metrolist.music.playback.LocalPlayerConnection
import com.metrolist.music.ui.menu.PlayerMenu
import com.metrolist.music.viewmodels.PlayerViewModel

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
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        modifier = Modifier.size(42.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = "Share",
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    FilledIconButton(
                        onClick = { viewModel.toggleLike() },
                        shape = RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 50.dp, bottomEnd = 50.dp),
                        colors =
                            IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        modifier = Modifier.size(42.dp),
                    ) {
                        Icon(
                            if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isLiked) "Unlike" else "Like",
                            modifier = Modifier.size(24.dp),
                            tint = if (isLiked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimary,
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
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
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

            @OptIn(ExperimentalMaterial3ExpressiveApi::class)
            ButtonGroup(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween, Alignment.CenterHorizontally),
            ) {
                val backInteractionSource = remember { MutableInteractionSource() }
                val playPauseInteractionSource = remember { MutableInteractionSource() }
                val nextInteractionSource = remember { MutableInteractionSource() }

                FilledTonalButton(
                    onClick = { viewModel.previous() },
                    modifier = Modifier.height(92.dp).weight(0.8f).animateWidth(backInteractionSource),
                    shape = RoundedCornerShape(46.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = sideButtonContainerColor,
                        contentColor = sideButtonContentColor,
                    ),
                    interactionSource = backInteractionSource,
                ) {
                    Icon(
                        Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        modifier = Modifier.size(32.dp),
                    )
                }

                ToggleButton(
                    checked = isPlaying,
                    onCheckedChange = { viewModel.togglePlayPause() },
                    modifier = Modifier.height(92.dp).weight(2.2f).animateWidth(playPauseInteractionSource),
                    shapes = ButtonGroupDefaults.connectedMiddleButtonShapes(),
                    colors = ToggleButtonDefaults.toggleButtonColors(
                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    interactionSource = playPauseInteractionSource,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(
                            if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                        )

                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isPlaying) "Pause" else "Play",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                FilledTonalButton(
                    onClick = { viewModel.next() },
                    modifier = Modifier.height(92.dp).weight(0.8f).animateWidth(nextInteractionSource),
                    shape = RoundedCornerShape(46.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = sideButtonContainerColor,
                        contentColor = sideButtonContentColor,
                    ),
                    interactionSource = nextInteractionSource,
                ) {
                    Icon(
                        Icons.Rounded.SkipNext,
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
                @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                ButtonGroup(
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                ) {
                    val queueInteractionSource = remember { MutableInteractionSource() }
                    val sleepInteractionSource = remember { MutableInteractionSource() }
                    val shuffleInteractionSource = remember { MutableInteractionSource() }
                    val lyricsInteractionSource = remember { MutableInteractionSource() }
                    val repeatInteractionSource = remember { MutableInteractionSource() }

                    // Queue button
                    ToggleButton(
                        checked = showQueue,
                        onCheckedChange = { showQueue = it },
                        modifier = Modifier.height(48.dp).animateWidth(queueInteractionSource),
                        interactionSource = queueInteractionSource,
                        shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                        colors = ToggleButtonDefaults.toggleButtonColors(
                            checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = "Queue",
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Sleep timer button
                    ToggleButton(
                        checked = showSleepTimer,
                        onCheckedChange = { showSleepTimer = it },
                        modifier = Modifier.height(48.dp).animateWidth(sleepInteractionSource),
                        interactionSource = sleepInteractionSource,
                        shapes = ButtonGroupDefaults.connectedMiddleButtonShapes(),
                        colors = ToggleButtonDefaults.toggleButtonColors(
                            checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    ) {
                        Icon(
                            Icons.Rounded.Timer,
                            contentDescription = "Sleep Timer",
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Shuffle button
                    ToggleButton(
                        checked = isShuffleOn,
                        onCheckedChange = { viewModel.toggleShuffle() },
                        modifier = Modifier.height(48.dp).animateWidth(shuffleInteractionSource),
                        interactionSource = shuffleInteractionSource,
                        shapes = ButtonGroupDefaults.connectedMiddleButtonShapes(),
                        colors = ToggleButtonDefaults.toggleButtonColors(
                            checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    ) {
                        Icon(
                            Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (isShuffleOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Lyrics button
                    ToggleButton(
                        checked = showLyrics,
                        onCheckedChange = { showLyrics = it },
                        modifier = Modifier.height(48.dp).animateWidth(lyricsInteractionSource),
                        interactionSource = lyricsInteractionSource,
                        shapes = ButtonGroupDefaults.connectedMiddleButtonShapes(),
                        colors = ToggleButtonDefaults.toggleButtonColors(
                            checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    ) {
                        Icon(
                            Icons.Rounded.Lyrics,
                            contentDescription = "Lyrics",
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Repeat button
                    ToggleButton(
                        checked = repeatMode > 0,
                        onCheckedChange = { viewModel.toggleRepeat() },
                        modifier = Modifier.height(48.dp).animateWidth(repeatInteractionSource),
                        interactionSource = repeatInteractionSource,
                        shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                        colors = ToggleButtonDefaults.toggleButtonColors(
                            checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    ) {
                        Icon(
                            when (repeatMode) {
                                1 -> Icons.Rounded.RepeatOne
                                else -> Icons.Rounded.Repeat
                            },
                            contentDescription = "Repeat",
                            tint = if (repeatMode > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Three dot menu
                IconButton(
                    onClick = { showPlayerMenu = true },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = "More",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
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
