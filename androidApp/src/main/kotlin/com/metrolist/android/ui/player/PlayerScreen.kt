/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.player

import android.content.res.Configuration
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.metrolist.android.LocalIsTv
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.SleepTimerState
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.component.BottomSheetState
import com.metrolist.android.ui.component.SleepTimerDialog
import com.metrolist.android.ui.menu.LyricsMenu
import com.metrolist.android.ui.menu.PlayerMenu
import com.metrolist.android.ui.menu.SongDetailsSheet
import com.metrolist.android.ui.theme.PlayerColorExtractor
import com.metrolist.android.ui.utils.nativeBlurCompat
import com.metrolist.android.ui.utils.offscreenCompat
import com.metrolist.android.ui.utils.supportsNativeBlur
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.rememberHapticManager
import com.metrolist.android.utils.shouldReduceVisualEffects
import com.metrolist.android.viewmodels.PlayerViewModel
import com.metrolist.shared.constants.QueuePeekHeight
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.PlayerThumbnailStyle
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.ui.components.LiquidBackground
import com.metrolist.shared.ui.components.PlayerConnectedButtonGroup
import com.metrolist.shared.ui.components.PlayerLikeShareButtons
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.VintagePlayerControls
import com.metrolist.shared.ui.components.VintagePlayerControlsText
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.LyricsView
import com.metrolist.shared.ui.components.lyrics.rememberSmoothLyricsPosition
import com.metrolist.shared.ui.components.lyrics.words.LyricsAnimationStyle
import com.metrolist.shared.ui.components.lyrics.words.WordLevelLyrics
import com.metrolist.shared.ui.components.sliders.PlayerSliderTrack
import com.metrolist.shared.ui.components.sliders.SquigglySlider
import com.metrolist.shared.ui.components.sliders.WavySlider
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
    val isQueueLoading = uiState.isQueueLoading
    val isLiked = uiState.isLiked
    val gradientUiColors = uiState.gradientColors
    val currentPosition by viewModel.currentPosition.collectAsState()
    val smoothPosition = rememberSmoothLyricsPosition(currentPosition, isPlaying, currentSong?.id)

    val playerConnection = LocalPlayerConnection.current
    val volume by playerConnection?.volume?.collectAsState() ?: remember { mutableFloatStateOf(1f) }
    val sleepTimerState by playerConnection?.sleepTimerState?.collectAsState()
        ?: remember { mutableStateOf(SleepTimerState()) }
    val listenTogetherManager = LocalListenTogetherManager.current
    val listenTogetherRole by listenTogetherManager?.role?.collectAsState()
        ?: remember { mutableStateOf(ListenTogetherRoomRole.NONE) }
    val isListenTogetherRoomActive by listenTogetherManager?.isInRoom?.collectAsState() ?: remember { mutableStateOf(false) }
    val isListenTogetherGuest = isListenTogetherRoomActive && listenTogetherRole == ListenTogetherRoomRole.GUEST
    val hostView = LocalView.current
    val shouldKeepScreenOn = Settings.shared.keepScreenOn && isPlaying && bottomSheetState.isExpanded

    DisposableEffect(hostView, shouldKeepScreenOn) {
        hostView.keepScreenOn = shouldKeepScreenOn
        onDispose { hostView.keepScreenOn = false }
    }

    var showPlayerMenu by remember { mutableStateOf(false) }
    var showSongDetails by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showLyricsMenu by remember { mutableStateOf(false) }
    val hapticManager = rememberHapticManager()
    val isPlayerBackHandlerEnabled = bottomSheetState.progress > 0.2f && !bottomSheetState.isDismissed

    if (isPlayerBackHandlerEnabled) {
        BackHandler {
            onClose()
        }
    }

    val isSystemInDarkTheme = isSystemInDarkTheme()
    val context = LocalContext.current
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
    val playerThumbnailStyle = Settings.shared.playerThumbnailStyle
    val playerType = Settings.shared.playerType
    val usesFullscreenThumbnail = playerThumbnailStyle == PlayerThumbnailStyle.FULLSCREEN
    val requestedPlayerBackground =
        if (isImmersive) {
            PlayerBackgroundStyle.BLURRED_ARTWORK
        } else {
            val selected = Settings.shared.playerBackgroundStyle
            if (usesFullscreenThumbnail && selected == PlayerBackgroundStyle.ANIMATED_GRADIENT) {
                PlayerBackgroundStyle.GRADIENT
            } else {
                selected
            }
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
    val playButtonShape =
        if (useRoundedRectPlayButton) {
            RoundedCornerShape(4.dp)
        } else {
            RoundedCornerShape(0.dp)
        }

    val textBackgroundColor by animateColorAsState(
        targetValue =
            when (playerBackground) {
                PlayerBackgroundStyle.BLURRED_ARTWORK,
                PlayerBackgroundStyle.GRADIENT,
                PlayerBackgroundStyle.ANIMATED_GRADIENT,
                PlayerBackgroundStyle.LIQUID,
                -> Color.White

                PlayerBackgroundStyle.SOLID -> MaterialTheme.colorScheme.onSurface
            },
        label = "TextBackgroundColor",
    )

    // side button colors are defined below based on `playerBackground`

    var lastFetchedSongId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentSong?.id, uiState.isLyricsVisible, Settings.shared.showLyricsOnPlayer) {
        if ((uiState.isLyricsVisible || Settings.shared.showLyricsOnPlayer) && currentSong != null) {
            if (lastFetchedSongId != currentSong.id) {
                lastFetchedSongId = currentSong.id
                viewModel.loadLyrics(
                    songId = currentSong.id,
                    title = currentSong.title,
                    artist = currentSong.artists.firstOrNull()?.name ?: "Unknown",
                    duration = currentSong.duration,
                    album = currentSong.album,
                    providerOrder = Settings.shared.lyricsProviderOrder,
                    enabledProviders = Settings.shared.lyricsEnabledProviders,
                )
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

    val (textButtonColor, iconButtonColor) =
        when (playerBackground) {
            PlayerBackgroundStyle.BLURRED_ARTWORK,
            PlayerBackgroundStyle.GRADIENT,
            PlayerBackgroundStyle.ANIMATED_GRADIENT,
            PlayerBackgroundStyle.LIQUID,
            -> {
                Pair(
                    Color.White,
                    Color.Black,
                )
            }

            PlayerBackgroundStyle.SOLID -> {
                Pair(MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.surface)
            }
        }

    val (sideButtonContainerColor, sideButtonContentColor) =
        when (playerBackground) {
            PlayerBackgroundStyle.BLURRED_ARTWORK, PlayerBackgroundStyle.LIQUID -> {
                Pair(
                    MaterialTheme.colorScheme.secondaryContainer,
                    MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }

            PlayerBackgroundStyle.GRADIENT, PlayerBackgroundStyle.ANIMATED_GRADIENT, PlayerBackgroundStyle.SOLID -> {
                Pair(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
            }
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

    // Keep an animated alpha for gradient/overlays, but use an immediate progress value
    // for the blurred artwork so it appears immediately when opening the player.
    val backgroundAlphaAnimated by animateFloatAsState(
        targetValue = bottomSheetState.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 800),
        label = "backgroundAlphaAnimated",
    )
    val backgroundAlphaImmediate = bottomSheetState.progress.coerceIn(0f, 1f)
    val lyricsBackgroundAlpha by animateFloatAsState(
        targetValue = if (uiState.isLyricsVisible) 1f else 0f,
        animationSpec = tween(durationMillis = if (uiState.isLyricsVisible) 400 else 300),
        label = "lyricsBackgroundAlpha",
    )

    val albumArtCornerRadius by animateDpAsState(
        targetValue = if (uiState.isLyricsVisible) 8.dp else 28.dp,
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
        val navigationBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LaunchedEffect(useLandscapeLayout, uiState.isLyricsExpanded) {
            if (useLandscapeLayout && uiState.isLyricsExpanded) {
                viewModel.setLyricsExpanded(false)
            }
        }

        var showQueue by rememberSaveable { mutableStateOf(false) }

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
                            (songTitleTopPx - playerRootHeightPx * FullscreenTitleTransitionOffsetFraction) /
                                playerRootHeightPx
                        ).coerceIn(0f, 0.85f)
                    val end =
                        (artistBottomPx / playerRootHeightPx)
                            .coerceAtLeast(start + FullscreenMinFadeSpanFraction)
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

            if (usesFullscreenThumbnail && currentSong?.displayThumbnail != null) {
                FullscreenThumbnailBackground(
                    thumbnailUrl = currentSong.displayThumbnail!!,
                    playerBackground = playerBackground,
                    backgroundColor = backgroundColor,
                    gradientColorStops = gradientColorStops,
                    alpha = backgroundAlphaImmediate * (1f - lyricsBackgroundAlpha),
                    transitionBounds = fullscreenTransitionBounds,
                    reduceVisualEffects = reduceVisualEffects,
                    isLandscape = useLandscapeLayout,
                    animatedCoverUrl = currentSong.displayAnimatedCover,
                )
            } else if (isImmersive && currentSong?.displayThumbnail != null) {
                val nativeBlur = supportsNativeBlur(reduceVisualEffects, allowReducedQuality = true)
                val blurRadiusPx =
                    if (reduceVisualEffects) PlayerBackgroundReducedBlurRadiusPx else PlayerBackgroundBlurRadiusPx
                AsyncImage(
                    url = currentSong.displayThumbnail,
                    contentDescription = null,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .alpha(backgroundAlphaImmediate),
                    contentScale = ContentScale.Crop,
                )
                if (nativeBlur) {
                    AsyncImage(
                        url = currentSong.displayThumbnail,
                        contentDescription = null,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .alpha(backgroundAlphaImmediate)
                                .nativeBlurCompat(blurRadiusPx, offscreen = true, enabled = nativeBlur)
                                .drawWithContent {
                                    drawContent()
                                    drawRect(Color.Black.copy(alpha = BlurredArtworkScrimAlpha))
                                    if (!uiState.isLyricsVisible) {
                                        drawRect(
                                            brush =
                                                Brush.verticalGradient(
                                                    colors = listOf(Color.Transparent, Color.Black),
                                                    startY = size.height * 0.4f,
                                                    endY = size.height * 0.7f,
                                                ),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
                                },
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .alpha(backgroundAlphaImmediate)
                                .background(
                                    Brush.verticalGradient(
                                        colors =
                                            listOf(
                                                Color.Black.copy(alpha = BlurredArtworkScrimAlpha),
                                                Color.Black.copy(alpha = if (uiState.isLyricsVisible) 0.22f else 0.48f),
                                            ),
                                    ),
                                ),
                    )
                }
            } else if (playerBackground == PlayerBackgroundStyle.BLURRED_ARTWORK && currentSong?.displayThumbnail != null) {
                val nativeBlur = supportsNativeBlur(reduceVisualEffects, allowReducedQuality = true)
                val blurRadiusPx =
                    if (reduceVisualEffects) PlayerBackgroundReducedBlurRadiusPx else PlayerBackgroundBlurRadiusPx
                AsyncImage(
                    url = currentSong.displayThumbnail,
                    contentDescription = null,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .alpha(backgroundAlphaImmediate * if (nativeBlur) 0.6f else 0.22f)
                            .nativeBlurCompat(blurRadiusPx, enabled = nativeBlur),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .alpha(backgroundAlphaImmediate)
                            .background(
                                Color.Black.copy(
                                    alpha = if (nativeBlur) BlurredArtworkFullScrimAlpha else LegacyBlurFallbackScrimAlpha,
                                ),
                            ),
                )
            } else if (playerBackground == PlayerBackgroundStyle.LIQUID && currentSong?.displayThumbnail != null) {
                LiquidBackground(
                    artworkUrl = currentSong.displayThumbnail,
                    modifier = Modifier.fillMaxSize().alpha(backgroundAlphaImmediate),
                    reduceVisualEffects = reduceVisualEffects,
                    isLyricsVisible = uiState.isLyricsVisible,
                )
            }

            if (
                !usesFullscreenThumbnail &&
                gradientColorStops.isNotEmpty() &&
                (playerBackground == PlayerBackgroundStyle.GRADIENT || playerBackground == PlayerBackgroundStyle.ANIMATED_GRADIENT)
            ) {
                val stops =
                    rememberAnimatedGradientStops(
                        gradientColorStops = gradientColorStops,
                        animate = playerBackground == PlayerBackgroundStyle.ANIMATED_GRADIENT,
                    )
                Box(
                    Modifier
                        .fillMaxSize()
                        .alpha(backgroundAlphaAnimated)
                        .background(Brush.verticalGradient(colorStops = stops))
                        .background(Color.Black.copy(alpha = 0.2f)),
                )
            }

            LyricsPlayerBackground(
                playerBackground = playerBackground,
                thumbnailUrl = currentSong?.displayThumbnail,
                backgroundColor = backgroundColor,
                gradientColorStops = gradientColorStops,
                alpha = backgroundAlphaImmediate * lyricsBackgroundAlpha,
                reduceVisualEffects = reduceVisualEffects,
            )

            // Main player content
            SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                val sharedTransitionScope = this
                if (useLandscapeLayout) {
                    if (useTabletLayout) {
                        TabletPlayerContent(
                            viewModel = viewModel,
                            currentSong = currentSong,
                            isPlaying = isPlaying,
                            duration = duration,
                            isLiked = isLiked,
                            uiState = uiState,
                            playerBackground = playerBackground,
                            usesFullscreenThumbnail = usesFullscreenThumbnail,
                            textBackgroundColor = textBackgroundColor,
                            sideButtonContainerColor = sideButtonContainerColor,
                            sideButtonContentColor = sideButtonContentColor,
                            reduceVisualEffects = reduceVisualEffects,
                            sleepTimerState = sleepTimerState,
                            isShuffleOn = isShuffleOn,
                            repeatMode = repeatMode,
                            onNavigateToArtist = onNavigateToArtist,
                            onShowLyricsMenu = { showLyricsMenu = true },
                            onShowSleepTimerChange = { show -> showSleepTimerDialog = show },
                            onToggleShuffle = viewModel::toggleShuffle,
                            onToggleRepeat = viewModel::toggleRepeat,
                            onOpenQueue = { showQueue = true },
                            onShowPlayerMenu = { showPlayerMenu = true },
                            onIsLyricsVisibleChange = { visible -> viewModel.setLyricsVisible(visible) },
                            onShareSong = viewModel::shareSong,
                            onToggleLike = viewModel::toggleLike,
                            isListenTogetherGuest = isListenTogetherGuest,
                            artworkSwipeEnabled = artworkSwipeEnabled,
                            artworkSwipeSensitivity = Settings.shared.swipeSensitivity,
                            playerType = playerType,
                            playPauseFocusRequester = playPauseFocusRequester,
                        )
                    } else {
                        LandscapePlayerContent(
                            viewModel = viewModel,
                            currentSong = currentSong,
                            isPlaying = isPlaying,
                            duration = duration,
                            isLiked = isLiked,
                            uiState = uiState,
                            playerBackground = playerBackground,
                            usesFullscreenThumbnail = usesFullscreenThumbnail,
                            textBackgroundColor = textBackgroundColor,
                            sideButtonContainerColor = sideButtonContainerColor,
                            sideButtonContentColor = sideButtonContentColor,
                            reduceVisualEffects = reduceVisualEffects,
                            sleepTimerState = sleepTimerState,
                            isShuffleOn = isShuffleOn,
                            repeatMode = repeatMode,
                            onNavigateToArtist = onNavigateToArtist,
                            onShowLyricsMenu = { showLyricsMenu = true },
                            onShowSleepTimerChange = { show -> showSleepTimerDialog = show },
                            onToggleShuffle = viewModel::toggleShuffle,
                            onToggleRepeat = viewModel::toggleRepeat,
                            onOpenQueue = { showQueue = true },
                            onShowPlayerMenu = { showPlayerMenu = true },
                            onIsLyricsVisibleChange = { visible -> viewModel.setLyricsVisible(visible) },
                            onShareSong = viewModel::shareSong,
                            onToggleLike = viewModel::toggleLike,
                            isListenTogetherGuest = isListenTogetherGuest,
                            artworkSwipeEnabled = artworkSwipeEnabled,
                            artworkSwipeSensitivity = Settings.shared.swipeSensitivity,
                            playerType = playerType,
                            playPauseFocusRequester = playPauseFocusRequester,
                        )
                    }
                } else {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.systemBars)
                                .padding(horizontal = 24.dp)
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
                                    agents = uiState.lyricsAgents,
                                    provider = uiState.lyricsProvider,
                                    timingOffsetMs = uiState.lyricsOffsetMs,
                                    onSeek = viewModel::seekToPosition,
                                    isLoading = uiState.isLyricsLoading,
                                    textColor = textBackgroundColor,
                                )
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    if (!usesFullscreenThumbnail) {
                                        // Now Playing header
                                        Box(
                                            modifier = Modifier.fillMaxWidth(),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = stringResource(R.string.now_playing),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = textBackgroundColor.copy(alpha = 0.8f),
                                                )
                                                val subtitleText =
                                                    currentSong?.album
                                                        ?: uiState.queueTitle
                                                        ?: currentSong?.artists?.joinToString(", ") { it.name }
                                                if (subtitleText != null) {
                                                    Text(
                                                        text = subtitleText,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Medium,
                                                        color = textBackgroundColor.copy(alpha = 0.6f),
                                                        maxLines = 1,
                                                        modifier = Modifier.basicMarquee(),
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(16.dp))
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier =
                                                Modifier.artworkSwipe(
                                                    enabled = artworkSwipeEnabled,
                                                    sensitivity = Settings.shared.swipeSensitivity,
                                                    onPrevious = viewModel::previous,
                                                    onNext = viewModel::next,
                                                ),
                                        ) {
                                            if (!isImmersive && !usesFullscreenThumbnail && currentSong?.displayThumbnail != null) {
                                                with(sharedTransitionScope) {
                                                    AsyncImage(
                                                        url = currentSong.displayThumbnail,
                                                        contentDescription = stringResource(R.string.album_art),
                                                        modifier =
                                                            Modifier
                                                                .sharedElement(
                                                                    sharedContentState =
                                                                        rememberSharedContentState(
                                                                            AlbumArtSharedKey,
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
                                                    AnimatedCoverBackground(
                                                        coverUrl = currentSong.displayAnimatedCover,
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

                                        ActiveLyricsLine(
                                            lyrics = uiState.lyrics,
                                            currentLineIndex = uiState.currentLyricLine,
                                            currentPosition = smoothPosition,
                                            timingOffsetMs = uiState.lyricsOffsetMs,
                                            isPlaying = isPlaying,
                                            textColor = textBackgroundColor,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Always show album art next to title if lyrics are visible
                                AnimatedVisibility(
                                    visible = !isImmersive && uiState.isLyricsVisible && currentSong?.displayThumbnail != null,
                                    enter = expandHorizontally(),
                                    exit = shrinkHorizontally(),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (usesFullscreenThumbnail) {
                                            AsyncImage(
                                                url = currentSong?.displayThumbnail,
                                                contentDescription = stringResource(R.string.small_album_art),
                                                modifier =
                                                    Modifier
                                                        .size(48.dp)
                                                        .clip(albumArtShape),
                                                contentScale = ContentScale.Crop,
                                            )
                                        } else {
                                            with(sharedTransitionScope) {
                                                AsyncImage(
                                                    url = currentSong?.displayThumbnail,
                                                    contentDescription = stringResource(R.string.small_album_art),
                                                    modifier =
                                                        Modifier
                                                            .sharedElement(
                                                                sharedContentState =
                                                                    rememberSharedContentState(
                                                                        AlbumArtSharedKey,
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
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = textBackgroundColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier =
                                                Modifier
                                                    .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                                    .then(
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
                                        style = MaterialTheme.typography.titleMedium,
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

                        Spacer(modifier = Modifier.height(24.dp))

                        PlayerProgressSlider(
                            viewModel = viewModel,
                            duration = duration,
                            isPlaying = isPlaying,
                            playerBackground = playerBackground,
                            textBackgroundColor = textBackgroundColor,
                            reduceVisualEffects = reduceVisualEffects,
                            canSeek = !isListenTogetherGuest,
                        )

                        AnimatedVisibility(
                            visible = controlsVisible,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Column {
                                if (!isListenTogetherGuest) {
                                    Spacer(modifier = Modifier.height(24.dp))

                                    if (playerType == PlayerType.VINTAGE) {
                                        VintagePlayerControls(
                                            text = vintagePlayerControlsText(),
                                            isPlaying = isPlaying,
                                            isShuffled = isShuffleOn,
                                            onShuffleClick = {
                                                Timber.tag("Haptics").d("Trigger PlayerScreen shuffle click")
                                                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                viewModel.toggleShuffle()
                                            },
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
                                            repeatMode =
                                                when (repeatMode) {
                                                    1 -> RepeatMode.ONE
                                                    2 -> RepeatMode.ALL
                                                    else -> RepeatMode.OFF
                                                },
                                            onRepeatClick = {
                                                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                viewModel.toggleRepeat()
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

                                    Spacer(modifier = Modifier.height(32.dp))
                                }
                            }
                        }

                        // Spacer for queue sheet collapsed content
                        AnimatedVisibility(visible = !uiState.isLyricsExpanded) {
                            Spacer(modifier = Modifier.height(QueuePeekHeight))
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !uiState.isLyricsExpanded,
                enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { it }),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                if (!useLandscapeLayout) {
                    BottomControlButtons(
                        sleepTimerState = sleepTimerState,
                        onShowSleepTimerChange = { show -> showSleepTimerDialog = show },
                        isShuffleOn = isShuffleOn,
                        onToggleShuffle = viewModel::toggleShuffle,
                        repeatMode = repeatMode,
                        onToggleRepeat = viewModel::toggleRepeat,
                        navigationBarBottomPadding = navigationBarBottomPadding,
                        onOpenQueue = { showQueue = true },
                        onShowPlayerMenu = { showPlayerMenu = true },
                        isLyricsVisible = uiState.isLyricsVisible,
                        onIsLyricsVisibleChange = { visible -> viewModel.setLyricsVisible(visible) },
                        isListenTogetherGuest = isListenTogetherGuest,
                        playerType = playerType,
                    )
                }
            }

            if (showQueue) {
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
                val playbackSpeed by pc?.playbackSpeed?.collectAsState() ?: remember { mutableStateOf(1f) }
                PlayerMenu(
                    playerViewModel = viewModel,
                    volume = volume,
                    onVolumeChange = { pc?.setVolume(it) },
                    playbackSpeed = playbackSpeed,
                    onPlaybackSpeedChange = { pc?.setPlaybackSpeed(it) },
                    onDismiss = { showPlayerMenu = false },
                    onNavigateToAlbum = onNavigateToAlbum,
                    onNavigateToArtist = onNavigateToArtist,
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
                    artworkUrl = currentSong?.displayThumbnail,
                    isLiked = uiState.isLiked,
                    isPlaying = uiState.isPlaying,
                    volume = volume,
                    lyricsOffsetMs = uiState.lyricsOffsetMs,
                    manualAiTranslationEnabled =
                        uiState.manualAiTranslationEnabled || uiState.lyrics.any { !it.translatedText.isNullOrBlank() },
                    providerResults = uiState.lyricsProviderResults,
                    isProviderResultsLoading = uiState.isLyricsProviderResultsLoading,
                    providerResultsError = uiState.lyricsProviderResultsError,
                    onDismiss = { showLyricsMenu = false },
                    onManualAiTranslationChange = { enabled ->
                        currentSong?.let { song ->
                            viewModel.loadLyrics(
                                songId = song.id,
                                title = song.title,
                                artist = song.artists.firstOrNull()?.name ?: "Unknown",
                                duration = song.duration,
                                album = song.album,
                                providerOrder = Settings.shared.lyricsProviderOrder,
                                enabledProviders = Settings.shared.lyricsEnabledProviders,
                                forceAiTranslation = enabled,
                            )
                        }
                    },
                    onRefetchLyrics = { customTitle, customArtist ->
                        currentSong?.let { song ->
                            viewModel.loadLyrics(
                                songId = song.id,
                                title = customTitle?.takeIf { it.isNotBlank() } ?: song.title,
                                artist = customArtist?.takeIf { it.isNotBlank() } ?: (song.artists.firstOrNull()?.name ?: "Unknown"),
                                duration = song.duration,
                                album = song.album,
                                providerOrder = Settings.shared.lyricsProviderOrder,
                                enabledProviders = Settings.shared.lyricsEnabledProviders,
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
                                artist = customArtist?.takeIf { it.isNotBlank() } ?: (song.artists.firstOrNull()?.name ?: "Unknown"),
                                duration = song.duration,
                                album = song.album,
                                providerOrder = Settings.shared.lyricsProviderOrder,
                                enabledProviders = Settings.shared.lyricsEnabledProviders,
                            )
                        }
                    },
                    onSelectProviderResult = { result ->
                        currentSong?.let { song ->
                            viewModel.selectLyricsProviderResult(song.id, result)
                        }
                    },
                    onLyricsOffsetChange = { offsetMs ->
                        currentSong?.let { song -> viewModel.setLyricsOffset(song.id, offsetMs) }
                    },
                    onEditLyrics = { editedText ->
                        currentSong?.let { song ->
                            viewModel.saveCustomLyrics(song.id, editedText)
                        }
                        showLyricsMenu = false
                    },
                    onToggleLike = {
                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                        viewModel.toggleLike()
                    },
                    onTogglePlayPause = {
                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                        viewModel.togglePlayPause()
                    },
                    onVolumeChange = { newVolume -> playerConnection?.setVolume(newVolume) },
                    onNewAiTranslation = {
                        currentSong?.let { song ->
                            viewModel.loadLyrics(
                                songId = song.id,
                                title = song.title,
                                artist = song.artists.firstOrNull()?.name ?: "Unknown",
                                duration = song.duration,
                                album = song.album,
                                providerOrder = Settings.shared.lyricsProviderOrder,
                                enabledProviders = Settings.shared.lyricsEnabledProviders,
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
    currentSong: PlayerViewModel.SongUiModel?,
    isPlaying: Boolean,
    duration: Long,
    isLiked: Boolean,
    uiState: PlayerViewModel.PlayerUiState,
    playerBackground: PlayerBackgroundStyle,
    usesFullscreenThumbnail: Boolean,
    textBackgroundColor: Color,
    sideButtonContainerColor: Color,
    sideButtonContentColor: Color,
    reduceVisualEffects: Boolean,
    sleepTimerState: SleepTimerState,
    isShuffleOn: Boolean,
    repeatMode: Int,
    onNavigateToArtist: (String) -> Unit,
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
    playerType: PlayerType = Settings.shared.playerType,
    playPauseFocusRequester: FocusRequester? = null,
) {
    val hapticManager = rememberHapticManager()

    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val compactHeight = maxHeight < 520.dp
        val horizontalPadding = if (compactHeight) 16.dp else LandscapePlayerHorizontalPadding
        val verticalPadding = if (compactHeight) 8.dp else LandscapePlayerVerticalPadding
        val sectionGap = if (compactHeight) 12.dp else 28.dp
        val artworkSize = (minOf(maxWidth, maxHeight) * 0.45f).coerceIn(280.dp, 520.dp)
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
                            if (!usesFullscreenThumbnail && currentSong?.thumbnail != null) {
                                AsyncImage(
                                    url = currentSong.thumbnail,
                                    contentDescription = stringResource(R.string.album_art),
                                    modifier =
                                        Modifier
                                            .size(artworkSize)
                                            .clip(RoundedCornerShape(28.dp))
                                            .artworkSwipe(
                                                enabled = artworkSwipeEnabled,
                                                sensitivity = artworkSwipeSensitivity,
                                                onPrevious = viewModel::previous,
                                                onNext = viewModel::next,
                                            ),
                                    contentScale = ContentScale.Crop,
                                )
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
                                modifier = Modifier.fillMaxWidth().basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp),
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
                                    playerBackground = playerBackground,
                                    textBackgroundColor = textBackgroundColor,
                                    reduceVisualEffects = reduceVisualEffects,
                                    canSeek = !isListenTogetherGuest,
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
                                            isShuffled = isShuffleOn,
                                            onShuffleClick = {
                                                Timber.tag("Haptics").d("Trigger PlayerScreen shuffle click")
                                                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                onToggleShuffle()
                                            },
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
                                            repeatMode =
                                                when (repeatMode) {
                                                    1 -> RepeatMode.ONE
                                                    2 -> RepeatMode.ALL
                                                    else -> RepeatMode.OFF
                                                },
                                            onRepeatClick = {
                                                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                                onToggleRepeat()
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

                                BottomControlButtons(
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
                                    modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                                    isListenTogetherGuest = isListenTogetherGuest,
                                    playerType = playerType,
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
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(top = 72.dp, bottom = 24.dp, end = 32.dp, start = 8.dp),
                ) {
                    LyricsViewWithPosition(
                        viewModel = viewModel,
                        lyrics = uiState.lyrics,
                        agents = uiState.lyricsAgents,
                        provider = uiState.lyricsProvider,
                        timingOffsetMs = uiState.lyricsOffsetMs,
                        onSeek = viewModel::seekToPosition,
                        isLoading = uiState.isLyricsLoading,
                        textColor = textBackgroundColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun LandscapePlayerContent(
    viewModel: PlayerViewModel,
    currentSong: PlayerViewModel.SongUiModel?,
    isPlaying: Boolean,
    duration: Long,
    isLiked: Boolean,
    uiState: PlayerViewModel.PlayerUiState,
    playerBackground: PlayerBackgroundStyle,
    usesFullscreenThumbnail: Boolean,
    textBackgroundColor: Color,
    sideButtonContainerColor: Color,
    sideButtonContentColor: Color,
    reduceVisualEffects: Boolean,
    sleepTimerState: SleepTimerState,
    isShuffleOn: Boolean,
    repeatMode: Int,
    onNavigateToArtist: (String) -> Unit,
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
    playerType: PlayerType = Settings.shared.playerType,
    playPauseFocusRequester: FocusRequester? = null,
) {
    val hapticManager = rememberHapticManager()
    val controlsVisible = !uiState.isLyricsExpanded || !Settings.shared.lyricsHideStatusBarInFullscreen

    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val compactHeight = maxHeight < 520.dp
        val horizontalPadding = if (compactHeight) 16.dp else LandscapePlayerHorizontalPadding
        val verticalPadding = if (compactHeight) 8.dp else LandscapePlayerVerticalPadding
        val paneGap = if (compactHeight) 24.dp else LandscapePlayerPaneGap
        val sectionGap = if (compactHeight) 12.dp else 28.dp

        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding)
                    .focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(paneGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BoxWithConstraints(
                modifier =
                    Modifier
                        .weight(1.15f)
                        .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                val artworkSize = minOf(maxWidth, maxHeight)
                AnimatedContent(
                    targetState = uiState.isLyricsVisible,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "landscapeLyricsToggle",
                    modifier = Modifier.fillMaxSize(),
                ) { showLyrics ->
                    if (showLyrics) {
                        LyricsViewWithPosition(
                            viewModel = viewModel,
                            lyrics = uiState.lyrics,
                            agents = uiState.lyricsAgents,
                            provider = uiState.lyricsProvider,
                            timingOffsetMs = uiState.lyricsOffsetMs,
                            onSeek = viewModel::seekToPosition,
                            isLoading = uiState.isLyricsLoading,
                            textColor = textBackgroundColor,
                        )
                    } else if (!usesFullscreenThumbnail && currentSong?.thumbnail != null) {
                        AsyncImage(
                            url = currentSong.thumbnail,
                            contentDescription = stringResource(R.string.album_art),
                            modifier =
                                Modifier
                                    .requiredSize(artworkSize)
                                    .clip(RoundedCornerShape(28.dp))
                                    .artworkSwipe(
                                        enabled = artworkSwipeEnabled,
                                        sensitivity = artworkSwipeSensitivity,
                                        onPrevious = viewModel::previous,
                                        onNext = viewModel::next,
                                    ),
                            contentScale = ContentScale.Crop,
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
                            modifier = Modifier.basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp),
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
                    playerBackground = playerBackground,
                    textBackgroundColor = textBackgroundColor,
                    reduceVisualEffects = reduceVisualEffects,
                    canSeek = !isListenTogetherGuest,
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
                                    isShuffled = isShuffleOn,
                                    onShuffleClick = {
                                        Timber.tag("Haptics").d("Trigger PlayerScreen shuffle click")
                                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                        onToggleShuffle()
                                    },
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
                                    repeatMode =
                                        when (repeatMode) {
                                            1 -> RepeatMode.ONE
                                            2 -> RepeatMode.ALL
                                            else -> RepeatMode.OFF
                                        },
                                    onRepeatClick = {
                                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                                        onToggleRepeat()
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

                        BottomControlButtons(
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
                            modifier = Modifier.fillMaxWidth(),
                            isListenTogetherGuest = isListenTogetherGuest,
                            playerType = playerType,
                            controlHeight = if (compactHeight) 48.dp else QueuePeekHeight,
                        )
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
    val isFocused by interactionSource.collectIsFocusedAsState()

    FilledIconButton(
        onClick = onClick,
        shape = shape,
        interactionSource = interactionSource,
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
                        shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                        contentPadding = PaddingValues(0.dp),
                        colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                        interactionSource = expandInteractionSource,
                        modifier =
                            Modifier
                                .size(width = 48.dp, height = 40.dp)
                                .semantics { contentDescription = "Expand" },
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
                        text = { Text(if (isLyricsExpanded) "Collapse" else "Expand") },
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
                        shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                        contentPadding = PaddingValues(0.dp),
                        colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                        interactionSource = menuInteractionSource,
                        modifier =
                            Modifier
                                .size(width = 48.dp, height = 40.dp)
                                .semantics { contentDescription = "More lyrics options" },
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
                        text = { Text("Lyrics options") },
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
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun BottomControlButtons(
    sleepTimerState: SleepTimerState,
    onShowSleepTimerChange: (Boolean) -> Unit,
    isShuffleOn: Boolean,
    onToggleShuffle: () -> Unit,
    repeatMode: Int,
    onToggleRepeat: () -> Unit,
    navigationBarBottomPadding: Dp,
    onOpenQueue: () -> Unit,
    onShowPlayerMenu: () -> Unit,
    isLyricsVisible: Boolean,
    onIsLyricsVisibleChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    isListenTogetherGuest: Boolean = false,
    playerType: PlayerType = Settings.shared.playerType,
    controlHeight: Dp = QueuePeekHeight,
    touchTarget: Dp = 40.dp,
) {
    val hapticManager = rememberHapticManager()
    val playerConnection = LocalPlayerConnection.current
    val volume by playerConnection?.volume?.collectAsState() ?: remember { mutableFloatStateOf(1f) }
    var lastAudibleVolume by remember { mutableFloatStateOf(1f) }
    val btnSize = touchTarget
    val groupHeight = touchTarget
    val showShuffle = !isListenTogetherGuest && playerType != PlayerType.VINTAGE
    val showRepeat = playerType != PlayerType.VINTAGE

    LaunchedEffect(volume) {
        if (volume > 0.01f) lastAudibleVolume = volume
    }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(controlHeight + navigationBarBottomPadding),
    ) {
        Box(
            modifier =
                Modifier
                    .matchParentSize()
                    .clickable(onClick = onOpenQueue),
        )
        Row(
            modifier =
                Modifier
                    .matchParentSize()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = navigationBarBottomPadding),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val sleepTimerProgress =
                if (sleepTimerState.isActive) {
                    val totalMs = sleepTimerState.totalDurationMs
                    val remainingMs = sleepTimerState.remainingMs
                    if (totalMs != null && totalMs > 0L && remainingMs != null) {
                        remainingMs.toFloat() / totalMs
                    } else {
                        null
                    }
                } else {
                    null
                }

            PlayerConnectedButtonGroup(
                onQueueClick = onOpenQueue,
                onLyricsClick = {
                    Timber.tag("Haptics").d("Trigger PlayerScreen lyrics button click")
                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                    onIsLyricsVisibleChange(!isLyricsVisible)
                },
                isLyricsActive = isLyricsVisible,
                isQueueActive = false, // Always false for the strip icon
                modifier = Modifier,
                compact = false,
                volume = volume,
                onVolumeChange = { newVolume -> playerConnection?.setVolume(newVolume) },
                onShuffleClick =
                    if (showShuffle) {
                        {
                            Timber.tag("Haptics").d("Trigger PlayerScreen shuffle button click")
                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                            onToggleShuffle()
                        }
                    } else {
                        null
                    },
                isShuffled = isShuffleOn,
                onRepeatClick =
                    if (showRepeat) {
                        {
                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                            onToggleRepeat()
                        }
                    } else {
                        null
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
                            Timber.tag("Haptics").d("Trigger PlayerScreen sleep timer button click")
                            hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                            onShowSleepTimerChange(true)
                        }
                    } else {
                        null
                    },
                isSleepTimerActive = sleepTimerState.isActive,
                sleepTimerProgress = sleepTimerProgress,
                sleepTimerContentDescription = sleepTimerContentDescription(sleepTimerState),
                touchTarget = touchTarget,
            )

            if (isListenTogetherGuest) {
                Button(
                    onClick = {
                        Timber.tag("Haptics").d("Trigger PlayerScreen guest mute click")
                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                        if (volume > 0.01f) {
                            playerConnection?.setVolume(0f)
                        } else {
                            playerConnection?.setVolume(lastAudibleVolume.coerceAtLeast(0.25f))
                        }
                    },
                    shape = RoundedCornerShape(100.dp),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier =
                        Modifier
                            .height(groupHeight)
                            .focusedPlayerBorder(RoundedCornerShape(100.dp)),
                ) {
                    Icon(
                        imageVector =
                            if (volume >
                                0.01f
                            ) {
                                MetrolistIcons.AutoMirrored.Filled.VolumeOff
                            } else {
                                MetrolistIcons.AutoMirrored.Filled.VolumeUp
                            },
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(if (volume > 0.01f) R.string.mute else R.string.unmute))
                }
            }

            FilledTonalIconButton(
                onClick = {
                    Timber.tag("Haptics").d("Trigger PlayerScreen more menu click")
                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                    onShowPlayerMenu()
                },
                shape = CircleShape,
                modifier =
                    Modifier
                        .size(btnSize)
                        .focusedPlayerBorder(CircleShape),
                colors =
                    IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
            ) {
                Icon(
                    MetrolistIcons.Default.MoreVert,
                    contentDescription = stringResource(R.string.more_options),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun sleepTimerContentDescription(state: SleepTimerState): String {
    val remainingMs = state.remainingMs?.takeIf { state.isActive } ?: return stringResource(R.string.sleep_timer)
    val totalMinutes = (remainingMs / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    val duration =
        when {
            hours > 0L && minutes > 0L -> {
                stringResource(
                    R.string.hours_and_minutes,
                    pluralStringResource(R.plurals.hours, hours.toInt(), hours),
                    pluralStringResource(R.plurals.minutes, minutes.toInt(), minutes),
                )
            }

            hours > 0L -> {
                pluralStringResource(R.plurals.hours, hours.toInt(), hours)
            }

            totalMinutes > 0L -> {
                pluralStringResource(R.plurals.minutes, totalMinutes.toInt(), totalMinutes)
            }

            else -> {
                stringResource(R.string.less_than_one_minute)
            }
        }
    return stringResource(R.string.sleep_timer_remaining, duration)
}

@Composable
private fun LyricsViewWithPosition(
    viewModel: PlayerViewModel,
    lyrics: List<com.metrolist.shared.model.LyricsEntry>,
    agents: Map<String, com.metrolist.shared.model.AgentInfo> = emptyMap(),
    provider: String?,
    timingOffsetMs: Int,
    onSeek: (Long) -> Unit,
    isLoading: Boolean,
    textColor: Color,
) {
    val resources = LocalResources.current
    val currentPosition by viewModel.currentPosition.collectAsState()
    val uiState by viewModel.uiState.collectAsState()

    LyricsView(
        noLyricsText = stringResource(R.string.lyrics_not_found),
        autoScrollText = stringResource(R.string.lyrics_auto_scroll_btn),
        lyricsProvidedBy = { providerName ->
            resources.getString(R.string.lyrics_provided_by, providerName)
        },
        lyrics = lyrics,
        agents = agents,
        provider = provider,
        currentPosition = currentPosition,
        timingOffsetMs = timingOffsetMs,
        isPlaying = uiState.isPlaying,
        onSeek = onSeek,
        isLoading = isLoading,
        textColor = textColor,
        songId = uiState.currentSong?.id,
    )
}

@Composable
private fun ActiveLyricsLine(
    lyrics: List<com.metrolist.shared.model.LyricsEntry>,
    currentLineIndex: Int,
    currentPosition: Long,
    timingOffsetMs: Int,
    isPlaying: Boolean,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    val showLyrics = Settings.shared.showLyricsOnPlayer
    val lyricsPosition = currentPosition - timingOffsetMs

    // Logic to determine visibility based on gaps (matching LyricsView indicator behavior)
    val currentLine = if (showLyrics) lyrics.getOrNull(currentLineIndex) else null
    val nextLine = if (showLyrics) lyrics.getOrNull(currentLineIndex + 1) else null

    val lineEndTime =
        currentLine?.let {
            com.metrolist.shared.api.lyrics.LyricsUtils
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
            AnimatedContent(
                targetState = currentLine,
                transitionSpec = {
                    (
                        fadeIn(animationSpec = tween(400, delayMillis = 90)) +
                            slideInVertically(
                                initialOffsetY = { it / 2 },
                                animationSpec = tween(400, delayMillis = 90),
                            )
                    ).togetherWith(fadeOut(animationSpec = tween(400)))
                },
                label = "activeLyricLineSwitch",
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

                    val style =
                        MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            textAlign = TextAlign.Center,
                        )

                    val isActiveLineForHighlight = lyricsPosition in line.time..lineEndTime

                    Box(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isWordAnimEnabled) {
                            WordLevelLyrics(
                                mainText = textToShow,
                                words = words,
                                isActiveLine = isActiveLineForHighlight,
                                currentPosition = lyricsPosition,
                                adjustedEndTimeMs = null,
                                lyricStyle = style,
                                lineColor = textColor,
                                expressiveAccent = textColor,
                                isBackground = false,
                                focusedAlpha = 0.35f,
                                alignment = TextAlign.Center,
                                textMeasurer = textMeasurer,
                                isPlaying = isPlaying,
                                animationStyle = animStyle,
                                romanizedWords = line.romanizedWords,
                                romanizedText = line.romanizedText,
                            )
                        } else {
                            val color by animateColorAsState(
                                if (isActiveLineForHighlight) textColor else textColor.copy(alpha = 0.35f),
                                label = "lineSyncColor",
                            )
                            Text(
                                text = textToShow,
                                style = style,
                                color = color,
                                softWrap = true,
                                overflow = TextOverflow.Visible,
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun vintagePlayerControlsText() =
    VintagePlayerControlsText(
        shuffle = stringResource(R.string.shuffle),
        previous = stringResource(R.string.previous),
        play = stringResource(R.string.play),
        pause = stringResource(R.string.pause),
        next = stringResource(R.string.next),
        repeat = stringResource(R.string.repeat),
        repeatOff = stringResource(R.string.repeat_mode_off),
        repeatOne = stringResource(R.string.repeat_mode_one),
        repeatAll = stringResource(R.string.repeat_mode_all),
    )

private const val SeekAnimationThreshold = 0.01f
private const val SeekAnimationMinMillis = 140
private const val SeekAnimationMaxMillis = 340
private const val SeekAnimationDurationPerFraction = 420f
private val SeekEasing: Easing = CubicBezierEasing(0.0f, 0.0f, 0.2f, 1.0f)

@Composable
private fun PlayerProgressSlider(
    viewModel: PlayerViewModel,
    duration: Long,
    isPlaying: Boolean,
    playerBackground: PlayerBackgroundStyle,
    textBackgroundColor: Color,
    reduceVisualEffects: Boolean,
    canSeek: Boolean,
) {
    val progress by viewModel.progress.collectAsState()
    var sliderValue by remember { mutableFloatStateOf(0f) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var displayedProgress by remember { mutableFloatStateOf(0f) }
    val hapticManager = rememberHapticManager()

    // Animatable.value isn't observable in composition, so we mirror it into
    // displayedProgress each frame to actually drive the Slider.
    val animatedProgress = remember { Animatable(0f) }

    LaunchedEffect(progress) {
        if (isDraggingSlider) return@LaunchedEffect
        if (abs(progress - sliderValue) <= SeekAnimationThreshold) {
            animatedProgress.snapTo(progress)
            displayedProgress = progress
            return@LaunchedEffect
        }
        val delta = abs(progress - animatedProgress.value)
        if (delta > SeekAnimationThreshold) {
            val duration =
                (SeekAnimationMinMillis + delta * SeekAnimationDurationPerFraction)
                    .toInt()
                    .coerceIn(SeekAnimationMinMillis, SeekAnimationMaxMillis)
            animatedProgress.animateTo(progress, tween(duration, easing = SeekEasing)) {
                displayedProgress = animatedProgress.value
            }
        } else {
            animatedProgress.snapTo(progress)
            displayedProgress = progress
        }
    }

    val sliderDisplayValue = if (isDraggingSlider) sliderValue else displayedProgress

    val requestedSliderStyle = Settings.shared.sliderStyle
    val sliderStyle =
        if (reduceVisualEffects) {
            when (requestedSliderStyle) {
                SliderStyle.WAVY, SliderStyle.LINEAR_WAVY, SliderStyle.SQUIGGLY -> SliderStyle.SLIM
                else -> requestedSliderStyle
            }
        } else {
            requestedSliderStyle
        }
    val sliderColors =
        SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary,
            inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f),
        )
    val trackThickness =
        Settings.shared.sliderTrackThicknessDp
            .coerceIn(2f, 10f)
            .dp
    val onValueChange: (Float) -> Unit = { newValue ->
        if (canSeek) {
            if (!isDraggingSlider) isDraggingSlider = true
            sliderValue = newValue
        }
    }
    val onValueChangeFinished = {
        if (canSeek) {
            Timber.tag("Haptics").d("Trigger PlayerScreen slider release value=%s", sliderValue)
            hapticManager.performHapticFeedback(HapticType.SELECTION)
            viewModel.seekTo(sliderValue)
            isDraggingSlider = false
        }
    }

    LaunchedEffect(isDraggingSlider) {
        if (!isDraggingSlider) {
            animatedProgress.snapTo(sliderValue)
            displayedProgress = sliderValue
        }
    }

    when (sliderStyle) {
        SliderStyle.LINEAR, SliderStyle.SLIM -> {
            Slider(
                value = sliderDisplayValue,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                enabled = canSeek,
                modifier = Modifier.fillMaxWidth(),
                colors = sliderColors,
                thumb = { Spacer(modifier = Modifier.size(0.dp)) },
                track = { sliderState ->
                    PlayerSliderTrack(
                        sliderState = sliderState,
                        colors = sliderColors,
                        trackHeight = trackThickness,
                    )
                },
            )
        }

        SliderStyle.WAVY, SliderStyle.LINEAR_WAVY -> {
            WavySlider(
                value = sliderDisplayValue,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                enabled = canSeek,
                colors = sliderColors,
                modifier = Modifier.fillMaxWidth(),
                isPlaying = isPlaying,
                strokeWidth = trackThickness,
            )
        }

        SliderStyle.SQUIGGLY -> {
            SquigglySlider(
                value = sliderDisplayValue,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                enabled = canSeek,
                isPlaying = isPlaying,
                strokeWidth = trackThickness,
                colors = sliderColors,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SliderStyle.DEFAULT -> {
            val defaultSliderColors =
                SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            Slider(
                value = sliderDisplayValue,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                enabled = canSeek,
                modifier = Modifier.fillMaxWidth(),
                colors = defaultSliderColors,
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = formatTime((sliderDisplayValue * duration).toLong()),
            style = MaterialTheme.typography.labelMedium,
            color = textBackgroundColor,
        )
        Text(
            text = formatTime(duration),
            style = MaterialTheme.typography.labelMedium,
            color = textBackgroundColor,
        )
    }
}

private fun formatTime(timeMs: Long): String {
    val totalSeconds = (timeMs / 1000).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

@Composable
private fun Modifier.focusedPlayerBorder(shape: Shape): Modifier {
    var isFocused by remember { mutableStateOf(false) }
    return onFocusChanged { isFocused = it.isFocused }
        .border(
            width = if (isFocused) 2.dp else 0.dp,
            color = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
            shape = shape,
        )
}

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
                    animate = playerBackground == PlayerBackgroundStyle.ANIMATED_GRADIENT,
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
    val blurRadiusPx = if (reduceVisualEffects) LyricsBackgroundReducedBlurRadiusPx else LyricsBackgroundBlurRadiusPx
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
                            alpha = if (nativeBlur) BlurredArtworkFullScrimAlpha else LegacyBlurFallbackScrimAlpha,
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
                        scrimAlpha = BlurredArtworkScrimAlpha,
                        reduceVisualEffects = reduceVisualEffects,
                    )
                }

                FullscreenSharpArtworkCanvas(
                    artwork = artworkBitmap,
                    mirrorSeamFraction = mirrorSeam,
                    alphaMask = artworkFadeMask,
                )

                if (animatedCoverUrl != null) {
                    AnimatedCoverBackground(
                        coverUrl = animatedCoverUrl,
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
                                BlurredArtworkScrimAlpha
                            } else {
                                0f
                            },
                        reduceVisualEffects = reduceVisualEffects,
                    )
                }
            }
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
                        scrimAlpha = BlurredArtworkFullScrimAlpha,
                        reduceVisualEffects = reduceVisualEffects,
                    )
                } else if (playerBackground == PlayerBackgroundStyle.LIQUID) {
                    FullscreenBlurredBackdropCanvas(
                        artwork = artworkBitmap,
                        scrimAlpha = BlurredArtworkScrimAlpha,
                        reduceVisualEffects = reduceVisualEffects,
                    )
                } else {
                    FullscreenArtworkBackdropCanvas(
                        artwork = artworkBitmap,
                        scrimAlpha = LandscapeFullscreenArtworkBackdropScrimAlpha,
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

private const val FullscreenTitleTransitionOffsetFraction = 0.08f
private const val FullscreenMinFadeSpanFraction = 0.18f
private val LandscapePlayerHorizontalPadding = 28.dp
private val LandscapePlayerVerticalPadding = 20.dp
private val LandscapePlayerPaneGap = 56.dp
private const val LandscapeFullscreenArtworkBackdropScrimAlpha = 0.48f
private const val PlayerBackgroundBlurRadiusPx = 100f
private const val PlayerBackgroundReducedBlurRadiusPx = 36f
private const val LyricsBackgroundBlurRadiusPx = 180f
private const val LyricsBackgroundReducedBlurRadiusPx = 56f
private val FullscreenBackdropBlurRadius = 48.dp
private val FullscreenBottomBlurRadius = 96.dp
private val FullscreenReducedBlurRadius = 32.dp
private const val BlurredArtworkScrimAlpha = 0.12f
private const val BlurredArtworkFullScrimAlpha = 0.30f
private const val LegacyBlurFallbackScrimAlpha = 0.56f

@Composable
private fun rememberAnimatedGradientStops(
    gradientColorStops: Array<Pair<Float, Color>>,
    animate: Boolean,
): Array<Pair<Float, Color>> {
    if (!animate) return gradientColorStops
    if (gradientColorStops.size < 2) return gradientColorStops

    val colors = remember(gradientColorStops) { gradientColorStops.map { it.second } }
    var gradientPhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(50.milliseconds)
            gradientPhase = (gradientPhase + 0.0125f) % colors.size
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

private const val AlbumArtSharedKey = "player_album_art"
