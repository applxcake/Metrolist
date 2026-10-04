/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.api.artwork.CanvasContentSource
import com.metrolist.shared.api.artwork.selectAnimatedCoverUrl
import com.metrolist.shared.cast.CastState
import com.metrolist.shared.constants.QueuePeekHeight
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.album_art
import com.metrolist.shared.generated.resources.cast
import com.metrolist.shared.generated.resources.collapse
import com.metrolist.shared.generated.resources.expand
import com.metrolist.shared.generated.resources.menu_seek_backward
import com.metrolist.shared.generated.resources.menu_seek_forward
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.seek_feedback_description
import com.metrolist.shared.generated.resources.seek_feedback_seconds
import com.metrolist.shared.generated.resources.small_album_art
import com.metrolist.shared.generated.resources.song
import com.metrolist.shared.generated.resources.unknown
import com.metrolist.shared.generated.resources.unknown_artist
import com.metrolist.shared.generated.resources.video
import com.metrolist.shared.playback.LocalPlayerSession
import com.metrolist.shared.playback.SleepTimerState
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.PlayerThumbnailStyle
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.LocalIsInPipMode
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.LocalPlayerImmersiveMode
import com.metrolist.shared.ui.components.BottomSheet
import com.metrolist.shared.ui.components.BottomSheetState
import com.metrolist.shared.ui.components.COLLAPSED_ANCHOR
import com.metrolist.shared.ui.components.CastDeviceDialog
import com.metrolist.shared.ui.components.CrossfadeArtwork
import com.metrolist.shared.ui.components.LiquidBackground
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.SleepTimerDialog
import com.metrolist.shared.ui.components.VintagePlayerControls
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.LyricsOffsetEditor
import com.metrolist.shared.ui.components.rememberBottomSheetState
import com.metrolist.shared.ui.haptics.HapticType
import com.metrolist.shared.ui.haptics.rememberHapticManager
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.NavigationBackHandler
import com.metrolist.shared.ui.utils.nativeBlurCompat
import com.metrolist.shared.ui.utils.rememberReduceVisualEffects
import com.metrolist.shared.ui.utils.supportsNativeBlur
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.viewmodels.PlayerViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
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
                    val threshold = artworkSwipeThresholdPx(size.width.toFloat(), sensitivity)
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

private val M3EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val M3EmphasizedAccelerateEasing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
private val M3EmphasizedDecelerateEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

private fun playerTextTransition(delayMillis: Int = 0): AnimatedContentTransitionScope<String>.() -> ContentTransform =
    {
        (
            fadeIn(
                animationSpec =
                    tween(
                        durationMillis = 350,
                        delayMillis = delayMillis,
                        easing = M3EmphasizedEasing,
                    ),
            ) +
                slideInVertically(
                    animationSpec =
                        tween(
                            durationMillis = 400,
                            delayMillis = delayMillis,
                            easing = M3EmphasizedDecelerateEasing,
                        ),
                ) { it / 5 }
        ).togetherWith(
            fadeOut(
                animationSpec =
                    tween(
                        durationMillis = 220,
                        easing = M3EmphasizedAccelerateEasing,
                    ),
            ) +
                slideOutVertically(
                    animationSpec =
                        tween(
                            durationMillis = 220,
                            easing = M3EmphasizedAccelerateEasing,
                        ),
                ) { -it / 5 },
        )
    }

@Composable
internal fun Modifier.artworkSeekGestures(
    seekEnabled: Boolean,
    stepMs: Long,
    onTap: (() -> Unit)?,
    tapLabel: String?,
    onSeek: (Long) -> Unit,
): Modifier {
    if (onTap != null) {
        return this.clickable(
            interactionSource = null,
            indication = null,
            onClickLabel = tapLabel,
            onClick = onTap,
        )
    }
    if (!seekEnabled) return this
    val currentOnSeek by rememberUpdatedState(onSeek)
    return this.pointerInput(stepMs) {
        detectTapGestures(
            onDoubleTap = { offset -> currentOnSeek(if (offset.x < size.width / 2f) -stepMs else stepMs) },
        )
    }
}

internal data class SeekFeedback(
    val deltaMs: Long,
    val nonce: Int,
)

@Composable
internal fun SeekFeedbackOverlay(
    feedback: SeekFeedback?,
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val reduceVisualEffects = rememberReduceVisualEffects()
    val spatialSpec =
        if (reduceVisualEffects) snap<Float>() else MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val effectsSpec =
        if (reduceVisualEffects) snap<Float>() else MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val deltaMs = feedback?.deltaMs ?: 0L
    val forward = deltaMs >= 0L
    val label = stringResource(Res.string.seek_feedback_seconds, (abs(deltaMs) / 1000L).toInt())
    val directionLabel = stringResource(if (forward) Res.string.menu_seek_forward else Res.string.menu_seek_backward)
    val seekDescription = stringResource(Res.string.seek_feedback_description, directionLabel, label)
    val density = LocalDensity.current
    val nudgeDistance = with(density) { 12.dp.toPx() }
    val supportsBlur = supportsNativeBlur(reduceVisualEffects)
    val labelShadow =
        remember(density) {
            Shadow(
                color = Color.Black.copy(alpha = 0.55f),
                offset = Offset(0f, with(density) { 1.dp.toPx() }),
                blurRadius = with(density) { 6.dp.toPx() },
            )
        }

    val arrowNudge = remember { Animatable(0f) }
    LaunchedEffect(feedback?.nonce) {
        if (feedback == null) return@LaunchedEffect
        arrowNudge.snapTo(if (forward) nudgeDistance else -nudgeDistance)
        arrowNudge.animateTo(0f, animationSpec = spatialSpec)
    }

    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(initialScale = 0.7f, animationSpec = spatialSpec) + fadeIn(animationSpec = effectsSpec),
        exit = scaleOut(targetScale = 0.9f, animationSpec = spatialSpec) + fadeOut(animationSpec = effectsSpec),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier =
                Modifier
                    .size(96.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = seekDescription
                        liveRegion = LiveRegionMode.Polite
                    },
        ) {
            Box(modifier = Modifier.size(32.dp)) {
                if (supportsBlur) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.FastForward,
                        contentDescription = null,
                        tint = Color.Black.copy(alpha = 0.45f),
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .offset(y = 1.dp)
                                .blur(6.dp, BlurredEdgeTreatment.Unbounded)
                                .graphicsLayer {
                                    if (!forward) scaleX = -1f
                                    translationX = arrowNudge.value
                                },
                    )
                }
                Icon(
                    imageVector = MetrolistIcons.Outlined.FastForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (!forward) scaleX = -1f
                                translationX = arrowNudge.value
                            },
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, shadow = labelShadow),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    bottomSheetState: BottomSheetState,
    onClose: () -> Unit = {},
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToListenTogether: () -> Unit = {},
    modifier: Modifier = Modifier,
    requestPlayPauseFocus: Boolean = false,
    onPlayPauseFocusRequested: () -> Unit = {},
    onLyricsVisibleChange: (Boolean) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val currentSong = uiState.currentSong
    val isPlaying = uiState.isPlaying
    val duration = uiState.duration
    val repeatMode = uiState.repeatMode
    val isShuffleOn = uiState.isShuffleOn
    val queueItems = uiState.queueItems
    val currentQueueIndex = uiState.currentQueueIndex
    val isLiked = uiState.isLiked
    SideEffect { onLyricsVisibleChange(uiState.isLyricsVisible) }

    val platform = LocalPlayerPlatform.current
    val playerConnection = LocalPlayerSession.current
    val isPlaybackLoading by playerConnection?.isPlaybackLoading?.collectAsState()
        ?: remember { mutableStateOf(false) }
    val volume by playerConnection?.volume?.collectAsState() ?: remember { mutableFloatStateOf(1f) }
    val sleepTimerState by playerConnection?.sleepTimerState?.collectAsState()
        ?: remember { mutableStateOf(SleepTimerState()) }
    val isPlayerConnected by playerConnection?.isConnected?.collectAsState() ?: remember { mutableStateOf(false) }
    val playbackResource by playerConnection?.currentPlaybackResource?.collectAsState()
        ?: remember { mutableStateOf(null) }
    val artworkCrossfade = platform.artworkCrossfade()
    val crossfadeNextArtworkUrl = artworkCrossfade.nextArtworkUrl
    val artworkCrossfadeProgress = artworkCrossfade.progress
    val isVideoViewerVisible by playerConnection?.isVideoViewerVisible?.collectAsState()
        ?: remember { mutableStateOf(true) }
    val isListenTogetherGuest = platform.isListenTogetherGuest() || platform.isDeviceConnectGuest()
    val castDevices by playerConnection?.castDevices?.collectAsState() ?: remember { mutableStateOf(emptyList()) }
    val castState by playerConnection?.castState?.collectAsState() ?: remember {
        mutableStateOf(
            CastState(),
        )
    }
    var showCastDialog by remember { mutableStateOf(false) }
    var showDeviceConnectSheet by remember { mutableStateOf(false) }
    val openCastDialog = platform.rememberCastDialogLauncher { showCastDialog = true }
    val isVideoModeActive by playerConnection?.isVideoModeActive?.collectAsState()
        ?: remember { mutableStateOf(false) }
    val isVideoModeResolving by playerConnection?.isVideoModeResolving?.collectAsState()
        ?: remember { mutableStateOf(false) }
    val showVideoButton =
        platform.supportsVideoPlayback &&
            shouldShowVideoButton(
                isListenTogetherGuest = isListenTogetherGuest,
                hideVideoSongs = Settings.shared.hideVideoSongs,
                videoPlaybackEnabled = Settings.shared.musicVideoPlaybackEnabled,
                songId = currentSong?.id,
                musicVideoType = currentSong?.musicVideoType,
            )

    var showPlayerMenu by remember { mutableStateOf(false) }
    var showSongDetails by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showLyricsMenu by remember { mutableStateOf(false) }
    var showLyricsOffsetEditor by rememberSaveable(currentSong?.id) { mutableStateOf(false) }
    val hapticManager = rememberHapticManager()
    var seekFeedback by remember { mutableStateOf<SeekFeedback?>(null) }
    var seekFeedbackVisible by remember { mutableStateOf(false) }
    val artworkSeekStepMs = Settings.shared.seekDurationSeconds * 1000L
    val onArtworkSeek: (Long) -> Unit = { deltaMs ->
        viewModel.seekBy(deltaMs)
        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
        seekFeedback = SeekFeedback(deltaMs = deltaMs, nonce = (seekFeedback?.nonce ?: 0) + 1)
    }
    LaunchedEffect(seekFeedback) {
        if (seekFeedback != null) {
            seekFeedbackVisible = true
            delay(650)
            seekFeedbackVisible = false
        }
    }
    val isPlayerContentVisible by remember(bottomSheetState) {
        derivedStateOf { bottomSheetState.value > bottomSheetState.collapsedBound && !bottomSheetState.isCollapsed }
    }
    val isPlayerBackHandlerEnabled by remember(bottomSheetState) {
        derivedStateOf { bottomSheetState.progress > 0.2f && !bottomSheetState.isDismissed }
    }

    if (isPlayerBackHandlerEnabled) {
        NavigationBackHandler {
            when {
                showLyricsOffsetEditor -> showLyricsOffsetEditor = false
                uiState.isFullscreen -> viewModel.toggleFullscreen()
                else -> onClose()
            }
        }
    }

    val isTv = LocalIsTv.current
    val isInPipMode = LocalIsInPipMode.current

    LaunchedEffect(bottomSheetState.isCollapsed, bottomSheetState.isDismissed, isInPipMode) {
        if ((bottomSheetState.isCollapsed || bottomSheetState.isDismissed || isInPipMode) && uiState.isFullscreen) {
            viewModel.setFullscreen(false)
        }
    }

    val windowSize = LocalWindowInfo.current.containerSize
    val isLandscape = windowSize.width > windowSize.height
    val windowWidth = with(LocalDensity.current) { windowSize.width.toDp() }
    val reduceVisualEffects = rememberReduceVisualEffects()
    val artworkSwipeEnabled =
        shouldEnableArtworkSwipe(
            enabled = Settings.shared.swipeThumbnail,
            isTv = isTv,
            touchExplorationEnabled = platform.isTouchExplorationEnabled(),
        )
    val isImmersive = Settings.shared.immersivePlayer
    val shouldHideSystemBars =
        !isInPipMode &&
            (
                (uiState.isFullscreen && isPlayerContentVisible) ||
                    (bottomSheetState.isExpanded && (isImmersive || uiState.isLyricsExpanded))
            )
    platform.PlayerWindowEffects(
        hideSystemBars = shouldHideSystemBars,
        lockLandscape =
            !isTv && uiState.isFullscreen && !bottomSheetState.isCollapsed && !bottomSheetState.isDismissed && !isInPipMode,
    )

    // Preserve sheet state without running off-screen artwork, lyrics, and slider animations.
    if (!isPlayerContentVisible || isInPipMode) return

    val playerThumbnailStyle =
        if (Settings.shared.isPlayerCanvasEnabled) {
            PlayerThumbnailStyle.CANVAS
        } else {
            Settings.shared.playerThumbnailStyle
        }
    val playerType = Settings.shared.playerType
    val usesCanvasThumbnail = playerThumbnailStyle == PlayerThumbnailStyle.CANVAS
    val usesFullscreenThumbnail = playerThumbnailStyle == PlayerThumbnailStyle.FULLSCREEN
    var failedArtworkUrls by remember(
        currentSong?.id,
        currentSong?.musicVideoCanvas,
        playerThumbnailStyle,
        Settings.shared.enableAnimatedCovers,
        Settings.shared.youtubeCanvasMode,
        Settings.shared.youtubeCanvasQuality,
        Settings.shared.animatedCoverResolution,
    ) {
        mutableStateOf(emptySet<String>())
    }
    val selectedAnimatedCover =
        currentSong?.let {
            selectAnimatedCoverUrl(
                canvasUrl = it.spotifyAnimatedCoverUrl,
                musicVideoUrl = it.musicVideoCanvas?.url,
                animatedCoverUrl = it.appleMusicAnimatedCoverUrl,
                canvasState = it.canvasState,
                thumbnailStyle = playerThumbnailStyle,
                failedUrls = failedArtworkUrls,
                contentOrder = CanvasContentSource.parseOrder(Settings.shared.canvasContentOrder),
                enabledSources =
                    CanvasContentSource.parseEnabled(Settings.shared.canvasEnabledSources).let { sources ->
                        if (Settings.shared.musicVideoPlaybackEnabled) sources else sources - CanvasContentSource.YOUTUBE_MUSIC_VIDEO
                    },
                animatedCoversEnabled = Settings.shared.enableAnimatedCovers,
            )
        }
    val selectedMusicVideoCanvas = currentSong?.musicVideoCanvas?.takeIf { it.url == selectedAnimatedCover }
    val fullscreenCanvasUrl = selectedAnimatedCover.takeIf { usesCanvasThumbnail }
    var canvasReady by remember(fullscreenCanvasUrl, selectedMusicVideoCanvas) { mutableStateOf(false) }
    val showCanvas = fullscreenCanvasUrl != null && canvasReady
    val selectedPlayerBackground = Settings.shared.playerBackgroundStyle
    val requestedPlayerBackground =
        if (usesFullscreenThumbnail && selectedPlayerBackground == PlayerBackgroundStyle.ANIMATED_GRADIENT) {
            PlayerBackgroundStyle.GRADIENT
        } else {
            selectedPlayerBackground
        }
    val playerBackground =
        if (reduceVisualEffects) {
            when (requestedPlayerBackground) {
                PlayerBackgroundStyle.ANIMATED_GRADIENT -> PlayerBackgroundStyle.GRADIENT
                else -> requestedPlayerBackground
            }
        } else {
            requestedPlayerBackground
        }
    val useRoundedRectPlayButton = Settings.shared.useRoundedRectPlayButton
    val playPauseFocusRequester = remember { FocusRequester() }
    val controlsVisible = !uiState.isLyricsExpanded || !Settings.shared.lyricsHideStatusBarInFullscreen

    LaunchedEffect(bottomSheetState.isExpanded, requestPlayPauseFocus, currentSong?.id, controlsVisible) {
        if (bottomSheetState.isExpanded && requestPlayPauseFocus && controlsVisible) {
            runCatching { playPauseFocusRequester.requestFocus() }
            onPlayPauseFocusRequested()
        }
    }

    val usesGradientBackground =
        playerBackground == PlayerBackgroundStyle.GRADIENT || playerBackground == PlayerBackgroundStyle.ANIMATED_GRADIENT
    val gradientColors = if (usesGradientBackground && currentSong?.displayThumbnail != null) uiState.gradientColors else emptyList()

    val shouldPresentMusicVideo =
        shouldShowMusicVideoSurface(
            isVideoModeActive = isVideoModeActive,
            isVideoViewerVisible = isVideoViewerVisible,
            hasVideo = playbackResource?.hasVideo == true,
        )
    val showVideoSurface =
        shouldPresentMusicVideo &&
            !bottomSheetState.isCollapsed &&
            !uiState.isLyricsVisible

    val isCanvasBackdropVisible =
        showCanvas &&
            !bottomSheetState.isCollapsed &&
            !showVideoSurface &&
            !uiState.isLyricsVisible
    val textBackgroundColor by animateColorAsState(
        targetValue =
            if (isCanvasBackdropVisible) {
                Color.White
            } else {
                when (playerBackground) {
                    PlayerBackgroundStyle.BLURRED_ARTWORK,
                    PlayerBackgroundStyle.LIQUID,
                    -> if (currentSong?.displayThumbnail != null) Color.White else MaterialTheme.colorScheme.onSurface

                    PlayerBackgroundStyle.GRADIENT,
                    PlayerBackgroundStyle.ANIMATED_GRADIENT,
                    -> Color.White

                    PlayerBackgroundStyle.SOLID -> MaterialTheme.colorScheme.onSurface
                }
            },
        label = "TextBackgroundColor",
    )

    var lastFetchedSongId by remember { mutableStateOf<String?>(null) }
    var canvasMinimalUi by rememberSaveable(currentSong?.id) { mutableStateOf(false) }
    val shouldLoadLyrics = uiState.isLyricsVisible || Settings.shared.showLyricsOnPlayer || canvasMinimalUi

    LaunchedEffect(currentSong?.id, shouldLoadLyrics) {
        if (shouldLoadLyrics && currentSong != null && lastFetchedSongId != currentSong.id) {
            lastFetchedSongId = currentSong.id
            viewModel.loadLyrics(currentSong)
        }
    }

    val nextSong = queueItems.getOrNull(currentQueueIndex + 1)
    LaunchedEffect(currentSong?.id, nextSong?.id, shouldLoadLyrics) {
        if (shouldLoadLyrics && nextSong != null) {
            viewModel.currentPosition
                .map { it >= 30_000L }
                .distinctUntilChanged()
                .collectLatest { shouldPrefetch ->
                    if (shouldPrefetch) {
                        delay(1_000L.milliseconds)
                        viewModel.prefetchLyrics(nextSong)
                    }
                }
        }
    }

    val targetBackgroundColor =
        when (playerBackground) {
            PlayerBackgroundStyle.BLURRED_ARTWORK,
            PlayerBackgroundStyle.GRADIENT,
            PlayerBackgroundStyle.ANIMATED_GRADIENT,
            PlayerBackgroundStyle.SOLID,
            PlayerBackgroundStyle.LIQUID,
            -> MaterialTheme.colorScheme.surfaceContainer
        }
    val backgroundColor by animateColorAsState(
        targetValue = targetBackgroundColor,
        animationSpec = tween(500, easing = M3EmphasizedEasing),
        label = "playerBackgroundColor",
    )

    val targetSideButtonContainerColor =
        if (isCanvasBackdropVisible) {
            Color.Black.copy(alpha = 0.2f)
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        }
    val sideButtonContainerColor by animateColorAsState(
        targetValue = targetSideButtonContainerColor,
        animationSpec = tween(500, easing = M3EmphasizedEasing),
        label = "sideButtonContainerColor",
    )

    val targetSideButtonContentColor =
        if (isCanvasBackdropVisible) {
            Color.White
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        }
    val sideButtonContentColor by animateColorAsState(
        targetValue = targetSideButtonContentColor,
        animationSpec = tween(500, easing = M3EmphasizedEasing),
        label = "sideButtonContentColor",
    )

    val palette = MaterialTheme.colorScheme

    val gradientColorStops =
        remember(gradientColors, palette) {
            val stops = playerGradientStops(gradientColors)
            if (stops.isNotEmpty()) {
                stops
            } else if (playerBackground == PlayerBackgroundStyle.GRADIENT || playerBackground == PlayerBackgroundStyle.ANIMATED_GRADIENT) {
                arrayOf(
                    0.0f to palette.primaryContainer,
                    0.5f to palette.tertiaryContainer,
                    1.0f to palette.surfaceContainer,
                )
            } else {
                emptyArray()
            }
        }

    val animatedColor0 by animateColorAsState(
        targetValue = gradientColorStops.getOrNull(0)?.second ?: palette.surfaceContainer,
        animationSpec = tween(500, easing = M3EmphasizedEasing),
        label = "animatedColor0",
    )
    val animatedColor1 by animateColorAsState(
        targetValue = gradientColorStops.getOrNull(1)?.second ?: palette.surfaceContainer,
        animationSpec = tween(500, easing = M3EmphasizedEasing),
        label = "animatedColor1",
    )
    val animatedColor2 by animateColorAsState(
        targetValue = gradientColorStops.getOrNull(2)?.second ?: palette.surfaceContainer,
        animationSpec = tween(500, easing = M3EmphasizedEasing),
        label = "animatedColor2",
    )
    val animatedGradientColorStops =
        remember(animatedColor0, animatedColor1, animatedColor2, gradientColorStops.size) {
            if (gradientColorStops.size >= 3) {
                arrayOf(
                    gradientColorStops[0].first to animatedColor0,
                    gradientColorStops[1].first to animatedColor1,
                    gradientColorStops[2].first to animatedColor2,
                )
            } else {
                gradientColorStops
            }
        }

    val lyricsBackgroundAlpha by animateFloatAsState(
        targetValue = if (uiState.isLyricsVisible) 1f else 0f,
        animationSpec = tween(durationMillis = if (uiState.isLyricsVisible) 400 else 300),
        label = "lyricsBackgroundAlpha",
    )

    val albumArtCornerRadius by animateDpAsState(
        targetValue = if (usesCanvasThumbnail || uiState.isLyricsVisible) 8.dp else 28.dp,
        animationSpec =
            spring(
                stiffness = Spring.StiffnessMediumLow,
                dampingRatio = Spring.DampingRatioNoBouncy,
            ),
        label = "albumArtCornerRadius",
    )
    val albumArtShape = RoundedCornerShape(albumArtCornerRadius)
    val albumArtBoundsTransform =
        remember {
            BoundsTransform { _, _ ->
                spring(
                    stiffness = Spring.StiffnessMediumLow,
                    dampingRatio = Spring.DampingRatioNoBouncy,
                )
            }
        }

    CompositionLocalProvider(LocalPlayerImmersiveMode provides shouldHideSystemBars) {
        BoxWithConstraints(
            modifier =
                modifier
                    .fillMaxSize()
                    .focusGroup(),
        ) {
            val screenWidth = this.maxWidth
            val maxHeight = this.maxHeight
            val useLandscapeLayout = (isLandscape || screenWidth > maxHeight) && screenWidth >= 600.dp && maxHeight >= 320.dp
            val useTabletLayout = useLandscapeLayout && minOf(screenWidth, maxHeight) >= 600.dp
            val showFullscreenThumbnailBackground = usesFullscreenThumbnail && !useLandscapeLayout
            val navigationBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val displayCutoutTopPadding = WindowInsets.displayCutout.asPaddingValues().calculateTopPadding()
            val queueSheetTopPadding =
                maxOf(
                    statusBarTopPadding,
                    if (displayCutoutTopPadding > 0.dp) displayCutoutTopPadding + 4.dp else 0.dp,
                    if (isImmersive) 16.dp else 0.dp,
                )
            val queuePeekHeight = if (useLandscapeLayout) 0.dp else QueuePeekHeight + 16.dp + navigationBarBottomPadding
            val queueSheetState =
                rememberBottomSheetState(
                    dismissedBound = 0.dp,
                    collapsedBound = queuePeekHeight,
                    expandedBound = maxHeight,
                    initialAnchor = COLLAPSED_ANCHOR,
                )

            LaunchedEffect(useLandscapeLayout, uiState.isLyricsExpanded) {
                if (useLandscapeLayout && uiState.isLyricsExpanded) {
                    viewModel.setLyricsExpanded(false)
                }
            }

            var showQueue by rememberSaveable { mutableStateOf(false) }
            val canvasMotionDuration = if (reduceVisualEffects) 0 else 320
            val canvasFadeDuration = if (reduceVisualEffects) 0 else 180
            val canvasControlsEnter =
                expandVertically(animationSpec = tween(canvasMotionDuration, easing = FastOutSlowInEasing)) +
                    fadeIn(animationSpec = tween(canvasFadeDuration))
            val canvasControlsExit =
                shrinkVertically(animationSpec = tween(canvasMotionDuration, easing = FastOutSlowInEasing)) +
                    fadeOut(animationSpec = tween(canvasFadeDuration))

            LaunchedEffect(showCanvas, uiState.isLyricsVisible, showVideoSurface) {
                if (!showCanvas || uiState.isLyricsVisible || showVideoSurface) {
                    canvasMinimalUi = false
                }
            }

            LaunchedEffect(showQueue) {
                if (showQueue && !useLandscapeLayout) {
                    showQueue = false
                    queueSheetState.expandSoft()
                }
            }

            var playerRootHeightPx by remember { mutableFloatStateOf(0f) }
            var songTitleTopPx by remember { mutableFloatStateOf(Float.NaN) }
            var artistBottomPx by remember { mutableFloatStateOf(Float.NaN) }
            val fullscreenTransitionBounds =
                remember(playerRootHeightPx, songTitleTopPx, artistBottomPx) {
                    if (
                        playerRootHeightPx > 0f &&
                        !songTitleTopPx.isNaN() &&
                        !artistBottomPx.isNaN()
                    ) {
                        val start =
                            (
                                (songTitleTopPx - playerRootHeightPx * FULLSCREEN_TITLE_TRANSITION_OFFSET_FRACTION) /
                                    playerRootHeightPx
                            ).coerceIn(0f, 0.85f)
                        val end =
                            (artistBottomPx / playerRootHeightPx)
                                .coerceAtLeast(start + FULLSCREEN_MIN_FADE_SPAN_FRACTION)
                                .coerceIn(start, 1f)
                        FullscreenTransitionBounds(
                            bottomTransitionStartFraction = start,
                            bottomTransitionEndFraction = end,
                        )
                    } else {
                        null
                    }
                }

            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .onSizeChanged { playerRootHeightPx = it.height.toFloat() },
            ) {
                // Background
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(backgroundColor),
                )

                // Sheet motion is already animated; read it in the layer, not the player composition.
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = bottomSheetState.progress.coerceIn(0f, 1f) }) {
                    if (showFullscreenThumbnailBackground && currentSong?.displayThumbnail != null && !showVideoSurface) {
                        FullscreenThumbnailBackground(
                            thumbnailUrl = currentSong.displayThumbnail!!,
                            playerBackground = playerBackground,
                            backgroundColor = backgroundColor,
                            gradientColorStops = animatedGradientColorStops,
                            alpha = 1f - lyricsBackgroundAlpha,
                            transitionBounds = fullscreenTransitionBounds,
                            reduceVisualEffects = reduceVisualEffects,
                            isLandscape = useLandscapeLayout,
                            animatedCoverUrl =
                                selectedAnimatedCover.takeUnless { bottomSheetState.isCollapsed },
                            animatedCoverHeaders = selectedMusicVideoCanvas?.resource?.headers.orEmpty(),
                            animatedCoverPlaybackResource = selectedMusicVideoCanvas?.resource,
                            animatedCoverClips = selectedMusicVideoCanvas?.clips.orEmpty(),
                            useActualDurationForAnimatedCoverClips = selectedMusicVideoCanvas?.needsActualDuration == true,
                            onAnimatedCoverError = { url -> failedArtworkUrls = failedArtworkUrls + url },
                            crossfadeNextThumbnailUrl = crossfadeNextArtworkUrl,
                            artworkCrossfadeProgress = artworkCrossfadeProgress,
                        )
                    } else if (
                        !showCanvas &&
                        (playerBackground == PlayerBackgroundStyle.BLURRED_ARTWORK || (usesFullscreenThumbnail && showVideoSurface)) &&
                        currentSong?.displayThumbnail != null
                    ) {
                        val nativeBlur = supportsNativeBlur(reduceVisualEffects, allowReducedQuality = true)
                        val blurRadiusPx =
                            if (reduceVisualEffects) PLAYER_BACKGROUND_REDUCED_BLUR_RADIUS_PX else PLAYER_BACKGROUND_BLUR_RADIUS_PX
                        val isQueueCrossfading = crossfadeNextArtworkUrl != null && artworkCrossfadeProgress > 0f

                        var blurredSlot0Url by remember { mutableStateOf(currentSong.displayThumbnail) }
                        var blurredSlot1Url by remember { mutableStateOf<String?>(null) }
                        var blurredActiveSlot by remember { mutableIntStateOf(0) }
                        val blurredAnimatable = remember { Animatable(1f) }

                        val currentUrl = currentSong.displayThumbnail
                        val incomingSlot = 1 - blurredActiveSlot
                        val incomingUrl = if (incomingSlot == 0) blurredSlot0Url else blurredSlot1Url
                        val activeUrl = if (blurredActiveSlot == 0) blurredSlot0Url else blurredSlot1Url

                        val effectiveBlurredActiveSlot =
                            if (currentUrl != null && currentUrl == incomingUrl) {
                                incomingSlot
                            } else {
                                blurredActiveSlot
                            }

                        LaunchedEffect(crossfadeNextArtworkUrl, isQueueCrossfading) {
                            if (isQueueCrossfading && crossfadeNextArtworkUrl != null) {
                                val targetIncoming = 1 - effectiveBlurredActiveSlot
                                if (targetIncoming == 0) {
                                    blurredSlot0Url = crossfadeNextArtworkUrl
                                } else {
                                    blurredSlot1Url = crossfadeNextArtworkUrl
                                }
                            }
                        }

                        LaunchedEffect(currentUrl) {
                            if (currentUrl != activeUrl) {
                                if (currentUrl != null && currentUrl == incomingUrl) {
                                    blurredActiveSlot = incomingSlot
                                    blurredAnimatable.snapTo(1f)
                                } else if (activeUrl != null && currentUrl != null) {
                                    val targetIncoming = 1 - blurredActiveSlot
                                    if (targetIncoming == 0) {
                                        blurredSlot0Url = currentUrl
                                    } else {
                                        blurredSlot1Url = currentUrl
                                    }
                                    blurredAnimatable.snapTo(0f)
                                    blurredAnimatable.animateTo(
                                        targetValue = 1f,
                                        animationSpec = tween(500, easing = M3EmphasizedEasing),
                                    )
                                    blurredActiveSlot = targetIncoming
                                } else {
                                    if (blurredActiveSlot == 0) blurredSlot0Url = currentUrl else blurredSlot1Url = currentUrl
                                    blurredAnimatable.snapTo(1f)
                                }
                            }
                        }

                        val (slot0Alpha, slot1Alpha) =
                            when {
                                isQueueCrossfading -> {
                                    val p = artworkCrossfadeProgress.coerceIn(0f, 1f)
                                    val angle = p * (PI.toFloat() / 2f)
                                    val aAlpha = cos(angle).coerceIn(0f, 1f)
                                    val iAlpha = sin(angle).coerceIn(0f, 1f)
                                    if (effectiveBlurredActiveSlot == 0) aAlpha to iAlpha else iAlpha to aAlpha
                                }

                                blurredAnimatable.value < 1f -> {
                                    val p = blurredAnimatable.value.coerceIn(0f, 1f)
                                    val angle = p * (PI.toFloat() / 2f)
                                    val aAlpha = cos(angle).coerceIn(0f, 1f)
                                    val iAlpha = sin(angle).coerceIn(0f, 1f)
                                    if (blurredActiveSlot == 0) aAlpha to iAlpha else iAlpha to aAlpha
                                }

                                else -> {
                                    if (effectiveBlurredActiveSlot == 0) 1f to 0f else 0f to 1f
                                }
                            }

                        val baseAlpha = if (nativeBlur) 0.6f else 0.22f
                        if (blurredSlot0Url != null) {
                            AsyncImage(
                                url = blurredSlot0Url,
                                contentDescription = null,
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .alpha(baseAlpha * slot0Alpha)
                                        .nativeBlurCompat(blurRadiusPx, enabled = nativeBlur),
                                contentScale = ContentScale.Crop,
                            )
                        }
                        if (blurredSlot1Url != null) {
                            AsyncImage(
                                url = blurredSlot1Url,
                                contentDescription = null,
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .alpha(baseAlpha * slot1Alpha)
                                        .nativeBlurCompat(blurRadiusPx, enabled = nativeBlur),
                                contentScale = ContentScale.Crop,
                            )
                        }
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .background(
                                        Color.Black.copy(
                                            alpha = if (nativeBlur) BLURRED_ARTWORK_FULL_SCRIM_ALPHA else LEGACY_BLUR_FALLBACK_SCRIM_ALPHA,
                                        ),
                                    ),
                        )
                    } else if (!showCanvas && playerBackground == PlayerBackgroundStyle.LIQUID && currentSong?.displayThumbnail != null) {
                        LiquidBackground(
                            artworkUrl = currentSong.displayThumbnail,
                            nextArtworkUrl = crossfadeNextArtworkUrl,
                            progress = artworkCrossfadeProgress,
                            modifier = Modifier.fillMaxSize(),
                            reduceVisualEffects = reduceVisualEffects,
                            isLyricsVisible = uiState.isLyricsVisible,
                        )
                    }

                    if (
                        !showCanvas && !showFullscreenThumbnailBackground &&
                        animatedGradientColorStops.isNotEmpty() &&
                        (playerBackground == PlayerBackgroundStyle.GRADIENT || playerBackground == PlayerBackgroundStyle.ANIMATED_GRADIENT)
                    ) {
                        val stops =
                            rememberAnimatedGradientStops(
                                gradientColorStops = animatedGradientColorStops,
                                animate = playerBackground == PlayerBackgroundStyle.ANIMATED_GRADIENT && !reduceVisualEffects,
                            )
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Brush.verticalGradient(colorStops = stops))
                                .background(Color.Black.copy(alpha = 0.2f)),
                        )
                    }

                    val canvasBackgroundUrl = fullscreenCanvasUrl.takeUnless { bottomSheetState.isCollapsed || showVideoSurface }
                    AnimatedContent(
                        targetState =
                            if (canvasBackgroundUrl != null &&
                                currentSong?.displayThumbnail != null
                            ) {
                                canvasBackgroundUrl
                            } else {
                                null
                            },
                        transitionSpec = {
                            fadeIn(animationSpec = tween(400, easing = M3EmphasizedEasing)) togetherWith
                                fadeOut(animationSpec = tween(350, easing = M3EmphasizedEasing))
                        },
                        label = "fullscreenCanvasCrossfade",
                    ) { bgUrl ->
                        if (bgUrl != null) {
                            val crossfadeAlpha =
                                if (artworkCrossfadeProgress > 0f) {
                                    cos(artworkCrossfadeProgress.coerceIn(0f, 1f) * (PI.toFloat() / 2f)).coerceIn(0f, 1f)
                                } else {
                                    1f
                                }
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .alpha(1f - lyricsBackgroundAlpha)
                                    .graphicsLayer { alpha = crossfadeAlpha },
                            ) {
                                AnimatedCoverVideo(
                                    url = bgUrl,
                                    headers = selectedMusicVideoCanvas?.resource?.headers.orEmpty(),
                                    playbackResource = selectedMusicVideoCanvas?.resource,
                                    clips = selectedMusicVideoCanvas?.clips.orEmpty(),
                                    useActualDurationForClips = selectedMusicVideoCanvas?.needsActualDuration == true,
                                    onError = { failedArtworkUrls = failedArtworkUrls + bgUrl },
                                    onReadyChanged = { ready -> canvasReady = ready },
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (showCanvas) {
                                    Box(
                                        Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    0f to Color.Black.copy(alpha = 0.65f),
                                                    0.12f to Color.Black.copy(alpha = 0.45f),
                                                    0.3f to Color.Black.copy(alpha = 0.2f),
                                                    0.48f to Color.Black.copy(alpha = 0.2f),
                                                    0.64f to Color.Black.copy(alpha = 0.65f),
                                                    1f to Color.Black.copy(alpha = 0.8f),
                                                ),
                                            ),
                                    )
                                }
                            }
                        }
                    }

                    LyricsPlayerBackground(
                        playerBackground = playerBackground,
                        thumbnailUrl = currentSong?.displayThumbnail,
                        backgroundColor = backgroundColor,
                        gradientColorStops = animatedGradientColorStops,
                        alpha = lyricsBackgroundAlpha,
                        reduceVisualEffects = reduceVisualEffects,
                    )
                }

                // Main player content
                SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                    val sharedTransitionScope = this
                    if (uiState.isFullscreen) {
                        FullscreenPlayerContent(
                            viewModel = viewModel,
                            currentSong = currentSong,
                            isPlaying = isPlaying,
                            duration = duration,
                            isLiked = isLiked,
                            uiState = uiState,
                            textBackgroundColor = textBackgroundColor,
                            showVideoSurface = shouldPresentMusicVideo,
                            onNavigateToArtist = onNavigateToArtist,
                            onToggleLike = viewModel::toggleLike,
                            onShareSong = viewModel::shareSong,
                            onToggleFullscreen = viewModel::toggleFullscreen,
                            onShowPlayerMenu = { showPlayerMenu = true },
                            onOpenCast = openCastDialog,
                            isCasting = castState.isConnected,
                        )
                    } else if (useLandscapeLayout) {
                        if (useTabletLayout) {
                            TabletPlayerContent(
                                viewModel = viewModel,
                                showLyricsOffsetEditor = showLyricsOffsetEditor,
                                onLyricsOffsetChange = { offset -> currentSong?.let { viewModel.setLyricsOffset(it.id, offset) } },
                                onDoneLyricsOffset = { showLyricsOffsetEditor = false },
                                currentSong = currentSong,
                                crossfadeNextArtworkUrl = crossfadeNextArtworkUrl,
                                artworkCrossfadeProgress = artworkCrossfadeProgress,
                                crossfadeNextTitle = artworkCrossfade.nextTitle,
                                crossfadeNextArtist = artworkCrossfade.nextArtist,
                                isPlaying = isPlaying,
                                duration = duration,
                                isLiked = isLiked,
                                uiState = uiState,
                                textBackgroundColor = textBackgroundColor,
                                sideButtonContainerColor = sideButtonContainerColor,
                                sideButtonContentColor = sideButtonContentColor,
                                reduceVisualEffects = reduceVisualEffects,
                                sleepTimerState = sleepTimerState,
                                isShuffleOn = isShuffleOn,
                                repeatMode = repeatMode,
                                onNavigateToArtist = onNavigateToArtist,
                                onNavigateToAlbum = onNavigateToAlbum,
                                onShowLyricsMenu = { showLyricsMenu = true },
                                onShowSleepTimerChange = { show -> showSleepTimerDialog = show },
                                onToggleShuffle = viewModel::toggleShuffle,
                                onToggleRepeat = viewModel::toggleRepeat,
                                onOpenQueue = { showQueue = true },
                                onShowPlayerMenu = { showPlayerMenu = true },
                                onIsLyricsVisibleChange = { visible -> viewModel.setLyricsVisible(visible) },
                                onShareSong = { viewModel.shareSong() },
                                onToggleLike = viewModel::toggleLike,
                                isListenTogetherGuest = isListenTogetherGuest,
                                artworkSwipeEnabled = artworkSwipeEnabled,
                                artworkSwipeSensitivity = Settings.shared.swipeSensitivity,
                                onArtworkSeek = onArtworkSeek,
                                seekFeedback = seekFeedback,
                                seekFeedbackVisible = seekFeedbackVisible,
                                playerType = playerType,
                                playPauseFocusRequester = playPauseFocusRequester,
                                showVideoSurface = showVideoSurface,
                                onOpenCast = openCastDialog,
                                castState = castState,
                                showVideoButton = showVideoButton,
                                isVideoModeActive = isVideoModeActive,
                                isVideoModeResolving = isVideoModeResolving,
                                animatedCoverUrl = selectedAnimatedCover.takeUnless { bottomSheetState.isCollapsed },
                                animatedCoverHeaders = selectedMusicVideoCanvas?.resource?.headers.orEmpty(),
                                animatedCoverPlaybackResource = selectedMusicVideoCanvas?.resource,
                                animatedCoverClips = selectedMusicVideoCanvas?.clips.orEmpty(),
                                useActualDurationForAnimatedCoverClips = selectedMusicVideoCanvas?.needsActualDuration == true,
                                onAnimatedCoverError = { url -> failedArtworkUrls = failedArtworkUrls + url },
                                canvasMinimalUi = canvasMinimalUi,
                            )
                        } else {
                            LandscapePlayerContent(
                                viewModel = viewModel,
                                showLyricsOffsetEditor = showLyricsOffsetEditor,
                                onLyricsOffsetChange = { offset -> currentSong?.let { viewModel.setLyricsOffset(it.id, offset) } },
                                onDoneLyricsOffset = { showLyricsOffsetEditor = false },
                                currentSong = currentSong,
                                crossfadeNextArtworkUrl = crossfadeNextArtworkUrl,
                                artworkCrossfadeProgress = artworkCrossfadeProgress,
                                crossfadeNextTitle = artworkCrossfade.nextTitle,
                                crossfadeNextArtist = artworkCrossfade.nextArtist,
                                isPlaying = isPlaying,
                                duration = duration,
                                isLiked = isLiked,
                                uiState = uiState,
                                textBackgroundColor = textBackgroundColor,
                                sideButtonContainerColor = sideButtonContainerColor,
                                sideButtonContentColor = sideButtonContentColor,
                                reduceVisualEffects = reduceVisualEffects,
                                sleepTimerState = sleepTimerState,
                                isShuffleOn = isShuffleOn,
                                repeatMode = repeatMode,
                                onNavigateToArtist = onNavigateToArtist,
                                onNavigateToAlbum = onNavigateToAlbum,
                                onShowLyricsMenu = { showLyricsMenu = true },
                                onShowSleepTimerChange = { show -> showSleepTimerDialog = show },
                                onToggleShuffle = viewModel::toggleShuffle,
                                onToggleRepeat = viewModel::toggleRepeat,
                                onOpenQueue = { showQueue = true },
                                onShowPlayerMenu = { showPlayerMenu = true },
                                onIsLyricsVisibleChange = { visible -> viewModel.setLyricsVisible(visible) },
                                onShareSong = { viewModel.shareSong() },
                                onToggleLike = viewModel::toggleLike,
                                isListenTogetherGuest = isListenTogetherGuest,
                                artworkSwipeEnabled = artworkSwipeEnabled,
                                artworkSwipeSensitivity = Settings.shared.swipeSensitivity,
                                onArtworkSeek = onArtworkSeek,
                                seekFeedback = seekFeedback,
                                seekFeedbackVisible = seekFeedbackVisible,
                                playerType = playerType,
                                playPauseFocusRequester = playPauseFocusRequester,
                                showVideoSurface = showVideoSurface,
                                onOpenCast = openCastDialog,
                                castState = castState,
                                showVideoButton = showVideoButton,
                                isVideoModeActive = isVideoModeActive,
                                isVideoModeResolving = isVideoModeResolving,
                                animatedCoverUrl = selectedAnimatedCover.takeUnless { bottomSheetState.isCollapsed },
                                animatedCoverHeaders = selectedMusicVideoCanvas?.resource?.headers.orEmpty(),
                                animatedCoverPlaybackResource = selectedMusicVideoCanvas?.resource,
                                animatedCoverClips = selectedMusicVideoCanvas?.clips.orEmpty(),
                                useActualDurationForAnimatedCoverClips = selectedMusicVideoCanvas?.needsActualDuration == true,
                                onAnimatedCoverError = { url -> failedArtworkUrls = failedArtworkUrls + url },
                                canvasMinimalUi = canvasMinimalUi,
                            )
                        }
                    } else {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .windowInsetsPadding(WindowInsets.safeDrawing)
                                    .windowInsetsPadding(
                                        WindowInsets.mandatorySystemGestures.only(WindowInsetsSides.Bottom),
                                    ).padding(horizontal = 24.dp)
                                    .padding(top = 16.dp),
                        ) {
                            AnimatedContent(
                                targetState = uiState.isLyricsVisible,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(400, delayMillis = 90))
                                        .togetherWith(fadeOut(animationSpec = tween(400)))
                                },
                                label = "lyricsToggle",
                                modifier = Modifier.weight(1f),
                            ) { showLyrics ->
                                if (showLyrics) {
                                    LyricsViewWithPosition(
                                        viewModel = viewModel,
                                        lyrics = uiState.lyrics,
                                        songwriters = uiState.lyricsSongwriters,
                                        agents = uiState.lyricsAgents,
                                        provider = uiState.lyricsProvider,
                                        timingOffsetMs = uiState.lyricsOffsetMs,
                                        onSeek = viewModel::seekToPosition,
                                        isLoading = uiState.isLyricsLoading,
                                        textColor = textBackgroundColor,
                                        isCasting = castState.isConnected,
                                    )
                                } else {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        // Modern Top Header: Center Video/Song toggle pill, Right Cast & More actions
                                        AnimatedVisibility(
                                            visible = !canvasMinimalUi,
                                            enter = canvasControlsEnter,
                                            exit = canvasControlsExit,
                                        ) {
                                            Box(
                                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).height(48.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                val songText =
                                                    stringResource(Res.string.song)
                                                val videoText =
                                                    stringResource(Res.string.video)
                                                val isVideoActive = isVideoModeActive
                                                val isVideoResolving = isVideoModeResolving
                                                val isResolvingToVideo = isVideoResolving && !isVideoActive
                                                val isResolvingToSong = isVideoResolving && isVideoActive

                                                if (showVideoButton) {
                                                    ButtonGroup(
                                                        overflowIndicator = { menuState ->
                                                            ButtonGroupDefaults.OverflowIndicator(menuState)
                                                        },
                                                        horizontalArrangement =
                                                            Arrangement.spacedBy(
                                                                ButtonGroupDefaults.ConnectedSpaceBetween,
                                                            ),
                                                        modifier = Modifier.height(40.dp),
                                                    ) {
                                                        val songSelected = !isVideoActive
                                                        customItem(
                                                            buttonGroupContent = {
                                                                ToggleButton(
                                                                    checked = songSelected,
                                                                    enabled = !isVideoResolving,
                                                                    onCheckedChange = {
                                                                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                                        playerConnection?.setVideoMode(false)
                                                                    },
                                                                    shapes = staticConnectedLeadingButtonShapes(),
                                                                    contentPadding = PaddingValues(0.dp),
                                                                    colors =
                                                                        ToggleButtonDefaults.toggleButtonColors(
                                                                            containerColor =
                                                                                MaterialTheme.colorScheme.surfaceVariant.copy(
                                                                                    alpha = 0.5f,
                                                                                ),
                                                                            contentColor = textBackgroundColor.copy(alpha = 0.7f),
                                                                            checkedContainerColor = MaterialTheme.colorScheme.primary,
                                                                            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                                                                            disabledContainerColor =
                                                                                MaterialTheme.colorScheme.surfaceVariant.copy(
                                                                                    alpha = 0.3f,
                                                                                ),
                                                                            disabledContentColor = textBackgroundColor.copy(alpha = 0.25f),
                                                                        ),
                                                                    modifier = Modifier.size(width = 46.dp, height = 40.dp),
                                                                ) {
                                                                    if (isResolvingToSong) {
                                                                        CircularProgressIndicator(
                                                                            modifier = Modifier.size(18.dp),
                                                                            strokeWidth = 2.dp,
                                                                            color = MaterialTheme.colorScheme.primary,
                                                                        )
                                                                    } else {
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
                                                                }
                                                            },
                                                            menuContent = {
                                                                DropdownMenuItem(
                                                                    leadingIcon = {
                                                                        if (isResolvingToSong) {
                                                                            CircularProgressIndicator(
                                                                                modifier = Modifier.size(20.dp),
                                                                                strokeWidth = 2.dp,
                                                                                color = MaterialTheme.colorScheme.primary,
                                                                            )
                                                                        } else {
                                                                            Icon(
                                                                                imageVector =
                                                                                    if (songSelected) {
                                                                                        MetrolistIcons.Filled.Headphones
                                                                                    } else {
                                                                                        MetrolistIcons.Outlined.Headphones
                                                                                    },
                                                                                contentDescription = null,
                                                                            )
                                                                        }
                                                                    },
                                                                    text = { Text(songText) },
                                                                    enabled = !isVideoResolving,
                                                                    onClick = {
                                                                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                                        playerConnection?.setVideoMode(false)
                                                                    },
                                                                )
                                                            },
                                                        )

                                                        customItem(
                                                            buttonGroupContent = {
                                                                ToggleButton(
                                                                    checked = isVideoActive,
                                                                    enabled = showVideoButton && !isVideoResolving,
                                                                    onCheckedChange = {
                                                                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                                        playerConnection?.setVideoMode(true)
                                                                    },
                                                                    shapes = staticConnectedTrailingButtonShapes(),
                                                                    contentPadding = PaddingValues(0.dp),
                                                                    colors =
                                                                        ToggleButtonDefaults.toggleButtonColors(
                                                                            containerColor =
                                                                                MaterialTheme.colorScheme.surfaceVariant.copy(
                                                                                    alpha = 0.5f,
                                                                                ),
                                                                            contentColor = textBackgroundColor.copy(alpha = 0.7f),
                                                                            checkedContainerColor = MaterialTheme.colorScheme.primary,
                                                                            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                                                                            disabledContainerColor =
                                                                                MaterialTheme.colorScheme.surfaceVariant.copy(
                                                                                    alpha = 0.3f,
                                                                                ),
                                                                            disabledContentColor = textBackgroundColor.copy(alpha = 0.25f),
                                                                        ),
                                                                    modifier = Modifier.size(width = 46.dp, height = 40.dp),
                                                                ) {
                                                                    if (isResolvingToVideo) {
                                                                        CircularProgressIndicator(
                                                                            modifier = Modifier.size(18.dp),
                                                                            strokeWidth = 2.dp,
                                                                            color = MaterialTheme.colorScheme.primary,
                                                                        )
                                                                    } else {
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
                                                                }
                                                            },
                                                            menuContent = {
                                                                DropdownMenuItem(
                                                                    leadingIcon = {
                                                                        if (isResolvingToVideo) {
                                                                            CircularProgressIndicator(
                                                                                modifier = Modifier.size(20.dp),
                                                                                strokeWidth = 2.dp,
                                                                                color = MaterialTheme.colorScheme.primary,
                                                                            )
                                                                        } else {
                                                                            Icon(
                                                                                imageVector =
                                                                                    if (isVideoActive) {
                                                                                        MetrolistIcons.Filled.SmartDisplay
                                                                                    } else {
                                                                                        MetrolistIcons.Outlined.SmartDisplay
                                                                                    },
                                                                                contentDescription = null,
                                                                            )
                                                                        }
                                                                    },
                                                                    text = { Text(videoText) },
                                                                    enabled = showVideoButton && !isVideoResolving,
                                                                    onClick = {
                                                                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                                        playerConnection?.setVideoMode(true)
                                                                    },
                                                                )
                                                            },
                                                        )
                                                    }
                                                }

                                                // Down chevron on the left to close player
                                                IconButton(
                                                    onClick = {
                                                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                        onClose()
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
                                                        tint = textBackgroundColor.copy(alpha = 0.7f),
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier.align(Alignment.CenterEnd),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    if (!isListenTogetherGuest && platform.supportsCasting) {
                                                        FilledIconButton(
                                                            onClick = {
                                                                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                                openCastDialog()
                                                            },
                                                            shape = CircleShape,
                                                            colors =
                                                                IconButtonDefaults.filledIconButtonColors(
                                                                    containerColor =
                                                                        if (castState.isConnected) {
                                                                            MaterialTheme.colorScheme.primary
                                                                        } else {
                                                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                                                        },
                                                                    contentColor =
                                                                        if (castState.isConnected) {
                                                                            MaterialTheme.colorScheme.onPrimary
                                                                        } else {
                                                                            textBackgroundColor
                                                                        },
                                                                ),
                                                            modifier = Modifier.size(36.dp),
                                                        ) {
                                                            Icon(
                                                                imageVector =
                                                                    if (castState.isConnected) {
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
                                        }

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .then(if (usesCanvasThumbnail) Modifier.weight(1f) else Modifier)
                                                        .artworkSwipe(
                                                            enabled = artworkSwipeEnabled,
                                                            sensitivity = Settings.shared.swipeSensitivity,
                                                            onPrevious = viewModel::previous,
                                                            onNext = viewModel::next,
                                                        ).artworkSeekGestures(
                                                            seekEnabled = !isListenTogetherGuest,
                                                            stepMs = artworkSeekStepMs,
                                                            onTap =
                                                                if (showCanvas && !showVideoSurface) {
                                                                    { canvasMinimalUi = !canvasMinimalUi }
                                                                } else {
                                                                    null
                                                                },
                                                            tapLabel =
                                                                if (showCanvas && !showVideoSurface) {
                                                                    stringResource(
                                                                        if (canvasMinimalUi) Res.string.expand else Res.string.collapse,
                                                                    )
                                                                } else {
                                                                    null
                                                                },
                                                            onSeek = onArtworkSeek,
                                                        ),
                                            ) {
                                                if (showVideoSurface) {
                                                    platform.MusicVideoSurface(
                                                        cornerRadius = 0.dp,
                                                        showControls = true,
                                                        useSurfaceView = false,
                                                        onFullscreenClick = viewModel::toggleFullscreen,
                                                        onPiPClick = {
                                                            platform.enterPictureInPicture(
                                                                isPlaying = isPlaying,
                                                                hasVideo = true,
                                                            )
                                                        },
                                                        modifier =
                                                            Modifier
                                                                .requiredWidth(windowWidth)
                                                                .graphicsLayer {
                                                                    val scale = lerp(0.8f, 1f, bottomSheetState.progress)
                                                                    scaleX = scale
                                                                    scaleY = scale
                                                                },
                                                    )
                                                } else if (
                                                    !usesFullscreenThumbnail &&
                                                    (!usesCanvasThumbnail || !showCanvas) &&
                                                    currentSong?.displayThumbnail != null &&
                                                    !(
                                                        isVideoModeActive &&
                                                            playbackResource?.hasVideo == true &&
                                                            bottomSheetState.isCollapsed
                                                    )
                                                ) {
                                                    with(sharedTransitionScope) {
                                                        CrossfadeArtwork(
                                                            currentUrl = currentSong.displayThumbnail,
                                                            nextUrl = crossfadeNextArtworkUrl,
                                                            progress = artworkCrossfadeProgress,
                                                            contentDescription = stringResource(Res.string.album_art),
                                                            modifier =
                                                                Modifier
                                                                    .sharedElement(
                                                                        sharedContentState =
                                                                            rememberSharedContentState(
                                                                                ALBUM_ART_SHARED_KEY,
                                                                            ),
                                                                        animatedVisibilityScope = this@AnimatedContent,
                                                                        boundsTransform = albumArtBoundsTransform,
                                                                        clipInOverlayDuringTransition = OverlayClip(albumArtShape),
                                                                    ).fillMaxWidth()
                                                                    .widthIn(max = 364.dp)
                                                                    .aspectRatio(1f)
                                                                    .clip(albumArtShape)
                                                                    .graphicsLayer {
                                                                        val scale = lerp(0.8f, 1f, bottomSheetState.progress)
                                                                        scaleX = scale
                                                                        scaleY = scale
                                                                    },
                                                            contentScale = ContentScale.Crop,
                                                        )
                                                    }

                                                    if (!uiState.isLyricsVisible && !usesCanvasThumbnail) {
                                                        AnimatedContent(
                                                            targetState = selectedAnimatedCover.takeUnless { bottomSheetState.isCollapsed },
                                                            transitionSpec = {
                                                                fadeIn(animationSpec = tween(400, easing = M3EmphasizedEasing)) togetherWith
                                                                    fadeOut(animationSpec = tween(350, easing = M3EmphasizedEasing))
                                                            },
                                                            label = "playerAnimatedCoverCrossfade",
                                                        ) { coverUrl ->
                                                            if (coverUrl != null) {
                                                                var videoFadedOutByCrossfade by remember { mutableStateOf(false) }

                                                                if (artworkCrossfadeProgress >= 0.95f) {
                                                                    videoFadedOutByCrossfade = true
                                                                } else if (
                                                                    artworkCrossfadeProgress == 0f &&
                                                                    currentSong?.musicVideoCanvas?.url != coverUrl
                                                                ) {
                                                                    videoFadedOutByCrossfade = false
                                                                }

                                                                val crossfadeAlpha =
                                                                    when {
                                                                        videoFadedOutByCrossfade -> {
                                                                            0f
                                                                        }

                                                                        artworkCrossfadeProgress > 0f -> {
                                                                            cos(
                                                                                artworkCrossfadeProgress.coerceIn(0f, 1f) *
                                                                                    (PI.toFloat() / 2f),
                                                                            ).coerceIn(0f, 1f)
                                                                        }

                                                                        else -> {
                                                                            1f
                                                                        }
                                                                    }
                                                                AnimatedCoverVideo(
                                                                    url = coverUrl,
                                                                    headers = selectedMusicVideoCanvas?.resource?.headers.orEmpty(),
                                                                    playbackResource = selectedMusicVideoCanvas?.resource,
                                                                    clips = selectedMusicVideoCanvas?.clips.orEmpty(),
                                                                    useActualDurationForClips =
                                                                        selectedMusicVideoCanvas?.needsActualDuration == true,
                                                                    onError = { failedArtworkUrls = failedArtworkUrls + coverUrl },
                                                                    modifier =
                                                                        Modifier
                                                                            .fillMaxWidth()
                                                                            .widthIn(max = 364.dp)
                                                                            .aspectRatio(1f)
                                                                            .clip(albumArtShape)
                                                                            .graphicsLayer {
                                                                                val scale = lerp(0.8f, 1f, bottomSheetState.progress)
                                                                                scaleX = scale
                                                                                scaleY = scale
                                                                                alpha = crossfadeAlpha
                                                                            },
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                SeekFeedbackOverlay(
                                                    feedback = seekFeedback,
                                                    visible = seekFeedbackVisible,
                                                )
                                            }

                                            ActiveLyricsLine(
                                                viewModel = viewModel,
                                                lyrics = uiState.lyrics,
                                                songId = currentSong?.id,
                                                timingOffsetMs = uiState.lyricsOffsetMs,
                                                isPlaying = isPlaying,
                                                showLyrics = Settings.shared.showLyricsOnPlayer || canvasMinimalUi,
                                                textColor =
                                                    if (usesFullscreenThumbnail) {
                                                        Color.White
                                                    } else {
                                                        textBackgroundColor
                                                    },
                                                isCasting = castState.isConnected,
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .then(
                                                            if (usesFullscreenThumbnail) {
                                                                Modifier.background(Color.Black.copy(alpha = 0.65f))
                                                            } else {
                                                                Modifier
                                                            },
                                                        ),
                                            )
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = uiState.isLyricsVisible && showLyricsOffsetEditor,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut(),
                            ) {
                                LyricsOffsetEditor(
                                    offsetMs = uiState.lyricsOffsetMs,
                                    onOffsetChange = { offset -> currentSong?.let { viewModel.setLyricsOffset(it.id, offset) } },
                                    onDone = { showLyricsOffsetEditor = false },
                                    contentColor = textBackgroundColor,
                                )
                            }

                            Spacer(modifier = Modifier.height(if (showLyricsOffsetEditor) 8.dp else 24.dp))

                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AnimatedVisibility(
                                        visible =
                                            (if (usesCanvasThumbnail) showCanvas else !isImmersive && uiState.isLyricsVisible) &&
                                                currentSong?.displayThumbnail != null,
                                        enter = expandHorizontally(),
                                        exit = shrinkHorizontally(),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (usesFullscreenThumbnail) {
                                                CrossfadeArtwork(
                                                    currentUrl = currentSong?.displayThumbnail,
                                                    nextUrl = crossfadeNextArtworkUrl,
                                                    progress = artworkCrossfadeProgress,
                                                    contentDescription = stringResource(Res.string.small_album_art),
                                                    modifier =
                                                        Modifier
                                                            .size(48.dp)
                                                            .clip(albumArtShape),
                                                    contentScale = ContentScale.Crop,
                                                )
                                            } else {
                                                with(sharedTransitionScope) {
                                                    CrossfadeArtwork(
                                                        currentUrl = currentSong?.displayThumbnail,
                                                        nextUrl = crossfadeNextArtworkUrl,
                                                        progress = artworkCrossfadeProgress,
                                                        contentDescription = stringResource(Res.string.small_album_art),
                                                        modifier =
                                                            Modifier
                                                                .sharedElement(
                                                                    sharedContentState =
                                                                        rememberSharedContentState(
                                                                            ALBUM_ART_SHARED_KEY,
                                                                        ),
                                                                    animatedVisibilityScope = this@AnimatedVisibility,
                                                                    boundsTransform = albumArtBoundsTransform,
                                                                    clipInOverlayDuringTransition = OverlayClip(albumArtShape),
                                                                ).size(48.dp)
                                                                .clip(albumArtShape),
                                                        contentScale = ContentScale.Crop,
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        var promotedTitle by remember { mutableStateOf<String?>(null) }
                                        var promotedArtist by remember { mutableStateOf<String?>(null) }

                                        val nextTitle = artworkCrossfade.nextTitle
                                        val nextArtist = artworkCrossfade.nextArtist
                                        val songTitle = currentSong?.title
                                        val songArtist = currentSong?.artists?.joinToString(", ") { it.name }

                                        if (artworkCrossfadeProgress >= 0.5f && !nextTitle.isNullOrBlank()) {
                                            promotedTitle = nextTitle
                                            promotedArtist = nextArtist
                                        } else if (artworkCrossfadeProgress == 0f && promotedTitle != null) {
                                            if (songTitle == promotedTitle) {
                                                promotedTitle = null
                                                promotedArtist = null
                                            }
                                        }

                                        val effectiveTitle =
                                            promotedTitle ?: songTitle ?: stringResource(Res.string.unknown)
                                        val effectiveArtist =
                                            promotedArtist ?: songArtist ?: stringResource(Res.string.unknown_artist)

                                        AnimatedContent(
                                            targetState = effectiveTitle,
                                            transitionSpec = playerTextTransition(),
                                            label = "titleAnimation",
                                        ) { title ->
                                            Text(
                                                text = title,
                                                style =
                                                    if (usesCanvasThumbnail) {
                                                        MaterialTheme.typography.titleMedium
                                                    } else {
                                                        MaterialTheme.typography.titleLarge
                                                    },
                                                fontWeight = FontWeight.Bold,
                                                color = textBackgroundColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier =
                                                    Modifier
                                                        .then(
                                                            if (usesCanvasThumbnail) {
                                                                Modifier
                                                            } else {
                                                                Modifier.basicMarquee(
                                                                    iterations = 1,
                                                                    initialDelayMillis = 3000,
                                                                    velocity = 30.dp,
                                                                )
                                                            },
                                                        ).clickable(enabled = currentSong?.albumId != null) {
                                                            currentSong?.albumId?.let(onNavigateToAlbum)
                                                        }.then(
                                                            if (usesFullscreenThumbnail) {
                                                                Modifier.onGloballyPositioned { coordinates ->
                                                                    songTitleTopPx = coordinates.positionInRoot().y
                                                                }
                                                            } else {
                                                                Modifier
                                                            },
                                                        ),
                                            )
                                        }
                                        AnimatedContent(
                                            targetState = effectiveArtist,
                                            transitionSpec = playerTextTransition(delayMillis = 40),
                                            label = "artistAnimation",
                                        ) { artistText ->
                                            Text(
                                                text = artistText,
                                                style =
                                                    if (usesCanvasThumbnail) {
                                                        MaterialTheme.typography.bodyMedium
                                                    } else {
                                                        MaterialTheme.typography.titleMedium
                                                    },
                                                color = textBackgroundColor.copy(alpha = 0.7f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier =
                                                    Modifier
                                                        .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                                        .clickable(enabled = currentSong?.artists?.firstOrNull()?.id != null) {
                                                            currentSong
                                                                ?.artists
                                                                ?.firstOrNull()
                                                                ?.id
                                                                ?.let { onNavigateToArtist(it) }
                                                        }.then(
                                                            if (usesFullscreenThumbnail) {
                                                                Modifier.onGloballyPositioned { coordinates ->
                                                                    artistBottomPx =
                                                                        coordinates.positionInRoot().y + coordinates.size.height
                                                                }
                                                            } else {
                                                                Modifier
                                                            },
                                                        ),
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                AnimatedVisibility(
                                    visible = !canvasMinimalUi,
                                    enter =
                                        expandHorizontally(animationSpec = tween(canvasMotionDuration, easing = FastOutSlowInEasing)) +
                                            fadeIn(animationSpec = tween(canvasFadeDuration)),
                                    exit =
                                        shrinkHorizontally(animationSpec = tween(canvasMotionDuration, easing = FastOutSlowInEasing)) +
                                            fadeOut(animationSpec = tween(canvasFadeDuration)),
                                ) {
                                    PlayerActionRow(
                                        isLyricsVisible = uiState.isLyricsVisible,
                                        isLyricsExpanded = uiState.isLyricsExpanded,
                                        onToggleLyricsExpanded = {
                                            Logger.d(
                                                "Haptics",
                                                "Trigger PlayerScreen lyrics expand click expanded=${!uiState.isLyricsExpanded}",
                                            )
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            viewModel.setLyricsExpanded(!uiState.isLyricsExpanded)
                                        },
                                        onShowLyricsMenu = { showLyricsMenu = true },
                                        isLiked = isLiked,
                                        onLikeClick = {
                                            Logger.d("Haptics", "Trigger PlayerScreen like click liked=$isLiked")
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            viewModel.toggleLike()
                                        },
                                        onShareClick = {
                                            Logger.d("Haptics", "Trigger PlayerScreen share click")
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            viewModel.shareSong()
                                        },
                                    )
                                }
                            }

                            Spacer(
                                modifier =
                                    Modifier.height(
                                        if (usesCanvasThumbnail || playerType == PlayerType.VINTAGE) 12.dp else 24.dp,
                                    ),
                            )

                            PlayerProgressSlider(
                                viewModel = viewModel,
                                duration = duration,
                                isPlaying = isPlaying,
                                textBackgroundColor = textBackgroundColor,
                                reduceVisualEffects = reduceVisualEffects,
                                canSeek = !isListenTogetherGuest,
                                isCasting = castState.isConnected,
                                songId = currentSong?.id,
                            )

                            AnimatedVisibility(
                                visible = controlsVisible && !canvasMinimalUi,
                                enter = if (usesCanvasThumbnail) canvasControlsEnter else expandVertically() + fadeIn(),
                                exit = if (usesCanvasThumbnail) canvasControlsExit else shrinkVertically() + fadeOut(),
                            ) {
                                Column {
                                    if (!isListenTogetherGuest) {
                                        Spacer(
                                            modifier =
                                                Modifier.height(
                                                    if (usesCanvasThumbnail || playerType == PlayerType.VINTAGE) 8.dp else 24.dp,
                                                ),
                                        )

                                        if (playerType == PlayerType.VINTAGE) {
                                            VintagePlayerControls(
                                                text = vintagePlayerControlsText(),
                                                isPlaying = isPlaying,
                                                isLoading = isPlaybackLoading,
                                                onSkipPrevious = {
                                                    Logger.d("Haptics", "Trigger PlayerScreen previous click")
                                                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                    viewModel.previous()
                                                },
                                                onTogglePlay = {
                                                    Logger.d("Haptics", "Trigger PlayerScreen play pause click isPlaying=$isPlaying")
                                                    hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                                                    viewModel.togglePlayPause()
                                                },
                                                onSkipNext = {
                                                    Logger.d("Haptics", "Trigger PlayerScreen next click")
                                                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                    viewModel.next()
                                                },
                                                sideButtonColor = textBackgroundColor,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        } else {
                                            PlayerPrimaryControls(
                                                isPlaying = isPlaying,
                                                isLoading = isPlaybackLoading,
                                                playText = stringResource(Res.string.play),
                                                pauseText = stringResource(Res.string.pause),
                                                onSkipPrevious = {
                                                    Logger.d("Haptics", "Trigger PlayerScreen previous click")
                                                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                    viewModel.previous()
                                                },
                                                onTogglePlay = {
                                                    Logger.d("Haptics", "Trigger PlayerScreen play pause click isPlaying=$isPlaying")
                                                    hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                                                    viewModel.togglePlayPause()
                                                },
                                                onSkipNext = {
                                                    Logger.d("Haptics", "Trigger PlayerScreen next click")
                                                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                    viewModel.next()
                                                },
                                                showLabels = true,
                                                sideButtonContainerColor = sideButtonContainerColor,
                                                sideButtonContentColor = sideButtonContentColor,
                                                useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                                                modifier = Modifier.fillMaxWidth(),
                                                buttonHeight = 67.dp,
                                                playPauseFocusRequester = playPauseFocusRequester,
                                            )
                                        }
                                    }

                                    // Spacer for queue sheet collapsed content
                                    AnimatedVisibility(visible = !uiState.isLyricsExpanded) {
                                        Spacer(modifier = Modifier.height(QueuePeekHeight + 16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = !uiState.isLyricsExpanded && !useLandscapeLayout && !canvasMinimalUi,
                    enter =
                        if (usesCanvasThumbnail) {
                            fadeIn(tween(canvasFadeDuration)) +
                                slideInVertically(tween(canvasMotionDuration, easing = FastOutSlowInEasing)) { it }
                        } else {
                            fadeIn() + slideInVertically(initialOffsetY = { it })
                        },
                    exit =
                        if (usesCanvasThumbnail) {
                            fadeOut(tween(canvasFadeDuration)) +
                                slideOutVertically(tween(canvasMotionDuration, easing = FastOutSlowInEasing)) { it }
                        } else {
                            fadeOut() + slideOutVertically(targetOffsetY = { it })
                        },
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
                                            .focusProperties { canFocus = false }
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = { queueSheetState.collapseSoft() },
                                            ),
                                )
                            }
                        },
                        collapsedContent = {
                            PlayerBottomControls(
                                sleepTimerState = sleepTimerState,
                                onShowSleepTimerChange = { show -> showSleepTimerDialog = show },
                                isShuffleOn = isShuffleOn,
                                onToggleShuffle = viewModel::toggleShuffle,
                                repeatMode = repeatMode,
                                onToggleRepeat = viewModel::toggleRepeat,
                                navigationBarBottomPadding = navigationBarBottomPadding,
                                onOpenQueue = { queueSheetState.expandSoft() },
                                onShowPlayerMenu = { showPlayerMenu = true },
                                isLyricsVisible = uiState.isLyricsVisible,
                                onIsLyricsVisibleChange = { visible -> viewModel.setLyricsVisible(visible) },
                                isVideoAvailable = uiState.isVideoAvailable,
                                isListenTogetherGuest = isListenTogetherGuest,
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
                                            queueSheetTopPadding * queueSheetState.progress.coerceIn(0f, 1f),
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
                                    viewModel = viewModel,
                                    onClose = { queueSheetState.collapseSoft() },
                                    onShowSleepTimer = { showSleepTimerDialog = true },
                                    onNavigateToAlbum = onNavigateToAlbum,
                                    onNavigateToArtist = onNavigateToArtist,
                                    onNavigateToListenTogether = onNavigateToListenTogether,
                                    modifier = Modifier.fillMaxWidth().weight(1f),
                                    nestedScrollConnection = queueSheetState.preUpPostDownNestedScrollConnection,
                                    backHandlerEnabled = isPlayerBackHandlerEnabled && queueSheetState.progress > 0.2f,
                                )
                            }
                        }
                    }
                }

                val hasVisibleVideoTransitionIndicator =
                    isVideoModeResolving &&
                        showVideoButton &&
                        !uiState.isFullscreen &&
                        (useLandscapeLayout || !uiState.isLyricsVisible) &&
                        !canvasMinimalUi
                if (
                    currentSong == null &&
                    bottomSheetState.isExpanded &&
                    shouldShowPlayerLoadingScreen(isPlaybackLoading, hasVisibleVideoTransitionIndicator)
                ) {
                    LoadingScreen()
                }

                if (showCastDialog) {
                    CastDeviceDialog(
                        devices = castDevices,
                        state = castState,
                        onDismiss = { showCastDialog = false },
                        onStartDiscovery = { playerConnection?.startCastDiscovery() },
                        onStopDiscovery = { playerConnection?.stopCastDiscovery() },
                        onDeviceClick = { playerConnection?.castTo(it) },
                        onDisconnect = { playerConnection?.disconnectCast() },
                        onDeviceConnectClick = {
                            showCastDialog = false
                            showDeviceConnectSheet = true
                        },
                        isDeviceConnectActive = platform.isDeviceConnectActive(),
                    )
                }

                if (showDeviceConnectSheet) {
                    platform.DeviceConnectSheet(onDismiss = { showDeviceConnectSheet = false })
                }

                if (useLandscapeLayout && showQueue) {
                    platform.ModalSheet(
                        onDismissRequest = { showQueue = false },
                        sheetMaxWidth = screenWidth,
                        dragHandle = { QueueSheetDragHandle() },
                    ) {
                        QueueScreen(
                            viewModel = viewModel,
                            onClose = { showQueue = false },
                            onShowSleepTimer = { showSleepTimerDialog = true },
                            onNavigateToAlbum = { albumId ->
                                showQueue = false
                                onNavigateToAlbum(albumId)
                            },
                            onNavigateToArtist = { artistId ->
                                showQueue = false
                                onNavigateToArtist(artistId)
                            },
                            onNavigateToListenTogether = {
                                showQueue = false
                                onNavigateToListenTogether()
                            },
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            backHandlerEnabled = true,
                        )
                    }
                }

                if (showPlayerMenu) {
                    platform.PlayerMenu(
                        viewModel = viewModel,
                        onDismiss = { showPlayerMenu = false },
                        onNavigateToAlbum = onNavigateToAlbum,
                        onNavigateToArtist = onNavigateToArtist,
                        onNavigateToListenTogether = onNavigateToListenTogether,
                        onShowSongDetails = {
                            showPlayerMenu = false
                            showSongDetails = true
                        },
                    )
                }

                if (showSongDetails) {
                    platform.SongDetailsSheet(viewModel = viewModel, onDismiss = { showSongDetails = false })
                }

                if (showSleepTimerDialog) {
                    SleepTimerDialog(
                        state = sleepTimerState,
                        onDismiss = { showSleepTimerDialog = false },
                        onStart = { durationMs, fadeOut -> playerConnection?.startSleepTimer(durationMs, fadeOut) },
                        onStopAfterCurrentSong = { fadeOut -> playerConnection?.stopAfterCurrentSong(fadeOut) },
                        onCancelTimer = { playerConnection?.cancelSleepTimer() },
                    )
                }

                if (showLyricsMenu) {
                    platform.LyricsMenu(
                        viewModel = viewModel,
                        onDismiss = { showLyricsMenu = false },
                        onShowLyricsOffset = {
                            showLyricsMenu = false
                            showLyricsOffsetEditor = true
                        },
                    )
                }
            }
        }
    }
}
