package com.metrolist.desktop.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.deviceconnect.DesktopDeviceConnect
import com.metrolist.desktop.state.app.AppState
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.playback.ListenTogetherState
import com.metrolist.desktop.state.playback.LyricsState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cd_playback_position
import com.metrolist.shared.generated.resources.more
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.not_playing
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.previewAspectRatio
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.ui.components.PlayerConnectedButtonGroup
import com.metrolist.shared.ui.components.PlayerLikeShareButtons
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.VintagePlayerControls
import com.metrolist.shared.ui.components.VintagePlayerControlsText
import com.metrolist.shared.ui.components.lyrics.rememberSmoothLyricsPositionState
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.cursorContextMenu
import com.metrolist.shared.ui.menu.rememberCursorContextMenuState
import com.metrolist.shared.utils.formatDuration
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun PlayerContentColumn(
    currentTrack: SongItem?,
    isPlaying: Boolean,
    artworkSize: Dp,
    modifier: Modifier = Modifier,
    toggleWindowFullscreen: () -> Unit,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        PlayerCoreContent(
            currentTrack = currentTrack,
            isPlaying = isPlaying,
            artworkSize = artworkSize,
            toggleWindowFullscreen = toggleWindowFullscreen,
            isExpanded = PlayerState.isExpanded,
        )
    }
}

@Composable
fun PlayerCoreContent(
    currentTrack: SongItem?,
    isPlaying: Boolean,
    artworkSize: Dp,
    toggleWindowFullscreen: () -> Unit,
    isExpanded: Boolean = false,
) {
    val playerMenu = rememberCursorContextMenuState()
    val castState by PlayerState.castManager.state.collectAsState()
    val isListenTogetherGuest = ListenTogetherState.isListenTogetherGuest()
    val deviceConnectState by DesktopDeviceConnect.manager.playbackSync.state
        .collectAsState()
    var showCastDialog by remember { mutableStateOf(false) }
    var showDetailsDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }

    Box(
        modifier =
            Modifier
                .then(if (isExpanded) Modifier.fillMaxHeight().padding(vertical = 48.dp) else Modifier)
                .widthIn(max = 700.dp)
                .padding(horizontal = 24.dp)
                .cursorContextMenu(playerMenu),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier,
        ) {
            Box(
                modifier =
                    run {
                        val ratio =
                            if (PlayerState.animatedCoverUrl != null) {
                                1f
                            } else {
                                currentTrack?.previewAspectRatio ?: 1f
                            }
                        if (ratio > 1f) {
                            Modifier.width(artworkSize).aspectRatio(ratio)
                        } else {
                            Modifier.size(artworkSize)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    url = PlayerState.currentArtworkUrl ?: "",
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(28.dp))
                            .shadow(24.dp, RoundedCornerShape(28.dp)),
                    extractColor = true,
                    contentScale = if (Settings.shared.cropAlbumArt) ContentScale.Crop else ContentScale.Fit,
                )
                PlayerState.animatedCoverUrl?.let { coverUrl ->
                    AnimatedCover(
                        url = coverUrl,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp)),
                        contentScale = if (Settings.shared.cropAlbumArt) ContentScale.Crop else ContentScale.Fit,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            val isSolid = Settings.shared.playerBackgroundStyle == PlayerBackgroundStyle.SOLID
            val textBackgroundColor by animateColorAsState(
                targetValue = if (isSolid) MaterialTheme.colorScheme.onSurface else Color.White,
                label = "PlayerContentTextColor",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        currentTrack?.title ?: stringResource(Res.string.not_playing),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = textBackgroundColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier.fillMaxWidth().basicMarquee(
                                iterations = if (isPlaying) Int.MAX_VALUE else 1,
                                initialDelayMillis = 2000,
                                velocity = 30.dp,
                            ),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        currentTrack?.artists?.joinToString { it.displayName } ?: "",
                        style = MaterialTheme.typography.titleMedium,
                        color = textBackgroundColor.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier.fillMaxWidth().basicMarquee(
                                iterations = if (isPlaying) Int.MAX_VALUE else 1,
                                initialDelayMillis = 2000,
                                velocity = 30.dp,
                            ),
                    )
                }

                Spacer(Modifier.width(16.dp))

                PlayerLikeShareButtons(
                    isLiked = currentTrack?.let { PlayerState.isLiked(it.id) } == true,
                    onLikeClick = { currentTrack?.let { PlayerState.toggleLike(it) } },
                    onShareClick = {
                        currentTrack?.let { track ->
                            AppState
                                .copyToClipboard("https://music.youtube.com/watch?v=${track.id}")
                        }
                    },
                    groupHeight = 40.dp,
                    iconSize = 20.dp,
                )
            }

            ActiveLyricsLine(
                modifier = Modifier.fillMaxWidth(),
                textColor = textBackgroundColor,
                compact = true,
            )

            Spacer(Modifier.height(12.dp))

            PlayerProgressSection()

            if (!isListenTogetherGuest) {
                Spacer(Modifier.height(20.dp))

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (Settings.shared.playerType == PlayerType.VINTAGE) {
                        VintagePlayerControls(
                            text =
                                VintagePlayerControlsText(
                                    previous = stringResource(Res.string.previous),
                                    play = stringResource(Res.string.play),
                                    pause = stringResource(Res.string.pause),
                                    next = stringResource(Res.string.next),
                                ),
                            isPlaying = isPlaying,
                            isLoading = PlayerState.isPlaybackLoading,
                            onSkipPrevious = { PlayerState.skipPrevious() },
                            onTogglePlay = { PlayerState.togglePlay() },
                            onSkipNext = { PlayerState.skipNext() },
                            sideButtonColor = textBackgroundColor,
                            modifier = Modifier.widthIn(max = 300.dp),
                        )
                    } else {
                        PlayerPrimaryControls(
                            isPlaying = isPlaying,
                            isLoading = PlayerState.isPlaybackLoading,
                            playText = stringResource(Res.string.play),
                            pauseText = stringResource(Res.string.pause),
                            onSkipPrevious = { PlayerState.skipPrevious() },
                            onTogglePlay = { PlayerState.togglePlay() },
                            onSkipNext = { PlayerState.skipNext() },
                            buttonHeight = 68.dp,
                            showLabels = true,
                            sideButtonContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            sideButtonContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            centerButtonContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            centerButtonContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                            modifier = Modifier.widthIn(max = 300.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerConnectedButtonGroup(
                    modifier = Modifier.widthIn(max = 280.dp),
                    onShuffleClick = null,
                    isShuffled = false,
                    onRepeatClick = null,
                    repeatMode = RepeatMode.OFF,
                    volume = PlayerState.volume,
                    onVolumeChange = { PlayerState.setVolumeLevel(it) },
                    onQueueClick = UiState::togglePersistentPlayerDrawer,
                    onLyricsClick = {
                        LyricsState.toggleLyricsDrawer()
                    },
                    isLyricsActive = UiState.showLyricsDrawer,
                    isQueueActive = UiState.showPersistentPlayerDrawer,
                    onVideoClick =
                        if (shouldShowVideoButton()) {
                            {
                                PlayerState.exitExpanded()
                                UiState.showVideoFullscreen = true
                                if (!PlayerState.isVideoActive) {
                                    PlayerState.requestVideoMode()
                                }
                            }
                        } else {
                            null
                        },
                    isVideoActive = false,
                    onSubtitleClick =
                        if (PlayerState.isVideoActive) {
                            {
                                PlayerState.isSubtitleActive = !PlayerState.isSubtitleActive
                            }
                        } else {
                            null
                        },
                    isSubtitleActive = PlayerState.isSubtitleActive,
                    onCastClick =
                        if (!isListenTogetherGuest) {
                            { showCastDialog = true }
                        } else {
                            null
                        },
                    isCasting = castState.isConnected,
                    onDeviceConnectClick = UiState::toggleDeviceConnectPanel,
                    isDeviceConnectActive = UiState.showDeviceConnectPanel || deviceConnectState.members.size > 1,
                    onFullscreenClick = { toggleWindowFullscreen() },
                    isFullscreen = PlayerState.isFullscreen,
                )

                Box {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.size(40.dp),
                    ) {
                        IconButton(
                            onClick = playerMenu::openAnchored,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Icon(
                                MetrolistIcons.Outlined.MoreVert,
                                contentDescription = stringResource(Res.string.more),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    if (playerMenu.expanded) {
                        PlayerMenuPanel(
                            expanded = playerMenu.expanded,
                            offset = playerMenu.offset,
                            onDismiss = playerMenu::dismiss,
                            onShowAddToPlaylistDialog = {
                                PlayerState.currentTrack?.let { song ->
                                    PlayerState.showAddToPlaylistSong = song
                                }
                                playerMenu.dismiss()
                            },
                            onShowDetailsDialog = {
                                playerMenu.dismiss()
                                showDetailsDialog = true
                            },
                            onShowSleepTimerDialog = {
                                playerMenu.dismiss()
                                showSleepDialog = true
                            },
                        )
                    }
                }
            }
        }
    }
    if (showCastDialog) {
        DesktopCastDialog(onDismiss = { showCastDialog = false })
    }

    if (showSleepDialog) {
        SleepTimerDialog(onDismiss = { showSleepDialog = false })
    }

    if (showDetailsDialog) {
        MediaDetailsDialog(
            song = PlayerState.currentTrack,
            onDismiss = { showDetailsDialog = false },
        )
    }
}

@Composable
fun PlayerProgressSection() {
    val position by PlayerState.playbackPosition.collectAsState()
    val bufferedPosition by PlayerState.playbackBufferedPosition.collectAsState()
    val duration by PlayerState.playbackDuration.collectAsState()
    val castState by PlayerState.castManager.state.collectAsState()
    val isPlaying = PlayerState.isPlaying
    val currentSongId = PlayerState.currentTrack?.id
    val isListenTogetherGuest = ListenTogetherState.isListenTogetherGuest()
    val playbackPositionDescription = stringResource(Res.string.cd_playback_position)

    val smoothPosition =
        rememberSmoothLyricsPositionState(
            currentPosition = position,
            isPlaying = isPlaying,
            songId = currentSongId,
            frameInterval = PlaybackAnimationFrameInterval,
            isCasting = castState.isConnected,
        )
    val progress = if (duration > 0) position.toFloat() / duration.toFloat() else 0f
    val bufferedProgress = if (duration > 0) (bufferedPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f

    var isDragging by remember { mutableStateOf(false) }
    var pendingSeekTargetMs by remember { mutableStateOf<Long?>(null) }
    var dragStartPosMs by remember { mutableLongStateOf(-1L) }
    var sliderValue by remember { mutableFloatStateOf(0f) }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(pendingSeekTargetMs) {
        if (pendingSeekTargetMs != null) {
            kotlinx.coroutines.delay(1200.milliseconds)
            pendingSeekTargetMs = null
        }
    }

    LaunchedEffect(position) {
        if (isDragging) return@LaunchedEffect
        val targetMs = pendingSeekTargetMs
        if (targetMs != null) {
            if (position != dragStartPosMs && kotlin.math.abs(position - targetMs) < 2000L) {
                pendingSeekTargetMs = null
            }
        }
    }

    val displayPosition = if (isDragging || pendingSeekTargetMs != null) (sliderValue * duration).toLong() else position

    val isSolid = Settings.shared.playerBackgroundStyle == PlayerBackgroundStyle.SOLID
    val textSecondaryColor by animateColorAsState(
        targetValue = if (isSolid) MaterialTheme.colorScheme.onSurfaceVariant else Color.White.copy(alpha = 0.7f),
        label = "PlayerProgressDurationColor",
    )

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = formatDuration(displayPosition),
            style = MaterialTheme.typography.bodySmall,
            color = textSecondaryColor,
        )

        PlayerSlider(
            value = if (isDragging || pendingSeekTargetMs != null) sliderValue else progress,
            valueProvider = {
                when {
                    isDragging || pendingSeekTargetMs != null -> sliderValue
                    duration > 0L -> smoothPosition.longValue.toFloat() / duration.toFloat()
                    else -> 0f
                }
            },
            onValueChange = {
                if (!isDragging) {
                    isDragging = true
                    dragStartPosMs = position
                }
                pendingSeekTargetMs = null
                sliderValue = it
            },
            onValueChangeFinished = {
                val targetMs = (sliderValue * duration).toLong()
                PlayerState.seekTo(sliderValue)
                isDragging = false
                pendingSeekTargetMs = targetMs
            },
            style = Settings.shared.sliderStyle,
            isPlaying = isPlaying,
            color = MaterialTheme.colorScheme.primary,
            bufferedValue = bufferedProgress,
            enabled = !isListenTogetherGuest,
            modifier =
                Modifier
                    .weight(1f)
                    .height(36.dp)
                    .onFocusChanged { isFocused = it.isFocused }
                    .semantics {
                        contentDescription = playbackPositionDescription
                        progressBarRangeInfo = ProgressBarRangeInfo(sliderValue.coerceIn(0f, 1f), 0f..1f, 99)
                        setProgress { target ->
                            sliderValue = target.coerceIn(0f, 1f)
                            PlayerState.seekTo(sliderValue)
                            true
                        }
                    },
            isFocused = isFocused,
        )

        Text(
            text = formatDuration(duration),
            style = MaterialTheme.typography.bodySmall,
            color = textSecondaryColor,
        )
    }
}
