/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.player

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.systemBars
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
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.metrolist.android.LocalIsInPipMode
import com.metrolist.android.LocalIsTv
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.R
import com.metrolist.android.deviceconnect.AndroidDeviceConnect
import com.metrolist.android.extensions.findActivity
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.component.BottomSheet
import com.metrolist.android.ui.component.BottomSheetState
import com.metrolist.android.ui.component.COLLAPSED_ANCHOR
import com.metrolist.android.ui.component.LocalPlayerImmersiveMode
import com.metrolist.android.ui.component.rememberBottomSheetState
import com.metrolist.android.ui.components.AnimatedCoverVideo
import com.metrolist.android.ui.components.CrossfadeArtwork
import com.metrolist.android.ui.menu.LyricsMenu
import com.metrolist.android.ui.menu.PlayerMenu
import com.metrolist.android.ui.menu.SongDetailsSheet
import com.metrolist.android.ui.screens.PlayerDeviceConnectSheet
import com.metrolist.android.ui.theme.PlayerColorExtractor
import com.metrolist.android.ui.utils.nativeBlurCompat
import com.metrolist.android.ui.utils.supportsNativeBlur
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.rememberHapticManager
import com.metrolist.android.utils.shouldReduceVisualEffects
import com.metrolist.android.viewmodels.PlayerViewModel
import com.metrolist.shared.api.artwork.CanvasContentSource
import com.metrolist.shared.api.artwork.selectAnimatedCoverUrl
import com.metrolist.shared.cast.CastState
import com.metrolist.shared.constants.QueuePeekHeight
import com.metrolist.shared.deviceconnect.DcRoomRole
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.song
import com.metrolist.shared.generated.resources.video
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.playback.SleepTimerState
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.PlayerThumbnailStyle
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.CastDeviceDialog
import com.metrolist.shared.ui.components.LiquidBackground
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.SleepTimerDialog
import com.metrolist.shared.ui.components.VintagePlayerControls
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.LyricsOffsetEditor
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.viewmodel.koinViewModel
import timber.log.Timber
import kotlin.math.abs
import kotlin.math.max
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
    val context = LocalContext.current
    val reduceVisualEffects = remember(context) { shouldReduceVisualEffects(context) }
    val spatialSpec =
        if (reduceVisualEffects) snap<Float>() else MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val effectsSpec =
        if (reduceVisualEffects) snap<Float>() else MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val deltaMs = feedback?.deltaMs ?: 0L
    val forward = deltaMs >= 0L
    val label = stringResource(R.string.seek_feedback_seconds, (abs(deltaMs) / 1000L).toInt())
    val directionLabel = stringResource(if (forward) R.string.menu_seek_forward else R.string.menu_seek_backward)
    val seekDescription = stringResource(R.string.seek_feedback_description, directionLabel, label)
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
    bottomSheetState: BottomSheetState,
    onClose: () -> Unit = {},
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToListenTogether: () -> Unit = {},
    modifier: Modifier = Modifier,
    requestPlayPauseFocus: Boolean = false,
    onPlayPauseFocusRequested: () -> Unit = {},
    onLyricsVisibleChange: (Boolean) -> Unit = {},
    viewModel: PlayerViewModel = koinViewModel(),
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

    val playerConnection = LocalPlayerConnection.current
    val isPlaybackLoading by playerConnection?.isPlaybackLoading?.collectAsState()
        ?: remember { mutableStateOf(false) }
    val volume by playerConnection?.volume?.collectAsState() ?: remember { mutableFloatStateOf(1f) }
    val sleepTimerState by playerConnection?.sleepTimerState?.collectAsState()
        ?: remember { mutableStateOf(SleepTimerState()) }
    val isPlayerConnected by playerConnection?.isConnected?.collectAsState() ?: remember { mutableStateOf(false) }
    val playbackResource by playerConnection?.currentPlaybackResource?.collectAsState()
        ?: remember { mutableStateOf(null) }
    val crossfadeState by playerConnection?.crossfadeState?.collectAsState()
        ?: remember { mutableStateOf(null) }
    val crossfadeNextArtworkUrl = crossfadeState?.nextSong?.thumbnail
    val artworkCrossfadeProgress = crossfadeState?.progress ?: 0f
    val isVideoViewerVisible by playerConnection?.isVideoViewerVisible?.collectAsState()
        ?: remember { mutableStateOf(true) }
    val videoPlayer = if (isPlayerConnected) playerConnection?.videoPlayer else null
    val listenTogetherManager = LocalListenTogetherManager.current
    val listenTogetherRole by listenTogetherManager?.role?.collectAsState()
        ?: remember { mutableStateOf(ListenTogetherRoomRole.NONE) }
    val isListenTogetherRoomActive by listenTogetherManager?.isInRoom?.collectAsState() ?: remember { mutableStateOf(false) }
    val deviceConnectState by AndroidDeviceConnect.manager.playbackSync.state
        .collectAsState()
    val isListenTogetherGuest =
        (isListenTogetherRoomActive && listenTogetherRole == ListenTogetherRoomRole.GUEST) ||
            (deviceConnectState.sessionId != null && deviceConnectState.roomRole == DcRoomRole.GUEST)
    val hostView = LocalView.current
    val context = LocalContext.current
    val castDevices by playerConnection?.castDevices?.collectAsState() ?: remember { mutableStateOf(emptyList()) }
    val castState by playerConnection?.castState?.collectAsState() ?: remember {
        mutableStateOf(
            CastState(),
        )
    }
    var showCastDialog by remember { mutableStateOf(false) }
    var showDeviceConnectSheet by remember { mutableStateOf(false) }
    val localNetworkPermissionLauncher =
        androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts
                .RequestPermission(),
        ) { granted ->
            if (granted) {
                showCastDialog = true
            } else {
                android.widget.Toast
                    .makeText(context, R.string.cast_permission_required, android.widget.Toast.LENGTH_SHORT)
                    .show()
            }
        }
    val openCastDialog = {
        if (
            android.os.Build.VERSION.SDK_INT < 37 ||
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.ACCESS_LOCAL_NETWORK,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            showCastDialog = true
        } else {
            localNetworkPermissionLauncher.launch(android.Manifest.permission.ACCESS_LOCAL_NETWORK)
        }
    }
    val isVideoModeActive by playerConnection?.isVideoModeActive?.collectAsState()
        ?: remember { mutableStateOf(false) }
    val isVideoModeResolving by playerConnection?.isVideoModeResolving?.collectAsState()
        ?: remember { mutableStateOf(false) }
    val showVideoButton =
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
        BackHandler {
            when {
                showLyricsOffsetEditor -> showLyricsOffsetEditor = false
                uiState.isFullscreen -> viewModel.toggleFullscreen()
                else -> onClose()
            }
        }
    }

    val isTv = LocalIsTv.current
    val isInPipMode = LocalIsInPipMode.current
    val activity = remember(context) { context.findActivity() }

    LaunchedEffect(bottomSheetState.isCollapsed, bottomSheetState.isDismissed, isInPipMode) {
        if ((bottomSheetState.isCollapsed || bottomSheetState.isDismissed || isInPipMode) && uiState.isFullscreen) {
            viewModel.setFullscreen(false)
        }
    }

    LaunchedEffect(uiState.isFullscreen, bottomSheetState.isCollapsed, bottomSheetState.isDismissed, isInPipMode) {
        if (uiState.isFullscreen && !bottomSheetState.isCollapsed && !bottomSheetState.isDismissed && !isInPipMode && !isTv) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else if (!isTv) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    DisposableEffect(activity) {
        onDispose {
            if (!isTv) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val reduceVisualEffects = remember(context) { shouldReduceVisualEffects(context) }
    val touchExplorationEnabled =
        remember(context) {
            (context.getSystemService(AccessibilityManager::class.java))?.isTouchExplorationEnabled == true
        }
    val artworkSwipeEnabled =
        shouldEnableArtworkSwipe(
            enabled = Settings.shared.swipeThumbnail,
            isTv = LocalIsTv.current,
            touchExplorationEnabled = touchExplorationEnabled,
        )
    val isImmersive = Settings.shared.immersivePlayer
    val shouldHideSystemBars =
        !isInPipMode &&
            (
                (uiState.isFullscreen && isPlayerContentVisible) ||
                    (bottomSheetState.isExpanded && (isImmersive || uiState.isLyricsExpanded))
            )
    DisposableEffect(activity, hostView, shouldHideSystemBars) {
        val window = activity?.window ?: return@DisposableEffect onDispose {}
        val insetsController = WindowCompat.getInsetsController(window, hostView)
        if (shouldHideSystemBars) {
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (shouldHideSystemBars) insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }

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

    // Gradient state (matching reference implementation)
    var gradientColors by remember { mutableStateOf<List<Color>>(emptyList()) }
    val gradientColorsCache = remember { mutableMapOf<String, List<Color>>() }
    val fallbackColor = MaterialTheme.colorScheme.surface.toArgb()

    LaunchedEffect(currentSong?.id, playerBackground) {
        if (playerBackground == PlayerBackgroundStyle.GRADIENT || playerBackground == PlayerBackgroundStyle.ANIMATED_GRADIENT) {
            if (currentSong != null && currentSong.displayThumbnail != null) {
                val cached = gradientColorsCache[currentSong.id]
                if (cached != null) {
                    gradientColors = cached
                    return@LaunchedEffect
                }
                withContext(Dispatchers.IO) {
                    val request =
                        ImageRequest
                            .Builder(context)
                            .data(currentSong.displayThumbnail)
                            .size(100, 100)
                            .memoryCacheKey("gradient_${currentSong.id}")
                            .build()
                    val result = runCatching { context.imageLoader.execute(request) }.getOrNull()
                    if (result != null) {
                        val bitmap = (result as? SuccessResult)?.image?.toBitmap()
                        if (bitmap != null) {
                            val swBitmap = bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                            if (swBitmap != null) {
                                val palette =
                                    withContext(Dispatchers.Default) {
                                        Palette
                                            .from(swBitmap)
                                            .maximumColorCount(8)
                                            .resizeBitmapArea(100 * 100)
                                            .generate()
                                    }
                                val extracted = PlayerColorExtractor.extractGradientColors(palette, fallbackColor)
                                gradientColorsCache[currentSong.id] = extracted
                                withContext(Dispatchers.Main) { gradientColors = extracted }
                            }
                        }
                    }
                }
            }
        } else {
            gradientColors = emptyList()
        }
    }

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

    val backgroundColor =
        when (playerBackground) {
            PlayerBackgroundStyle.BLURRED_ARTWORK,
            PlayerBackgroundStyle.GRADIENT,
            PlayerBackgroundStyle.ANIMATED_GRADIENT,
            PlayerBackgroundStyle.SOLID,
            PlayerBackgroundStyle.LIQUID,
            -> MaterialTheme.colorScheme.surfaceContainer
        }

    val (sideButtonContainerColor, sideButtonContentColor) =
        if (isCanvasBackdropVisible) {
            Pair(Color.Black.copy(alpha = 0.2f), Color.White)
        } else {
            Pair(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        }

    val palette = MaterialTheme.colorScheme

    val gradientColorStops =
        remember(gradientColors, palette) {
            val colors = gradientColors
            if (colors.size >= 3) {
                arrayOf(
                    0.0f to colors[0],
                    0.5f to colors[1],
                    1.0f to colors[2],
                )
            } else if (colors.isNotEmpty()) {
                arrayOf(
                    0.0f to colors[0],
                    0.6f to colors[0].copy(alpha = 0.7f),
                    1.0f to Color.Black,
                )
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
                            gradientColorStops = gradientColorStops,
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
                        )
                    } else if (
                        !showCanvas &&
                        (playerBackground == PlayerBackgroundStyle.BLURRED_ARTWORK || (usesFullscreenThumbnail && showVideoSurface)) &&
                        currentSong?.displayThumbnail != null
                    ) {
                        val nativeBlur = supportsNativeBlur(reduceVisualEffects, allowReducedQuality = true)
                        val blurRadiusPx =
                            if (reduceVisualEffects) PLAYER_BACKGROUND_REDUCED_BLUR_RADIUS_PX else PLAYER_BACKGROUND_BLUR_RADIUS_PX
                        AsyncImage(
                            url = currentSong.displayThumbnail,
                            contentDescription = null,
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .alpha(if (nativeBlur) 0.6f else 0.22f)
                                    .nativeBlurCompat(blurRadiusPx, enabled = nativeBlur),
                            contentScale = ContentScale.Crop,
                        )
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
                            modifier = Modifier.fillMaxSize(),
                            reduceVisualEffects = reduceVisualEffects,
                            isLyricsVisible = uiState.isLyricsVisible,
                        )
                    }

                    if (
                        !showCanvas && !showFullscreenThumbnailBackground &&
                        gradientColorStops.isNotEmpty() &&
                        (playerBackground == PlayerBackgroundStyle.GRADIENT || playerBackground == PlayerBackgroundStyle.ANIMATED_GRADIENT)
                    ) {
                        val stops =
                            rememberAnimatedGradientStops(
                                gradientColorStops = gradientColorStops,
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
                    if (canvasBackgroundUrl != null && currentSong?.displayThumbnail != null) {
                        Box(Modifier.fillMaxSize().alpha(1f - lyricsBackgroundAlpha)) {
                            AnimatedCoverVideo(
                                url = canvasBackgroundUrl,
                                headers = selectedMusicVideoCanvas?.resource?.headers.orEmpty(),
                                playbackResource = selectedMusicVideoCanvas?.resource,
                                clips = selectedMusicVideoCanvas?.clips.orEmpty(),
                                useActualDurationForClips = selectedMusicVideoCanvas?.needsActualDuration == true,
                                onError = { failedArtworkUrls = failedArtworkUrls + canvasBackgroundUrl },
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

                    LyricsPlayerBackground(
                        playerBackground = playerBackground,
                        thumbnailUrl = currentSong?.displayThumbnail,
                        backgroundColor = backgroundColor,
                        gradientColorStops = gradientColorStops,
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
                            videoPlayer = videoPlayer,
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
                                                    org.jetbrains.compose.resources
                                                        .stringResource(Res.string.song)
                                                val videoText =
                                                    org.jetbrains.compose.resources
                                                        .stringResource(Res.string.video)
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
                                                        contentDescription = stringResource(R.string.collapse),
                                                        modifier = Modifier.size(24.dp),
                                                        tint = textBackgroundColor.copy(alpha = 0.7f),
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier.align(Alignment.CenterEnd),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    if (!isListenTogetherGuest) {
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
                                                                contentDescription = stringResource(R.string.cast),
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
                                                                        if (canvasMinimalUi) R.string.expand else R.string.collapse,
                                                                    )
                                                                } else {
                                                                    null
                                                                },
                                                            onSeek = onArtworkSeek,
                                                        ),
                                            ) {
                                                if (showVideoSurface) {
                                                    MusicVideoSurface(
                                                        player = videoPlayer,
                                                        cornerRadius = 0.dp,
                                                        onFullscreenClick = viewModel::toggleFullscreen,
                                                        onPiPClick = {
                                                            if (activity != null) {
                                                                PictureInPictureHelper.enterPictureInPicture(
                                                                    activity = activity,
                                                                    isPlaying = isPlaying,
                                                                    videoSize = videoPlayer?.videoSize,
                                                                )
                                                            }
                                                        },
                                                        modifier =
                                                            Modifier
                                                                .requiredWidth(LocalConfiguration.current.screenWidthDp.dp)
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
                                                            contentDescription = stringResource(R.string.album_art),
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
                                                        selectedAnimatedCover
                                                            .takeUnless { bottomSheetState.isCollapsed }
                                                            ?.let { coverUrl ->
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
                                                                            },
                                                                )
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
                                                    contentDescription = stringResource(R.string.small_album_art),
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
                                                        contentDescription = stringResource(R.string.small_album_art),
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
                                        AnimatedContent(
                                            targetState = currentSong?.title ?: stringResource(R.string.unknown),
                                            transitionSpec = { fadeIn() togetherWith fadeOut() },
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
                                        Text(
                                            text =
                                                currentSong?.artists?.joinToString(", ") { it.name }
                                                    ?: stringResource(R.string.unknown_artist),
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
                                            Timber.tag("Haptics").d(
                                                "Trigger PlayerScreen lyrics expand click expanded=%s",
                                                !uiState.isLyricsExpanded,
                                            )
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            viewModel.setLyricsExpanded(!uiState.isLyricsExpanded)
                                        },
                                        onShowLyricsMenu = { showLyricsMenu = true },
                                        isLiked = isLiked,
                                        onLikeClick = {
                                            Timber.tag("Haptics").d("Trigger PlayerScreen like click liked=%s", isLiked)
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            viewModel.toggleLike()
                                        },
                                        onShareClick = {
                                            Timber.tag("Haptics").d("Trigger PlayerScreen share click")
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
                                                    Timber.tag("Haptics").d("Trigger PlayerScreen previous click")
                                                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                    viewModel.previous()
                                                },
                                                onTogglePlay = {
                                                    Timber.tag("Haptics").d("Trigger PlayerScreen play pause click isPlaying=%s", isPlaying)
                                                    hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                                                    viewModel.togglePlayPause()
                                                },
                                                onSkipNext = {
                                                    Timber.tag("Haptics").d("Trigger PlayerScreen next click")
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
                                                playText = stringResource(R.string.play),
                                                pauseText = stringResource(R.string.pause),
                                                onSkipPrevious = {
                                                    Timber.tag("Haptics").d("Trigger PlayerScreen previous click")
                                                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                    viewModel.previous()
                                                },
                                                onTogglePlay = {
                                                    Timber
                                                        .tag("Haptics")
                                                        .d("Trigger PlayerScreen play pause click isPlaying=%s", isPlaying)
                                                    hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                                                    viewModel.togglePlayPause()
                                                },
                                                onSkipNext = {
                                                    Timber.tag("Haptics").d("Trigger PlayerScreen next click")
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
                        isDeviceConnectActive = deviceConnectState.members.size > 1,
                    )
                }

                if (showDeviceConnectSheet) {
                    PlayerDeviceConnectSheet(onDismissRequest = { showDeviceConnectSheet = false })
                }

                if (useLandscapeLayout && showQueue) {
                    AdaptiveModalBottomSheet(
                        onDismissRequest = { showQueue = false },
                        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
                        sheetMaxWidth = screenWidth,
                        dragHandle = { QueueSheetDragHandle() },
                    ) {
                        QueueScreen(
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
                    val pc = LocalPlayerConnection.current
                    val volume by pc?.volume?.collectAsState() ?: remember { mutableStateOf(1f) }
                    val playbackSpeed by pc?.playbackSpeedFlow?.collectAsState() ?: remember { mutableStateOf(1f) }
                    PlayerMenu(
                        playerViewModel = viewModel,
                        volume = volume,
                        onVolumeChange = { pc?.setVolume(it) },
                        playbackSpeed = playbackSpeed,
                        onPlaybackSpeedChange = { pc?.setPlaybackSpeed(it) },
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
                    val pc = LocalPlayerConnection.current
                    val detailSong by pc?.currentSong?.collectAsState()
                        ?: remember { mutableStateOf(null) }
                    val volume by pc?.volume?.collectAsState() ?: remember { mutableStateOf(1f) }
                    SongDetailsSheet(
                        song = detailSong?.let { it.copy(thumbnail = currentSong?.displayThumbnail ?: it.thumbnail) },
                        playbackResource = pc?.getCurrentPlaybackResource(),
                        volume = volume,
                        onDismiss = { showSongDetails = false },
                    )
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
                    LyricsMenu(
                        lyrics = uiState.lyrics,
                        rawLyrics = uiState.rawLyrics,
                        songTitle = currentSong?.title ?: stringResource(R.string.unknown),
                        artistName = currentSong?.artists?.joinToString(", ") { it.name } ?: stringResource(R.string.unknown),
                        searchTitle = uiState.lyricsQueryTitle ?: currentSong?.title.orEmpty(),
                        searchArtist = uiState.lyricsQueryArtist ?: currentSong?.artists?.joinToString(", ") { it.name }.orEmpty(),
                        artworkUrl = currentSong?.displayThumbnail,
                        lyricsOffsetMs = uiState.lyricsOffsetMs,
                        manualAiTranslationEnabled =
                            uiState.manualAiTranslationEnabled || uiState.lyrics.any { !it.translatedText.isNullOrBlank() },
                        providerResults = uiState.lyricsProviderResults,
                        isProviderResultsLoading = uiState.isLyricsProviderResultsLoading,
                        onDismiss = { showLyricsMenu = false },
                        onManualAiTranslationChange = { enabled ->
                            currentSong?.let { song ->
                                viewModel.loadLyrics(
                                    song = song,
                                    forceAiTranslation = enabled,
                                )
                            }
                        },
                        onRefetchLyrics = { customTitle, customArtist ->
                            currentSong?.let { song ->
                                viewModel.loadLyrics(
                                    songId = song.id,
                                    title = customTitle?.takeIf { it.isNotBlank() } ?: song.title,
                                    artist = customArtist?.takeIf { it.isNotBlank() } ?: song.artists.joinToString { it.name },
                                    duration = song.duration,
                                    album = song.album,
                                    skipCache = true,
                                    forceAiTranslation = uiState.manualAiTranslationEnabled,
                                )
                            }
                        },
                        onLoadProviderResults = { customTitle, customArtist ->
                            currentSong?.let { song ->
                                viewModel.loadLyricsProviderResults(
                                    songId = song.id,
                                    title = customTitle?.takeIf { it.isNotBlank() } ?: song.title,
                                    artist = customArtist?.takeIf { it.isNotBlank() } ?: song.artists.joinToString { it.name },
                                    duration = song.duration,
                                    album = song.album,
                                )
                            }
                        },
                        onSelectProviderResult = { result ->
                            currentSong?.let { song ->
                                viewModel.selectLyricsProviderResult(song.id, result)
                            }
                        },
                        onShowLyricsOffset = {
                            showLyricsMenu = false
                            showLyricsOffsetEditor = true
                        },
                        onEditLyrics = { editedText ->
                            currentSong?.let { song ->
                                viewModel.saveCustomLyrics(song.id, editedText)
                            }
                            showLyricsMenu = false
                        },
                        onNewAiTranslation = {
                            currentSong?.let { song ->
                                viewModel.loadLyrics(
                                    song = song,
                                    skipCache = true,
                                    forceAiTranslation = true,
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}
