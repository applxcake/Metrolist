/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.player

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import coil3.compose.AsyncImage
import com.metrolist.music.R
import com.metrolist.music.constants.QueuePeekHeight
import com.metrolist.music.ui.component.BottomSheet
import com.metrolist.music.ui.component.BottomSheetState
import com.metrolist.music.ui.component.collapsedAnchor
import com.metrolist.music.ui.component.rememberBottomSheetState
import com.metrolist.music.ui.components.lyrics.LyricsView
import com.metrolist.music.ui.menu.PlayerMenu
import com.metrolist.music.viewmodels.PlayerViewModel
import com.metrolist.shared.settings.Settings
import org.koin.compose.viewmodel.koinViewModel

enum class PlayerBackgroundStyle {
    DEFAULT,
    GRADIENT,
    BLUR,
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerScreen(
    bottomSheetState: BottomSheetState,
    onClose: () -> Unit = {},
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val currentSong = uiState.currentSong
    val isPlaying = uiState.isPlaying
    val progress = uiState.progress
    val duration = uiState.duration
    val repeatMode = uiState.repeatMode
    val isShuffleOn = uiState.isShuffleOn
    val queueItems = uiState.queueItems
    val currentQueueIndex = uiState.currentQueueIndex
    val isQueueLoading = uiState.isQueueLoading
    val isLiked = uiState.isLiked
    val gradientColors = uiState.gradientColors

    var showPlayerMenu by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var sliderValue by remember { mutableFloatStateOf(0f) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var showLyricsOverflowMenu by remember { mutableStateOf(false) }

    BackHandler {
        onClose()
    }

    val isSystemInDarkTheme = isSystemInDarkTheme()
    // TODO: do not hardcode this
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

    var lastFetchedSongId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentSong?.id, uiState.isLyricsVisible) {
        if (uiState.isLyricsVisible && currentSong != null) {
            if (lastFetchedSongId != currentSong.id) {
                lastFetchedSongId = currentSong.id
                viewModel.loadLyrics(
                    songId = currentSong.id,
                    title = currentSong.title,
                    artist = currentSong.artists.firstOrNull()?.name ?: "Unknown",
                    duration = currentSong.duration,
                    album = currentSong.album,
                    providerOrder = Settings.shared.lyricsProviderOrder,
                    enabledProviders = Settings.shared.lyricsEnabledProviders,
                )
            }
        }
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
        targetValue = bottomSheetState.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 800),
        label = "backgroundAlpha",
    )

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
    ) {
        val maxHeight = this.maxHeight
        val navigationBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val queuePeekHeight = QueuePeekHeight + navigationBarBottomPadding

        val queueSheetState =
            rememberBottomSheetState(
                dismissedBound = queuePeekHeight,
                collapsedBound = queuePeekHeight + 1.dp,
                expandedBound = maxHeight,
                initialAnchor = collapsedAnchor,
            )

        Box(
            modifier = Modifier.fillMaxSize(),
        ) {
            // Background
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(backgroundColor),
            )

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

            // Main player content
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
                    AnimatedContent(
                        targetState = uiState.isLyricsVisible,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "lyricsToggle",
                    ) { showLyrics ->
                        if (showLyrics) {
                            LyricsView(
                                lyrics = uiState.lyrics,
                                provider = uiState.lyricsProvider,
                                currentPosition = (progress * duration).toLong(),
                                onSeek = viewModel::seekToPosition,
                                isLoading = uiState.isLyricsLoading,
                            )
                        } else {
                            if (currentSong?.thumbnail != null) {
                                AsyncImage(
                                    model = currentSong.thumbnail,
                                    contentDescription = "Album Art",
                                    modifier =
                                        Modifier
                                            .size(300.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .graphicsLayer {
                                                val scale = lerp(0.8f, 1f, bottomSheetState.progress)
                                                scaleX = scale
                                                scaleY = scale
                                            },
                                    contentScale = ContentScale.Crop,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Always show album art next to title if lyrics are visible
                        AnimatedVisibility(
                            visible = uiState.isLyricsVisible && currentSong?.thumbnail != null,
                            enter = fadeIn() + expandHorizontally(),
                            exit = fadeOut() + shrinkHorizontally(),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = currentSong?.thumbnail,
                                    contentDescription = "Small Art",
                                    modifier =
                                        Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                        }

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
                                    modifier = Modifier.basicMarquee(),
                                )
                            }
                            Text(
                                text = currentSong?.artists?.joinToString(", ") { it.name } ?: "Unknown Artist",
                                style = MaterialTheme.typography.titleMedium,
                                color = textBackgroundColor.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (uiState.isLyricsVisible) {
                            // Expand/Collapse Button
                            FilledIconButton(
                                onClick = { viewModel.setLyricsExpanded(!uiState.isLyricsExpanded) },
                                shape = RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp, topEnd = 3.dp, bottomEnd = 3.dp),
                                colors =
                                    IconButtonDefaults.filledIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                modifier = Modifier.size(42.dp),
                            ) {
                                Icon(
                                    if (uiState.isLyricsExpanded) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                    contentDescription = "Expand",
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            // More Lyrics Options Button
                            Box {
                                FilledIconButton(
                                    onClick = { showLyricsOverflowMenu = true },
                                    shape = RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 50.dp, bottomEnd = 50.dp),
                                    colors =
                                        IconButtonDefaults.filledIconButtonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                    modifier = Modifier.size(42.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.MoreVert,
                                        contentDescription = "More options",
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                                DropdownMenu(
                                    expanded = showLyricsOverflowMenu,
                                    onDismissRequest = { showLyricsOverflowMenu = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.refetch)) },
                                        onClick = {
                                            showLyricsOverflowMenu = false
                                            currentSong?.let { song ->
                                                viewModel.loadLyrics(
                                                    songId = song.id,
                                                    title = song.title,
                                                    artist = song.artists.firstOrNull()?.name ?: "Unknown",
                                                    duration = song.duration,
                                                    album = song.album,
                                                    providerOrder = Settings.shared.lyricsProviderOrder,
                                                    enabledProviders = Settings.shared.lyricsEnabledProviders,
                                                    skipCache = true,
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                        } else {
                            // Original Share/Like buttons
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

                val controlsVisible = !uiState.isLyricsExpanded || !Settings.shared.lyricsHideStatusBarInFullscreen
                AnimatedVisibility(
                    visible = controlsVisible,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(24.dp))

                        PlaybackControlCluster(
                            isPlaying = isPlaying,
                            sideButtonContainerColor = sideButtonContainerColor,
                            sideButtonContentColor = sideButtonContentColor,
                            onPrevious = viewModel::previous,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onNext = viewModel::next,
                            showLabel = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Spacer(modifier = Modifier.height(32.dp))
                    }
                }

                // Spacer for queue sheet collapsed content
                AnimatedVisibility(visible = !uiState.isLyricsExpanded) {
                    Spacer(modifier = Modifier.height(QueuePeekHeight))
                }
            }

            // Nested Queue BottomSheet
            AnimatedVisibility(
                visible = !uiState.isLyricsExpanded,
                enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { it }),
            ) {
                BottomSheet(
                    state = queueSheetState,
                    modifier = Modifier.fillMaxSize(),
                    background = {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .background(Color.Transparent),
                        )
                    },
                    onDismiss = null,
                    collapsedContent = {
                        BottomControlButtons(
                            showSleepTimer = showSleepTimer,
                            onShowSleepTimerChange = { show -> showSleepTimer = show },
                            isShuffleOn = isShuffleOn,
                            onToggleShuffle = viewModel::toggleShuffle,
                            repeatMode = repeatMode,
                            onToggleRepeat = viewModel::toggleRepeat,
                            navigationBarBottomPadding = navigationBarBottomPadding,
                            onOpenQueue = { queueSheetState.expandSoft() },
                            onShowPlayerMenu = { showPlayerMenu = true },
                            isLyricsVisible = uiState.isLyricsVisible,
                            onIsLyricsVisibleChange = { visible -> viewModel.setLyricsVisible(visible) },
                        )
                    },
                ) {
                    QueueScreen(
                        onClose = { queueSheetState.collapseSoft() },
                        onNavigateToAlbum = onNavigateToAlbum,
                        onNavigateToArtist = onNavigateToArtist,
                        modifier = Modifier.fillMaxSize(),
                        nestedScrollConnection = queueSheetState.preUpPostDownNestedScrollConnection,
                    )
                }
            }

            if (showPlayerMenu) {
                PlayerMenu(
                    playerViewModel = viewModel,
                    onDismiss = { showPlayerMenu = false },
                    onNavigateToArtist = onNavigateToArtist,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BottomControlButtons(
    showSleepTimer: Boolean,
    onShowSleepTimerChange: (Boolean) -> Unit,
    isShuffleOn: Boolean,
    onToggleShuffle: () -> Unit,
    repeatMode: Int,
    onToggleRepeat: () -> Unit,
    navigationBarBottomPadding: Dp,
    onOpenQueue: () -> Unit,
    onShowPlayerMenu: () -> Unit,
    isLyricsVisible: Boolean,
    onIsLyricsVisibleChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bottomSpatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val bottomBarInteractionSource = remember { MutableInteractionSource() }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(QueuePeekHeight + navigationBarBottomPadding)
                .clickable(
                    indication = null,
                    interactionSource = bottomBarInteractionSource,
                    onClick = onOpenQueue,
                ),
    ) {
        Row(
            modifier =
                Modifier
                    .matchParentSize()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = navigationBarBottomPadding),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ButtonGroup(
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                val queueInteractionSource = remember { MutableInteractionSource() }
                val sleepInteractionSource = remember { MutableInteractionSource() }
                val shuffleInteractionSource = remember { MutableInteractionSource() }
                val lyricsInteractionSource = remember { MutableInteractionSource() }
                val repeatInteractionSource = remember { MutableInteractionSource() }

                val isQueuePressed by queueInteractionSource.collectIsPressedAsState()
                val queueScale by animateFloatAsState(
                    targetValue = if (isQueuePressed) 0.9f else 1f,
                    animationSpec = bottomSpatialSpec,
                    label = "queueScale",
                )
                val isSleepPressed by sleepInteractionSource.collectIsPressedAsState()
                val sleepScale by animateFloatAsState(
                    targetValue = if (isSleepPressed) 0.9f else 1f,
                    animationSpec = bottomSpatialSpec,
                    label = "sleepScale",
                )
                val isShufflePressed by shuffleInteractionSource.collectIsPressedAsState()
                val shuffleScale by animateFloatAsState(
                    targetValue = if (isShufflePressed) 0.9f else 1f,
                    animationSpec = bottomSpatialSpec,
                    label = "shuffleScale",
                )
                val isLyricsPressed by lyricsInteractionSource.collectIsPressedAsState()
                val lyricsScale by animateFloatAsState(
                    targetValue = if (isLyricsPressed) 0.9f else 1f,
                    animationSpec = bottomSpatialSpec,
                    label = "lyricsScale",
                )
                val isRepeatPressed by repeatInteractionSource.collectIsPressedAsState()
                val repeatScale by animateFloatAsState(
                    targetValue = if (isRepeatPressed) 0.9f else 1f,
                    animationSpec = bottomSpatialSpec,
                    label = "repeatScale",
                )

                ToggleButton(
                    checked = false,
                    onCheckedChange = { onOpenQueue() },
                    modifier =
                        Modifier
                            .height(40.dp)
                            .animateWidth(queueInteractionSource)
                            .graphicsLayer {
                                scaleX = queueScale
                                scaleY = queueScale
                                transformOrigin = TransformOrigin.Center
                            },
                    interactionSource = queueInteractionSource,
                    shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                    colors =
                        ToggleButtonDefaults.toggleButtonColors(
                            checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Queue",
                        modifier = Modifier.size(20.dp),
                    )
                }

                ToggleButton(
                    checked = showSleepTimer,
                    onCheckedChange = onShowSleepTimerChange,
                    modifier =
                        Modifier
                            .height(40.dp)
                            .animateWidth(sleepInteractionSource)
                            .graphicsLayer {
                                scaleX = sleepScale
                                scaleY = sleepScale
                                transformOrigin = TransformOrigin.Center
                            },
                    interactionSource = sleepInteractionSource,
                    shapes = ButtonGroupDefaults.connectedMiddleButtonShapes(),
                    colors =
                        ToggleButtonDefaults.toggleButtonColors(
                            checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                ) {
                    Icon(
                        Icons.Rounded.Timer,
                        contentDescription = "Sleep Timer",
                        modifier = Modifier.size(20.dp),
                    )
                }

                ToggleButton(
                    checked = isShuffleOn,
                    onCheckedChange = { onToggleShuffle() },
                    modifier =
                        Modifier
                            .height(40.dp)
                            .animateWidth(shuffleInteractionSource)
                            .graphicsLayer {
                                scaleX = shuffleScale
                                scaleY = shuffleScale
                                transformOrigin = TransformOrigin.Center
                            },
                    interactionSource = shuffleInteractionSource,
                    shapes = ButtonGroupDefaults.connectedMiddleButtonShapes(),
                    colors =
                        ToggleButtonDefaults.toggleButtonColors(
                            checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                ) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        modifier = Modifier.size(20.dp),
                    )
                }

                ToggleButton(
                    checked = isLyricsVisible,
                    onCheckedChange = onIsLyricsVisibleChange,
                    modifier =
                        Modifier
                            .height(40.dp)
                            .animateWidth(lyricsInteractionSource)
                            .graphicsLayer {
                                scaleX = lyricsScale
                                scaleY = lyricsScale
                                transformOrigin = TransformOrigin.Center
                            },
                    interactionSource = lyricsInteractionSource,
                    shapes = ButtonGroupDefaults.connectedMiddleButtonShapes(),
                    colors =
                        ToggleButtonDefaults.toggleButtonColors(
                            checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                ) {
                    Icon(
                        Icons.Rounded.Lyrics,
                        contentDescription = "Lyrics",
                        modifier = Modifier.size(20.dp),
                    )
                }

                ToggleButton(
                    checked = repeatMode > 0,
                    onCheckedChange = { onToggleRepeat() },
                    modifier =
                        Modifier
                            .height(40.dp)
                            .animateWidth(repeatInteractionSource)
                            .graphicsLayer {
                                scaleX = repeatScale
                                scaleY = repeatScale
                                transformOrigin = TransformOrigin.Center
                            },
                    interactionSource = repeatInteractionSource,
                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                    colors =
                        ToggleButtonDefaults.toggleButtonColors(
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
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            val moreInteractionSource = remember { MutableInteractionSource() }
            val isMorePressed by moreInteractionSource.collectIsPressedAsState()
            val moreScale by animateFloatAsState(
                targetValue = if (isMorePressed) 0.9f else 1f,
                animationSpec = bottomSpatialSpec,
                label = "moreScale",
            )
            FilledTonalIconButton(
                onClick = onShowPlayerMenu,
                modifier =
                    Modifier
                        .size(40.dp)
                        .graphicsLayer {
                            scaleX = moreScale
                            scaleY = moreScale
                            transformOrigin = TransformOrigin.Center
                        },
                interactionSource = moreInteractionSource,
            ) {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = "More",
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlaybackControlCluster(
    isPlaying: Boolean,
    sideButtonContainerColor: Color,
    sideButtonContentColor: Color,
    centerButtonContainerColor: Color = MaterialTheme.colorScheme.primary,
    centerButtonContentColor: Color = MaterialTheme.colorScheme.onPrimary,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    showLabel: Boolean = false,
    buttonHeight: Dp = 92.dp,
    sideIconSize: Dp = 32.dp,
    centerIconSize: Dp = 32.dp,
    sideWeight: Float = 0.8f,
    centerWeight: Float = 2.2f,
) {
    val sideShape = RoundedCornerShape(buttonHeight / 2f)
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()

    ButtonGroup(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween, Alignment.CenterHorizontally),
    ) {
        val backInteractionSource = remember { MutableInteractionSource() }
        val playPauseInteractionSource = remember { MutableInteractionSource() }
        val nextInteractionSource = remember { MutableInteractionSource() }

        val isBackPressed by backInteractionSource.collectIsPressedAsState()
        val backScale by animateFloatAsState(
            targetValue = if (isBackPressed) 0.92f else 1f,
            animationSpec = spatialSpec,
            label = "backScale",
        )

        val isPlayPausePressed by playPauseInteractionSource.collectIsPressedAsState()
        val playPauseScale by animateFloatAsState(
            targetValue = if (isPlayPausePressed) 0.92f else 1f,
            animationSpec = spatialSpec,
            label = "playPauseScale",
        )

        val isNextPressed by nextInteractionSource.collectIsPressedAsState()
        val nextScale by animateFloatAsState(
            targetValue = if (isNextPressed) 0.92f else 1f,
            animationSpec = spatialSpec,
            label = "nextScale",
        )

        FilledTonalButton(
            onClick = onPrevious,
            modifier =
                Modifier
                    .height(buttonHeight)
                    .weight(sideWeight)
                    .animateWidth(backInteractionSource)
                    .graphicsLayer {
                        scaleX = backScale
                        scaleY = backScale
                        transformOrigin = TransformOrigin.Center
                    },
            shape = sideShape,
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = sideButtonContainerColor,
                    contentColor = sideButtonContentColor,
                ),
            interactionSource = backInteractionSource,
            contentPadding = PaddingValues(0.dp),
        ) {
            Icon(
                Icons.Rounded.SkipPrevious,
                contentDescription = "Previous",
                modifier = Modifier.size(sideIconSize),
                tint = sideButtonContentColor,
            )
        }

        ToggleButton(
            checked = isPlaying,
            onCheckedChange = { onTogglePlayPause() },
            modifier =
                Modifier
                    .height(buttonHeight)
                    .weight(centerWeight)
                    .animateWidth(playPauseInteractionSource)
                    .graphicsLayer {
                        scaleX = playPauseScale
                        scaleY = playPauseScale
                        transformOrigin = TransformOrigin.Center
                    },
            shapes = ButtonGroupDefaults.connectedMiddleButtonShapes(),
            colors =
                ToggleButtonDefaults.toggleButtonColors(
                    checkedContainerColor = centerButtonContainerColor,
                    checkedContentColor = centerButtonContentColor,
                    containerColor = centerButtonContainerColor,
                    contentColor = centerButtonContentColor,
                ),
            interactionSource = playPauseInteractionSource,
        ) {
            if (showLabel) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Icon(
                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(centerIconSize),
                        tint = centerButtonContentColor,
                    )

                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPlaying) "Pause" else "Play",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            } else {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    modifier = Modifier.size(centerIconSize),
                    tint = centerButtonContentColor,
                )
            }
        }

        FilledTonalButton(
            onClick = onNext,
            modifier =
                Modifier
                    .height(buttonHeight)
                    .weight(sideWeight)
                    .animateWidth(nextInteractionSource)
                    .graphicsLayer {
                        scaleX = nextScale
                        scaleY = nextScale
                        transformOrigin = TransformOrigin.Center
                    },
            shape = sideShape,
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = sideButtonContainerColor,
                    contentColor = sideButtonContentColor,
                ),
            interactionSource = nextInteractionSource,
            contentPadding = PaddingValues(0.dp),
        ) {
            Icon(
                Icons.Rounded.SkipNext,
                contentDescription = "Next",
                modifier = Modifier.size(sideIconSize),
                tint = sideButtonContentColor,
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

private fun lerp(
    start: Float,
    stop: Float,
    fraction: Float,
): Float = start + fraction * (stop - start)
