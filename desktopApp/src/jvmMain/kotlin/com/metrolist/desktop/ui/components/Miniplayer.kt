/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import com.materialkolor.ktx.isLight
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.playback.ListenTogetherState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.desktop.ui.WaylandDensityProvider
import com.metrolist.desktop.ui.theme.MetrolistTheme
import com.metrolist.desktop.window.ObserveHyprlandRenderVisibility
import com.metrolist.desktop.window.WindowsMiniPlayerWindowFrame
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cd_playback_position
import com.metrolist.shared.generated.resources.close_miniplayer
import com.metrolist.shared.generated.resources.enter_focus_mode
import com.metrolist.shared.generated.resources.exit_focus_mode
import com.metrolist.shared.generated.resources.loading
import com.metrolist.shared.generated.resources.miniplayer
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.no_track_playing
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.utils.OsUtil
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun MiniplayerWindow() {
    if (!PlayerState.showMiniplayer || UiState.showSettings) return

    val isFocusMode = PlayerState.miniplayerFocusMode
    val windowSize = if (isFocusMode) DpSize(300.dp, 300.dp) else DpSize(420.dp, 160.dp)
    val windowState =
        remember {
            WindowState(
                position = WindowPosition.Aligned(Alignment.BottomEnd),
                size = windowSize,
            )
        }

    // Sync window size when mode changes
    LaunchedEffect(isFocusMode) {
        windowState.size = windowSize
    }

    val seedColor = UiState.seedColor
    val isNightMode = Settings.shared.isPureBlackTheme()

    Window(
        onCloseRequest = { PlayerState.showMiniplayer = false },
        title = stringResource(Res.string.miniplayer),
        resizable = false,
        visible = true,
        undecorated = !OsUtil.isWindows,
        // Transparent undecorated windows are not composited reliably by Linux
        // desktop backends and can consume the main render loop without drawing.
        transparent = !(OsUtil.isLinux || OsUtil.isWindows),
        state = windowState,
        alwaysOnTop = true,
    ) {
        ObserveHyprlandRenderVisibility(window)
        if (OsUtil.isWindows) {
            val areWeInDarkMode = remember { mutableStateOf(false) }
            WindowsMiniPlayerWindowFrame(
                onCloseRequest = { PlayerState.showMiniplayer = false },
                content = {
                    MetrolistTheme(seedColor = seedColor, pureBlack = isNightMode) {
                        val colorScheme = MaterialTheme.colorScheme
                        areWeInDarkMode.value = !MaterialTheme.colorScheme.background.isLight()
                        WindowDraggableArea {
                            if (isFocusMode) {
                                FocusModeMiniplayer(colorScheme, isNightMode)
                            } else {
                                StandardMiniplayer(colorScheme, isNightMode)
                            }
                        }
                    }
                },
                state = windowState,
                darkTheme = areWeInDarkMode.value,
            )
        } else {
            WaylandDensityProvider {
                MetrolistTheme(seedColor = seedColor, pureBlack = isNightMode) {
                    val colorScheme = MaterialTheme.colorScheme

                    WindowDraggableArea {
                        if (isFocusMode) {
                            FocusModeMiniplayer(colorScheme, isNightMode)
                        } else {
                            StandardMiniplayer(colorScheme, isNightMode)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StandardMiniplayer(
    colorScheme: ColorScheme,
    isNightMode: Boolean,
) {
    val playerPosition by PlayerState.playbackPosition.collectAsState()
    val playerDuration by PlayerState.playbackDuration.collectAsState()
    val isListenTogetherGuest = ListenTogetherState.isListenTogetherGuest()
    var isDragging by remember { mutableStateOf(false) }
    var pendingSeekTargetMs by remember { mutableStateOf<Long?>(null) }
    var dragStartPosMs by remember { mutableLongStateOf(-1L) }
    var sliderValue by remember { mutableFloatStateOf(0f) }
    val playbackPositionDescription = stringResource(Res.string.cd_playback_position)

    LaunchedEffect(pendingSeekTargetMs) {
        if (pendingSeekTargetMs != null) {
            kotlinx.coroutines.delay(1200.milliseconds)
            pendingSeekTargetMs = null
        }
    }

    LaunchedEffect(PlayerState.progress, playerPosition) {
        if (isDragging) return@LaunchedEffect
        val targetMs = pendingSeekTargetMs
        if (targetMs != null) {
            if (playerPosition != dragStartPosMs && kotlin.math.abs(playerPosition - targetMs) < 2000L) {
                pendingSeekTargetMs = null
                sliderValue = PlayerState.progress
            }
        } else {
            sliderValue = PlayerState.progress
        }
    }
    Surface(
        modifier =
            Modifier
                .fillMaxSize(),
        shape = RoundedCornerShape(if (OsUtil.isWindows) 0.dp else 16.dp),
        color = if (isNightMode) Color.Black else colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.3f)),
        tonalElevation = 0.dp,
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (!OsUtil.isLinux) {
                if (Settings.shared.playerBackgroundStyle == PlayerBackgroundStyle.BLURRED_ARTWORK) {
                    AsyncImage(
                        url = PlayerState.currentArtworkUrl ?: "",
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(if (OsUtil.isWindows) 6.dp else 16.dp)).blur(64.dp),
                        contentScale = ContentScale.Crop,
                    )
                }
                if (!PlayerState.miniplayerFocusMode) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(if (OsUtil.isWindows) 6.dp else 16.dp))
                                .background(
                                    if (isNightMode || !MaterialTheme.colorScheme.background.isLight()) {
                                        colorScheme.primaryContainer.copy(alpha = 0.5f)
                                    } else {
                                        colorScheme.primary.copy(alpha = 0.25f)
                                    },
                                ),
                    )
                }
            }

            // Main content shifted slightly up to remove gap and make room for slider
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Album Art
                    AsyncImage(
                        url = PlayerState.currentArtworkUrl ?: "",
                        modifier = Modifier.songThumbSize(PlayerState.currentTrack, 80.dp).clip(RoundedCornerShape(4.dp)),
                        shape = RoundedCornerShape(4.dp),
                        contentScale = if (Settings.shared.cropAlbumArt) ContentScale.Crop else ContentScale.Fit,
                    )

                    Spacer(Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = PlayerState.currentTrack?.title ?: stringResource(Res.string.no_track_playing),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(end = 84.dp)
                                    .basicMarquee(
                                        iterations = if (PlayerState.isPlaying) Int.MAX_VALUE else 1,
                                        initialDelayMillis = 10000,
                                        velocity = 30.dp,
                                    ),
                        )

                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(end = 84.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val artists = PlayerState.currentTrack?.artists ?: emptyList()
                            Text(
                                text = artists.joinToString { it.displayName },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier =
                                    Modifier
                                        .weight(1f, fill = false)
                                        .basicMarquee(
                                            iterations = if (PlayerState.isPlaying) Int.MAX_VALUE else 1,
                                            initialDelayMillis = 10000,
                                            velocity = 30.dp,
                                        ),
                            )
                            val album = PlayerState.currentTrack?.album
                            if (album != null && album.name.isNotBlank()) {
                                Text(
                                    " • ",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = album.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier =
                                        Modifier
                                            .weight(1f, fill = false)
                                            .basicMarquee(
                                                iterations = if (PlayerState.isPlaying) Int.MAX_VALUE else 1,
                                                initialDelayMillis = 10000,
                                                velocity = 30.dp,
                                            ),
                                )
                            }
                        }

                        if (!isListenTogetherGuest) {
                            Spacer(Modifier.height(8.dp))

                            PlaybackControls(colorScheme)
                        }
                    }
                }

                PlayerSlider(
                    value = if (isDragging || pendingSeekTargetMs != null) sliderValue else PlayerState.progress,
                    onValueChange = {
                        if (!isDragging) {
                            isDragging = true
                            dragStartPosMs = playerPosition
                        }
                        pendingSeekTargetMs = null
                        sliderValue = it
                    },
                    onValueChangeFinished = {
                        val targetMs = (sliderValue * playerDuration).toLong()
                        PlayerState.seekTo(sliderValue)
                        isDragging = false
                        pendingSeekTargetMs = targetMs
                    },
                    style = Settings.shared.sliderStyle,
                    isPlaying = PlayerState.isPlaying,
                    color = colorScheme.primary,
                    bufferedValue = PlayerState.bufferedProgress,
                    enabled = !isListenTogetherGuest,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .semantics {
                                contentDescription = playbackPositionDescription
                            },
                )
            }

            // Window Controls Overlay
            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = { Settings.shared.miniplayerFocusMode = !Settings.shared.miniplayerFocusMode },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        MetrolistIcons.Outlined.Fullscreen,
                        stringResource(Res.string.enter_focus_mode),
                        modifier = Modifier.size(16.dp),
                        tint = colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { PlayerState.showMiniplayer = false },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        MetrolistIcons.Outlined.Close,
                        stringResource(Res.string.close_miniplayer),
                        modifier = Modifier.size(16.dp),
                        tint = colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FocusModeMiniplayer(
    colorScheme: ColorScheme,
    isNightMode: Boolean,
) {
    val playbackPositionDescription = stringResource(Res.string.cd_playback_position)
    val playerPosition by PlayerState.playbackPosition.collectAsState()
    val playerDuration by PlayerState.playbackDuration.collectAsState()
    val isListenTogetherGuest = ListenTogetherState.isListenTogetherGuest()
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    var hasFocus by remember { mutableStateOf(false) }
    val showControls = isHovered || hasFocus
    var isDragging by remember { mutableStateOf(false) }
    var pendingSeekTargetMs by remember { mutableStateOf<Long?>(null) }
    var dragStartPosMs by remember { mutableLongStateOf(-1L) }
    var sliderValue by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(pendingSeekTargetMs) {
        if (pendingSeekTargetMs != null) {
            kotlinx.coroutines.delay(1200.milliseconds)
            pendingSeekTargetMs = null
        }
    }

    LaunchedEffect(PlayerState.progress, playerPosition) {
        if (isDragging) return@LaunchedEffect
        val targetMs = pendingSeekTargetMs
        if (targetMs != null) {
            if (playerPosition != dragStartPosMs && kotlin.math.abs(playerPosition - targetMs) < 2000L) {
                pendingSeekTargetMs = null
                sliderValue = PlayerState.progress
            }
        } else {
            sliderValue = PlayerState.progress
        }
    }

    Surface(
        modifier =
            Modifier
                .fillMaxSize()
                .hoverable(interactionSource)
                .onFocusChanged { hasFocus = it.hasFocus }
                .focusable(interactionSource = interactionSource),
        shape = RoundedCornerShape(if (OsUtil.isWindows) 0.dp else 12.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.2f)),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                url = PlayerState.currentArtworkUrl ?: "",
                modifier =
                    Modifier.fillMaxSize().then(
                        if (!OsUtil.isLinux && showControls) Modifier.blur(16.dp) else Modifier,
                    ),
                shape = RoundedCornerShape(0.dp),
                contentScale = ContentScale.Crop,
            )

            // Overlay only when hovered
            if (showControls) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                if (isNightMode || !MaterialTheme.colorScheme.background.isLight()) {
                                    colorScheme.primaryContainer.copy(alpha = 0.5f)
                                } else {
                                    colorScheme.primary.copy(alpha = 0.25f)
                                },
                            ),
                )
            }

            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = { Settings.shared.miniplayerFocusMode = !Settings.shared.miniplayerFocusMode },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                MetrolistIcons.Outlined.FullscreenExit,
                                stringResource(Res.string.exit_focus_mode),
                                modifier = Modifier.size(18.dp),
                                tint = Color.White,
                            )
                        }
                        IconButton(
                            onClick = { PlayerState.showMiniplayer = false },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                MetrolistIcons.Outlined.Close,
                                stringResource(Res.string.close_miniplayer),
                                modifier = Modifier.size(18.dp),
                                tint = Color.White,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = PlayerState.currentTrack?.title ?: stringResource(Res.string.no_track_playing),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .basicMarquee(
                                        iterations = if (PlayerState.isPlaying) Int.MAX_VALUE else 1,
                                        initialDelayMillis = 10000,
                                        velocity = 30.dp,
                                    ),
                        )
                        Text(
                            text = PlayerState.currentTrack?.artists?.joinToString { it.displayName } ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .basicMarquee(
                                        iterations = if (PlayerState.isPlaying) Int.MAX_VALUE else 1,
                                        initialDelayMillis = 10000,
                                        velocity = 30.dp,
                                    ),
                        )

                        if (!isListenTogetherGuest) {
                            Spacer(Modifier.height(24.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(20.dp),
                            ) {
                                IconButton(
                                    onClick = { PlayerState.skipPrevious() },
                                    modifier = Modifier.size(40.dp),
                                    colors =
                                        IconButtonDefaults.iconButtonColors(
                                            containerColor = colorScheme.secondaryContainer,
                                            contentColor = colorScheme.onSecondaryContainer,
                                        ),
                                ) {
                                    Icon(
                                        MetrolistIcons.Rounded.SkipPrevious,
                                        stringResource(Res.string.previous),
                                        modifier = Modifier.size(28.dp),
                                        tint = colorScheme.onSecondaryContainer,
                                    )
                                }

                                Surface(
                                    onClick = { PlayerState.togglePlay() },
                                    enabled = !PlayerState.isPlaybackLoading,
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.2f),
                                    modifier = Modifier.size(56.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (PlayerState.isPlaybackLoading) {
                                            val loadingText = stringResource(Res.string.loading)
                                            LoadingIndicator(
                                                modifier = Modifier.size(28.dp).semantics { contentDescription = loadingText },
                                                color = Color.White,
                                            )
                                        } else {
                                            val playPauseIcon =
                                                if (PlayerState.isPlaying) {
                                                    MetrolistIcons.Rounded.Pause
                                                } else {
                                                    MetrolistIcons.Rounded.PlayArrow
                                                }
                                            val playPauseDesc =
                                                if (PlayerState.isPlaying) {
                                                    stringResource(Res.string.pause)
                                                } else {
                                                    stringResource(Res.string.play)
                                                }
                                            Icon(
                                                imageVector = playPauseIcon,
                                                contentDescription = playPauseDesc,
                                                modifier = Modifier.size(32.dp),
                                                tint = Color.White,
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = { PlayerState.skipNext() },
                                    modifier = Modifier.size(40.dp),
                                    colors =
                                        IconButtonDefaults.iconButtonColors(
                                            containerColor = colorScheme.secondaryContainer,
                                            contentColor = colorScheme.onSecondaryContainer,
                                        ),
                                ) {
                                    Icon(
                                        MetrolistIcons.Rounded.SkipNext,
                                        stringResource(Res.string.next),
                                        modifier = Modifier.size(28.dp),
                                        tint = colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        }
                    }

                    PlayerSlider(
                        value = if (isDragging || pendingSeekTargetMs != null) sliderValue else PlayerState.progress,
                        onValueChange = {
                            if (!isDragging) {
                                isDragging = true
                                dragStartPosMs = playerPosition
                            }
                            pendingSeekTargetMs = null
                            sliderValue = it
                        },
                        onValueChangeFinished = {
                            val targetMs = (sliderValue * playerDuration).toLong()
                            PlayerState.seekTo(sliderValue)
                            isDragging = false
                            pendingSeekTargetMs = targetMs
                        },
                        style = Settings.shared.sliderStyle,
                        isPlaying = PlayerState.isPlaying,
                        color = colorScheme.primary,
                        bufferedValue = PlayerState.bufferedProgress,
                        enabled = !isListenTogetherGuest,
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .height(48.dp)
                                .semantics {
                                    contentDescription = playbackPositionDescription
                                },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaybackControls(colorScheme: ColorScheme) {
    val backInteractionSource = remember { MutableInteractionSource() }
    val nextInteractionSource = remember { MutableInteractionSource() }
    val playPauseInteractionSource = remember { MutableInteractionSource() }

    val isBackPressed by backInteractionSource.collectIsPressedAsState()
    val isNextPressed by nextInteractionSource.collectIsPressedAsState()
    val isPlayPausePressed by playPauseInteractionSource.collectIsPressedAsState()

    val playPauseWeight by animateFloatAsState(
        targetValue =
            if (isPlayPausePressed) {
                1.8f
            } else if (isBackPressed || isNextPressed) {
                1.1f
            } else {
                1.3f
            },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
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
    )

    Row(
        modifier = Modifier.width(180.dp).height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledIconButton(
            onClick = { PlayerState.skipPrevious() },
            shape = RoundedCornerShape(50),
            interactionSource = backInteractionSource,
            colors =
                IconButtonDefaults.filledIconButtonColors(
                    containerColor =
                        colorScheme.surfaceContainerHighest.copy(
                            alpha = 1.0f,
                        ),
                    contentColor = colorScheme.onSurface,
                ),
            modifier = Modifier.fillMaxHeight().weight(backButtonWeight),
        ) { Icon(MetrolistIcons.Rounded.SkipPrevious, stringResource(Res.string.previous), modifier = Modifier.size(20.dp)) }

        Spacer(Modifier.width(8.dp))

        val playDesc = stringResource(Res.string.play)
        val pauseDesc = stringResource(Res.string.pause)
        val loadingDesc = stringResource(Res.string.loading)

        MetrolistPlayPauseButton(
            isPlaying = PlayerState.isPlaying,
            isLoading = PlayerState.isPlaybackLoading,
            onClick = { PlayerState.togglePlay() },
            colorScheme = colorScheme,
            isWide = false,
            interactionSource = playPauseInteractionSource,
            modifier =
                Modifier
                    .fillMaxHeight()
                    .weight(playPauseWeight)
                    .semantics {
                        contentDescription =
                            if (PlayerState.isPlaybackLoading) {
                                loadingDesc
                            } else if (PlayerState.isPlaying) {
                                pauseDesc
                            } else {
                                playDesc
                            }
                    },
        )

        Spacer(Modifier.width(8.dp))

        FilledIconButton(
            onClick = { PlayerState.skipNext() },
            shape = RoundedCornerShape(50),
            interactionSource = nextInteractionSource,
            colors =
                IconButtonDefaults.filledIconButtonColors(
                    containerColor =
                        colorScheme.surfaceContainerHighest.copy(
                            alpha = 1.0f,
                        ),
                    contentColor = colorScheme.onSurface,
                ),
            modifier = Modifier.fillMaxHeight().weight(nextButtonWeight),
        ) { Icon(MetrolistIcons.Rounded.SkipNext, stringResource(Res.string.next), modifier = Modifier.size(20.dp)) }
    }
}
