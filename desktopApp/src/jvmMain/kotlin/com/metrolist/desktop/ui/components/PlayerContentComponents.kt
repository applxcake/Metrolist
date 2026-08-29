package com.metrolist.desktop.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.LyricsState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cd_playback_position
import com.metrolist.shared.generated.resources.more
import com.metrolist.shared.generated.resources.not_playing
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.model.previewAspectRatio
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.PlayerConnectedButtonGroup
import com.metrolist.shared.ui.components.PlayerLikeShareButtons
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.lyrics.rememberSmoothLyricsPosition
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.cursorContextMenu
import com.metrolist.shared.ui.menu.rememberCursorContextMenuState
import com.metrolist.shared.utils.formatDuration
import org.jetbrains.compose.resources.stringResource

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
    var showCastDialog by remember { mutableStateOf(false) }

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
                            if (PlayerState.appleMusicArtworkUrl != null || PlayerState.animatedCoverUrl != null) {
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

            Text(
                currentTrack?.title ?: stringResource(Res.string.not_playing),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 2000, velocity = 30.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                currentTrack?.artists?.joinToString { it.name } ?: "",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 2000, velocity = 30.dp),
            )

            ActiveLyricsLine(
                modifier = Modifier.fillMaxWidth(),
                compact = true,
            )

            Spacer(Modifier.height(12.dp))

            PlayerProgressSection()

            Spacer(Modifier.height(20.dp))

            Box(Modifier.widthIn(max = 320.dp).fillMaxWidth()) {
                PlayerPrimaryControls(
                    isPlaying = isPlaying,
                    playText = stringResource(Res.string.play),
                    pauseText = stringResource(Res.string.pause),
                    onSkipPrevious = { PlayerState.skipPrevious() },
                    onTogglePlay = { PlayerState.togglePlay() },
                    onSkipNext = { PlayerState.skipNext() },
                    buttonHeight = 72.dp,
                    useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                )
            }

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    PlayerLikeShareButtons(
                        isLiked = currentTrack?.let { PlayerState.isLiked(it.id) } == true,
                        onLikeClick = { currentTrack?.let { PlayerState.toggleLike(it) } },
                        onShareClick = {
                            currentTrack?.let { track ->
                                com.metrolist.desktop.state.AppState
                                    .copyToClipboard("https://music.youtube.com/watch?v=${track.id}")
                            }
                        },
                        groupHeight = 40.dp,
                        iconSize = 20.dp,
                    )
                }

                Box(contentAlignment = Alignment.Center) {
                    PlayerConnectedButtonGroup(
                        onQueueClick = {
                            UiState.showPersistentPlayerDrawer = !UiState.showPersistentPlayerDrawer
                        },
                        onLyricsClick = {
                            LyricsState.toggleLyricsDrawer()
                        },
                        isLyricsActive = UiState.showLyricsDrawer,
                        isQueueActive = UiState.showPersistentPlayerDrawer,
                        volume = PlayerState.volume,
                        onVolumeChange = { PlayerState.setVolumeLevel(it) },
                        onFullscreenClick = { toggleWindowFullscreen() },
                        isFullscreen = PlayerState.isFullscreen,
                        onShuffleClick = { PlayerState.toggleShuffle() },
                        isShuffled = PlayerState.shuffleEnabled,
                        onRepeatClick = {
                            PlayerState.repeatMode =
                                when (PlayerState.repeatMode) {
                                    RepeatMode.OFF -> RepeatMode.ALL
                                    RepeatMode.ALL -> RepeatMode.ONE
                                    RepeatMode.ONE -> RepeatMode.OFF
                                }
                        },
                        repeatMode = PlayerState.repeatMode,
                        onVideoClick =
                            if (shouldShowVideoButton()) {
                                {
                                    PlayerState.isExpanded = false
                                    UiState.showVideoFullscreen = true
                                    if (!PlayerState.isVideoActive) {
                                        PlayerState.requestVideoMode()
                                    }
                                }
                            } else {
                                null
                            },
                        isVideoActive = false,
                        onSubtitleClick = {
                            PlayerState.isSubtitleActive = !PlayerState.isSubtitleActive
                        },
                        isSubtitleActive = PlayerState.isSubtitleActive,
                        onCastClick = { showCastDialog = true },
                        isCasting = castState.isConnected,
                    )
                }

                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Box {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(40.dp),
                        ) {
                            IconButton(
                                onClick = playerMenu::openAnchored,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                Icon(
                                    MetrolistIcons.Outlined.MoreVert,
                                    contentDescription = stringResource(Res.string.more),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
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
                                        PlayerState.fetchUserPlaylists()
                                    }
                                    playerMenu.dismiss()
                                },
                                onShowDetailsDialog = null,
                                onShowSleepTimerDialog = null,
                            )
                        }
                    }
                }
            }
        }
    }
    if (showCastDialog) {
        DesktopCastDialog(onDismiss = { showCastDialog = false })
    }
}

@Composable
fun PlayerProgressSection() {
    val position by PlayerState.playbackPosition.collectAsState()
    val bufferedPosition by PlayerState.playbackBufferedPosition.collectAsState()
    val duration by PlayerState.playbackDuration.collectAsState()
    val isPlaying = PlayerState.isPlaying
    val currentSongId = PlayerState.currentTrack?.id
    val playbackPositionDescription = stringResource(Res.string.cd_playback_position)

    val smoothPosition = rememberSmoothLyricsPosition(position, isPlaying, currentSongId)
    val progress = if (duration > 0) smoothPosition.toFloat() / duration.toFloat() else 0f
    val bufferedProgress = if (duration > 0) (bufferedPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f

    var isDragging by remember { mutableStateOf(false) }
    var pendingSeekTargetMs by remember { mutableStateOf<Long?>(null) }
    var dragStartPosMs by remember { mutableLongStateOf(-1L) }
    var sliderValue by remember { mutableFloatStateOf(0f) }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(pendingSeekTargetMs) {
        if (pendingSeekTargetMs != null) {
            kotlinx.coroutines.delay(1200)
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

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PlayerSlider(
            value = if (isDragging || pendingSeekTargetMs != null) sliderValue else progress,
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
            modifier =
                Modifier
                    .fillMaxWidth()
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

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val displayPosition = if (isDragging || pendingSeekTargetMs != null) (sliderValue * duration).toLong() else smoothPosition
            Text(
                formatDuration(displayPosition),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f),
            )
            Text(formatDuration(duration), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
        }
    }
}
