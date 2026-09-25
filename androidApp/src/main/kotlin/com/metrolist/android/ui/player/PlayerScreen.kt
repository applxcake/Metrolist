/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.player

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.SystemClock
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SizeTransform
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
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
import com.metrolist.android.playback.AndroidCrossfadeState
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.SleepTimerState
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.component.BottomSheet
import com.metrolist.android.ui.component.BottomSheetState
import com.metrolist.android.ui.component.COLLAPSED_ANCHOR
import com.metrolist.android.ui.component.SleepTimerDialog
import com.metrolist.android.ui.component.rememberBottomSheetState
import com.metrolist.android.ui.components.AnimatedCoverVideo
import com.metrolist.android.ui.components.CrossfadeArtwork
import com.metrolist.android.ui.menu.LyricsMenu
import com.metrolist.android.ui.menu.PlayerMenu
import com.metrolist.android.ui.menu.SongDetailsSheet
import com.metrolist.android.ui.screens.PlayerDeviceConnectSheet
import com.metrolist.android.ui.theme.PlayerColorExtractor
import com.metrolist.android.ui.utils.nativeBlurCompat
import com.metrolist.android.ui.utils.offscreenCompat
import com.metrolist.android.ui.utils.supportsNativeBlur
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.rememberHapticManager
import com.metrolist.android.utils.shouldReduceVisualEffects
import com.metrolist.android.viewmodels.PlayerViewModel
import com.metrolist.shared.api.artwork.CanvasContentSource
import com.metrolist.shared.api.artwork.YouTubeCanvasClip
import com.metrolist.shared.api.artwork.selectAnimatedCoverUrl
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.cast.CastState
import com.metrolist.shared.constants.QueuePeekHeight
import com.metrolist.shared.deviceconnect.DcRoomRole
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.song
import com.metrolist.shared.generated.resources.video
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.model.AgentInfo
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.repository.isLocalLyricsProvider
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.PlayerThumbnailStyle
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.CastDeviceDialog
import com.metrolist.shared.ui.components.LiquidBackground
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.PlayerConnectedButtonGroup
import com.metrolist.shared.ui.components.PlayerLikeShareButtons
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.VintagePlayerControls
import com.metrolist.shared.ui.components.VintagePlayerControlsText
import com.metrolist.shared.ui.components.formatSleepTimerRemaining
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.ActiveLyricsLineContent
import com.metrolist.shared.ui.components.lyrics.LyricsOffsetEditor
import com.metrolist.shared.ui.components.lyrics.LyricsView
import com.metrolist.shared.ui.components.lyrics.rememberSmoothLyricsPosition
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.ComponentShapes
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CoroutineScope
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
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

private fun Modifier.artworkSwipe(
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
private fun Modifier.artworkSeekGestures(
    seekEnabled: Boolean,
    stepMs: Long,
    onTap: (() -> Unit)?,
    tapLabel: String?,
    onSeek: (Long) -> Unit,
): Modifier {
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnSeek by rememberUpdatedState(onSeek)
    if (!seekEnabled && onTap == null) return this
    val tapModifier =
        if (onTap != null) {
            Modifier.semantics {
                onClick(label = tapLabel.orEmpty()) {
                    currentOnTap?.invoke()
                    true
                }
            }
        } else {
            Modifier
        }
    return this.then(tapModifier).pointerInput(seekEnabled, stepMs, onTap != null) {
        detectTapGestures(
            onTap = if (onTap == null) null else { _ -> currentOnTap?.invoke() },
            onDoubleTap =
                if (seekEnabled) {
                    { offset -> currentOnSeek(if (offset.x < size.width / 2f) -stepMs else stepMs) }
                } else {
                    null
                },
        )
    }
}

private data class SeekFeedback(
    val deltaMs: Long,
    val nonce: Int,
)

@Composable
private fun SeekFeedbackOverlay(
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
        isLandscape ||
            (!uiState.isFullscreen && bottomSheetState.isExpanded && (isImmersive || uiState.isLyricsExpanded))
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
            if (shouldHideSystemBars && !isLandscape) insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Preserve sheet state without running off-screen artwork, lyrics, and slider animations.
    if (!isPlayerContentVisible || isInPipMode) return

    val playerThumbnailStyle = Settings.shared.playerThumbnailStyle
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
                animatedCoversEnabled = Settings.shared.enableAnimatedCovers,
            )
        }
    val selectedMusicVideoCanvas = currentSong?.musicVideoCanvas?.takeIf { it.url == selectedAnimatedCover }
    val fullscreenCanvasUrl = selectedAnimatedCover.takeIf { usesCanvasThumbnail }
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
        fullscreenCanvasUrl != null &&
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
    val shouldLoadLyrics = uiState.isLyricsVisible || Settings.shared.showLyricsOnPlayer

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
        val showFullscreenThumbnailBackground = (usesFullscreenThumbnail && !useLandscapeLayout) || fullscreenCanvasUrl != null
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
        var canvasMinimalUi by rememberSaveable(currentSong?.id) { mutableStateOf(false) }
        val canvasMotionDuration = if (reduceVisualEffects) 0 else 320
        val canvasFadeDuration = if (reduceVisualEffects) 0 else 180
        val canvasControlsEnter =
            expandVertically(animationSpec = tween(canvasMotionDuration, easing = FastOutSlowInEasing)) +
                fadeIn(animationSpec = tween(canvasFadeDuration))
        val canvasControlsExit =
            shrinkVertically(animationSpec = tween(canvasMotionDuration, easing = FastOutSlowInEasing)) +
                fadeOut(animationSpec = tween(canvasFadeDuration))

        LaunchedEffect(usesCanvasThumbnail, uiState.isLyricsVisible, showVideoSurface) {
            if (!usesCanvasThumbnail || uiState.isLyricsVisible || showVideoSurface) {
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
                    val canvasBackgroundUrl = fullscreenCanvasUrl.takeUnless { bottomSheetState.isCollapsed }
                    if (canvasBackgroundUrl != null) {
                        Box(
                            modifier = Modifier.fillMaxSize().alpha(1f - lyricsBackgroundAlpha),
                        ) {
                            AnimatedCoverVideo(
                                url = canvasBackgroundUrl,
                                headers = selectedMusicVideoCanvas?.resource?.headers.orEmpty(),
                                playbackResource = selectedMusicVideoCanvas?.resource,
                                clips = selectedMusicVideoCanvas?.clips.orEmpty(),
                                useActualDurationForClips = selectedMusicVideoCanvas?.needsActualDuration == true,
                                onError = { failedArtworkUrls = failedArtworkUrls + canvasBackgroundUrl },
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier =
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
                    } else {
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
                    }
                } else if (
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
                } else if (playerBackground == PlayerBackgroundStyle.LIQUID && currentSong?.displayThumbnail != null) {
                    LiquidBackground(
                        artworkUrl = currentSong.displayThumbnail,
                        modifier = Modifier.fillMaxSize(),
                        reduceVisualEffects = reduceVisualEffects,
                        isLyricsVisible = uiState.isLyricsVisible,
                    )
                }

                if (
                    !showFullscreenThumbnailBackground &&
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
                                                    overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
                                                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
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
                                                            if (usesCanvasThumbnail && !showVideoSurface) {
                                                                { canvasMinimalUi = !canvasMinimalUi }
                                                            } else {
                                                                null
                                                            },
                                                        tapLabel =
                                                            if (usesCanvasThumbnail && !showVideoSurface) {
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
                                                shouldShowStaticPlayerArtwork(
                                                    usesFullscreenThumbnail = usesFullscreenThumbnail,
                                                    usesCanvasThumbnail = usesCanvasThumbnail,
                                                    animatedCoverUrl = fullscreenCanvasUrl,
                                                ) &&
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

                                                if (!uiState.isLyricsVisible) {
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

                                        AnimatedVisibility(
                                            visible = !canvasMinimalUi,
                                            enter = canvasControlsEnter,
                                            exit = canvasControlsExit,
                                        ) {
                                            ActiveLyricsLine(
                                                viewModel = viewModel,
                                                lyrics = uiState.lyrics,
                                                songId = currentSong?.id,
                                                timingOffsetMs = uiState.lyricsOffsetMs,
                                                isPlaying = isPlaying,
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
                                        (usesCanvasThumbnail || (!isImmersive && uiState.isLyricsVisible)) &&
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
                                            currentSong?.artists?.joinToString(", ") { it.name } ?: stringResource(R.string.unknown_artist),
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
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun TabletPlayerContent(
    viewModel: PlayerViewModel,
    showLyricsOffsetEditor: Boolean,
    onLyricsOffsetChange: (Int) -> Unit,
    onDoneLyricsOffset: () -> Unit,
    currentSong: PlayerViewModel.SongUiModel?,
    crossfadeNextArtworkUrl: String?,
    artworkCrossfadeProgress: Float,
    isPlaying: Boolean,
    duration: Long,
    isLiked: Boolean,
    uiState: PlayerViewModel.PlayerUiState,
    textBackgroundColor: Color,
    sideButtonContainerColor: Color,
    sideButtonContentColor: Color,
    reduceVisualEffects: Boolean,
    sleepTimerState: SleepTimerState,
    isShuffleOn: Boolean,
    repeatMode: Int,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToAlbum: (String) -> Unit,
    onShowLyricsMenu: () -> Unit,
    onShowSleepTimerChange: (Boolean) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    onShowPlayerMenu: () -> Unit,
    onIsLyricsVisibleChange: (Boolean) -> Unit,
    onShareSong: () -> Unit,
    onToggleLike: () -> Unit,
    isListenTogetherGuest: Boolean,
    artworkSwipeEnabled: Boolean,
    artworkSwipeSensitivity: Float,
    onArtworkSeek: (Long) -> Unit,
    seekFeedback: SeekFeedback?,
    seekFeedbackVisible: Boolean,
    playerType: PlayerType = Settings.shared.playerType,
    playPauseFocusRequester: FocusRequester? = null,
    showVideoSurface: Boolean = false,
    onOpenCast: () -> Unit,
    castState: CastState,
    showVideoButton: Boolean,
    isVideoModeActive: Boolean,
    isVideoModeResolving: Boolean,
) {
    val hapticManager = rememberHapticManager()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val playerConnection = LocalPlayerConnection.current
    val artworkSeekStepMs = Settings.shared.seekDurationSeconds * 1000L

    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
    ) {
        val compactHeight = maxHeight < 720.dp
        val horizontalPadding = if (compactHeight) 16.dp else LandscapePlayerHorizontalPadding
        val verticalPadding = if (compactHeight) 8.dp else LandscapePlayerVerticalPadding
        val sectionGap = if (compactHeight) 12.dp else 28.dp
        val artworkSize = LandscapePlayerArtworkSize
        val topButtonSize = if (compactHeight) 36.dp else 40.dp
        val lyricsFraction by animateFloatAsState(
            targetValue = if (uiState.isLyricsVisible) 1f else 0f,
            animationSpec =
                tween(
                    durationMillis = 300,
                    easing = FastOutSlowInEasing,
                ),
            label = "tabletLyricsDrawer",
        )

        val drawerWidth = (maxWidth - horizontalPadding * 2f) / 2f
        val drawerWidthPx = with(LocalDensity.current) { drawerWidth.toPx() }
        val contentHorizontalPadding = 32.dp
        val sliderMaxWidth = drawerWidth - contentHorizontalPadding * 2f

        Row(
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = verticalPadding, end = horizontalPadding)
                    .zIndex(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showVideoButton) {
                LandscapePlayerModeSwitcher(
                    isVideoActive = isVideoModeActive,
                    isResolving = isVideoModeResolving,
                    textColor = textBackgroundColor,
                    buttonHeight = topButtonSize,
                    onSongClick = {
                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                        playerConnection?.setVideoMode(false)
                    },
                    onVideoClick = {
                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                        playerConnection?.setVideoMode(true)
                    },
                )
            }
            if (!isListenTogetherGuest) {
                LandscapePlayerCastButton(
                    isCasting = castState.isConnected,
                    textColor = textBackgroundColor,
                    buttonSize = topButtonSize,
                    onClick = {
                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                        onOpenCast()
                    },
                )
            }
        }

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding)
                    .focusGroup(),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = -lyricsFraction * drawerWidthPx * 0.5f
                        },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxHeight()
                            .then(
                                if (compactHeight) {
                                    Modifier.verticalScroll(rememberScrollState())
                                } else {
                                    Modifier
                                },
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.widthIn(max = 760.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (currentSong?.displayThumbnail != null || showVideoSurface) {
                                val videoPlayer = playerConnection?.videoPlayer

                                if (showVideoSurface) {
                                    MusicVideoSurface(
                                        player = videoPlayer,
                                        modifier = Modifier.requiredSize(artworkSize),
                                        cornerRadius = LandscapePlayerArtworkCornerRadius,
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
                                    )
                                } else {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.requiredSize(artworkSize),
                                    ) {
                                        CrossfadeArtwork(
                                            currentUrl = requireNotNull(currentSong?.displayThumbnail),
                                            nextUrl = crossfadeNextArtworkUrl,
                                            progress = artworkCrossfadeProgress,
                                            contentDescription = stringResource(R.string.album_art),
                                            modifier =
                                                Modifier
                                                    .requiredSize(artworkSize)
                                                    .clip(RoundedCornerShape(LandscapePlayerArtworkCornerRadius))
                                                    .artworkSwipe(
                                                        enabled = artworkSwipeEnabled,
                                                        sensitivity = artworkSwipeSensitivity,
                                                        onPrevious = viewModel::previous,
                                                        onNext = viewModel::next,
                                                    ).artworkSeekGestures(
                                                        seekEnabled = !isListenTogetherGuest,
                                                        stepMs = artworkSeekStepMs,
                                                        onTap = null,
                                                        tapLabel = null,
                                                        onSeek = onArtworkSeek,
                                                    ),
                                            contentScale = ContentScale.Crop,
                                        )
                                        SeekFeedbackOverlay(
                                            feedback = seekFeedback,
                                            visible = seekFeedbackVisible,
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            Text(
                                text = currentSong?.title ?: stringResource(R.string.unknown),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = textBackgroundColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .basicMarquee(
                                            iterations = 1,
                                            initialDelayMillis = 3000,
                                            velocity = 30.dp,
                                        ).clickable(enabled = currentSong?.albumId != null) {
                                            currentSong?.albumId?.let(onNavigateToAlbum)
                                        },
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = currentSong?.artists?.joinToString(", ") { it.name } ?: stringResource(R.string.unknown_artist),
                                style = MaterialTheme.typography.titleMedium,
                                color = textBackgroundColor.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .focusedPlayerBorder(RoundedCornerShape(10.dp))
                                        .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                        .clickable(enabled = currentSong?.artists?.firstOrNull()?.id != null) {
                                            currentSong
                                                ?.artists
                                                ?.firstOrNull()
                                                ?.id
                                                ?.let(onNavigateToArtist)
                                        }.padding(vertical = 4.dp),
                            )

                            Spacer(modifier = Modifier.height(sectionGap))

                            Box(
                                modifier =
                                    Modifier
                                        .widthIn(max = sliderMaxWidth)
                                        .fillMaxWidth()
                                        .padding(horizontal = contentHorizontalPadding),
                            ) {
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
                            }

                            Spacer(modifier = Modifier.height(sectionGap))

                            Column(
                                modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (!isListenTogetherGuest) {
                                    if (playerType == PlayerType.VINTAGE) {
                                        VintagePlayerControls(
                                            text = vintagePlayerControlsText(),
                                            isPlaying = isPlaying,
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
                                            playText = stringResource(R.string.play),
                                            pauseText = stringResource(R.string.pause),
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
                                            showLabels = true,
                                            sideButtonContainerColor = sideButtonContainerColor,
                                            sideButtonContentColor = sideButtonContentColor,
                                            useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                                            modifier = Modifier.fillMaxWidth(),
                                            buttonHeight = if (compactHeight) 56.dp else 72.dp,
                                            playPauseFocusRequester = playPauseFocusRequester,
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(if (compactHeight) 8.dp else 18.dp))
                                }

                                PlayerBottomControls(
                                    sleepTimerState = sleepTimerState,
                                    onShowSleepTimerChange = onShowSleepTimerChange,
                                    isShuffleOn = isShuffleOn,
                                    onToggleShuffle = onToggleShuffle,
                                    repeatMode = repeatMode,
                                    onToggleRepeat = onToggleRepeat,
                                    navigationBarBottomPadding = 0.dp,
                                    onOpenQueue = onOpenQueue,
                                    onShowPlayerMenu = onShowPlayerMenu,
                                    isLyricsVisible = uiState.isLyricsVisible,
                                    onIsLyricsVisibleChange = onIsLyricsVisibleChange,
                                    isVideoAvailable = uiState.isVideoAvailable,
                                    modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                                    isListenTogetherGuest = isListenTogetherGuest,
                                    controlHeight = if (compactHeight) 48.dp else 56.dp,
                                    touchTarget = 48.dp,
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier =
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width(drawerWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = (1f - lyricsFraction) * drawerWidthPx
                            alpha = lyricsFraction
                        },
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(top = 72.dp, bottom = 24.dp, end = 32.dp, start = 8.dp),
                ) {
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
                        modifier = Modifier.weight(1f),
                    )
                    AnimatedVisibility(visible = showLyricsOffsetEditor) {
                        LyricsOffsetEditor(
                            offsetMs = uiState.lyricsOffsetMs,
                            onOffsetChange = onLyricsOffsetChange,
                            onDone = onDoneLyricsOffset,
                            contentColor = textBackgroundColor,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LandscapePlayerModeSwitcher(
    isVideoActive: Boolean,
    isResolving: Boolean,
    textColor: Color,
    buttonHeight: Dp,
    onSongClick: () -> Unit,
    onVideoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val songText =
        org.jetbrains.compose.resources
            .stringResource(Res.string.song)
    val videoText =
        org.jetbrains.compose.resources
            .stringResource(Res.string.video)
    val colors =
        ToggleButtonDefaults.toggleButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            contentColor = textColor.copy(alpha = 0.7f),
            checkedContainerColor = MaterialTheme.colorScheme.primary,
            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
            disabledContentColor = textColor.copy(alpha = 0.25f),
        )

    Row(
        modifier = modifier.height(buttonHeight),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        val songSelected = !isVideoActive
        ToggleButton(
            checked = songSelected,
            enabled = !isResolving,
            onCheckedChange = { onSongClick() },
            shapes = staticConnectedLeadingButtonShapes(),
            contentPadding = PaddingValues(0.dp),
            colors = colors,
            modifier = Modifier.size(width = 46.dp, height = buttonHeight),
        ) {
            if (isResolving && isVideoActive) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector = if (songSelected) MetrolistIcons.Filled.Headphones else MetrolistIcons.Outlined.Headphones,
                    contentDescription = songText,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        ToggleButton(
            checked = isVideoActive,
            enabled = !isResolving,
            onCheckedChange = { onVideoClick() },
            shapes = staticConnectedTrailingButtonShapes(),
            contentPadding = PaddingValues(0.dp),
            colors = colors,
            modifier = Modifier.size(width = 46.dp, height = buttonHeight),
        ) {
            if (isResolving && !isVideoActive) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector =
                        if (isVideoActive) MetrolistIcons.Filled.SmartDisplay else MetrolistIcons.Outlined.SmartDisplay,
                    contentDescription = videoText,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun LandscapePlayerCastButton(
    isCasting: Boolean,
    textColor: Color,
    buttonSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledIconButton(
        onClick = onClick,
        shape = CircleShape,
        colors =
            IconButtonDefaults.filledIconButtonColors(
                containerColor =
                    if (isCasting) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    },
                contentColor =
                    if (isCasting) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        textColor.copy(alpha = 0.7f)
                    },
            ),
        modifier = modifier.size(buttonSize),
    ) {
        Icon(
            imageVector = if (isCasting) MetrolistIcons.Filled.Cast else MetrolistIcons.Outlined.Cast,
            contentDescription = stringResource(R.string.cast),
            modifier = Modifier.size(20.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LandscapePlayerContent(
    viewModel: PlayerViewModel,
    showLyricsOffsetEditor: Boolean,
    onLyricsOffsetChange: (Int) -> Unit,
    onDoneLyricsOffset: () -> Unit,
    currentSong: PlayerViewModel.SongUiModel?,
    crossfadeNextArtworkUrl: String?,
    artworkCrossfadeProgress: Float,
    isPlaying: Boolean,
    duration: Long,
    isLiked: Boolean,
    uiState: PlayerViewModel.PlayerUiState,
    textBackgroundColor: Color,
    sideButtonContainerColor: Color,
    sideButtonContentColor: Color,
    reduceVisualEffects: Boolean,
    sleepTimerState: SleepTimerState,
    isShuffleOn: Boolean,
    repeatMode: Int,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToAlbum: (String) -> Unit,
    onShowLyricsMenu: () -> Unit,
    onShowSleepTimerChange: (Boolean) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    onShowPlayerMenu: () -> Unit,
    onIsLyricsVisibleChange: (Boolean) -> Unit,
    onShareSong: () -> Unit,
    onToggleLike: () -> Unit,
    isListenTogetherGuest: Boolean,
    artworkSwipeEnabled: Boolean,
    artworkSwipeSensitivity: Float,
    onArtworkSeek: (Long) -> Unit,
    seekFeedback: SeekFeedback?,
    seekFeedbackVisible: Boolean,
    playerType: PlayerType = Settings.shared.playerType,
    playPauseFocusRequester: FocusRequester? = null,
    showVideoSurface: Boolean = false,
    onOpenCast: () -> Unit = {},
    castState: CastState = CastState(),
    showVideoButton: Boolean = false,
    isVideoModeActive: Boolean = false,
    isVideoModeResolving: Boolean = false,
) {
    val hapticManager = rememberHapticManager()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val controlsVisible = !uiState.isLyricsExpanded || !Settings.shared.lyricsHideStatusBarInFullscreen
    val playerConnection = LocalPlayerConnection.current
    val artworkSeekStepMs = Settings.shared.seekDurationSeconds * 1000L
    val volume by playerConnection?.volume?.collectAsState() ?: remember { mutableFloatStateOf(1f) }

    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
    ) {
        val compactHeight = maxHeight < 520.dp
        val horizontalPadding = if (compactHeight) 16.dp else LandscapePlayerHorizontalPadding
        val verticalPadding = if (compactHeight) 8.dp else LandscapePlayerVerticalPadding
        val paneGap = if (compactHeight) 24.dp else LandscapePlayerPaneGap
        val sectionGap = if (compactHeight) 12.dp else 28.dp
        val topButtonSize = if (compactHeight) 36.dp else 40.dp
        val rightPaneWidth = (maxWidth - horizontalPadding * 2 - paneGap) / 2.15f

        if (showVideoButton) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = verticalPadding, end = horizontalPadding)
                        .width(rightPaneWidth)
                        .zIndex(1f),
                contentAlignment = Alignment.TopCenter,
            ) {
                LandscapePlayerModeSwitcher(
                    isVideoActive = isVideoModeActive,
                    isResolving = isVideoModeResolving,
                    textColor = textBackgroundColor,
                    buttonHeight = topButtonSize,
                    onSongClick = {
                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                        playerConnection?.setVideoMode(false)
                    },
                    onVideoClick = {
                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                        playerConnection?.setVideoMode(true)
                    },
                )
            }
        }

        if (!isListenTogetherGuest) {
            LandscapePlayerCastButton(
                isCasting = castState.isConnected,
                textColor = textBackgroundColor,
                buttonSize = topButtonSize,
                onClick = {
                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                    onOpenCast()
                },
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = verticalPadding, end = LandscapePlayerHorizontalPadding)
                        .zIndex(1f),
            )
        }

        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding)
                    .focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(paneGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .weight(1.15f)
                        .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                val artworkSize = LandscapePlayerArtworkSize
                Column(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = uiState.isLyricsVisible,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "landscapeLyricsToggle",
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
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
                        } else if (showVideoSurface || currentSong?.displayThumbnail != null) {
                            val videoPlayer = playerConnection?.videoPlayer

                            if (showVideoSurface) {
                                MusicVideoSurface(
                                    player = videoPlayer,
                                    modifier = Modifier.requiredSize(artworkSize),
                                    cornerRadius = LandscapePlayerArtworkCornerRadius,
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
                                )
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.requiredSize(artworkSize),
                                ) {
                                    CrossfadeArtwork(
                                        currentUrl = requireNotNull(currentSong?.displayThumbnail),
                                        nextUrl = crossfadeNextArtworkUrl,
                                        progress = artworkCrossfadeProgress,
                                        contentDescription = stringResource(R.string.album_art),
                                        modifier =
                                            Modifier
                                                .requiredSize(artworkSize)
                                                .clip(RoundedCornerShape(LandscapePlayerArtworkCornerRadius))
                                                .artworkSwipe(
                                                    enabled = artworkSwipeEnabled,
                                                    sensitivity = artworkSwipeSensitivity,
                                                    onPrevious = viewModel::previous,
                                                    onNext = viewModel::next,
                                                ).artworkSeekGestures(
                                                    seekEnabled = !isListenTogetherGuest,
                                                    stepMs = artworkSeekStepMs,
                                                    onTap = null,
                                                    tapLabel = null,
                                                    onSeek = onArtworkSeek,
                                                ),
                                        contentScale = ContentScale.Crop,
                                    )
                                    SeekFeedbackOverlay(
                                        feedback = seekFeedback,
                                        visible = seekFeedbackVisible,
                                    )
                                }
                            }
                        }
                    }
                    AnimatedVisibility(visible = uiState.isLyricsVisible && showLyricsOffsetEditor) {
                        LyricsOffsetEditor(
                            offsetMs = uiState.lyricsOffsetMs,
                            onOffsetChange = onLyricsOffsetChange,
                            onDone = onDoneLyricsOffset,
                            contentColor = textBackgroundColor,
                        )
                    }
                }
            }

            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(if (compactHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                        .focusGroup(),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentSong?.title ?: stringResource(R.string.unknown),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = textBackgroundColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier =
                                Modifier
                                    .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                    .clickable(enabled = currentSong?.albumId != null) {
                                        currentSong?.albumId?.let(onNavigateToAlbum)
                                    },
                        )
                        Text(
                            text = currentSong?.artists?.joinToString(", ") { it.name } ?: stringResource(R.string.unknown_artist),
                            style = MaterialTheme.typography.titleMedium,
                            color = textBackgroundColor.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .focusedPlayerBorder(RoundedCornerShape(10.dp))
                                    .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                    .clickable(enabled = currentSong?.artists?.firstOrNull()?.id != null) {
                                        currentSong
                                            ?.artists
                                            ?.firstOrNull()
                                            ?.id
                                            ?.let(onNavigateToArtist)
                                    }.padding(vertical = 4.dp),
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))
                    PlayerActionButtons(
                        uiState = uiState,
                        isLiked = isLiked,
                        onShareSong = onShareSong,
                        onToggleLike = onToggleLike,
                        onShowLyricsMenu = onShowLyricsMenu,
                    )
                }

                Spacer(modifier = Modifier.height(sectionGap))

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
                    visible = controlsVisible,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(sectionGap))
                        if (!isListenTogetherGuest) {
                            if (playerType == PlayerType.VINTAGE) {
                                VintagePlayerControls(
                                    text = vintagePlayerControlsText(),
                                    isPlaying = isPlaying,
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
                                    playText = stringResource(R.string.play),
                                    pauseText = stringResource(R.string.pause),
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
                                    showLabels = true,
                                    sideButtonContainerColor = sideButtonContainerColor,
                                    sideButtonContentColor = sideButtonContentColor,
                                    useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                                    modifier = Modifier.fillMaxWidth(),
                                    buttonHeight = if (compactHeight) 56.dp else 72.dp,
                                    playPauseFocusRequester = playPauseFocusRequester,
                                )
                            }

                            Spacer(modifier = Modifier.height(if (compactHeight) 8.dp else 18.dp))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().height(if (compactHeight) 44.dp else 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Left: Old buttons style (Connected button group for Queue, Lyrics, Sleep Timer, Shuffle/Repeat)
                            PlayerConnectedButtonGroup(
                                onQueueClick = onOpenQueue,
                                onLyricsClick = {
                                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                    onIsLyricsVisibleChange(!uiState.isLyricsVisible)
                                },
                                isLyricsActive = uiState.isLyricsVisible,
                                isQueueActive = false,
                                compact = compactHeight,
                                volume = volume,
                                onVolumeChange = { newVolume -> playerConnection?.setVolume(newVolume) },
                                onShuffleClick =
                                    if (!isListenTogetherGuest) {
                                        {
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            onToggleShuffle()
                                        }
                                    } else {
                                        null
                                    },
                                isShuffled = isShuffleOn,
                                onRepeatClick = {
                                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                    onToggleRepeat()
                                },
                                repeatMode =
                                    when (repeatMode) {
                                        1 -> RepeatMode.ONE
                                        2 -> RepeatMode.ALL
                                        else -> RepeatMode.OFF
                                    },
                                onSleepTimerClick =
                                    if (!isListenTogetherGuest) {
                                        {
                                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                            onShowSleepTimerChange(true)
                                        }
                                    } else {
                                        null
                                    },
                                isSleepTimerActive = sleepTimerState.isActive,
                                sleepTimerDisplay =
                                    sleepTimerState.remainingMs
                                        ?.takeIf { sleepTimerState.isActive }
                                        ?.let(::formatSleepTimerRemaining),
                                sleepTimerContentDescription = sleepTimerContentDescription(sleepTimerState),
                                touchTarget = if (compactHeight) 36.dp else 40.dp,
                            )

                            FilledIconButton(
                                onClick = {
                                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                    onShowPlayerMenu()
                                },
                                shape = CircleShape,
                                colors =
                                    IconButtonDefaults.filledIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    ),
                                modifier = Modifier.size(if (compactHeight) 36.dp else 40.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Default.MoreVert,
                                    contentDescription = stringResource(R.string.more_options),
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

@Composable
private fun PlayerActionButtons(
    uiState: PlayerViewModel.PlayerUiState,
    isLiked: Boolean,
    onShareSong: () -> Unit,
    onToggleLike: () -> Unit,
    onShowLyricsMenu: () -> Unit,
) {
    val hapticManager = rememberHapticManager()

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (uiState.isLyricsVisible) {
            FocusedPlayerActionIconButton(
                onClick = {
                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                    onShowLyricsMenu()
                },
                shape = CircleShape,
            ) {
                Icon(
                    MetrolistIcons.Default.MoreHoriz,
                    contentDescription = stringResource(R.string.more_lyrics_options),
                    modifier = Modifier.size(24.dp),
                )
            }
        } else {
            PlayerLikeShareButtons(
                isLiked = isLiked,
                onLikeClick = {
                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                    onToggleLike()
                },
                onShareClick = {
                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                    onShareSong()
                },
                groupHeight = 40.dp,
                buttonWidth = 48.dp,
                iconSize = 20.dp,
            )
        }
    }
}

@Composable
private fun FocusedPlayerActionIconButton(
    onClick: () -> Unit,
    shape: Shape,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }

    FilledIconButton(
        onClick = onClick,
        shape = shape,
        interactionSource = interactionSource,
        colors =
            IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        modifier =
            Modifier
                .size(48.dp)
                .focusedPlayerBorder(shape),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlayerActionRow(
    isLyricsVisible: Boolean,
    isLyricsExpanded: Boolean,
    onToggleLyricsExpanded: () -> Unit,
    onShowLyricsMenu: () -> Unit,
    isLiked: Boolean,
    onLikeClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isLyricsVisible) {
        val expandDescription = stringResource(R.string.expand)
        val collapseDescription = stringResource(R.string.collapse)
        val moreLyricsOptionsDescription = stringResource(R.string.more_lyrics_options)
        val expandInteractionSource = remember { MutableInteractionSource() }
        val menuInteractionSource = remember { MutableInteractionSource() }

        ButtonGroup(
            overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
            expandedRatio = 1f,
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier.height(40.dp),
        ) {
            customItem(
                buttonGroupContent = {
                    ToggleButton(
                        checked = isLyricsExpanded,
                        onCheckedChange = { onToggleLyricsExpanded() },
                        shapes = staticConnectedLeadingButtonShapes(),
                        contentPadding = PaddingValues(0.dp),
                        colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                        interactionSource = expandInteractionSource,
                        modifier =
                            Modifier
                                .size(width = 48.dp, height = 40.dp)
                                .semantics {
                                    contentDescription = if (isLyricsExpanded) collapseDescription else expandDescription
                                },
                    ) {
                        Icon(
                            if (isLyricsExpanded) MetrolistIcons.Default.FullscreenExit else MetrolistIcons.Default.Fullscreen,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                if (isLyricsExpanded) MetrolistIcons.Default.FullscreenExit else MetrolistIcons.Default.Fullscreen,
                                contentDescription = null,
                            )
                        },
                        text = { Text(stringResource(if (isLyricsExpanded) R.string.collapse else R.string.expand)) },
                        onClick = {
                            onToggleLyricsExpanded()
                            menuState.dismiss()
                        },
                    )
                },
            )
            customItem(
                buttonGroupContent = {
                    ToggleButton(
                        checked = false,
                        onCheckedChange = { onShowLyricsMenu() },
                        shapes = staticConnectedTrailingButtonShapes(),
                        contentPadding = PaddingValues(0.dp),
                        colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                        interactionSource = menuInteractionSource,
                        modifier =
                            Modifier
                                .size(width = 48.dp, height = 40.dp)
                                .semantics { contentDescription = moreLyricsOptionsDescription },
                    ) {
                        Icon(
                            MetrolistIcons.Default.MoreHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        leadingIcon = { Icon(MetrolistIcons.Default.MoreHoriz, contentDescription = null) },
                        text = { Text(moreLyricsOptionsDescription) },
                        onClick = {
                            onShowLyricsMenu()
                            menuState.dismiss()
                        },
                    )
                },
            )
        }
    } else {
        PlayerLikeShareButtons(
            isLiked = isLiked,
            onLikeClick = onLikeClick,
            onShareClick = onShareClick,
            groupHeight = 40.dp,
            buttonWidth = 48.dp,
            iconSize = 20.dp,
            modifier = modifier,
        )
    }
}

@Composable
internal fun LyricsViewWithPosition(
    viewModel: PlayerViewModel,
    lyrics: List<LyricsEntry>,
    songwriters: List<String> = emptyList(),
    agents: Map<String, AgentInfo> = emptyMap(),
    provider: String?,
    timingOffsetMs: Int,
    onSeek: (Long) -> Unit,
    isLoading: Boolean,
    textColor: Color,
    isCasting: Boolean,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val currentPosition by viewModel.currentPosition.collectAsState()
    val uiState by viewModel.uiState.collectAsState()

    LyricsView(
        noLyricsText = stringResource(R.string.lyrics_not_found),
        translationErrorText = if (uiState.lyricsTranslationFailed) stringResource(R.string.error_occurred) else null,
        autoScrollText = stringResource(R.string.lyrics_auto_scroll_btn),
        lyricsProvidedBy = { providerName ->
            resources.getString(R.string.lyrics_provided_by, providerName)
        },
        lyrics = lyrics,
        songwriters = songwriters,
        agents = agents,
        provider = if (isLocalLyricsProvider(provider)) stringResource(R.string.local) else provider,
        currentPosition = currentPosition,
        timingOffsetMs = timingOffsetMs,
        isPlaying = uiState.isPlaying,
        onSeek = onSeek,
        isLoading = isLoading,
        textColor = textColor,
        songId = uiState.currentSong?.id,
        isCasting = isCasting,
        modifier = modifier,
    )
}

@Composable
private fun ActiveLyricsLine(
    viewModel: PlayerViewModel,
    lyrics: List<LyricsEntry>,
    songId: String?,
    timingOffsetMs: Int,
    isPlaying: Boolean,
    textColor: Color,
    isCasting: Boolean,
    modifier: Modifier = Modifier,
) {
    val showLyrics = Settings.shared.showLyricsOnPlayer
    val currentPosition by viewModel.currentPosition.collectAsState()
    val lyricsPosition =
        rememberSmoothLyricsPosition(
            currentPosition = currentPosition,
            isPlaying = isPlaying,
            songId = songId,
            isCasting = isCasting,
        ) - timingOffsetMs

    // Resolve from the offset-adjusted smooth position so line-synced lyrics do not lag the player state collector.
    val currentLineIndex = if (showLyrics) LyricsUtils.findCurrentLineIndex(lyrics, lyricsPosition) else -1
    val currentLine = lyrics.getOrNull(currentLineIndex)
    val nextLine = lyrics.getOrNull(currentLineIndex + 1)

    val lineEndTime =
        currentLine?.let {
            LyricsUtils
                .getLineEndTime(it, nextLine)
        } ?: 0L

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
        currentLineIndex == -1 && (lyrics.firstOrNull()?.time ?: 0L) > 5000L && lyricsPosition < (lyrics.firstOrNull()?.time ?: 0L)

    val isVisible = showLyrics && currentLine != null && !inSignificantGap && !afterLastLine && !isBeforeFirstLine

    AnimatedVisibility(
        visible = isVisible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val style =
                MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            val reservedLineHeight = with(LocalDensity.current) { style.lineHeight.toDp() * 2 }
            AnimatedContent(
                targetState = currentLine,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(400)) togetherWith fadeOut(animationSpec = tween(400)))
                        .using(SizeTransform(clip = true))
                },
                contentAlignment = Alignment.Center,
                label = "activeLyricLineSwitch",
                modifier = Modifier.sizeIn(minHeight = reservedLineHeight),
            ) { line ->
                if (line != null) {
                    ActiveLyricsLineContent(
                        entry = line,
                        isActive = lyricsPosition in line.time..lineEndTime,
                        currentPosition = lyricsPosition,
                        lineEndTimeMs = lineEndTime,
                        isPlaying = isPlaying,
                        textColor = textColor,
                        lyricStyle = style,
                        textMeasurer = rememberTextMeasurer(),
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

@Composable
private fun vintagePlayerControlsText() =
    VintagePlayerControlsText(
        previous = stringResource(R.string.previous),
        play = stringResource(R.string.play),
        pause = stringResource(R.string.pause),
        next = stringResource(R.string.next),
    )

private fun lerp(
    start: Float,
    stop: Float,
    fraction: Float,
): Float = start + fraction * (stop - start)

private fun lerpColor(
    start: Color,
    stop: Color,
    fraction: Float,
): Color =
    Color(
        red = lerp(start.red, stop.red, fraction),
        green = lerp(start.green, stop.green, fraction),
        blue = lerp(start.blue, stop.blue, fraction),
        alpha = lerp(start.alpha, stop.alpha, fraction),
    )

private data class FullscreenTransitionBounds(
    val bottomTransitionStartFraction: Float,
    val bottomTransitionEndFraction: Float,
)

@Composable
private fun LyricsPlayerBackground(
    playerBackground: PlayerBackgroundStyle,
    thumbnailUrl: String?,
    backgroundColor: Color,
    gradientColorStops: Array<Pair<Float, Color>>,
    alpha: Float,
    reduceVisualEffects: Boolean,
) {
    if (alpha <= 0f) return
    when (playerBackground) {
        PlayerBackgroundStyle.BLURRED_ARTWORK -> {
            if (thumbnailUrl != null) {
                LyricsBlurredArtworkBackground(
                    thumbnailUrl = thumbnailUrl,
                    alpha = alpha,
                    reduceVisualEffects = reduceVisualEffects,
                )
            } else {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .alpha(alpha)
                            .background(backgroundColor),
                )
            }
        }

        PlayerBackgroundStyle.GRADIENT,
        PlayerBackgroundStyle.ANIMATED_GRADIENT,
        -> {
            val stops =
                rememberAnimatedGradientStops(
                    gradientColorStops = gradientColorStops,
                    animate = playerBackground == PlayerBackgroundStyle.ANIMATED_GRADIENT && !reduceVisualEffects,
                )
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .alpha(alpha)
                        .background(
                            if (stops.isNotEmpty()) {
                                Brush.verticalGradient(colorStops = stops)
                            } else {
                                Brush.verticalGradient(listOf(backgroundColor, backgroundColor))
                            },
                        ).background(Color.Black.copy(alpha = 0.2f)),
            )
        }

        PlayerBackgroundStyle.SOLID -> {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .alpha(alpha)
                        .background(backgroundColor),
            )
        }

        PlayerBackgroundStyle.LIQUID -> {
            if (thumbnailUrl != null) {
                LiquidBackground(
                    artworkUrl = thumbnailUrl,
                    modifier = Modifier.fillMaxSize().alpha(alpha),
                    reduceVisualEffects = reduceVisualEffects,
                    isLyricsVisible = true,
                )
            } else {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .alpha(alpha)
                            .background(backgroundColor),
                )
            }
        }
    }
}

@Composable
private fun LyricsBlurredArtworkBackground(
    thumbnailUrl: String,
    alpha: Float,
    reduceVisualEffects: Boolean,
) {
    val nativeBlur = supportsNativeBlur(reduceVisualEffects, allowReducedQuality = true)
    val blurRadiusPx = if (reduceVisualEffects) LYRICS_BACKGROUND_REDUCED_BLUR_RADIUS_PX else LYRICS_BACKGROUND_BLUR_RADIUS_PX
    AsyncImage(
        url = thumbnailUrl,
        contentDescription = null,
        modifier =
            Modifier
                .fillMaxSize()
                .alpha(alpha * if (nativeBlur) 1f else 0.42f)
                .nativeBlurCompat(blurRadiusPx, enabled = nativeBlur)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Color.Black.copy(
                            alpha = if (nativeBlur) BLURRED_ARTWORK_FULL_SCRIM_ALPHA else LEGACY_BLUR_FALLBACK_SCRIM_ALPHA,
                        ),
                    )
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                colorStops =
                                    arrayOf(
                                        0.0f to Color.White.copy(alpha = 0.12f),
                                        0.52f to Color.Transparent,
                                        1.0f to Color.Black.copy(alpha = 0.42f),
                                    ),
                            ),
                    )
                },
        contentScale = ContentScale.Crop,
    )
}

@Composable
private fun FullscreenThumbnailBackground(
    thumbnailUrl: String,
    playerBackground: PlayerBackgroundStyle,
    backgroundColor: Color,
    gradientColorStops: Array<Pair<Float, Color>>,
    alpha: Float,
    transitionBounds: FullscreenTransitionBounds?,
    reduceVisualEffects: Boolean,
    isLandscape: Boolean,
    animatedCoverUrl: String? = null,
    animatedCoverHeaders: Map<String, String> = emptyMap(),
    animatedCoverPlaybackResource: PlaybackResource? = null,
    animatedCoverClips: List<YouTubeCanvasClip> = emptyList(),
    useActualDurationForAnimatedCoverClips: Boolean = false,
    onAnimatedCoverError: (String) -> Unit = {},
) {
    if (isLandscape) {
        LandscapeFullscreenThumbnailBackground(
            thumbnailUrl = thumbnailUrl,
            playerBackground = playerBackground,
            backgroundColor = backgroundColor,
            gradientColorStops = gradientColorStops,
            alpha = alpha,
            reduceVisualEffects = reduceVisualEffects,
        )
        return
    }

    val rawStart = transitionBounds?.bottomTransitionStartFraction ?: 0.58f
    val rawEnd = transitionBounds?.bottomTransitionEndFraction ?: 0.66f
    val fadeStart = rawStart.coerceIn(0f, 0.75f)
    val mirrorSeam =
        rawEnd
            .coerceAtLeast(fadeStart + 0.06f)
            .coerceIn(0f, 0.85f)
    val statusBarFadeHeight = WindowInsets.systemBars.asPaddingValues().calculateTopPadding() + 56.dp
    val artworkFadeMask =
        Brush.verticalGradient(
            colorStops =
                arrayOf(
                    0.0f to Color.Black,
                    (fadeStart - 0.03f).coerceAtLeast(0f) to Color.Black,
                    fadeStart to Color.Black,
                    mirrorSeam to Color.Transparent,
                    1.0f to Color.Transparent,
                ),
        )
    val animatedCoverFadeMask =
        Brush.verticalGradient(
            colorStops =
                arrayOf(
                    0.0f to Color.Black,
                    ((fadeStart - 0.03f).coerceAtLeast(0f) / mirrorSeam) to Color.Black,
                    (fadeStart / mirrorSeam) to Color.Black,
                    1.0f to Color.Transparent,
                ),
        )
    val mirrorRevealMask =
        Brush.verticalGradient(
            colorStops =
                arrayOf(
                    0.0f to Color.Transparent,
                    fadeStart to Color.Transparent,
                    mirrorSeam to Color.Black,
                    1.0f to Color.Black,
                ),
        )
    val nativeBlur = supportsNativeBlur(reduceVisualEffects, allowReducedQuality = true)

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .alpha(alpha),
    ) {
        when (playerBackground) {
            PlayerBackgroundStyle.GRADIENT -> {
                if (gradientColorStops.isNotEmpty()) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(colorStops = gradientColorStops)),
                    )
                }
            }

            PlayerBackgroundStyle.LIQUID -> {
                LiquidBackground(
                    artworkUrl = thumbnailUrl,
                    modifier = Modifier.fillMaxSize(),
                    reduceVisualEffects = reduceVisualEffects,
                )
            }

            PlayerBackgroundStyle.ANIMATED_GRADIENT,
            PlayerBackgroundStyle.SOLID,
            PlayerBackgroundStyle.BLURRED_ARTWORK,
            -> {}
        }

        Crossfade(
            targetState = thumbnailUrl,
            animationSpec = tween(200),
            label = "artworkCrossfade",
        ) { currentUrl ->
            val artworkBitmap = rememberFullscreenArtworkBitmap(currentUrl, reduceVisualEffects)
            if (artworkBitmap != null) {
                if (playerBackground == PlayerBackgroundStyle.BLURRED_ARTWORK && nativeBlur) {
                    FullscreenBlurredBackdropCanvas(
                        artwork = artworkBitmap,
                        scrimAlpha = BLURRED_ARTWORK_SCRIM_ALPHA,
                        reduceVisualEffects = reduceVisualEffects,
                    )
                }

                FullscreenSharpArtworkCanvas(
                    artwork = artworkBitmap,
                    mirrorSeamFraction = mirrorSeam,
                    alphaMask = artworkFadeMask,
                )

                if (playerBackground == PlayerBackgroundStyle.BLURRED_ARTWORK) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .drawWithContent {
                                    drawRect(
                                        brush =
                                            Brush.verticalGradient(
                                                colorStops =
                                                    arrayOf(
                                                        0.0f to Color.Transparent,
                                                        mirrorSeam to Color.Transparent,
                                                        0.92f to Color.Black.copy(alpha = 0.18f),
                                                        1.0f to Color.Black.copy(alpha = 0.38f),
                                                    ),
                                            ),
                                    )
                                },
                    )
                }

                if (
                    playerBackground == PlayerBackgroundStyle.BLURRED_ARTWORK ||
                    playerBackground == PlayerBackgroundStyle.GRADIENT ||
                    playerBackground == PlayerBackgroundStyle.LIQUID
                ) {
                    FullscreenMirroredBlurCanvas(
                        artwork = artworkBitmap,
                        mirrorSeamFraction = mirrorSeam,
                        mirrorRevealMask = mirrorRevealMask,
                        scrimAlpha =
                            if (playerBackground == PlayerBackgroundStyle.BLURRED_ARTWORK) {
                                BLURRED_ARTWORK_SCRIM_ALPHA
                            } else {
                                0f
                            },
                        reduceVisualEffects = reduceVisualEffects,
                    )
                }
            }
        }

        if (animatedCoverUrl != null) {
            AnimatedCoverVideo(
                url = animatedCoverUrl,
                headers = animatedCoverHeaders,
                playbackResource = animatedCoverPlaybackResource,
                clips = animatedCoverClips,
                useActualDurationForClips = useActualDurationForAnimatedCoverClips,
                onError = { onAnimatedCoverError(animatedCoverUrl) },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(mirrorSeam)
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = animatedCoverFadeMask,
                                blendMode = BlendMode.DstIn,
                            )
                        },
            )
        }

        Box(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(statusBarFadeHeight)
                    .background(
                        Brush.verticalGradient(
                            colorStops =
                                arrayOf(
                                    0.0f to Color.Black.copy(alpha = 0.52f),
                                    0.45f to Color.Black.copy(alpha = 0.20f),
                                    1.0f to Color.Transparent,
                                ),
                        ),
                    ),
        )
    }
}

@Composable
private fun LandscapeFullscreenThumbnailBackground(
    thumbnailUrl: String,
    playerBackground: PlayerBackgroundStyle,
    backgroundColor: Color,
    gradientColorStops: Array<Pair<Float, Color>>,
    alpha: Float,
    reduceVisualEffects: Boolean,
) {
    val statusBarFadeHeight = WindowInsets.systemBars.asPaddingValues().calculateTopPadding() + 56.dp

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .alpha(alpha)
                .background(backgroundColor),
    ) {
        if (playerBackground == PlayerBackgroundStyle.GRADIENT && gradientColorStops.isNotEmpty()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.horizontalGradient(colorStops = gradientColorStops)),
            )
        } else if (playerBackground == PlayerBackgroundStyle.LIQUID) {
            LiquidBackground(
                artworkUrl = thumbnailUrl,
                modifier = Modifier.fillMaxSize(),
                reduceVisualEffects = reduceVisualEffects,
            )
        }

        Crossfade(
            targetState = thumbnailUrl,
            animationSpec = tween(200),
            label = "artworkCrossfade",
        ) { currentUrl ->
            val artworkBitmap = rememberFullscreenArtworkBitmap(currentUrl, reduceVisualEffects)
            if (artworkBitmap != null) {
                if (playerBackground == PlayerBackgroundStyle.BLURRED_ARTWORK) {
                    FullscreenBlurredBackdropCanvas(
                        artwork = artworkBitmap,
                        scrimAlpha = BLURRED_ARTWORK_FULL_SCRIM_ALPHA,
                        reduceVisualEffects = reduceVisualEffects,
                    )
                } else if (playerBackground == PlayerBackgroundStyle.LIQUID) {
                    FullscreenBlurredBackdropCanvas(
                        artwork = artworkBitmap,
                        scrimAlpha = BLURRED_ARTWORK_SCRIM_ALPHA,
                        reduceVisualEffects = reduceVisualEffects,
                    )
                } else {
                    FullscreenArtworkBackdropCanvas(
                        artwork = artworkBitmap,
                        scrimAlpha = LANDSCAPE_FULLSCREEN_ARTWORK_BACKDROP_SCRIM_ALPHA,
                    )
                }
            }
        }

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colorStops =
                                arrayOf(
                                    0.0f to Color.Black.copy(alpha = 0.28f),
                                    0.42f to Color.Black.copy(alpha = 0.16f),
                                    0.50f to Color.Black.copy(alpha = 0.42f),
                                    0.56f to Color.Black.copy(alpha = 0.18f),
                                    1.0f to Color.Black.copy(alpha = 0.24f),
                                ),
                        ),
                    ),
        )

        Box(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(statusBarFadeHeight)
                    .background(
                        Brush.verticalGradient(
                            colorStops =
                                arrayOf(
                                    0.0f to Color.Black.copy(alpha = 0.52f),
                                    0.45f to Color.Black.copy(alpha = 0.20f),
                                    1.0f to Color.Transparent,
                                ),
                        ),
                    ),
        )
    }
}

@Composable
private fun FullscreenArtworkBackdropCanvas(
    artwork: ImageBitmap,
    scrimAlpha: Float,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val fullWidthPx = with(density) { maxWidth.toPx() }
        val fullHeightPx = with(density) { maxHeight.toPx() }
        val artworkTransform =
            remember(artwork, fullWidthPx, fullHeightPx) {
                calculateFullscreenCropTransform(
                    imageWidth = artwork.width.toFloat(),
                    imageHeight = artwork.height.toFloat(),
                    dstWidth = fullWidthPx,
                    dstHeight = fullHeightPx,
                )
            }

        Canvas(
            modifier =
                Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        drawContent()
                        drawRect(Color.Black.copy(alpha = scrimAlpha))
                    },
        ) {
            drawFullscreenCrop(artwork, artworkTransform)
        }
    }
}

@Composable
private fun rememberFullscreenArtworkBitmap(
    thumbnailUrl: String,
    reduceVisualEffects: Boolean,
): ImageBitmap? {
    val context = LocalContext.current
    var artwork by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(thumbnailUrl, reduceVisualEffects) {
        val targetSize = if (reduceVisualEffects) 480 else 720
        val loaded =
            withContext(Dispatchers.IO) {
                val request =
                    ImageRequest
                        .Builder(context)
                        .data(thumbnailUrl)
                        .size(targetSize, targetSize)
                        .build()
                val result = runCatching { context.imageLoader.execute(request) }.getOrNull()
                (result as? SuccessResult)?.image?.toBitmap()?.asImageBitmap()
            }
        if (loaded != null) {
            artwork = loaded
        }
    }

    return artwork
}

private data class FullscreenCropTransform(
    val offsetX: Float,
    val offsetY: Float,
    val width: Float,
    val height: Float,
)

private fun calculateFullscreenFillHeightTransform(
    imageWidth: Float,
    imageHeight: Float,
    dstWidth: Float,
    zoneHeight: Float,
): FullscreenCropTransform {
    val scale = zoneHeight / imageHeight
    val width = imageWidth * scale
    return FullscreenCropTransform(
        offsetX = (dstWidth - width) / 2f,
        offsetY = 0f,
        width = width,
        height = zoneHeight,
    )
}

private fun calculateFullscreenCropTransform(
    imageWidth: Float,
    imageHeight: Float,
    dstWidth: Float,
    dstHeight: Float,
): FullscreenCropTransform {
    val scale = max(dstWidth / imageWidth, dstHeight / imageHeight)
    val width = imageWidth * scale
    val height = imageHeight * scale
    return FullscreenCropTransform(
        offsetX = (dstWidth - width) / 2f,
        offsetY = (dstHeight - height) / 2f,
        width = width,
        height = height,
    )
}

private fun DrawScope.drawFullscreenCrop(
    artwork: ImageBitmap,
    transform: FullscreenCropTransform,
) {
    drawImage(
        image = artwork,
        dstOffset = IntOffset(transform.offsetX.roundToInt(), transform.offsetY.roundToInt()),
        dstSize = IntSize(transform.width.roundToInt(), transform.height.roundToInt()),
    )
}

@Composable
private fun FullscreenBlurredBackdropCanvas(
    artwork: ImageBitmap,
    blurRadius: Dp = FullscreenBackdropBlurRadius,
    scrimAlpha: Float = 0f,
    reduceVisualEffects: Boolean,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val fullWidthPx = with(density) { maxWidth.toPx() }
        val fullHeightPx = with(density) { maxHeight.toPx() }
        val artworkTransform =
            remember(artwork, fullWidthPx, fullHeightPx) {
                calculateFullscreenCropTransform(
                    imageWidth = artwork.width.toFloat(),
                    imageHeight = artwork.height.toFloat(),
                    dstWidth = fullWidthPx,
                    dstHeight = fullHeightPx,
                )
            }
        val effectiveBlurRadius = if (reduceVisualEffects) FullscreenReducedBlurRadius else blurRadius
        val blurRadiusPx = with(density) { effectiveBlurRadius.toPx() }
        val nativeBlur = supportsNativeBlur(reduceVisualEffects, allowReducedQuality = true)

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .nativeBlurCompat(blurRadiusPx, enabled = nativeBlur)
                    .drawWithContent {
                        drawContent()
                        val effectiveScrimAlpha = if (nativeBlur) scrimAlpha else max(scrimAlpha, 0.34f)
                        if (effectiveScrimAlpha > 0f) drawRect(Color.Black.copy(alpha = effectiveScrimAlpha))
                    },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawFullscreenCrop(artwork, artworkTransform)
            }
        }
    }
}

@Composable
private fun FullscreenMirroredBlurCanvas(
    artwork: ImageBitmap,
    mirrorSeamFraction: Float,
    mirrorRevealMask: Brush,
    blurRadius: Dp = FullscreenBottomBlurRadius,
    scrimAlpha: Float = 0f,
    reduceVisualEffects: Boolean,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val fullWidthPx = with(density) { maxWidth.toPx() }
        val fullHeightPx = with(density) { maxHeight.toPx() }
        val seamPx = fullHeightPx * mirrorSeamFraction
        val artworkTransform =
            remember(artwork, fullWidthPx, seamPx) {
                calculateFullscreenFillHeightTransform(
                    imageWidth = artwork.width.toFloat(),
                    imageHeight = artwork.height.toFloat(),
                    dstWidth = fullWidthPx,
                    zoneHeight = seamPx,
                )
            }
        val effectiveBlurRadius = if (reduceVisualEffects) FullscreenReducedBlurRadius else blurRadius
        val blurRadiusPx = with(density) { effectiveBlurRadius.toPx() }
        val nativeBlur = supportsNativeBlur(reduceVisualEffects, allowReducedQuality = true)

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .then(
                        if (nativeBlur) {
                            Modifier.nativeBlurCompat(blurRadiusPx, offscreen = true)
                        } else {
                            Modifier.offscreenCompat()
                        },
                    ).drawWithContent {
                        drawContent()
                        val effectiveScrimAlpha = if (nativeBlur) scrimAlpha else max(scrimAlpha, 0.24f)
                        if (effectiveScrimAlpha > 0f) drawRect(Color.Black.copy(alpha = effectiveScrimAlpha))
                        drawRect(
                            brush = mirrorRevealMask,
                            blendMode = BlendMode.DstIn,
                        )
                    },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                clipRect(
                    left = 0f,
                    top = seamPx,
                    right = size.width,
                    bottom = size.height,
                ) {
                    withTransform({
                        scale(scaleX = 1f, scaleY = -1f, pivot = Offset(size.width / 2f, seamPx))
                    }) {
                        drawFullscreenCrop(artwork, artworkTransform)
                    }
                }
            }
        }
    }
}

@Composable
private fun FullscreenSharpArtworkCanvas(
    artwork: ImageBitmap,
    mirrorSeamFraction: Float,
    alphaMask: Brush,
) {
    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = alphaMask,
                        blendMode = BlendMode.DstIn,
                    )
                },
    ) {
        val density = LocalDensity.current
        val fullWidthPx = with(density) { maxWidth.toPx() }
        val fullHeightPx = with(density) { maxHeight.toPx() }
        val zoneHeightPx = fullHeightPx * mirrorSeamFraction
        val artworkTransform =
            remember(artwork, fullWidthPx, zoneHeightPx) {
                calculateFullscreenCropTransform(
                    imageWidth = artwork.width.toFloat(),
                    imageHeight = artwork.height.toFloat(),
                    dstWidth = fullWidthPx,
                    dstHeight = zoneHeightPx,
                )
            }

        Canvas(modifier = Modifier.fillMaxSize()) {
            drawFullscreenCrop(artwork, artworkTransform)
        }
    }
}

private const val FULLSCREEN_TITLE_TRANSITION_OFFSET_FRACTION = 0.08f
private const val FULLSCREEN_MIN_FADE_SPAN_FRACTION = 0.18f
private val LandscapePlayerHorizontalPadding = 28.dp
private val LandscapePlayerVerticalPadding = 20.dp
private val LandscapePlayerPaneGap = 56.dp
private val LandscapePlayerArtworkSize = 392.dp
private val LandscapePlayerArtworkCornerRadius = 28.dp
private const val LANDSCAPE_FULLSCREEN_ARTWORK_BACKDROP_SCRIM_ALPHA = 0.48f
private const val PLAYER_BACKGROUND_BLUR_RADIUS_PX = 100f
private const val PLAYER_BACKGROUND_REDUCED_BLUR_RADIUS_PX = 36f
private const val LYRICS_BACKGROUND_BLUR_RADIUS_PX = 180f
private const val LYRICS_BACKGROUND_REDUCED_BLUR_RADIUS_PX = 56f
private val FullscreenBackdropBlurRadius = 48.dp
private val FullscreenBottomBlurRadius = 96.dp
private val FullscreenReducedBlurRadius = 32.dp
private const val BLURRED_ARTWORK_SCRIM_ALPHA = 0.12f
private const val BLURRED_ARTWORK_FULL_SCRIM_ALPHA = 0.30f
private const val LEGACY_BLUR_FALLBACK_SCRIM_ALPHA = 0.56f

@Composable
private fun rememberAnimatedGradientStops(
    gradientColorStops: Array<Pair<Float, Color>>,
    animate: Boolean,
): Array<Pair<Float, Color>> {
    if (!animate) return gradientColorStops
    if (gradientColorStops.size < 2) return gradientColorStops

    val colors = remember(gradientColorStops) { gradientColorStops.map { it.second } }
    var gradientPhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(colors) {
        var lastUpdateTime = SystemClock.uptimeMillis()
        while (true) {
            delay(50.milliseconds)
            val updateTime = SystemClock.uptimeMillis()
            val elapsedMillis = (updateTime - lastUpdateTime).coerceIn(0L, 100L)
            gradientPhase = (gradientPhase + elapsedMillis * 0.00025f) % colors.size
            lastUpdateTime = updateTime
        }
    }

    val baseIndex = gradientPhase.toInt()
    val fraction = gradientPhase - baseIndex

    fun colorAt(offset: Int): Color {
        val start = colors[(baseIndex + offset) % colors.size]
        val stop = colors[(baseIndex + offset + 1) % colors.size]
        return lerpColor(start, stop, fraction)
    }

    return arrayOf(
        0.0f to colorAt(0),
        0.5f to colorAt(1),
        1.0f to colorAt(2),
    )
}

private const val ALBUM_ART_SHARED_KEY = "player_album_art"

private fun Shape.asStaticShape(): Shape =
    object : Shape {
        override fun createOutline(
            size: Size,
            layoutDirection: LayoutDirection,
            density: Density,
        ): Outline = this@asStaticShape.createOutline(size, layoutDirection, density)
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun staticConnectedLeadingButtonShapes(): ToggleButtonShapes {
    val shape = ButtonGroupDefaults.connectedLeadingButtonShape.asStaticShape()
    val pressShape = ButtonGroupDefaults.connectedLeadingButtonPressShape.asStaticShape()
    return ButtonGroupDefaults.connectedLeadingButtonShapes(
        shape = shape,
        pressedShape = pressShape,
        checkedShape = shape,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun staticConnectedTrailingButtonShapes(): ToggleButtonShapes {
    val shape = ButtonGroupDefaults.connectedTrailingButtonShape.asStaticShape()
    val pressShape = ButtonGroupDefaults.connectedTrailingButtonPressShape.asStaticShape()
    return ButtonGroupDefaults.connectedTrailingButtonShapes(
        shape = shape,
        pressedShape = pressShape,
        checkedShape = shape,
    )
}
