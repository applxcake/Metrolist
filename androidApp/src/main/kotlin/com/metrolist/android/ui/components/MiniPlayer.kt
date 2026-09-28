/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import androidx.palette.graphics.Palette
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.compose.rememberConstraintsSizeResolver
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Scale
import coil3.toBitmap
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.component.BottomSheetState
import com.metrolist.android.ui.player.MusicVideoSurface
import com.metrolist.android.ui.player.shouldShowMusicVideoSurface
import com.metrolist.android.ui.theme.PlayerColorExtractor
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.ui.utils.nativeBlurCompat
import com.metrolist.android.ui.utils.supportsNativeBlur
import com.metrolist.android.utils.HapticFeedbackManager
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.rememberHapticManager
import com.metrolist.android.utils.shouldReduceVisualEffects
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.MiniPlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.state.SongMetadataState
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import kotlin.math.abs
import kotlin.math.absoluteValue

private const val MINI_PLAYER_BLUR_RADIUS_PX = 30f

@UnstableApi
@Composable
fun MiniPlayer(
    onExpand: () -> Unit = {},
    onDpadExpand: () -> Unit = onExpand,
    modifier: Modifier = Modifier,
    bottomSheetState: BottomSheetState? = null,
    cardFocusRequester: FocusRequester? = null,
) {
    val playerConnection = LocalPlayerConnection.current ?: return

    val currentSong by playerConnection.currentSong.collectAsState(initial = null)
    val isPlaying by playerConnection.isPlaying.collectAsState(initial = false)
    val volume by playerConnection.volume.collectAsState(initial = 1f)
    val listenTogetherManager = LocalListenTogetherManager.current
    val listenTogetherRole by listenTogetherManager?.role?.collectAsState()
        ?: remember { mutableStateOf(ListenTogetherRoomRole.NONE) }
    val isInListenTogetherRoom by listenTogetherManager?.isInRoom?.collectAsState()
        ?: remember { mutableStateOf(false) }
    val isListenTogetherGuest = isInListenTogetherRoom && listenTogetherRole == ListenTogetherRoomRole.GUEST
    val isMuted = volume <= 0.01f
    val isPlaybackLoading by playerConnection.isPlaybackLoading.collectAsState(initial = false)
    val progress = playerConnection.progress.collectAsState(initial = 0f)
    val bufferedProgress = playerConnection.bufferedProgress.collectAsState(initial = 0f)
    val canSkipNext by playerConnection.canSkipNext.collectAsState(initial = false)
    val canSkipPrevious by playerConnection.canSkipPrevious.collectAsState(initial = false)
    val playbackResource by playerConnection.currentPlaybackResource.collectAsState(initial = null)
    val crossfadeState by playerConnection.crossfadeState.collectAsState()
    val isVideoModeActive by playerConnection.isVideoModeActive.collectAsState()
    val isVideoViewerVisible by playerConnection.isVideoViewerVisible.collectAsState()

    if (currentSong == null) return
    val song = SongMetadataState.apply(currentSong!!)

    val coroutineScope = rememberCoroutineScope()
    val hapticManager = rememberHapticManager()
    val context = LocalContext.current
    val reduceVisualEffects = remember(context) { shouldReduceVisualEffects(context) }
    val layoutDirection = LocalLayoutDirection.current

    val dragOffset = remember { mutableStateOf(Offset.Zero) }
    var offsetResetJob by remember { mutableStateOf<Job?>(null) }
    val animationSpec = remember { spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow) }

    fun resetDragOffset() {
        offsetResetJob?.cancel()
        val startOffset = dragOffset.value
        offsetResetJob =
            coroutineScope.launch {
                Animatable(0f).animateTo(1f, animationSpec) {
                    dragOffset.value = startOffset * (1f - value)
                }
                dragOffset.value = Offset.Zero
            }
    }

    // 73% → 1.0x (current behaviour), 100% → 0.73x (easier), 0% → 1.73x (harder).
    val sensitivityFactor = (173f - Settings.shared.swipeSensitivity) / 100f
    val swipeThreshold = 100f * sensitivityFactor

    val arcAlpha by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.5f,
        label = "arcAlpha",
    )

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(64.dp)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = 16.dp)
                .miniPlayerGestures(
                    layoutDirection = layoutDirection,
                    hapticManager = hapticManager,
                    dragOffset = dragOffset,
                    onDragStart = {
                        offsetResetJob?.cancel()
                        dragOffset.value = Offset.Zero
                    },
                    onResetDragOffset = ::resetDragOffset,
                    swipeThreshold = swipeThreshold,
                    canSkipNext = canSkipNext,
                    canSkipPrevious = canSkipPrevious,
                    onSkipNext = { playerConnection.skipToNext() },
                    onSkipPrevious = { playerConnection.skipToPrevious() },
                ),
    ) {
        MiniPlayerCard(
            currentSong = song,
            nextArtworkUrl = crossfadeState?.nextSong?.thumbnail,
            artworkCrossfadeProgress = crossfadeState?.progress ?: 0f,
            isPlaying = isPlaying,
            isPlaybackLoading = isPlaybackLoading,
            progress = { progress.value },
            bufferedProgress = { bufferedProgress.value },
            arcAlpha = arcAlpha,
            dragOffset = dragOffset,
            reduceVisualEffects = reduceVisualEffects,
            onExpand = {
                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                onExpand()
            },
            onDpadExpand = {
                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                onDpadExpand()
            },
            onTogglePlayPause = {
                hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                if (isListenTogetherGuest) {
                    playerConnection.setVolume(if (volume > 0.01f) 0f else 1f)
                } else {
                    playerConnection.togglePlayPause()
                }
            },
            canSkipNext = canSkipNext && !isListenTogetherGuest,
            onSkipNext = {
                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                playerConnection.skipToNext()
            },
            isListenTogetherGuest = isListenTogetherGuest,
            isMuted = isMuted,
            onLike = { songId ->
                hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                SongLikeState.toggleLike(song)
            },
            videoPlayer = playerConnection.videoPlayer,
            showVideo =
                shouldShowMusicVideoSurface(
                    isVideoModeActive = isVideoModeActive,
                    isVideoViewerVisible = isVideoViewerVisible,
                    hasVideo = playbackResource?.hasVideo == true,
                    presentationAllowed =
                        Settings.shared.playVideosInMiniPlayer &&
                            (bottomSheetState == null || bottomSheetState.isCollapsed),
                ),
            focusRequester = cardFocusRequester,
        )
    }
}

private fun Modifier.miniPlayerGestures(
    layoutDirection: LayoutDirection,
    hapticManager: HapticFeedbackManager,
    dragOffset: MutableState<Offset>,
    onDragStart: () -> Unit,
    onResetDragOffset: () -> Unit,
    swipeThreshold: Float,
    canSkipNext: Boolean,
    canSkipPrevious: Boolean,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
) = pointerInput(layoutDirection, swipeThreshold, canSkipNext, canSkipPrevious) {
    var accumulatedX = 0f

    detectHorizontalDragGestures(
        onDragStart = {
            accumulatedX = 0f
            onDragStart()
        },
        onDragCancel = {
            onResetDragOffset()
        },
        onHorizontalDrag = { change, dragAmount ->
            val adjustedDragAmount =
                if (layoutDirection == LayoutDirection.Rtl) -dragAmount else dragAmount
            val tryingToSwipeRight = adjustedDragAmount > 0
            val tryingToSwipeLeft = adjustedDragAmount < 0
            val allowLeft = tryingToSwipeLeft && canSkipNext
            val allowRight = tryingToSwipeRight && canSkipPrevious

            val canReturnToCenter =
                (tryingToSwipeRight && !canSkipPrevious && dragOffset.value.x < 0) ||
                    (tryingToSwipeLeft && !canSkipNext && dragOffset.value.x > 0)

            if (allowLeft || allowRight || canReturnToCenter) {
                accumulatedX += adjustedDragAmount
                dragOffset.value = Offset(accumulatedX, 0f)
                change.consume()
            }
        },
        onDragEnd = {
            onHorizontalDragEnd(
                currentOffset = dragOffset.value.x,
                swipeThreshold = swipeThreshold,
                hapticManager = hapticManager,
                canSkipNext = canSkipNext,
                canSkipPrevious = canSkipPrevious,
                onSkipNext = onSkipNext,
                onSkipPrevious = onSkipPrevious,
            )
            onResetDragOffset()
        },
    )
}

private fun onHorizontalDragEnd(
    currentOffset: Float,
    swipeThreshold: Float,
    hapticManager: HapticFeedbackManager,
    canSkipNext: Boolean,
    canSkipPrevious: Boolean,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
) {
    if (currentOffset.absoluteValue > swipeThreshold) {
        if (currentOffset > 0 && canSkipPrevious) {
            Timber.tag("Haptics").d("Trigger MiniPlayer swipe previous")
            hapticManager.performHapticFeedback(HapticType.MEDIUM)
            onSkipPrevious()
        } else if (currentOffset < 0 && canSkipNext) {
            Timber.tag("Haptics").d("Trigger MiniPlayer swipe next")
            hapticManager.performHapticFeedback(HapticType.MEDIUM)
            onSkipNext()
        }
    }
}

@UnstableApi
@Composable
internal fun MiniPlayerCard(
    currentSong: SongItem,
    nextArtworkUrl: String? = null,
    artworkCrossfadeProgress: Float = 0f,
    isPlaying: Boolean,
    isPlaybackLoading: Boolean,
    progress: () -> Float,
    bufferedProgress: () -> Float = { 0f },
    arcAlpha: Float,
    dragOffset: State<Offset>,
    reduceVisualEffects: Boolean,
    onExpand: () -> Unit,
    onDpadExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    canSkipNext: Boolean,
    onSkipNext: () -> Unit,
    isListenTogetherGuest: Boolean,
    isMuted: Boolean,
    onLike: (songId: String) -> Unit,
    videoPlayer: androidx.media3.common.Player?,
    showVideo: Boolean,
    focusRequester: FocusRequester?,
) {
    val artworkUrl = currentSong.thumbnail
    val useBlurMiniPlayer =
        !reduceVisualEffects && Settings.shared.miniPlayerBackgroundStyle == "BLURRED_ARTWORK" && artworkUrl != null
    val useGradientMiniPlayer =
        !reduceVisualEffects && Settings.shared.miniPlayerBackgroundStyle == "GRADIENT" && artworkUrl != null
    val useSolidBlackMiniPlayer = Settings.shared.miniPlayerBackgroundStyle == "SOLID_BLACK"
    val nativeBlur = supportsNativeBlur(reduceVisualEffects)
    val context = LocalContext.current
    var gradientColors by remember { mutableStateOf<List<Color>>(emptyList()) }
    val gradientColorsCache = remember { mutableMapOf<String, List<Color>>() }

    LaunchedEffect(currentSong.id, useGradientMiniPlayer) {
        gradientColors = emptyList()
        if (useGradientMiniPlayer) {
            val cached = gradientColorsCache[currentSong.id]
            if (cached != null) {
                gradientColors = cached
            } else {
                withContext(Dispatchers.IO) {
                    val request =
                        ImageRequest
                            .Builder(context)
                            .data(artworkUrl)
                            .size(100, 100)
                            .build()
                    val result = runCatching { context.imageLoader.execute(request) }.getOrNull()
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
                            val extracted =
                                PlayerColorExtractor.extractGradientColors(
                                    palette = palette,
                                    fallbackColor = 0xFF000000.toInt(),
                                )
                            gradientColorsCache[currentSong.id] = extracted
                            withContext(Dispatchers.Main) { gradientColors = extracted }
                        }
                    }
                }
            }
        }
    }
    val backgroundColor = if (useSolidBlackMiniPlayer) Color.Black else MaterialTheme.colorScheme.surfaceContainer
    val contentColor =
        if (useSolidBlackMiniPlayer || useGradientMiniPlayer) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryContentColor = contentColor.copy(alpha = 0.7f)
    val buttonBorderColor = contentColor.copy(alpha = 0.3f)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()

    val miniPlayerType = Settings.shared.miniPlayerType
    val isModern = miniPlayerType == MiniPlayerType.MODERN

    val animatedScale =
        animateFloatAsState(
            targetValue = if (isPressed) 0.98f else 1f,
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            label = "miniPlayerScale",
        )

    val cornerRadius = if (isModern) 32.dp else 16.dp

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .graphicsLayer {
                    translationX = dragOffset.value.x
                    scaleX = animatedScale.value
                    scaleY = animatedScale.value
                }.clip(RoundedCornerShape(cornerRadius))
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .testTag("mini_player_card")
                .semantics { selected = isFocused }
                .onPreviewKeyEvent { event ->
                    if (isFocused && event.type == KeyEventType.KeyUp && (event.key == Key.Enter || event.key == Key.DirectionCenter)) {
                        onDpadExpand()
                        true
                    } else {
                        false
                    }
                }.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onExpand,
                ),
        shape = RoundedCornerShape(cornerRadius),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = backgroundColor,
            ),
        border =
            if (isModern) {
                BorderStroke(
                    width = if (isFocused) 4.dp else 1.dp,
                    color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                )
            } else {
                if (isFocused) {
                    BorderStroke(4.dp, MaterialTheme.colorScheme.primary)
                } else {
                    null
                }
            },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (useBlurMiniPlayer) {
                AsyncImage(
                    url = artworkUrl,
                    contentDescription = null,
                    modifier =
                        Modifier
                            .matchParentSize()
                            .nativeBlurCompat(MINI_PLAYER_BLUR_RADIUS_PX),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier =
                        Modifier
                            .matchParentSize()
                            .background(
                                backgroundColor.copy(alpha = if (nativeBlur) 0.48f else 0.78f),
                            ),
                )
            }

            if (useGradientMiniPlayer) {
                val colors =
                    if (gradientColors.isNotEmpty()) {
                        gradientColors
                    } else {
                        listOf(
                            MaterialTheme.colorScheme.surfaceContainer,
                            MaterialTheme.colorScheme.surfaceContainer,
                        )
                    }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(colors),
                        ).background(Color.Black.copy(alpha = 0.15f)),
                )
            }

            MiniPlayerContent(
                currentSong = currentSong,
                artworkUrl = artworkUrl,
                nextArtworkUrl = nextArtworkUrl,
                artworkCrossfadeProgress = artworkCrossfadeProgress,
                isPlaying = isPlaying,
                isPlaybackLoading = isPlaybackLoading,
                progress = progress,
                arcAlpha = arcAlpha,
                contentColor = contentColor,
                secondaryContentColor = secondaryContentColor,
                buttonBorderColor = buttonBorderColor,
                miniPlayerType = miniPlayerType,
                onTogglePlayPause = onTogglePlayPause,
                canSkipNext = canSkipNext,
                onSkipNext = onSkipNext,
                isListenTogetherGuest = isListenTogetherGuest,
                isMuted = isMuted,
                onLike = onLike,
                videoPlayer = videoPlayer,
                showVideo = showVideo,
            )

            if (!isModern) {
                val progressColor = MaterialTheme.colorScheme.primary
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(contentColor.copy(alpha = 0.08f))
                            .drawBehind {
                                fun drawProgress(
                                    fraction: Float,
                                    color: Color,
                                ) {
                                    val width = size.width * fraction.coerceIn(0f, 1f)
                                    drawRect(
                                        color = color,
                                        topLeft = Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f, 0f),
                                        size = Size(width, size.height),
                                    )
                                }
                                drawProgress(bufferedProgress(), progressColor.copy(alpha = 0.38f))
                                drawProgress(progress(), progressColor)
                            },
                )
            }
        }
    }
}

@Composable
private fun MiniPlayerContent(
    currentSong: SongItem,
    artworkUrl: String?,
    nextArtworkUrl: String?,
    artworkCrossfadeProgress: Float,
    isPlaying: Boolean,
    isPlaybackLoading: Boolean,
    progress: () -> Float,
    arcAlpha: Float,
    contentColor: Color,
    secondaryContentColor: Color,
    buttonBorderColor: Color,
    miniPlayerType: MiniPlayerType,
    onTogglePlayPause: () -> Unit,
    canSkipNext: Boolean,
    onSkipNext: () -> Unit,
    isListenTogetherGuest: Boolean,
    isMuted: Boolean,
    onLike: (songId: String) -> Unit,
    videoPlayer: androidx.media3.common.Player?,
    showVideo: Boolean,
) {
    if (miniPlayerType == MiniPlayerType.MODERN) {
        ModernMiniPlayerContent(
            currentSong = currentSong,
            artworkUrl = artworkUrl,
            nextArtworkUrl = nextArtworkUrl,
            artworkCrossfadeProgress = artworkCrossfadeProgress,
            isPlaying = isPlaying,
            isPlaybackLoading = isPlaybackLoading,
            progress = progress,
            arcAlpha = arcAlpha,
            contentColor = contentColor,
            secondaryContentColor = secondaryContentColor,
            buttonBorderColor = buttonBorderColor,
            onTogglePlayPause = onTogglePlayPause,
            isListenTogetherGuest = isListenTogetherGuest,
            isMuted = isMuted,
            onLike = onLike,
            videoPlayer = videoPlayer,
            showVideo = showVideo,
        )
    } else {
        VintageMiniPlayerContent(
            currentSong = currentSong,
            artworkUrl = artworkUrl,
            nextArtworkUrl = nextArtworkUrl,
            artworkCrossfadeProgress = artworkCrossfadeProgress,
            isPlaying = isPlaying,
            isPlaybackLoading = isPlaybackLoading,
            contentColor = contentColor,
            secondaryContentColor = secondaryContentColor,
            onTogglePlayPause = onTogglePlayPause,
            canSkipNext = canSkipNext,
            onSkipNext = onSkipNext,
            isListenTogetherGuest = isListenTogetherGuest,
            isMuted = isMuted,
            videoPlayer = videoPlayer,
            showVideo = showVideo,
        )
    }
}

@Composable
private fun ModernMiniPlayerContent(
    currentSong: SongItem,
    artworkUrl: String?,
    nextArtworkUrl: String?,
    artworkCrossfadeProgress: Float,
    isPlaying: Boolean,
    isPlaybackLoading: Boolean,
    progress: () -> Float,
    arcAlpha: Float,
    contentColor: Color,
    secondaryContentColor: Color,
    buttonBorderColor: Color,
    onTogglePlayPause: () -> Unit,
    isListenTogetherGuest: Boolean,
    isMuted: Boolean,
    onLike: (songId: String) -> Unit,
    videoPlayer: androidx.media3.common.Player?,
    showVideo: Boolean,
) {
    val primaryColor = MaterialTheme.colorScheme.primary

    val isLiked = SongLikeState.isLiked(currentSong.id)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        PlayButtonWithProgress(
            isPlaying = isPlaying,
            isLoading = isPlaybackLoading,
            progress = progress,
            thumbnailUrl = artworkUrl,
            nextThumbnailUrl = nextArtworkUrl,
            artworkCrossfadeProgress = artworkCrossfadeProgress,
            videoPlayer = videoPlayer,
            showVideo = showVideo,
            isListenTogetherGuest = isListenTogetherGuest,
            isMuted = isMuted,
            primaryColor = primaryColor,
            outlineColor = buttonBorderColor,
            onClick = onTogglePlayPause,
            arcAlpha = arcAlpha,
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = currentSong.title,
                color = contentColor,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 10000, velocity = 30.dp),
            )

            Text(
                text = currentSong.artists.joinToString { it.name }.takeIf { it.isNotBlank() } ?: stringResource(R.string.unknown),
                color = secondaryContentColor,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 10000, velocity = 30.dp),
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        MiniPlayerLikeButton(
            songId = currentSong.id,
            isLiked = isLiked,
            buttonBorderColor = buttonBorderColor,
            contentColor = secondaryContentColor,
            onLike = onLike,
        )
    }
}

@Composable
private fun MiniPlayerLikeButton(
    songId: String,
    isLiked: Boolean,
    buttonBorderColor: Color,
    contentColor: Color,
    onLike: (String) -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .border(1.dp, buttonBorderColor, CircleShape)
                .tvFocusHighlight(CircleShape, scale = 1.08f, borderWidth = 4.dp)
                .testTag("mini_player_like")
                .clickable { onLike(songId) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
            contentDescription = stringResource(if (isLiked) R.string.remove_from_favorites else R.string.add_to_favorites),
            modifier = Modifier.size(20.dp),
            tint = if (isLiked) MaterialTheme.colorScheme.error else contentColor,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VintageMiniPlayerContent(
    currentSong: SongItem,
    artworkUrl: String?,
    nextArtworkUrl: String?,
    artworkCrossfadeProgress: Float,
    isPlaying: Boolean,
    isPlaybackLoading: Boolean,
    contentColor: Color,
    secondaryContentColor: Color,
    onTogglePlayPause: () -> Unit,
    canSkipNext: Boolean,
    onSkipNext: () -> Unit,
    isListenTogetherGuest: Boolean,
    isMuted: Boolean,
    videoPlayer: androidx.media3.common.Player?,
    showVideo: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp)),
        ) {
            if (showVideo) {
                MusicVideoSurface(
                    player = videoPlayer,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 8.dp,
                    fillContainer = true,
                )
            } else {
                CrossfadeArtwork(
                    currentUrl = artworkUrl,
                    nextUrl = nextArtworkUrl,
                    progress = artworkCrossfadeProgress,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = currentSong.title,
                color = contentColor,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 10000, velocity = 30.dp),
            )

            Text(
                text = currentSong.artists.joinToString { it.name }.takeIf { it.isNotBlank() } ?: stringResource(R.string.unknown),
                color = secondaryContentColor,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 10000, velocity = 30.dp),
            )
        }

        IconButton(
            onClick = onTogglePlayPause,
            enabled = !isPlaybackLoading,
            modifier = Modifier.testTag("mini_player_play"),
        ) {
            if (isPlaybackLoading) {
                val loadingText = stringResource(R.string.loading)
                LoadingIndicator(
                    modifier = Modifier.size(32.dp).semantics { contentDescription = loadingText },
                    color = contentColor,
                )
            } else {
                Icon(
                    imageVector =
                        when {
                            isListenTogetherGuest && isMuted -> MetrolistIcons.AutoMirrored.Filled.VolumeUp
                            isListenTogetherGuest -> MetrolistIcons.AutoMirrored.Filled.VolumeOff
                            isPlaying -> MetrolistIcons.Rounded.Pause
                            else -> MetrolistIcons.Rounded.PlayArrow
                        },
                    contentDescription =
                        stringResource(
                            when {
                                isListenTogetherGuest && isMuted -> R.string.unmute
                                isListenTogetherGuest -> R.string.mute
                                isPlaying -> R.string.pause
                                else -> R.string.play
                            },
                        ),
                    modifier = Modifier.size(28.dp),
                    tint = contentColor,
                )
            }
        }

        IconButton(
            onClick = onSkipNext,
            enabled = canSkipNext,
            modifier = Modifier.testTag("mini_player_skip_next"),
        ) {
            Icon(
                imageVector = MetrolistIcons.Rounded.SkipNext,
                contentDescription = stringResource(R.string.next),
                modifier = Modifier.size(28.dp),
                tint = contentColor,
            )
        }
    }
}

@Composable
private fun PlayButtonWithProgress(
    isPlaying: Boolean,
    isListenTogetherGuest: Boolean,
    isMuted: Boolean,
    isLoading: Boolean,
    progress: () -> Float,
    thumbnailUrl: String?,
    nextThumbnailUrl: String?,
    artworkCrossfadeProgress: Float,
    primaryColor: Color,
    outlineColor: Color,
    onClick: () -> Unit,
    arcAlpha: Float = 1f,
    videoPlayer: androidx.media3.common.Player?,
    showVideo: Boolean,
) {
    val trackColor = outlineColor.copy(alpha = 0.2f)
    val strokeWidth = 3.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(48.dp)
                .drawWithContent {
                    drawContent()
                    val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
                    val diameter = size.minDimension
                    val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)

                    drawArc(
                        color = trackColor.copy(alpha = trackColor.alpha * arcAlpha),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = stroke,
                    )
                    drawArc(
                        color = primaryColor.copy(alpha = primaryColor.alpha * arcAlpha),
                        startAngle = -90f,
                        sweepAngle = 360f * progress().coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = stroke,
                    )
                },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .testTag("mini_player_play")
                    .tvFocusHighlight(CircleShape, scale = 1.08f, borderWidth = 4.dp)
                    .clickable(enabled = !isLoading, onClick = onClick),
        ) {
            if (showVideo) {
                MusicVideoSurface(
                    player = videoPlayer,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 18.dp,
                    fillContainer = true,
                )
            } else {
                CrossfadeArtwork(
                    currentUrl = thumbnailUrl,
                    nextUrl = nextThumbnailUrl,
                    progress = artworkCrossfadeProgress,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f), CircleShape),
                )
                ContainedLoadingIndicator(Modifier.size(32.dp))
            } else if (isListenTogetherGuest || !isPlaying) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.4f), CircleShape),
                )
                Icon(
                    imageVector =
                        if (isListenTogetherGuest) {
                            if (isMuted) {
                                MetrolistIcons.AutoMirrored.Filled.VolumeUp
                            } else {
                                MetrolistIcons.AutoMirrored.Filled.VolumeOff
                            }
                        } else {
                            MetrolistIcons.Outlined.PlayArrow
                        },
                    contentDescription =
                        if (isListenTogetherGuest) {
                            null
                        } else {
                            stringResource(R.string.play)
                        },
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
internal fun CrossfadeArtwork(
    currentUrl: String?,
    nextUrl: String?,
    progress: Float,
    contentDescription: String?,
    contentScale: ContentScale,
    modifier: Modifier,
) {
    val crossfadeProgress = if (nextUrl == null) 0f else progress.coerceIn(0f, 1f)
    Box(modifier, contentAlignment = Alignment.Center) {
        LoadingArtwork(
            url = currentUrl,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = Modifier.matchParentSize().alpha(1f - crossfadeProgress),
        )
        if (crossfadeProgress > 0f) {
            LoadingArtwork(
                url = nextUrl,
                contentDescription = null,
                contentScale = contentScale,
                modifier = Modifier.matchParentSize().alpha(crossfadeProgress),
            )
        }
    }
}

@Composable
internal fun LoadingArtwork(
    url: String?,
    contentDescription: String?,
    contentScale: ContentScale,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val sizeResolver = rememberConstraintsSizeResolver()
    val decodeScale = if (contentScale == ContentScale.Fit || contentScale == ContentScale.Inside) Scale.FIT else Scale.FILL
    val request =
        remember(url, context, sizeResolver, decodeScale) {
            ImageRequest
                .Builder(context)
                .data(url)
                .size(sizeResolver)
                .scale(decodeScale)
                .build()
        }
    val painter = rememberAsyncImagePainter(model = request)
    val state by painter.state.collectAsState()
    val loaded = state is AsyncImagePainter.State.Success || state is AsyncImagePainter.State.Error || url.isNullOrBlank()
    val imageAlpha by animateFloatAsState(
        targetValue = if (loaded) 1f else 0f,
        animationSpec = tween(220),
        label = "miniPlayerArtworkFade",
    )
    Box(modifier.then(sizeResolver), contentAlignment = Alignment.Center) {
        Image(
            painter = painter,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = Modifier.fillMaxSize().alpha(imageAlpha),
        )
        if (state is AsyncImagePainter.State.Error) {
            Icon(
                imageVector = MetrolistIcons.Outlined.MusicNote,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp),
            )
        }
        if (!loaded) ContainedLoadingIndicator(Modifier.size(32.dp).alpha(1f - imageAlpha))
    }
}
