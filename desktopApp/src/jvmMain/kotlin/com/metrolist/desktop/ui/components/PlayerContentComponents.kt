package com.metrolist.desktop.ui.components

import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.model.RepeatMode
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.utils.formatDuration
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.PlayerConnectedButtonGroup
import com.metrolist.shared.ui.components.PlayerLikeShareButtons
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun PlayerContentColumn(
    currentTrack: SongItem?,
    isPlaying: Boolean,
    artworkSize: Dp,
    modifier: Modifier = Modifier,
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
        )
    }
}

@Composable
fun PlayerCoreContent(
    currentTrack: SongItem?,
    isPlaying: Boolean,
    artworkSize: Dp,
) {
    var showMenu by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.widthIn(max = 700.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(artworkSize)
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    url = currentTrack?.thumbnail ?: "",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(28.dp))
                        .shadow(24.dp, RoundedCornerShape(28.dp)),
                    extractColor = true,
                )
            }

            Spacer(Modifier.height(24.dp))

            Text(
                currentTrack?.title ?: "Not Playing",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 2000, velocity = 30.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                currentTrack?.artists?.joinToString { it.name } ?: "",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 2000, velocity = 30.dp),
            )

            Spacer(Modifier.height(24.dp))

            PlayerProgressSection()

            Spacer(Modifier.height(28.dp))

            Box(Modifier.widthIn(max = 320.dp).fillMaxWidth()) {
                PlayerPrimaryControls(
                    isPlaying = isPlaying,
                    onSkipPrevious = { PlayerState.skipPrevious() },
                    onTogglePlay = { PlayerState.togglePlay() },
                    onSkipNext = { PlayerState.skipNext() },
                    buttonHeight = 72.dp,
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
                                com.metrolist.desktop.state.AppState.copyToClipboard("https://music.youtube.com/watch?v=${track.id}")
                            }
                        },
                    )
                }

                Box(contentAlignment = Alignment.Center) {
                    PlayerConnectedButtonGroup(
                        onQueueClick = {
                            UiState.showPersistentPlayerDrawer = !UiState.showPersistentPlayerDrawer
                        },
                        onVolumeClick = { },
                        onLyricsClick = {
                            UiState.showLyricsDrawer = !UiState.showLyricsDrawer
                        },
                        isLyricsActive = UiState.showLyricsDrawer,
                        isQueueActive = UiState.showPersistentPlayerDrawer,
                        volume = PlayerState.volume,
                        onVolumeChange = { PlayerState.setVolumeLevel(it) },
                        onFullscreenClick = { PlayerState.isExpanded = !PlayerState.isExpanded },
                        isFullscreen = PlayerState.isExpanded,
                        onShuffleClick = { PlayerState.shuffleEnabled = !PlayerState.shuffleEnabled },
                        isShuffled = PlayerState.shuffleEnabled,
                        onRepeatClick = {
                            PlayerState.repeatMode = when (PlayerState.repeatMode) {
                                RepeatMode.OFF -> RepeatMode.ALL
                                RepeatMode.ALL -> RepeatMode.ONE
                                RepeatMode.ONE -> RepeatMode.OFF
                            }
                        },
                        repeatMode = PlayerState.repeatMode,
                    )
                }

                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Box {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(36.dp),
                        ) {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                Icon(
                                    MetrolistIcons.Outlined.MoreVert,
                                    contentDescription = "More",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        if (showMenu) {
                            PlayerMenuPanel(
                                colorScheme = MaterialTheme.colorScheme,
                                onDismiss = { showMenu = false },
                                onShowAddToPlaylistDialog = {
                                    PlayerState.currentTrack?.let { song ->
                                        PlayerState.showAddToPlaylistSong = song
                                        PlayerState.fetchUserPlaylists()
                                    }
                                    showMenu = false
                                },
                                onShowDetailsDialog = { showMenu = false },
                                onShowSleepTimerDialog = { showMenu = false },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlayerProgressSection() {
    val position by PlayerState.player.currentPosition.collectAsState()
    val duration by PlayerState.player.duration.collectAsState()
    val progress = if (duration > 0) position.toFloat() / duration.toFloat() else 0f

    var isDragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }

    var extrapolatedProgress by remember { mutableStateOf(progress) }
    LaunchedEffect(position, duration, PlayerState.isPlaying) {
        if (duration <= 0) { extrapolatedProgress = 0f; return@LaunchedEffect }
        if (!PlayerState.isPlaying) { extrapolatedProgress = progress; return@LaunchedEffect }
        val startPos = position; val startTime = System.currentTimeMillis()
        while (isActive) {
            val elapsed = System.currentTimeMillis() - startTime
            extrapolatedProgress = ((startPos + elapsed).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            delay(16L)
        }
    }

    val displayProgress = if (isDragging) dragValue else extrapolatedProgress

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PlayerSlider(
            value = displayProgress,
            onValueChange = {
                isDragging = true
                dragValue = it
            },
            onValueChangeFinished = {
                PlayerState.seekTo(dragValue)
                isDragging = false
            },
            style = Settings.shared.sliderStyle,
            isPlaying = PlayerState.isPlaying,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth().height(32.dp),
            isFocused = true,
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(formatDuration(if (isDragging) (dragValue * duration).toLong() else position), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
            Text(formatDuration(duration), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
        }
    }
}
