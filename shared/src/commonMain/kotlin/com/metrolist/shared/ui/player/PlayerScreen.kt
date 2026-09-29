package com.metrolist.shared.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.constants.QueuePeekHeight
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.album_art
import com.metrolist.shared.generated.resources.cast
import com.metrolist.shared.generated.resources.collapse
import com.metrolist.shared.generated.resources.error_occurred
import com.metrolist.shared.generated.resources.local
import com.metrolist.shared.generated.resources.lyrics_auto_scroll_btn
import com.metrolist.shared.generated.resources.lyrics_not_found
import com.metrolist.shared.generated.resources.lyrics_provided_by
import com.metrolist.shared.generated.resources.lyrics_written_by
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.playback_error_no_playable_stream
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.sleep_timer
import com.metrolist.shared.generated.resources.sleep_timer_end_current_song
import com.metrolist.shared.generated.resources.sleep_timer_remaining
import com.metrolist.shared.generated.resources.small_album_art
import com.metrolist.shared.generated.resources.song
import com.metrolist.shared.generated.resources.unknown
import com.metrolist.shared.generated.resources.unknown_artist
import com.metrolist.shared.generated.resources.video
import com.metrolist.shared.model.MusicVideoType
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.parseMusicVideoType
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.PlayerThumbnailStyle
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.state.SongMetadataState
import com.metrolist.shared.ui.components.BottomSheet
import com.metrolist.shared.ui.components.COLLAPSED_ANCHOR
import com.metrolist.shared.ui.components.CastDeviceDialog
import com.metrolist.shared.ui.components.LiquidBackground
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.PlayerProgressSlider
import com.metrolist.shared.ui.components.SleepTimerDialog
import com.metrolist.shared.ui.components.VintagePlayerControls
import com.metrolist.shared.ui.components.VintagePlayerControlsText
import com.metrolist.shared.ui.components.formatSleepTimerRemaining
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.LyricsOffsetEditor
import com.metrolist.shared.ui.components.lyrics.LyricsView
import com.metrolist.shared.ui.components.rememberBottomSheetState
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.LyricsMenu
import com.metrolist.shared.ui.menu.MediaMenuSheetContent
import com.metrolist.shared.ui.menu.songMediaMenuModel
import com.metrolist.shared.ui.navigation.NavigationBackHandler
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.playback.playbackPositionReachedSeekTarget
import com.metrolist.shared.ui.settings.IosPlayerVisibilityEffect
import com.metrolist.shared.ui.theme.getGradientColors
import com.metrolist.shared.ui.theme.rememberArtworkSeedColor
import com.metrolist.shared.ui.utils.setText
import com.metrolist.shared.viewmodels.LyricsViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

internal fun Modifier.artworkSwipe(
    enabled: Boolean,
    sensitivity: Float,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
): Modifier =
    if (!enabled) {
        this
    } else {
        pointerInput(sensitivity) {
            var totalDrag = 0f
            detectHorizontalDragGestures(
                onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
                onDragEnd = {
                    val threshold = size.width.toFloat() * (0.42f - sensitivity.coerceIn(0f, 100f) * 0.0024f)
                    when {
                        totalDrag >= threshold -> onPrevious()
                        totalDrag <= -threshold -> onNext()
                    }
                    totalDrag = 0f
                },
                onDragCancel = { totalDrag = 0f },
            )
        }
    }

internal fun shouldShowVideoButton(
    isListenTogetherGuest: Boolean = false,
    hideVideoSongs: Boolean = Settings.shared.hideVideoSongs,
    songId: String? = null,
    musicVideoType: String? = null,
): Boolean {
    if (isListenTogetherGuest) return false
    if (hideVideoSongs) return false
    if (songId == null) return false
    if (parseMusicVideoType(musicVideoType) == MusicVideoType.PODCAST_EPISODE) return false
    if (songId.startsWith("local_")) return false
    return true
}

@OptIn(
    ExperimentalComposeUiApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun PlayerScreen(
    playbackController: PlaybackController,
    lyricsViewModel: LyricsViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    onAddToPlaylist: ((SongItem) -> Unit)? = null,
    onCastClick: (() -> Unit)? = null,
    isCasting: Boolean = false,
) {
    val state by playbackController.state.collectAsState()
    val song = state.currentSong?.let(SongMetadataState::apply) ?: return
    val likedSongs by SongLikeState.likedSongsFlow.collectAsState()
    val isLiked = likedSongs.any { it.id == song.id }
    val clipboard = LocalClipboard.current
    val haptic = LocalHapticFeedback.current
    val isCastingEffective = isCasting || state.castState.isConnected
    var seekPosition by remember(song.id) { mutableStateOf(state.positionMs.toFloat()) }
    var isSeeking by remember(song.id) { mutableStateOf(false) }
    var pendingSeekTarget by remember(song.id) { mutableStateOf<Long?>(null) }
    var showQueue by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var isLyricsExpanded by remember { mutableStateOf(false) }
    IosPlayerVisibilityEffect(
        expandedPlayerVisible = true,
        lyricsVisible = showLyrics,
        lyricsFullscreenVisible = showLyrics && isLyricsExpanded,
        isPlaying = state.isPlaying,
    )
    var showLyricsMenu by remember { mutableStateOf(false) }
    var showLyricsOffsetEditor by remember(song.id) { mutableStateOf(false) }
    var showPlayerMenu by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showCastDialog by remember { mutableStateOf(false) }
    val sleepTimerState = state.sleepTimerState
    val sleepTimerContentDescription =
        if (sleepTimerState.isActive) {
            if (sleepTimerState.stopAfterCurrentSong) {
                stringResource(Res.string.sleep_timer_end_current_song)
            } else {
                stringResource(Res.string.sleep_timer_remaining, formatSleepTimerRemaining(sleepTimerState.remainingMs))
            }
        } else {
            stringResource(Res.string.sleep_timer)
        }
    val lyricsUiState by lyricsViewModel.uiState.collectAsState()
    val displayedPosition =
        if (isSeeking || pendingSeekTarget != null) {
            seekPosition
        } else {
            state.positionMs.toFloat().coerceAtLeast(0f)
        }
    val playerBackground = Settings.shared.playerBackgroundStyle
    val baseSeedColor = MaterialTheme.colorScheme.primary
    val artworkSeedColor = rememberArtworkSeedColor(song.thumbnail)
    val effectiveSeedColor = artworkSeedColor ?: baseSeedColor
    val gradientColors = remember(effectiveSeedColor) { getGradientColors(effectiveSeedColor) }
    val isImmersive = Settings.shared.immersivePlayer
    val usesFullscreenThumbnail = Settings.shared.playerThumbnailStyle == PlayerThumbnailStyle.FULLSCREEN
    val textBackgroundColor =
        when (playerBackground) {
            PlayerBackgroundStyle.BLURRED_ARTWORK,
            PlayerBackgroundStyle.GRADIENT,
            PlayerBackgroundStyle.ANIMATED_GRADIENT,
            PlayerBackgroundStyle.LIQUID,
            -> Color.White

            PlayerBackgroundStyle.SOLID -> MaterialTheme.colorScheme.onSurface
        }
    val contentColor by animateColorAsState(
        targetValue = textBackgroundColor,
        label = "playerContentColor",
    )
    val secondaryContentColor = contentColor.copy(alpha = 0.7f)

    val albumArtCornerRadius by animateDpAsState(
        targetValue = if (showLyrics) 8.dp else 28.dp,
        animationSpec =
            spring(
                stiffness = Spring.StiffnessMediumLow,
                dampingRatio = Spring.DampingRatioNoBouncy,
            ),
        label = "albumArtCornerRadius",
    )
    val albumArtShape =
        if (usesFullscreenThumbnail) {
            RoundedCornerShape(4.dp)
        } else {
            RoundedCornerShape(albumArtCornerRadius)
        }

    val lyricsBackgroundAlpha by animateFloatAsState(
        targetValue = if (showLyrics) 1f else 0f,
        animationSpec = tween(durationMillis = if (showLyrics) 400 else 300),
        label = "lyricsBackgroundAlpha",
    )

    val gradientColorStops =
        remember(gradientColors, MaterialTheme.colorScheme) {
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

    LaunchedEffect(state.positionMs, isSeeking, pendingSeekTarget) {
        if (!isSeeking && playbackPositionReachedSeekTarget(state.positionMs, pendingSeekTarget)) pendingSeekTarget = null
    }
    LaunchedEffect(pendingSeekTarget) {
        if (pendingSeekTarget != null) {
            delay(1500L.milliseconds)
            pendingSeekTarget = null
        }
    }

    LaunchedEffect(song.id, showLyrics) {
        if (showLyrics) lyricsViewModel.loadLyrics(song)
    }

    val nextSong = state.queue.getOrNull(state.currentQueueIndex + 1)
    val shouldPrefetchLyrics = showLyrics && state.positionMs >= 30_000L
    LaunchedEffect(song.id, nextSong?.id, shouldPrefetchLyrics) {
        if (shouldPrefetchLyrics && nextSong != null) {
            delay(1_000L.milliseconds)
            lyricsViewModel.prefetchLyrics(nextSong)
        }
    }

    LaunchedEffect(showLyrics) {
        if (!showLyrics) isLyricsExpanded = false
    }

    val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navigationBarBottomPadding = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
    val queuePeekHeight = QueuePeekHeight + 16.dp + navigationBarBottomPadding

    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val playerTranslationY = remember { Animatable(0f) }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
    ) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val useLandscapeLayout = (screenWidth > screenHeight) && screenWidth >= 600.dp && screenHeight >= 320.dp
        val useTabletLayout = useLandscapeLayout && minOf(screenWidth, screenHeight) >= 600.dp
        val screenHeightPx = with(density) { screenHeight.toPx() }
        val dismissThresholdPx = screenHeightPx * 0.38f
        val queueSheetState =
            rememberBottomSheetState(
                dismissedBound = 0.dp,
                collapsedBound = if (useLandscapeLayout) 0.dp else queuePeekHeight,
                expandedBound = screenHeight,
                initialAnchor = COLLAPSED_ANCHOR,
            )

        val playerDragModifier =
            Modifier.pointerInput(screenHeightPx, queueSheetState.progress) {
                if (queueSheetState.progress > 0.05f) return@pointerInput
                val velocityTracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = {
                        velocityTracker.resetTracking()
                    },
                    onVerticalDrag = { change, dragAmount ->
                        if (queueSheetState.progress <= 0.05f) {
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val currentY = playerTranslationY.value
                            if (currentY > 0f || dragAmount > 0f) {
                                change.consume()
                                coroutineScope.launch {
                                    playerTranslationY.snapTo((currentY + dragAmount).coerceAtLeast(0f))
                                }
                            }
                        }
                    },
                    onDragEnd = {
                        if (queueSheetState.progress <= 0.05f) {
                            val velocity = velocityTracker.calculateVelocity().y
                            val currentY = playerTranslationY.value
                            if (currentY > dismissThresholdPx || velocity > 1200f) {
                                coroutineScope.launch {
                                    playerTranslationY.animateTo(
                                        targetValue = screenHeightPx,
                                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                                    )
                                    onDismiss()
                                    playerTranslationY.snapTo(0f)
                                }
                            } else if (currentY > 0f) {
                                coroutineScope.launch {
                                    playerTranslationY.animateTo(
                                        targetValue = 0f,
                                        animationSpec =
                                            spring(
                                                stiffness = Spring.StiffnessMediumLow,
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                            ),
                                    )
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        if (playerTranslationY.value > 0f) {
                            coroutineScope.launch {
                                playerTranslationY.animateTo(
                                    targetValue = 0f,
                                    animationSpec =
                                        spring(
                                            stiffness = Spring.StiffnessMediumLow,
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                        ),
                                )
                            }
                        }
                    },
                )
            }

        NavigationBackHandler(enabled = queueSheetState.progress <= 0.2f) {
            if (showLyricsOffsetEditor) {
                showLyricsOffsetEditor = false
            } else {
                coroutineScope.launch {
                    playerTranslationY.animateTo(
                        targetValue = screenHeightPx,
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                    )
                    onDismiss()
                    playerTranslationY.snapTo(0f)
                }
            }
        }

        LaunchedEffect(showQueue, useLandscapeLayout) {
            if (showQueue && !useLandscapeLayout) {
                showQueue = false
                queueSheetState.expandSoft()
            }
        }

        LaunchedEffect(useLandscapeLayout, isLyricsExpanded) {
            if (useLandscapeLayout && isLyricsExpanded) {
                isLyricsExpanded = false
            }
        }

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(
                        Color.Black.copy(
                            alpha = (0.5f * (1f - (playerTranslationY.value / screenHeightPx).coerceIn(0f, 1f))),
                        ),
                    ),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationY = playerTranslationY.value
                            val progress = (playerTranslationY.value / screenHeightPx).coerceIn(0f, 1f)
                            val cornerRadius = with(density) { (28.dp * progress).toPx() }
                            shape = RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius)
                            clip = progress > 0f
                        }.background(if (isImmersive) Color.Black else MaterialTheme.colorScheme.surface),
            ) {
                when (playerBackground) {
                    PlayerBackgroundStyle.SOLID -> {
                        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer))
                    }

                    PlayerBackgroundStyle.BLURRED_ARTWORK -> {
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black))
                        Box(modifier = Modifier.fillMaxSize().scale(1.6f).blur(80.dp)) {
                            AsyncImage(
                                url = song.thumbnail,
                                modifier = Modifier.fillMaxSize(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                            )
                        }
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
                    }

                    PlayerBackgroundStyle.GRADIENT -> {
                        if (gradientColorStops.isNotEmpty()) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(Brush.verticalGradient(colorStops = gradientColorStops))
                                    .background(Color.Black.copy(alpha = 0.2f)),
                            )
                        }
                    }

                    PlayerBackgroundStyle.ANIMATED_GRADIENT -> {
                        if (gradientColorStops.isNotEmpty()) {
                            val stops =
                                rememberAnimatedGradientStops(
                                    gradientColorStops = gradientColorStops,
                                    animate = true,
                                )
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(Brush.verticalGradient(colorStops = stops))
                                    .background(Color.Black.copy(alpha = 0.2f)),
                            )
                        }
                    }

                    PlayerBackgroundStyle.LIQUID -> {
                        LiquidBackground(
                            artworkUrl = song.thumbnail,
                            modifier = Modifier.fillMaxSize(),
                            isLyricsVisible = showLyrics,
                        )
                    }
                }

                if (usesFullscreenThumbnail && song.thumbnail != null) {
                    AsyncImage(
                        url = song.thumbnail,
                        modifier = Modifier.fillMaxSize(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                    )
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.4f to Color.Black.copy(alpha = 0.35f),
                                        0.7f to Color.Black.copy(alpha = 0.75f),
                                        1.0f to Color.Black.copy(alpha = 0.92f),
                                    ),
                                ),
                    )
                }

                LyricsPlayerBackground(
                    playerBackground = playerBackground,
                    thumbnailUrl = song.thumbnail,
                    backgroundColor = MaterialTheme.colorScheme.surfaceContainer,
                    gradientColorStops = gradientColorStops,
                    alpha = lyricsBackgroundAlpha,
                )

                if (useLandscapeLayout) {
                    if (useTabletLayout) {
                        TabletPlayerContent(
                            song = song,
                            showLyricsOffsetEditor = showLyricsOffsetEditor,
                            onLyricsOffsetChange = { offset -> lyricsViewModel.updateLyricsOffset(song.id, offset) },
                            onDoneLyricsOffset = { showLyricsOffsetEditor = false },
                            state = state,
                            lyricsUiState = lyricsUiState,
                            showLyrics = showLyrics,
                            onToggleLyrics = { showLyrics = !showLyrics },
                            isLyricsExpanded = isLyricsExpanded,
                            onToggleLyricsExpanded = { isLyricsExpanded = !isLyricsExpanded },
                            showLyricsMenu = { showLyricsMenu = true },
                            isLiked = isLiked,
                            onToggleLike = { SongLikeState.toggleLike(song) },
                            onShareSong = {
                                coroutineScope.launch {
                                    clipboard.setText("https://music.youtube.com/watch?v=${song.id}")
                                }
                            },
                            onOpenQueue = { showQueue = true },
                            onShowPlayerMenu = { showPlayerMenu = true },
                            onShowSleepTimer = { showSleepTimerDialog = true },
                            sleepTimerState = sleepTimerState,
                            onArtistClick = onArtistClick,
                            onAlbumClick = onAlbumClick,
                            onDismiss = onDismiss,
                            playbackController = playbackController,
                            displayedPosition = displayedPosition,
                            onSeekChange = {
                                isSeeking = true
                                seekPosition = it
                            },
                            onSeekFinished = {
                                pendingSeekTarget = seekPosition.toLong()
                                playbackController.seekTo(seekPosition.toLong())
                                isSeeking = false
                            },
                            contentColor = contentColor,
                            secondaryContentColor = secondaryContentColor,
                        )
                    } else {
                        LandscapePlayerContent(
                            song = song,
                            showLyricsOffsetEditor = showLyricsOffsetEditor,
                            onLyricsOffsetChange = { offset -> lyricsViewModel.updateLyricsOffset(song.id, offset) },
                            onDoneLyricsOffset = { showLyricsOffsetEditor = false },
                            state = state,
                            lyricsUiState = lyricsUiState,
                            showLyrics = showLyrics,
                            onToggleLyrics = { showLyrics = !showLyrics },
                            isLyricsExpanded = isLyricsExpanded,
                            onToggleLyricsExpanded = { isLyricsExpanded = !isLyricsExpanded },
                            showLyricsMenu = { showLyricsMenu = true },
                            isLiked = isLiked,
                            onToggleLike = { SongLikeState.toggleLike(song) },
                            onShareSong = {
                                coroutineScope.launch {
                                    clipboard.setText("https://music.youtube.com/watch?v=${song.id}")
                                }
                            },
                            onOpenQueue = { showQueue = true },
                            onShowPlayerMenu = { showPlayerMenu = true },
                            onShowSleepTimer = { showSleepTimerDialog = true },
                            sleepTimerState = sleepTimerState,
                            sleepTimerContentDescription = sleepTimerContentDescription,
                            onArtistClick = onArtistClick,
                            onAlbumClick = onAlbumClick,
                            onDismiss = onDismiss,
                            playbackController = playbackController,
                            displayedPosition = displayedPosition,
                            onSeekChange = {
                                isSeeking = true
                                seekPosition = it
                            },
                            onSeekFinished = {
                                pendingSeekTarget = seekPosition.toLong()
                                playbackController.seekTo(seekPosition.toLong())
                                isSeeking = false
                            },
                            contentColor = contentColor,
                            secondaryContentColor = secondaryContentColor,
                            onCastClick = onCastClick,
                            isCasting = isCasting,
                            onOpenCast = { showCastDialog = true },
                        )
                    }
                } else {
                    Column(
                        Modifier
                            .align(Alignment.Center)
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(horizontal = 24.dp)
                            .padding(top = 16.dp)
                            .widthIn(max = 640.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AnimatedContent(
                            targetState = showLyrics,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(400, delayMillis = 90))
                                    .togetherWith(fadeOut(animationSpec = tween(400)))
                            },
                            label = "lyricsToggle",
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        ) { isLyricsShowing ->
                            if (isLyricsShowing) {
                                val providerText =
                                    if (lyricsUiState.provider == "Local" || lyricsUiState.provider == "METROLIST_LOCAL") {
                                        stringResource(Res.string.local)
                                    } else {
                                        lyricsUiState.provider
                                    }
                                val providedByTemplate = stringResource(Res.string.lyrics_provided_by, "%s")
                                val writtenByTemplate = stringResource(Res.string.lyrics_written_by, "%s")

                                LyricsView(
                                    noLyricsText = stringResource(Res.string.lyrics_not_found),
                                    translationErrorText =
                                        if (lyricsUiState.songId == song.id && lyricsUiState.translationFailed) {
                                            stringResource(Res.string.error_occurred)
                                        } else {
                                            null
                                        },
                                    autoScrollText = stringResource(Res.string.lyrics_auto_scroll_btn),
                                    lyricsProvidedBy = { providerName ->
                                        providedByTemplate.replace("%s", providerName)
                                    },
                                    lyricsWrittenBy = { writers ->
                                        writtenByTemplate.replace("%s", writers.joinToString())
                                    },
                                    lyrics = lyricsUiState.lyrics,
                                    songwriters = lyricsUiState.songwriters,
                                    agents = lyricsUiState.agents,
                                    provider = providerText,
                                    currentPosition = displayedPosition.toLong(),
                                    timingOffsetMs = lyricsUiState.timingOffsetMs,
                                    isPlaying = state.isPlaying,
                                    onSeek = { playbackController.seekTo(it) },
                                    isLoading = lyricsUiState.isLoading,
                                    textColor = contentColor,
                                    songId = song.id,
                                    isCasting = isCastingEffective,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxSize().then(playerDragModifier),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    if (!usesFullscreenThumbnail) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (playbackController.supportsVideoPlayback) {
                                                val songText = stringResource(Res.string.song)
                                                val videoText = stringResource(Res.string.video)
                                                val isVideoActive = state.isVideoModeActive
                                                val showVideoButton =
                                                    shouldShowVideoButton(
                                                        songId = song.id,
                                                        musicVideoType = song.musicVideoType,
                                                    )

                                                ButtonGroup(
                                                    overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
                                                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                                                    modifier = Modifier.height(40.dp),
                                                ) {
                                                    val songSelected = !isVideoActive
                                                    customItem(
                                                        buttonGroupContent = {
                                                            ToggleButton(
                                                                checked = songSelected,
                                                                onCheckedChange = {
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    playbackController.setVideoMode(false)
                                                                },
                                                                shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                                                                contentPadding = PaddingValues(0.dp),
                                                                colors =
                                                                    ToggleButtonDefaults.toggleButtonColors(
                                                                        containerColor =
                                                                            MaterialTheme.colorScheme.surfaceVariant.copy(
                                                                                alpha = 0.5f,
                                                                            ),
                                                                        contentColor = secondaryContentColor,
                                                                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                                                                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                                                                    ),
                                                                modifier = Modifier.size(width = 46.dp, height = 40.dp),
                                                            ) {
                                                                Icon(
                                                                    imageVector =
                                                                        if (songSelected) {
                                                                            MetrolistIcons.Filled.Headphones
                                                                        } else {
                                                                            MetrolistIcons.Outlined.Headphones
                                                                        },
                                                                    contentDescription = songText,
                                                                    modifier = Modifier.size(20.dp),
                                                                )
                                                            }
                                                        },
                                                        menuContent = {
                                                            DropdownMenuItem(
                                                                leadingIcon = {
                                                                    Icon(
                                                                        imageVector =
                                                                            if (songSelected) {
                                                                                MetrolistIcons.Filled.Headphones
                                                                            } else {
                                                                                MetrolistIcons.Outlined.Headphones
                                                                            },
                                                                        contentDescription = null,
                                                                    )
                                                                },
                                                                text = { Text(songText) },
                                                                onClick = {
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    playbackController.setVideoMode(false)
                                                                },
                                                            )
                                                        },
                                                    )

                                                    customItem(
                                                        buttonGroupContent = {
                                                            ToggleButton(
                                                                checked = isVideoActive,
                                                                enabled = showVideoButton,
                                                                onCheckedChange = {
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    playbackController.setVideoMode(true)
                                                                },
                                                                shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                                                                contentPadding = PaddingValues(0.dp),
                                                                colors =
                                                                    ToggleButtonDefaults.toggleButtonColors(
                                                                        containerColor =
                                                                            MaterialTheme.colorScheme.surfaceVariant.copy(
                                                                                alpha = 0.5f,
                                                                            ),
                                                                        contentColor = secondaryContentColor,
                                                                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                                                                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                                                                        disabledContainerColor =
                                                                            MaterialTheme.colorScheme.surfaceVariant.copy(
                                                                                alpha = 0.3f,
                                                                            ),
                                                                        disabledContentColor = secondaryContentColor.copy(alpha = 0.25f),
                                                                    ),
                                                                modifier = Modifier.size(width = 46.dp, height = 40.dp),
                                                            ) {
                                                                Icon(
                                                                    imageVector =
                                                                        if (isVideoActive) {
                                                                            MetrolistIcons.Filled.SmartDisplay
                                                                        } else {
                                                                            MetrolistIcons.Outlined.SmartDisplay
                                                                        },
                                                                    contentDescription = videoText,
                                                                    modifier = Modifier.size(20.dp),
                                                                )
                                                            }
                                                        },
                                                        menuContent = {
                                                            DropdownMenuItem(
                                                                leadingIcon = {
                                                                    Icon(
                                                                        imageVector =
                                                                            if (isVideoActive) {
                                                                                MetrolistIcons.Filled.SmartDisplay
                                                                            } else {
                                                                                MetrolistIcons.Outlined.SmartDisplay
                                                                            },
                                                                        contentDescription = null,
                                                                    )
                                                                },
                                                                text = { Text(videoText) },
                                                                enabled = showVideoButton,
                                                                onClick = {
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    playbackController.setVideoMode(true)
                                                                },
                                                            )
                                                        },
                                                    )
                                                }
                                            }

                                            IconButton(
                                                onClick = {
                                                    coroutineScope.launch {
                                                        playerTranslationY.animateTo(
                                                            targetValue = screenHeightPx,
                                                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                                                        )
                                                        onDismiss()
                                                        playerTranslationY.snapTo(0f)
                                                    }
                                                },
                                                modifier =
                                                    Modifier
                                                        .align(Alignment.CenterStart)
                                                        .size(36.dp),
                                            ) {
                                                Icon(
                                                    imageVector = MetrolistIcons.Outlined.KeyboardArrowDown,
                                                    contentDescription = stringResource(Res.string.collapse),
                                                    modifier = Modifier.size(24.dp),
                                                    tint = secondaryContentColor,
                                                )
                                            }

                                            if (playbackController.supportsCasting || onCastClick != null) {
                                                Row(
                                                    modifier = Modifier.align(Alignment.CenterEnd),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    FilledIconButton(
                                                        onClick = {
                                                            if (onCastClick != null) {
                                                                onCastClick()
                                                            } else {
                                                                showCastDialog = true
                                                            }
                                                        },
                                                        shape = CircleShape,
                                                        colors =
                                                            IconButtonDefaults.filledIconButtonColors(
                                                                containerColor =
                                                                    if (isCastingEffective) {
                                                                        MaterialTheme.colorScheme.primary
                                                                    } else {
                                                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                                                    },
                                                                contentColor =
                                                                    if (isCastingEffective) {
                                                                        MaterialTheme.colorScheme.onPrimary
                                                                    } else {
                                                                        contentColor
                                                                    },
                                                            ),
                                                        modifier = Modifier.size(36.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector =
                                                                if (isCastingEffective) {
                                                                    MetrolistIcons.Filled.Cast
                                                                } else {
                                                                    MetrolistIcons.Outlined.Cast
                                                                },
                                                            contentDescription = stringResource(Res.string.cast),
                                                            modifier = Modifier.size(20.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(12.dp))
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        if (!isImmersive && !usesFullscreenThumbnail && song.thumbnail != null) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier =
                                                    Modifier.artworkSwipe(
                                                        enabled = Settings.shared.swipeThumbnail,
                                                        sensitivity = Settings.shared.swipeSensitivity,
                                                        onPrevious = playbackController::skipToPrevious,
                                                        onNext = playbackController::skipToNext,
                                                    ),
                                            ) {
                                                AsyncImage(
                                                    url = song.thumbnail,
                                                    contentDescription = stringResource(Res.string.album_art),
                                                    modifier =
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .widthIn(max = 364.dp)
                                                            .aspectRatio(1f)
                                                            .clip(albumArtShape),
                                                    contentScale = ContentScale.Crop,
                                                )
                                            }
                                        }
                                        ActiveLyricsLine(
                                            lyrics = lyricsUiState.lyrics,
                                            timingOffsetMs = lyricsUiState.timingOffsetMs,
                                            isPlaying = state.isPlaying,
                                            currentPosition = displayedPosition.toLong(),
                                            songId = song.id,
                                            textColor = contentColor,
                                            isCasting = isCastingEffective,
                                            onClick = { showLyrics = true },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = showLyrics && showLyricsOffsetEditor,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            LyricsOffsetEditor(
                                offsetMs = lyricsUiState.timingOffsetMs,
                                onOffsetChange = { offset -> lyricsViewModel.updateLyricsOffset(song.id, offset) },
                                onDone = { showLyricsOffsetEditor = false },
                                contentColor = contentColor,
                            )
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth().then(playerDragModifier),
                        ) {
                            Spacer(modifier = Modifier.height(24.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AnimatedVisibility(
                                        visible = !isImmersive && showLyrics && song.thumbnail != null,
                                        enter = expandHorizontally(),
                                        exit = shrinkHorizontally(),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            AsyncImage(
                                                url = song.thumbnail,
                                                contentDescription = stringResource(Res.string.small_album_art),
                                                modifier =
                                                    Modifier
                                                        .size(48.dp)
                                                        .clip(albumArtShape),
                                                contentScale = ContentScale.Crop,
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        AnimatedContent(
                                            targetState = song.title.ifBlank { stringResource(Res.string.unknown) },
                                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                                            label = "titleAnimation",
                                        ) { title ->
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = contentColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier =
                                                    Modifier
                                                        .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                                        .clickable(enabled = song.album?.id != null) {
                                                            song.album?.id?.let { albumId ->
                                                                onDismiss()
                                                                onAlbumClick?.invoke(albumId)
                                                            }
                                                        },
                                            )
                                        }
                                        val primaryArtistId = song.artists.firstOrNull { !it.id.isNullOrEmpty() }?.id
                                        Text(
                                            text =
                                                if (song.artists.isNotEmpty()) {
                                                    song.artists.joinToString(", ") { it.name }
                                                } else {
                                                    stringResource(Res.string.unknown_artist)
                                                },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = secondaryContentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier =
                                                Modifier
                                                    .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                                    .clickable(enabled = primaryArtistId != null) {
                                                        primaryArtistId?.let { artistId ->
                                                            onDismiss()
                                                            onArtistClick?.invoke(artistId)
                                                        }
                                                    },
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                PlayerActionRow(
                                    isLyricsVisible = showLyrics,
                                    isLyricsExpanded = isLyricsExpanded,
                                    onToggleLyricsExpanded = { isLyricsExpanded = !isLyricsExpanded },
                                    onShowLyricsMenu = { showLyricsMenu = true },
                                    isLiked = isLiked,
                                    onLikeClick = { SongLikeState.toggleLike(song) },
                                    onShareClick = {
                                        coroutineScope.launch {
                                            clipboard.setText("https://music.youtube.com/watch?v=${song.id}")
                                        }
                                    },
                                )
                            }

                            val controlsVisible = !isLyricsExpanded || !Settings.shared.lyricsHideStatusBarInFullscreen

                            Spacer(
                                modifier =
                                    Modifier.height(
                                        if (Settings.shared.playerType == PlayerType.VINTAGE) 12.dp else 24.dp,
                                    ),
                            )

                            PlayerProgressSlider(
                                positionMs = displayedPosition,
                                durationMs = state.durationMs,
                                isPlaying = state.isPlaying,
                                enabled = state.durationMs > 0L && !state.isLoading,
                                onValueChange = {
                                    isSeeking = true
                                    seekPosition = it
                                },
                                onValueChangeFinished = {
                                    pendingSeekTarget = seekPosition.toLong()
                                    playbackController.seekTo(seekPosition.toLong())
                                    isSeeking = false
                                },
                                textColor = contentColor,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (state.error != null) {
                                Text(
                                    text = stringResource(Res.string.playback_error_no_playable_stream),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }

                            AnimatedVisibility(
                                visible = controlsVisible,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut(),
                            ) {
                                Column {
                                    Spacer(
                                        modifier =
                                            Modifier.height(
                                                if (Settings.shared.playerType == PlayerType.VINTAGE) 8.dp else 24.dp,
                                            ),
                                    )

                                    if (Settings.shared.playerType == PlayerType.VINTAGE) {
                                        VintagePlayerControls(
                                            text =
                                                VintagePlayerControlsText(
                                                    previous = stringResource(Res.string.previous),
                                                    play = stringResource(Res.string.play),
                                                    pause = stringResource(Res.string.pause),
                                                    next = stringResource(Res.string.next),
                                                ),
                                            isPlaying = state.isPlaying,
                                            isLoading = state.isLoading,
                                            onSkipPrevious =
                                                playbackController::skipToPrevious.takeIf {
                                                    playbackController.canSkipPrevious
                                                },
                                            onTogglePlay = playbackController::togglePlayPause,
                                            onSkipNext = playbackController::skipToNext.takeIf { playbackController.canSkipNext },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    } else {
                                        PlayerPrimaryControls(
                                            isPlaying = state.isPlaying,
                                            isLoading = state.isLoading,
                                            playText = stringResource(Res.string.play),
                                            pauseText = stringResource(Res.string.pause),
                                            previousText = stringResource(Res.string.previous),
                                            nextText = stringResource(Res.string.next),
                                            onSkipPrevious =
                                                playbackController::skipToPrevious.takeIf {
                                                    playbackController.canSkipPrevious
                                                },
                                            onTogglePlay = playbackController::togglePlayPause,
                                            onSkipNext = playbackController::skipToNext.takeIf { playbackController.canSkipNext },
                                            buttonHeight = 67.dp,
                                            showLabels = true,
                                            sideButtonContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            sideButtonContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            centerButtonContainerColor = MaterialTheme.colorScheme.primary,
                                            centerButtonContentColor = MaterialTheme.colorScheme.onPrimary,
                                            useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }

                                    // Spacer for queue sheet collapsed content
                                    AnimatedVisibility(visible = !isLyricsExpanded) {
                                        Spacer(modifier = Modifier.height(QueuePeekHeight + 16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = !isLyricsExpanded && !useLandscapeLayout,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it }),
                ) {
                    BottomSheet(
                        state = queueSheetState,
                        modifier = Modifier.fillMaxSize(),
                        isDraggableWhenCollapsed = true,
                        collapsedContentAlpha = { progress -> (1f - progress * 5f).coerceIn(0f, 1f) },
                        contentAlpha = { progress -> ((progress - 0.2f) * 4f).coerceIn(0f, 1f) },
                        preserveContentWhenCollapsed = true,
                        background = {
                            if (queueSheetState.progress > 0.05f) {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.5f * queueSheetState.progress.coerceIn(0f, 1f)))
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = { queueSheetState.collapseSoft() },
                                            ),
                                )
                            }
                        },
                        onDismiss = null,
                        collapsedContent = {
                            PlayerBottomControls(
                                sleepTimerState = sleepTimerState,
                                onShowSleepTimerChange = { showSleepTimerDialog = it },
                                isShuffleOn = state.isShuffled,
                                onToggleShuffle = playbackController::toggleShuffle,
                                repeatMode = state.repeatMode,
                                onToggleRepeat = playbackController::toggleRepeat,
                                navigationBarBottomPadding = navigationBarBottomPadding,
                                onOpenQueue = { queueSheetState.expandSoft() },
                                onShowPlayerMenu = { showPlayerMenu = true },
                                isLyricsVisible = showLyrics,
                                onIsLyricsVisibleChange = { showLyrics = it },
                            )
                        },
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Spacer(
                                    modifier =
                                        Modifier.height(
                                            statusBarTopPadding * queueSheetState.progress.coerceIn(0f, 1f),
                                        ),
                                )
                                QueueSheetDragHandle(
                                    modifier =
                                        Modifier
                                            .align(Alignment.CenterHorizontally)
                                            .graphicsLayer {
                                                alpha = ((queueSheetState.progress - 0.4f) * 2.5f).coerceIn(0f, 1f)
                                            },
                                )
                                QueueScreen(
                                    playbackController = playbackController,
                                    onDismiss = { queueSheetState.collapseSoft() },
                                    onArtistClick = onArtistClick,
                                    onAlbumClick = onAlbumClick,
                                    onAddToPlaylist = onAddToPlaylist,
                                    onShowSleepTimer = { showSleepTimerDialog = true },
                                    nestedScrollConnection = queueSheetState.preUpPostDownNestedScrollConnection,
                                    backHandlerEnabled = queueSheetState.progress > 0.2f,
                                    modifier = Modifier.fillMaxWidth().weight(1f),
                                )
                            }
                        }
                    }
                }

                if (showCastDialog && playbackController.supportsCasting) {
                    CastDeviceDialog(
                        devices = state.castDevices,
                        state = state.castState,
                        onDismiss = { showCastDialog = false },
                        onStartDiscovery = playbackController::startCastDiscovery,
                        onStopDiscovery = playbackController::stopCastDiscovery,
                        onDeviceClick = playbackController::castTo,
                        onDisconnect = playbackController::disconnectCast,
                    )
                }

                if (useLandscapeLayout && showQueue) {
                    ModalBottomSheet(
                        onDismissRequest = { showQueue = false },
                        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
                        dragHandle = { QueueSheetDragHandle() },
                    ) {
                        QueueScreen(
                            playbackController = playbackController,
                            onDismiss = { showQueue = false },
                            onArtistClick = {
                                showQueue = false
                                onArtistClick?.invoke(it)
                            },
                            onAlbumClick = {
                                showQueue = false
                                onAlbumClick?.invoke(it)
                            },
                            onAddToPlaylist = { songItem ->
                                showQueue = false
                                onAddToPlaylist?.invoke(songItem)
                            },
                            onShowSleepTimer = { showSleepTimerDialog = true },
                            nestedScrollConnection = null,
                            backHandlerEnabled = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (showPlayerMenu) {
                    ModalBottomSheet(
                        onDismissRequest = { showPlayerMenu = false },
                    ) {
                        MediaMenuSheetContent(
                            model =
                                songMediaMenuModel(
                                    song = song,
                                    isLiked = isLiked,
                                    onDismiss = { showPlayerMenu = false },
                                    onLike = { SongLikeState.toggleLike(song) },
                                    onAddToPlaylist = onAddToPlaylist?.let { cb -> { cb(song) } },
                                    onGoToArtist = onArtistClick,
                                    onGoToAlbum = onAlbumClick?.let { cb -> song.album?.id?.let { albumId -> { cb(albumId) } } },
                                    onShare = {
                                        coroutineScope.launch {
                                            clipboard.setText("https://music.youtube.com/watch?v=${song.id}")
                                        }
                                    },
                                ),
                        )
                    }
                }

                if (showLyricsMenu) {
                    LyricsMenu(
                        song = song,
                        lyricsUiState = lyricsUiState,
                        onDismiss = { showLyricsMenu = false },
                        onRefetch = { customTitle, customArtist ->
                            lyricsViewModel.loadLyrics(
                                song = song,
                                skipCache = true,
                                customTitle = customTitle,
                                customArtist = customArtist,
                            )
                        },
                        onLoadProviders = { customTitle, customArtist ->
                            lyricsViewModel.loadProviderResults(
                                song = song,
                                customTitle = customTitle,
                                customArtist = customArtist,
                            )
                        },
                        onSelectProvider = { providerResult ->
                            lyricsViewModel.selectProviderResult(song, providerResult)
                        },
                        onShowLyricsOffset = {
                            showLyricsMenu = false
                            showLyricsOffsetEditor = true
                        },
                        onSaveCustomLyrics = { customLyricsText ->
                            lyricsViewModel.saveCustomLyrics(song.id, customLyricsText)
                        },
                        onManualAiTranslationChange = { enabled ->
                            lyricsViewModel.loadLyrics(
                                song = song,
                                skipCache = true,
                                forceAiTranslation = enabled,
                            )
                        },
                    )
                }

                if (showSleepTimerDialog) {
                    SleepTimerDialog(
                        state = sleepTimerState,
                        onDismiss = { showSleepTimerDialog = false },
                        onStart = { durationMs, fadeOut ->
                            playbackController.startSleepTimer(durationMs, fadeOut)
                        },
                        onStopAfterCurrentSong = { fadeOut ->
                            playbackController.stopSleepTimerAfterCurrentSong(fadeOut)
                        },
                        onCancelTimer = {
                            playbackController.cancelSleepTimer()
                        },
                    )
                }
            }
        }
    }
}
