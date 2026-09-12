/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import com.metrolist.android.LocalIsInPipMode
import com.metrolist.android.LocalIsTv
import com.metrolist.android.R
import com.metrolist.android.extensions.findActivity
import com.metrolist.android.ui.player.PictureInPictureHelper
import com.metrolist.android.ui.utils.nativeBlurCompat
import com.metrolist.android.utils.formatQueueTime
import com.metrolist.android.viewmodels.PlayerViewModel
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.PlayerConnectedButtonGroup
import com.metrolist.shared.ui.components.PlayerLikeShareButtons
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.words.LyricsAnimationStyle
import com.metrolist.shared.ui.components.lyrics.words.WordLevelLyrics
import com.metrolist.shared.ui.components.lyrics.words.buildFormattedMainText
import com.metrolist.shared.ui.components.lyrics.words.isRtlText
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.PictureInPictureIcon
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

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
    playbackResource: PlaybackResource?,
    onNavigateToArtist: (String) -> Unit,
    onToggleLike: () -> Unit,
    onShareSong: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onShowPlayerMenu: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }

    val currentPosition by viewModel.currentPosition.collectAsState()

    var controlsVisible by remember { mutableStateOf(true) }
    var subtitleOffset by remember { mutableStateOf(IntOffset.Zero) }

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

    val isSplitScreen = uiState.isLyricsVisible || uiState.isQueueVisible

    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        // Background
        if (currentSong?.displayThumbnail != null && playbackResource?.hasVideo != true) {
            AsyncImage(
                url = currentSong.displayThumbnail,
                contentDescription = null,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .alpha(0.35f)
                        .nativeBlurCompat(120f, enabled = true),
                contentScale = ContentScale.Crop,
            )
        }

        // Main Content (Video & Drawer)
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left: Video/Thumbnail
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(if (isSplitScreen) 32.dp else 0.dp),
                contentAlignment = Alignment.Center,
            ) {
                val videoModifier =
                    if (isSplitScreen) {
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16 / 9f)
                            .clip(RoundedCornerShape(24.dp))
                    } else {
                        Modifier.fillMaxSize()
                    }

                if (playbackResource?.hasVideo == true) {
                    MusicVideoSurface(
                        player = videoPlayer,
                        showControls = false,
                        modifier = videoModifier,
                        fillContainer = !isSplitScreen,
                        useSurfaceView = !isSplitScreen,
                        cornerRadius = if (isSplitScreen) 24.dp else 0.dp,
                    )
                } else if (currentSong?.displayThumbnail != null) {
                    AsyncImage(
                        url = currentSong.displayThumbnail,
                        contentDescription = stringResource(R.string.album_art),
                        modifier =
                            Modifier
                                .fillMaxWidth(if (isSplitScreen) 1f else 0.8f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(28.dp))
                                .shadow(24.dp, RoundedCornerShape(28.dp)),
                        contentScale = ContentScale.Crop,
                    )
                }
            }

            // Right: Drawer (Lyrics or Queue)
            AnimatedVisibility(
                visible = isSplitScreen,
                enter = slideInHorizontally { it } + fadeIn(),
                exit = slideOutHorizontally { it } + fadeOut(),
                modifier = Modifier.fillMaxHeight().fillMaxWidth(0.45f),
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(topStart = 32.dp, bottomStart = 32.dp),
                    modifier = Modifier.fillMaxSize().padding(vertical = 32.dp).padding(end = 32.dp),
                ) {
                    if (uiState.isLyricsVisible) {
                        Box(modifier = Modifier.padding(24.dp)) {
                            LyricsViewWithPosition(
                                viewModel = viewModel,
                                lyrics = uiState.lyrics,
                                songwriters = uiState.lyricsSongwriters,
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

        // Subtitle Overlay (Floating over everything)
        if (uiState.isSubtitleActive && !uiState.isLyricsVisible) {
            SubtitleOverlay(
                uiState = uiState,
                currentPosition = currentPosition,
                isPlaying = isPlaying,
                offset = subtitleOffset,
                onOffsetChange = { subtitleOffset = it },
            )
        }

        val isInPipMode = LocalIsInPipMode.current

        // Overlay Controls
        if (!isInPipMode) {
            FullscreenControlsOverlay(
                currentSong = currentSong,
                isPlaying = isPlaying,
                duration = duration,
                isLiked = isLiked,
                uiState = uiState,
                videoPlayer = videoPlayer,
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
                onShowPlayerMenu = onShowPlayerMenu,
                onToggleSubtitle = { viewModel.setSubtitleActive(!uiState.isSubtitleActive) },
                visible = controlsVisible,
                onVisibilityChange = { controlsVisible = it },
                viewModel = viewModel,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FullscreenControlsOverlay(
    currentSong: PlayerViewModel.SongUiModel?,
    isPlaying: Boolean,
    duration: Long,
    isLiked: Boolean,
    uiState: PlayerViewModel.PlayerUiState,
    videoPlayer: Player?,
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
    onShowPlayerMenu: () -> Unit,
    onToggleSubtitle: () -> Unit,
    visible: Boolean,
    onVisibilityChange: (Boolean) -> Unit,
    viewModel: PlayerViewModel,
) {
    val isTv = LocalIsTv.current
    val videoFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    var remoteInteractionVersion by remember { mutableIntStateOf(0) }

    LaunchedEffect(isPlaying, visible, remoteInteractionVersion) {
        if (isPlaying && visible) {
            delay(5000)
            onVisibilityChange(false)
        }
    }
    LaunchedEffect(isTv, visible) {
        if (isTv) {
            withFrameNanos { }
            runCatching {
                if (visible) playPauseFocusRequester.requestFocus() else videoFocusRequester.requestFocus()
            }
        }
    }

    val currentPosition by viewModel.currentPosition.collectAsState()

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .focusRequester(videoFocusRequester)
                .onPreviewKeyEvent { event ->
                    if (!isTv || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionUp,
                        Key.DirectionDown,
                        Key.DirectionLeft,
                        Key.DirectionRight,
                        Key.DirectionCenter,
                        Key.Enter,
                        Key.NumPadEnter,
                        -> {
                            remoteInteractionVersion++
                            if (!visible) {
                                onVisibilityChange(true)
                                true
                            } else {
                                false
                            }
                        }

                        else -> {
                            false
                        }
                    }
                }.clickable(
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
                        .background(Color.Black.copy(alpha = 0.5f)),
            ) {
                val systemBarsPadding = WindowInsets.systemBars.asPaddingValues()
                val topPadding = systemBarsPadding.calculateTopPadding()
                val bottomPadding = systemBarsPadding.calculateBottomPadding()
                val leftPadding = systemBarsPadding.calculateStartPadding(LayoutDirection.Ltr)
                val rightPadding = systemBarsPadding.calculateEndPadding(LayoutDirection.Ltr)

                // Top Bar: Back button and Info
                Row(
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(top = topPadding + 16.dp, start = leftPadding + 24.dp, end = rightPadding + 24.dp)
                            .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.close),
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column {
                        Text(
                            text = currentSong?.title ?: stringResource(R.string.unknown),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                        )
                        Text(
                            text = currentSong?.artists?.joinToString(", ") { it.name } ?: stringResource(R.string.unknown_artist),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                        )
                    }
                }

                // Middle: Floating Primary Controls
                Box(
                    modifier = Modifier.align(Alignment.Center).widthIn(max = 300.dp).fillMaxWidth(),
                ) {
                    PlayerPrimaryControls(
                        isPlaying = isPlaying,
                        playText = stringResource(R.string.play),
                        pauseText = stringResource(R.string.pause),
                        onSkipPrevious = onSkipPrevious,
                        onTogglePlay = onTogglePlay,
                        onSkipNext = onSkipNext,
                        buttonHeight = 56.dp,
                        showLabels = true,
                        useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                        playPauseFocusRequester = if (isTv) playPauseFocusRequester else null,
                    )
                }

                // Bottom Section
                Column(
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = bottomPadding + 16.dp, start = leftPadding + 24.dp, end = rightPadding + 24.dp)
                            .fillMaxWidth(),
                ) {
                    // Timestamps
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(
                            text = "${formatQueueTime(currentPosition)} / ${formatQueueTime(duration)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.padding(bottom = 4.dp),
                        )

                        // PiP and Fullscreen buttons above the slider end
                        if (currentSong?.isVideoSong == true) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(bottom = 4.dp),
                            ) {
                                IconButton(
                                    onClick = {
                                        if (activity != null) {
                                            PictureInPictureHelper.enterPictureInPicture(
                                                activity = activity,
                                                isPlaying = isPlaying,
                                                videoSize = videoPlayer?.videoSize,
                                            )
                                        }
                                    },
                                    modifier = Modifier.size(40.dp, 32.dp),
                                ) {
                                    Icon(
                                        imageVector = PictureInPictureIcon,
                                        contentDescription = stringResource(R.string.enter_pip),
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }

                                IconButton(
                                    onClick = onToggleFullscreen,
                                    modifier = Modifier.size(40.dp, 32.dp),
                                ) {
                                    Icon(
                                        imageVector = MetrolistIcons.Default.Fullscreen,
                                        contentDescription = stringResource(R.string.full_screen),
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Slider
                    PlayerProgressSlider(
                        viewModel = viewModel,
                        duration = duration,
                        isPlaying = isPlaying,
                        textBackgroundColor = Color.White,
                        reduceVisualEffects = false,
                        canSeek = true,
                        showTimers = false,
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Left Actions: Like, Share, Queue, Cast (placeholder), Lyrics
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            PlayerLikeShareButtons(
                                isLiked = isLiked,
                                onLikeClick = onToggleLike,
                                onShareClick = onShareSong,
                                groupHeight = 40.dp,
                                iconSize = 20.dp,
                            )

                            PlayerConnectedButtonGroup(
                                onQueueClick = onToggleQueue,
                                onLyricsClick = onToggleLyrics,
                                isLyricsActive = uiState.isLyricsVisible,
                                isQueueActive = uiState.isQueueVisible,
                                isShuffled = uiState.isShuffleOn,
                                onShuffleClick = onToggleShuffle,
                                onRepeatClick = onToggleRepeat,
                                repeatMode =
                                    when (uiState.repeatMode) {
                                        1 -> RepeatMode.ONE
                                        2 -> RepeatMode.ALL
                                        else -> RepeatMode.OFF
                                    },
                                onSubtitleClick = onToggleSubtitle,
                                isSubtitleActive = uiState.isSubtitleActive,
                                touchTarget = 40.dp,
                            )
                        }

                        // Middle: Empty (Placeholder removed)
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        }

                        // Right Actions: More menu
                        IconButton(
                            onClick = onShowPlayerMenu,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                MetrolistIcons.Default.MoreVert,
                                contentDescription = stringResource(R.string.more_options),
                                tint = Color.White,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubtitleOverlay(
    uiState: PlayerViewModel.PlayerUiState,
    currentPosition: Long,
    isPlaying: Boolean,
    offset: IntOffset,
    onOffsetChange: (IntOffset) -> Unit,
) {
    val lyrics = uiState.lyrics
    val lyricsOffsetMs = uiState.lyricsOffsetMs
    val lyricsPosition = currentPosition - lyricsOffsetMs

    val currentLineIndex = LyricsUtils.findCurrentLineIndex(lyrics, lyricsPosition)
    val currentLine = lyrics.getOrNull(currentLineIndex)
    val nextLine = lyrics.getOrNull(currentLineIndex + 1)

    val lineEndTime =
        if (currentLine != null) {
            LyricsUtils.getLineEndTime(currentLine, nextLine)
        } else {
            0L
        }

    val inSignificantGap =
        currentLine != null &&
            nextLine != null &&
            lyricsPosition > lineEndTime &&
            (nextLine.time - lineEndTime) > 5000L

    val afterLastLine =
        currentLine != null &&
            nextLine == null &&
            lyricsPosition > lineEndTime + 2000L

    val isBeforeFirstLine =
        currentLineIndex == -1 &&
            (lyrics.firstOrNull()?.time ?: 0L) > 5000L &&
            lyricsPosition < (lyrics.firstOrNull()?.time ?: 0L)

    val isVisible = currentLine != null && !inSignificantGap && !afterLastLine && !isBeforeFirstLine

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(bottom = 64.dp, start = 32.dp, end = 32.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier =
                Modifier
                    .offset { offset }
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onOffsetChange(
                                IntOffset(
                                    (offset.x + dragAmount.x).roundToInt(),
                                    (offset.y + dragAmount.y).roundToInt(),
                                ),
                            )
                        }
                    },
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier =
                    Modifier
                        .wrapContentSize(Alignment.Center)
                        .animateContentSize(animationSpec = tween(200))
                        .widthIn(min = 120.dp, max = 600.dp),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = currentLine,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(200)) + slideInVertically(initialOffsetY = { it / 4 }))
                                .togetherWith(fadeOut(animationSpec = tween(200)))
                        },
                        label = "subtitleContentSwitch",
                    ) { line ->
                        if (line != null) {
                            val isRomanizationEnabled = Settings.shared.lyricsRomanizationEnabled
                            val romanizeAsMain =
                                isRomanizationEnabled && Settings.shared.lyricsRomanizeAsMain && !line.romanizedText.isNullOrBlank()

                            val textToShow =
                                when {
                                    romanizeAsMain -> line.romanizedText!!
                                    !line.translatedText.isNullOrBlank() -> line.translatedText!!
                                    else -> line.text
                                }

                            val words = (if (romanizeAsMain) line.romanizedWords else line.words)?.filter { !it.isBackground }
                            val animStyle = LyricsAnimationStyle.fromString(Settings.shared.lyricsAnimationStyle)
                            val isWordAnimEnabled = animStyle != LyricsAnimationStyle.NONE && !words.isNullOrEmpty()

                            val textMeasurer = rememberTextMeasurer()
                            val density = LocalDensity.current
                            val subtitleFontSize = Settings.shared.subtitleTextSize.sp
                            val isRtlContent = isRtlText(textToShow)
                            val style =
                                MaterialTheme.typography.titleMedium.copy(
                                    fontSize = subtitleFontSize,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    textDirection = if (isRtlContent) TextDirection.ContentOrRtl else TextDirection.ContentOrLtr,
                                )

                            val showSyllables =
                                Settings.shared.lyricsRomanizationEnabled &&
                                    Settings.shared.lyricsSyllableRomanizationEnabled &&
                                    !isRtlContent

                            val textToMeasure =
                                if (showSyllables && words != null) {
                                    buildFormattedMainText(
                                        mainText = textToShow,
                                        words = words,
                                        romanizedWords = if (romanizeAsMain) line.words else line.romanizedWords,
                                        romanizedText = if (romanizeAsMain) line.text else line.romanizedText,
                                        lyricStyle = style,
                                        textMeasurer = textMeasurer,
                                        widthPx = 8000,
                                        fontSizePx = with(density) { style.fontSize.toPx() },
                                    )
                                } else {
                                    textToShow
                                }

                            val measuredWidth =
                                remember(textToMeasure, style, density) {
                                    val measured =
                                        textMeasurer.measure(
                                            text = textToMeasure,
                                            style = style,
                                        )
                                    with(density) { measured.size.width.toDp() }
                                }

                            val isActiveLineForHighlight = lyricsPosition >= line.time && lyricsPosition <= lineEndTime

                            if (isWordAnimEnabled) {
                                Box(
                                    modifier =
                                        Modifier
                                            .widthIn(min = 120.dp, max = 600.dp)
                                            .width(minOf(600.dp, measuredWidth + 48.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    WordLevelLyrics(
                                        mainText = textToShow,
                                        words = words,
                                        isActiveLine = isActiveLineForHighlight,
                                        currentPosition = lyricsPosition,
                                        adjustedEndTimeMs = if (lineEndTime != Long.MAX_VALUE) lineEndTime else null,
                                        lyricStyle = style,
                                        lineColor = Color.White.copy(alpha = 0.35f),
                                        expressiveAccent = Color.White,
                                        isBackground = false,
                                        focusedAlpha = 0.35f,
                                        alignment = TextAlign.Center,
                                        textMeasurer = textMeasurer,
                                        isPlaying = isPlaying,
                                        animationStyle = animStyle,
                                        romanizedWords = if (romanizeAsMain) line.words else line.romanizedWords,
                                        romanizedText = if (romanizeAsMain) line.text else line.romanizedText,
                                    )
                                }
                            } else {
                                val color by animateColorAsState(
                                    if (isActiveLineForHighlight) Color.White else Color.White.copy(alpha = 0.35f),
                                    label = "lineSyncColor",
                                )
                                Text(
                                    text = textToShow,
                                    style = style,
                                    color = color,
                                    softWrap = true,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
