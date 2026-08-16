/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.metrolist.android.R
import com.metrolist.android.extensions.findActivity
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.utils.nativeBlurCompat
import com.metrolist.android.utils.formatQueueTime
import com.metrolist.android.utils.rememberHapticManager
import com.metrolist.android.viewmodels.PlayerViewModel
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.PlayerConnectedButtonGroup
import com.metrolist.shared.ui.components.PlayerLikeShareButtons
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.rememberSmoothLyricsPosition
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.delay

@Composable
fun FullscreenPlayerContent(
    viewModel: PlayerViewModel,
    currentSong: PlayerViewModel.SongUiModel?,
    isPlaying: Boolean,
    duration: Long,
    isLiked: Boolean,
    uiState: PlayerViewModel.PlayerUiState,
    textBackgroundColor: Color,
    videoPlayer: androidx.media3.common.Player?,
    playbackResource: com.metrolist.shared.youtube.playback.PlaybackResource?,
    onNavigateToArtist: (String) -> Unit,
    onToggleLike: () -> Unit,
    onShareSong: () -> Unit,
    onToggleFullscreen: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }
    
    var controlsVisible by remember { mutableStateOf(true) }

    DisposableEffect(activity, view) {
        val window = activity?.window ?: return@DisposableEffect onDispose {}
        val insetsController = WindowCompat.getInsetsController(window, view)
        
        insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        
        onDispose {
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(controlsVisible) {
        val window = activity?.window ?: return@LaunchedEffect
        val insetsController = WindowCompat.getInsetsController(window, view)
        if (!controlsVisible) {
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black),
    ) {
        // Background
        if (currentSong?.displayThumbnail != null && !(currentSong.isVideoSong && playbackResource?.hasVideo == true)) {
            AsyncImage(
                url = currentSong.displayThumbnail,
                contentDescription = null,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .alpha(0.45f)
                        .nativeBlurCompat(80f, enabled = true),
                contentScale = ContentScale.Crop,
            )
        }

        Row(modifier = Modifier.fillMaxSize()) {
            // Left: Video/Thumbnail
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                if (currentSong?.isVideoSong == true && playbackResource?.hasVideo == true) {
                    MusicVideoSurface(
                        player = videoPlayer,
                        showControls = false,
                        modifier = Modifier.fillMaxSize(),
                        fillContainer = true, // LibreTube style: fill the container
                    )
                } else if (currentSong?.displayThumbnail != null) {
                    AsyncImage(
                        url = currentSong.displayThumbnail,
                        contentDescription = stringResource(R.string.album_art),
                        modifier =
                            Modifier
                                .fillMaxWidth(0.8f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(28.dp))
                                .shadow(24.dp, RoundedCornerShape(28.dp)),
                        contentScale = ContentScale.Crop,
                    )
                }
            }

            // Right: Drawer (Lyrics or Queue)
            AnimatedVisibility(
                visible = uiState.isLyricsVisible || uiState.isQueueVisible,
                enter = slideInHorizontally { it } + fadeIn(),
                exit = slideOutHorizontally { it } + fadeOut(),
                modifier = Modifier.fillMaxHeight().width(400.dp),
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.3f),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (uiState.isLyricsVisible) {
                        Box(modifier = Modifier.padding(24.dp)) {
                            LyricsViewWithPosition(
                                viewModel = viewModel,
                                lyrics = uiState.lyrics,
                                agents = uiState.lyricsAgents,
                                provider = uiState.lyricsProvider,
                                timingOffsetMs = uiState.lyricsOffsetMs,
                                onSeek = viewModel::seekToPosition,
                                isLoading = uiState.isLyricsLoading,
                                textColor = Color.White,
                            )
                        }
                    } else if (uiState.isQueueVisible) {
                        QueueScreen(
                            onClose = { viewModel.setQueueVisible(false) },
                            onNavigateToArtist = onNavigateToArtist,
                            modifier = Modifier.fillMaxSize(),
                            viewModel = viewModel,
                            backHandlerEnabled = false,
                        )
                    }
                }
            }
        }

        // Overlay Controls
        FullscreenControlsOverlay(
            currentSong = currentSong,
            isPlaying = isPlaying,
            duration = duration,
            isLiked = isLiked,
            uiState = uiState,
            onTogglePlay = viewModel::togglePlayPause,
            onSkipNext = viewModel::next,
            onSkipPrevious = viewModel::previous,
            onToggleLike = onToggleLike,
            onShareSong = onShareSong,
            onToggleFullscreen = onToggleFullscreen,
            onToggleLyrics = { viewModel.setLyricsVisible(!uiState.isLyricsVisible) },
            onToggleQueue = { viewModel.setQueueVisible(!uiState.isQueueVisible) },
            onToggleShuffle = viewModel::toggleShuffle,
            onToggleRepeat = viewModel::toggleRepeat,
            visible = controlsVisible,
            onVisibilityChange = { controlsVisible = it },
            viewModel = viewModel,
        )
    }
}

@Composable
private fun FullscreenControlsOverlay(
    currentSong: PlayerViewModel.SongUiModel?,
    isPlaying: Boolean,
    duration: Long,
    isLiked: Boolean,
    uiState: PlayerViewModel.PlayerUiState,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleLike: () -> Unit,
    onShareSong: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleLyrics: () -> Unit,
    onToggleQueue: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    visible: Boolean,
    onVisibilityChange: (Boolean) -> Unit,
    viewModel: PlayerViewModel,
) {
    LaunchedEffect(isPlaying, visible) {
        if (isPlaying && visible) {
            delay(3000)
            onVisibilityChange(false)
        }
    }

    val playerConnection = LocalPlayerConnection.current
    val volume by playerConnection?.volume?.collectAsState() ?: remember { mutableFloatStateOf(1f) }
    val isVideoViewerVisible by playerConnection?.isVideoViewerVisible?.collectAsState()
        ?: remember { mutableStateOf(true) }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onVisibilityChange(!visible) },
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.4f)),
            ) {
                val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

                // Top: Close Button
                IconButton(
                    onClick = onToggleFullscreen,
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = statusBarPadding + 16.dp, end = 24.dp)
                            .size(48.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = Color.White,
                    )
                }

                // Middle: Primary Controls
                Box(
                    modifier = Modifier.align(Alignment.Center).widthIn(max = 400.dp).fillMaxWidth(),
                ) {
                    PlayerPrimaryControls(
                        isPlaying = isPlaying,
                        playText = stringResource(R.string.play),
                        pauseText = stringResource(R.string.pause),
                        onSkipPrevious = onSkipPrevious,
                        onTogglePlay = onTogglePlay,
                        onSkipNext = onSkipNext,
                        buttonHeight = 88.dp,
                        sideButtonContainerColor = Color.Transparent,
                        sideButtonContentColor = Color.White,
                        useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                    )
                }

                // Bottom: Info, Slider, and Secondary Actions
                Column(
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 48.dp)
                            .padding(bottom = navBarPadding + 24.dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    // Song Info
                    Text(
                        text = currentSong?.title ?: stringResource(R.string.unknown),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Start,
                    )
                    Text(
                        text = currentSong?.artists?.joinToString(", ") { it.name } ?: stringResource(R.string.unknown_artist),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        textAlign = TextAlign.Start,
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // Slider (LibreTube style: use standard configured slider)
                    PlayerProgressSlider(
                        viewModel = viewModel,
                        duration = duration,
                        isPlaying = isPlaying,
                        textBackgroundColor = Color.White,
                        reduceVisualEffects = false,
                        canSeek = true,
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    // Secondary Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            PlayerLikeShareButtons(
                                isLiked = isLiked,
                                onLikeClick = onToggleLike,
                                onShareClick = onShareSong,
                                groupHeight = 40.dp,
                                iconSize = 20.dp,
                            )
                        }

                        Box(contentAlignment = Alignment.Center) {
                            PlayerConnectedButtonGroup(
                                onQueueClick = onToggleQueue,
                                onLyricsClick = onToggleLyrics,
                                isLyricsActive = uiState.isLyricsVisible,
                                isQueueActive = uiState.isQueueVisible,
                                onFullscreenClick = onToggleFullscreen,
                                isFullscreen = true,
                                onShuffleClick = onToggleShuffle,
                                isShuffled = uiState.isShuffleOn,
                                onRepeatClick = onToggleRepeat,
                                repeatMode =
                                    when (uiState.repeatMode) {
                                        1 -> RepeatMode.ONE
                                        2 -> RepeatMode.ALL
                                        else -> RepeatMode.OFF
                                    },
                                onVideoClick =
                                    if (uiState.isVideoAvailable || currentSong?.isVideoSong == true) {
                                        {
                                            if (currentSong?.isVideoSong == true) {
                                                playerConnection?.toggleVideoViewer()
                                            } else {
                                                playerConnection?.toggleVideoMode()
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                isVideoActive = if (currentSong?.isVideoSong == true) isVideoViewerVisible else uiState.isVideoModeActive,
                                volume = volume,
                                onVolumeChange = { playerConnection?.setVolume(it) },
                                touchTarget = 40.dp,
                            )
                        }

                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(40.dp),
                            ) {
                                IconButton(
                                    onClick = { /* show menu */ },
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    Icon(
                                        MetrolistIcons.Outlined.MoreVert,
                                        contentDescription = stringResource(R.string.more_options),
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

