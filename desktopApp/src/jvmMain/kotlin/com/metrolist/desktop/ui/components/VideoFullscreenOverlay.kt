@file:OptIn(ExperimentalMaterial3Api::class)

package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.LyricsState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.ui.layouts.LayoutConstants
import com.metrolist.desktop.utils.SkiaCacheCleaner
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.close_video_fullscreen
import com.metrolist.shared.generated.resources.copy_debug_info
import com.metrolist.shared.generated.resources.copy_url_at_current_time
import com.metrolist.shared.generated.resources.local
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.lyrics_auto_scroll_btn
import com.metrolist.shared.generated.resources.lyrics_provided_by
import com.metrolist.shared.generated.resources.no_lyrics_for_this_track
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.stats_for_nerds
import com.metrolist.shared.generated.resources.thumbnail
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.repository.isLocalLyricsProvider
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.PlayerConnectedButtonGroup
import com.metrolist.shared.ui.components.PlayerLikeShareButtons
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.LyricsView
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.CursorDropdownMenu
import com.metrolist.shared.utils.formatDuration
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import java.awt.Point
import java.awt.Toolkit
import java.awt.image.BufferedImage

@Composable
fun VideoFullscreenOverlay(
    colorScheme: ColorScheme,
    toggleWindowFullscreen: () -> Unit,
) {
    val visible = UiState.showVideoFullscreen && PlayerState.isVideoAvailable && PlayerState.currentTrack != null
    val showQueue = UiState.showVideoFullscreenQueue
    val showLyrics = UiState.showVideoFullscreenLyrics
    var subtitleOffset by remember { mutableStateOf(IntOffset.Zero) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(220)),
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            val availableWidth = maxWidth

            Row(modifier = Modifier.fillMaxSize()) {
                VideoPlayerArea(
                    colorScheme = colorScheme,
                    showQueue = showQueue,
                    onQueueClick = {
                        UiState.showVideoFullscreenQueue = !UiState.showVideoFullscreenQueue
                        if (UiState.showVideoFullscreenQueue) UiState.showVideoFullscreenLyrics = false
                    },
                    showLyrics = showLyrics,
                    onLyricsClick = {
                        UiState.showVideoFullscreenLyrics = !UiState.showVideoFullscreenLyrics
                        if (UiState.showVideoFullscreenLyrics) {
                            UiState.showVideoFullscreenQueue = false
                            if (LyricsState.currentLyricsEntries.isEmpty()) {
                                PlayerState.currentTrack?.let(LyricsState::fetchLyrics)
                            }
                        }
                    },
                    subtitleOffset = subtitleOffset,
                    onSubtitleOffsetChange = { subtitleOffset = it },
                    toggleWindowFullscreen = toggleWindowFullscreen,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )

                // Right-side Drawers
                val widthClass = currentWindowAdaptiveInfoV2().windowSizeClass.minWidthDp
                val preferredWidth =
                    if (widthClass < 600) {
                        320.dp
                    } else if (widthClass < 840) {
                        360.dp
                    } else {
                        420.dp
                    }
                val canShareSupportingSpace = availableWidth >= LayoutConstants.MinimumSupportingPaneWidth * 2

                val queueDrawerWidth =
                    if (availableWidth < LayoutConstants.MinimumSupportingPaneWidth) {
                        availableWidth.coerceAtLeast(320.dp)
                    } else {
                        minOf(preferredWidth, if (showQueue && canShareSupportingSpace) availableWidth / 2 else availableWidth)
                    }
                val animatedQueueWidth by animateDpAsState(
                    targetValue = queueDrawerWidth,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                    label = "queueWidth",
                )

                AnimatedVisibility(
                    visible = showQueue,
                    modifier = Modifier.fillMaxHeight(),
                    enter =
                        expandHorizontally(
                            expandFrom = Alignment.End,
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                        ) +
                            slideInHorizontally(
                                initialOffsetX = { it },
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                            ) + fadeIn(),
                    exit =
                        shrinkHorizontally(
                            shrinkTowards = Alignment.End,
                            animationSpec = spring(dampingRatio = 0.88f, stiffness = 450f),
                        ) +
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = spring(dampingRatio = 0.88f, stiffness = 450f),
                            ) + fadeOut(),
                ) {
                    Surface(
                        modifier = Modifier.width(animatedQueueWidth).fillMaxHeight(),
                        shape = RectangleShape,
                        color = colorScheme.surfaceContainer,
                        tonalElevation = 2.dp,
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    stringResource(Res.string.queue),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurface,
                                )
                                IconButton(onClick = { UiState.showVideoFullscreenQueue = false }) {
                                    Icon(
                                        MetrolistIcons.Default.Close,
                                        stringResource(Res.string.close),
                                        tint = colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            QueueContent(colorScheme)
                        }
                    }
                }

                val lyricsDrawerWidth =
                    if (availableWidth < LayoutConstants.MinimumSupportingPaneWidth) {
                        availableWidth.coerceAtLeast(320.dp)
                    } else {
                        minOf(preferredWidth, if (showLyrics && canShareSupportingSpace) availableWidth / 2 else availableWidth)
                    }
                val animatedLyricsWidth by animateDpAsState(
                    targetValue = lyricsDrawerWidth,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                    label = "lyricsWidth",
                )

                AnimatedVisibility(
                    visible = showLyrics,
                    modifier = Modifier.fillMaxHeight(),
                    enter =
                        expandHorizontally(
                            expandFrom = Alignment.End,
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                        ) +
                            slideInHorizontally(
                                initialOffsetX = { it },
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                            ) + fadeIn(),
                    exit =
                        shrinkHorizontally(
                            shrinkTowards = Alignment.End,
                            animationSpec = spring(dampingRatio = 0.88f, stiffness = 450f),
                        ) +
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = spring(dampingRatio = 0.88f, stiffness = 450f),
                            ) + fadeOut(),
                ) {
                    Surface(
                        modifier = Modifier.width(animatedLyricsWidth).fillMaxHeight(),
                        shape = RectangleShape,
                        color = colorScheme.surfaceContainer,
                        tonalElevation = 2.dp,
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    stringResource(Res.string.lyrics),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurface,
                                )
                                IconButton(onClick = { UiState.showVideoFullscreenLyrics = false }) {
                                    Icon(
                                        MetrolistIcons.Default.Close,
                                        stringResource(Res.string.close),
                                        tint = colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            val lyricsRaw = LyricsState.currentLyrics ?: ""
                            val lyricsDoc = remember(lyricsRaw) { LyricsUtils.parseMlxDocument(lyricsRaw) }
                            val enrichedLyrics = LyricsState.currentLyricsEntries
                            val lyrics =
                                remember(lyricsDoc, enrichedLyrics) {
                                    enrichedLyrics.ifEmpty {
                                        lyricsDoc?.lines ?: LyricsUtils.parseLyrics(lyricsRaw)
                                    }
                                }
                            var isSelectionMode by remember { mutableStateOf(false) }
                            val selectedIndices = remember { mutableStateListOf<Int>() }
                            val durationMs =
                                PlayerState.player.duration
                                    .collectAsState(0L)
                                    .value
                            val playerPos = (PlayerState.progress * durationMs).toLong()
                            val lyricsProvidedByFmt = stringResource(Res.string.lyrics_provided_by)

                            LyricsView(
                                noLyricsText = stringResource(Res.string.no_lyrics_for_this_track),
                                autoScrollText = stringResource(Res.string.lyrics_auto_scroll_btn),
                                lyricsProvidedBy = { provider -> String.format(lyricsProvidedByFmt, provider) },
                                lyrics = lyrics,
                                agents = lyricsDoc?.agents ?: LyricsState.currentLyricsAgents,
                                provider =
                                    if (isLocalLyricsProvider(LyricsState.currentLyricsProvider)) {
                                        stringResource(Res.string.local)
                                    } else {
                                        LyricsState.currentLyricsProvider
                                    },
                                currentPosition = playerPos,
                                timingOffsetMs = LyricsState.currentLyricsOffsetMs,
                                isPlaying = PlayerState.isPlaying,
                                onSeek = { pos -> if (Settings.shared.lyricsClickToSeek) PlayerState.seekToPosition(pos) },
                                isLoading = LyricsState.isLyricsLoading,
                                onLyricsClosed = { SkiaCacheCleaner.schedulePurge() },
                                songId = PlayerState.currentTrack?.id,
                                isSelectionMode = isSelectionMode,
                                selectedIndices = selectedIndices.toSet(),
                                onToggleSelection = { idx ->
                                    if (selectedIndices.contains(idx)) {
                                        selectedIndices.remove(idx)
                                        if (selectedIndices.isEmpty()) isSelectionMode = false
                                    } else {
                                        selectedIndices.add(idx)
                                    }
                                },
                                textColor = colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoPlayerArea(
    colorScheme: androidx.compose.material3.ColorScheme,
    showQueue: Boolean,
    onQueueClick: () -> Unit,
    showLyrics: Boolean,
    onLyricsClick: () -> Unit,
    subtitleOffset: IntOffset,
    onSubtitleOffsetChange: (IntOffset) -> Unit,
    toggleWindowFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isControlsVisible by remember { mutableStateOf(true) }
    var lastActivityTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isDraggingSeekbar by remember { mutableStateOf(false) }
    val bottomControlsInteractionSource = remember { MutableInteractionSource() }
    val isBottomControlsHovered by bottomControlsInteractionSource.collectIsHoveredAsState()
    val topControlsInteractionSource = remember { MutableInteractionSource() }
    val isTopControlsHovered by topControlsInteractionSource.collectIsHoveredAsState()

    val areControlsVisible =
        isControlsVisible ||
            !PlayerState.isPlaying ||
            isDraggingSeekbar ||
            isBottomControlsHovered ||
            isTopControlsHovered

    val resetInactivity =
        remember {
            {
                isControlsVisible = true
                lastActivityTime = System.currentTimeMillis()
            }
        }

    LaunchedEffect(Unit) {
        resetInactivity()
    }

    LaunchedEffect(isBottomControlsHovered, isTopControlsHovered) {
        if (isBottomControlsHovered || isTopControlsHovered) {
            resetInactivity()
        }
    }

    LaunchedEffect(
        isControlsVisible,
        PlayerState.isPlaying,
        isDraggingSeekbar,
        isBottomControlsHovered,
        isTopControlsHovered,
    ) {
        if (!isControlsVisible ||
            !PlayerState.isPlaying ||
            isDraggingSeekbar ||
            isBottomControlsHovered ||
            isTopControlsHovered
        ) {
            return@LaunchedEffect
        }
        while (true) {
            delay(250)
            if (System.currentTimeMillis() - lastActivityTime >= 2500L) {
                isControlsVisible = false
                break
            }
        }
    }

    val blankCursor =
        remember {
            try {
                val img = BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB)
                val cursor = Toolkit.getDefaultToolkit().createCustomCursor(img, Point(0, 0), "blank_cursor")
                PointerIcon(cursor)
            } catch (_: Exception) {
                PointerIcon.Default
            }
        }

    val currentPointerIcon = if (!areControlsVisible) blankCursor else PointerIcon.Default

    Box(
        modifier =
            modifier
                .pointerHoverIcon(currentPointerIcon)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            when (event.type) {
                                PointerEventType.Move,
                                PointerEventType.Enter,
                                PointerEventType.Press,
                                PointerEventType.Release,
                                PointerEventType.Scroll,
                                -> {
                                    resetInactivity()
                                }

                                PointerEventType.Exit -> {
                                    // Let inactivity timer handle auto-hide so popups and menus are not closed abruptly
                                }
                            }
                        }
                    }
                },
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            VideoFullscreenDisplay(
                onTogglePlay = {
                    resetInactivity()
                    PlayerState.togglePlay()
                },
                modifier = Modifier.fillMaxSize(),
            )

            if (PlayerState.isVideoResolving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(48.dp),
                    color = Color.White,
                    strokeWidth = 4.dp,
                )
            }

            // Subtitle Overlay
            if (PlayerState.isSubtitleActive && !showLyrics) {
                val currentPosition by PlayerState.player.currentPosition.collectAsState(0L)
                val animatedBottomPadding by animateDpAsState(
                    targetValue = if (areControlsVisible) 220.dp else 120.dp,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
                    label = "subtitleBottomPadding",
                )
                SubtitleOverlay(
                    currentPosition = currentPosition,
                    offset = subtitleOffset,
                    onOffsetChange = onSubtitleOffsetChange,
                    bottomPadding = animatedBottomPadding,
                )
            }

            // Stats for Nerds floating overlay
            if (UiState.showVideoStatsForNerds) {
                VideoStatsForNerdsOverlay(
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 16.dp, top = 68.dp),
                    onClose = { UiState.showVideoStatsForNerds = false },
                )
            }
        }

        if (PlayerState.isFullscreen) {
            // Top-right Close button overlay
            AnimatedVisibility(
                visible = areControlsVisible,
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp),
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(200)),
            ) {
                IconButton(
                    onClick = {
                        toggleWindowFullscreen()
                    },
                    modifier =
                        Modifier
                            .hoverable(topControlsInteractionSource)
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                            .size(40.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Default.Close,
                        contentDescription = stringResource(Res.string.close_video_fullscreen),
                        tint = Color.White,
                    )
                }
            }
        } else {
            // Top-left Close button overlay
            AnimatedVisibility(
                visible = areControlsVisible,
                modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(200)),
            ) {
                IconButton(
                    onClick = {
                        UiState.showVideoFullscreen = false
                        PlayerState.isExpanded = false
                    },
                    modifier =
                        Modifier
                            .hoverable(topControlsInteractionSource)
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                            .size(40.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(Res.string.close_video_fullscreen),
                        tint = Color.White,
                    )
                }
            }
        }

        // Bottom video controls bar (shows on mouse move, stays visible when paused or dragging)
        AnimatedVisibility(
            visible = areControlsVisible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200)),
        ) {
            FullscreenVideoControls(
                colorScheme = colorScheme,
                showQueue = showQueue,
                onQueueClick = {
                    resetInactivity()
                    onQueueClick()
                },
                showLyrics = showLyrics,
                onLyricsClick = {
                    resetInactivity()
                    onLyricsClick()
                },
                onDraggingChange = { isDraggingSeekbar = it },
                onUserInteract = resetInactivity,
                modifier = Modifier.hoverable(bottomControlsInteractionSource),
                toggleWindowFullscreen = toggleWindowFullscreen,
            )
        }
    }
}

@Composable
private fun FullscreenVideoControls(
    colorScheme: androidx.compose.material3.ColorScheme,
    showQueue: Boolean,
    onQueueClick: () -> Unit,
    showLyrics: Boolean,
    onLyricsClick: () -> Unit,
    onDraggingChange: (Boolean) -> Unit,
    onUserInteract: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableStateOf(0f) }

    // Lampcord-style bottom gradient: fades from transparent over the video into a solid black control bar.
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.7f),
                            Color.Black.copy(alpha = 0.9f),
                        ),
                    ),
                ).padding(top = 48.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            // Slider Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val duration by PlayerState.player.duration.collectAsState(0L)
                val currentProgress = if (isDragging) dragProgress else PlayerState.progress
                Text(
                    formatDuration((currentProgress * duration).toLong()),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.9f),
                )
                PlayerSlider(
                    value = currentProgress,
                    onValueChange = {
                        isDragging = true
                        onDraggingChange(true)
                        dragProgress = it
                        onUserInteract()
                    },
                    onValueChangeFinished = {
                        isDragging = false
                        onDraggingChange(false)
                        PlayerState.seekTo(dragProgress)
                        onUserInteract()
                    },
                    style = Settings.shared.sliderStyle,
                    isPlaying = PlayerState.isPlaying,
                    color = colorScheme.primary,
                    bufferedValue = PlayerState.bufferedProgress,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    formatDuration(duration),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.9f),
                    textAlign = TextAlign.End,
                )
            }

            Spacer(Modifier.height(4.dp))

            // Controls Row
            Row(
                modifier = Modifier.fillMaxWidth().height(64.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Left: Info
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val track = PlayerState.currentTrack
                    if (track != null) {
                        AsyncImage(
                            url = track.previewThumbnailUrl,
                            contentDescription = stringResource(Res.string.thumbnail),
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                track.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1500, velocity = 30.dp),
                            )
                            Row(
                                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1500, velocity = 30.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                track.artists.forEachIndexed { idx, artist ->
                                    Text(
                                        artist.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.7f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier =
                                            Modifier.clickable(
                                                enabled = artist.id != null,
                                                indication = null,
                                                interactionSource = remember { MutableInteractionSource() },
                                            ) {
                                                onUserInteract()
                                                artist.id?.let {
                                                    UiState.showVideoFullscreen = false
                                                    PlayerState.isExpanded = false
                                                    com.metrolist.desktop.state.ArtistState
                                                        .fetchArtistData(it)
                                                }
                                            },
                                    )
                                    if (idx < track.artists.lastIndex) {
                                        Text(
                                            ", ",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White.copy(alpha = 0.7f),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        val isLiked = PlayerState.isLiked(track.id)
                        PlayerLikeShareButtons(
                            isLiked = isLiked,
                            onLikeClick = {
                                onUserInteract()
                                PlayerState.toggleLike(track)
                            },
                            onShareClick = {
                                onUserInteract()
                                AppState.copyToClipboard("https://music.youtube.com/watch?v=${track.id}")
                            },
                            groupHeight = 40.dp,
                            iconSize = 20.dp,
                        )
                    }
                }

                // Center: Primary Controls
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayerPrimaryControls(
                        isPlaying = PlayerState.isPlaying,
                        playText = stringResource(Res.string.play),
                        pauseText = stringResource(Res.string.pause),
                        onSkipPrevious = {
                            onUserInteract()
                            PlayerState.skipPrevious()
                        },
                        onTogglePlay = {
                            onUserInteract()
                            PlayerState.togglePlay()
                        },
                        onSkipNext = {
                            onUserInteract()
                            PlayerState.skipNext()
                        },
                        modifier = Modifier.widthIn(max = 200.dp),
                        buttonHeight = 48.dp,
                        showLabels = false,
                        useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                    )
                }

                // Right: Actions
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.End,
                ) {
                    PlayerConnectedButtonGroup(
                        onQueueClick = {
                            onUserInteract()
                            onQueueClick()
                        },
                        onLyricsClick = {
                            onUserInteract()
                            onLyricsClick()
                        },
                        isLyricsActive = showLyrics,
                        isQueueActive = showQueue,
                        modifier = Modifier,
                        compact = false,
                        volume = PlayerState.volume,
                        onVolumeChange = {
                            onUserInteract()
                            PlayerState.setVolumeLevel(it)
                        },
                        onMiniplayerClick = {
                            onUserInteract()
                            PlayerState.showMiniplayer = !PlayerState.showMiniplayer
                        },
                        showMiniplayer = PlayerState.showMiniplayer,
                        onFullscreenClick = {
                            onUserInteract()
                            toggleWindowFullscreen()
                        },
                        isFullscreen = PlayerState.isFullscreen,
                        onShuffleClick = {
                            onUserInteract()
                            PlayerState.toggleShuffle()
                        },
                        isShuffled = PlayerState.shuffleEnabled,
                        onRepeatClick = {
                            onUserInteract()
                            PlayerState.repeatMode = RepeatMode.entries[(PlayerState.repeatMode.ordinal + 1) % 3]
                        },
                        repeatMode = PlayerState.repeatMode,
                        onSleepTimerClick = null,
                        isSleepTimerActive = false,
                        sleepTimerProgress = null,
                        sleepTimerContentDescription = null,
                        onVideoClick = null,
                        isVideoActive = true,
                        onSubtitleClick = {
                            onUserInteract()
                            PlayerState.isSubtitleActive = !PlayerState.isSubtitleActive
                            if (PlayerState.isSubtitleActive && LyricsState.currentLyricsEntries.isEmpty()) {
                                PlayerState.currentTrack?.let(LyricsState::fetchLyrics)
                            }
                        },
                        isSubtitleActive = PlayerState.isSubtitleActive,
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoFullscreenDisplay(
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showContextMenu by remember { mutableStateOf(false) }
    var menuOffset by remember { mutableStateOf(DpOffset.Zero) }
    val density = LocalDensity.current
    var windowOrigin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }

    Box(
        modifier =
            modifier
                .onGloballyPositioned { coordinates ->
                    windowOrigin = coordinates.localToWindow(androidx.compose.ui.geometry.Offset.Zero)
                }.pointerInput(density, windowOrigin) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            if (event.type == PointerEventType.Press) {
                                val change = event.changes.firstOrNull() ?: continue
                                if (event.buttons.isSecondaryPressed) {
                                    menuOffset =
                                        with(density) {
                                            DpOffset(
                                                (windowOrigin.x + change.position.x).toDp(),
                                                (windowOrigin.y + change.position.y).toDp(),
                                            )
                                        }
                                    showContextMenu = true
                                    continue
                                }

                                val startTime = System.currentTimeMillis()
                                val startPos = change.position
                                val slop = viewConfiguration.touchSlop
                                var isDrag = false

                                while (true) {
                                    val nextEvent = awaitPointerEvent(PointerEventPass.Main)
                                    val nextChange = nextEvent.changes.firstOrNull() ?: break
                                    if (nextEvent.type == PointerEventType.Release || !nextChange.pressed) {
                                        val elapsed = System.currentTimeMillis() - startTime
                                        if (!isDrag && elapsed <= 350L && nextEvent.type == PointerEventType.Release) {
                                            onTogglePlay()
                                        }
                                        break
                                    } else {
                                        val dist = (nextChange.position - startPos).getDistance()
                                        if (dist > slop || (System.currentTimeMillis() - startTime) > 350L) {
                                            isDrag = true
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
    ) {
        VideoRenderer(
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
            onViewportSizeChanged = PlayerState::setVideoTargetSize,
        )

        VideoContextMenu(
            expanded = showContextMenu,
            offset = menuOffset,
            onDismiss = { showContextMenu = false },
        )
    }
}

@Composable
fun VideoContextMenu(
    expanded: Boolean,
    offset: DpOffset,
    onDismiss: () -> Unit,
) {
    CursorDropdownMenu(
        expanded = expanded,
        offset = offset,
        onDismissRequest = onDismiss,
        modifier = Modifier.width(220.dp),
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(Res.string.stats_for_nerds)) },
            leadingIcon = {
                Icon(
                    imageVector = MetrolistIcons.Default.Info,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            trailingIcon = {
                if (UiState.showVideoStatsForNerds) {
                    Icon(
                        imageVector = MetrolistIcons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            },
            onClick = {
                UiState.showVideoStatsForNerds = !UiState.showVideoStatsForNerds
                onDismiss()
            },
        )

        DropdownMenuItem(
            text = { Text(stringResource(Res.string.copy_debug_info)) },
            leadingIcon = {
                Icon(
                    imageVector = MetrolistIcons.Outlined.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            onClick = {
                PlayerState.copyVideoDebugInfo()
                onDismiss()
            },
        )

        val track = PlayerState.currentTrack
        if (track != null) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.copy_url_at_current_time)) },
                leadingIcon = {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = {
                    val sec = (PlayerState.player.currentPosition.value / 1000L).coerceAtLeast(0L)
                    AppState.copyToClipboard("https://music.youtube.com/watch?v=${track.id}&t=${sec}s")
                    onDismiss()
                },
            )
        }
    }
}
