package com.metrolist.shared.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.cast.CastDevice
import com.metrolist.shared.cast.CastState
import com.metrolist.shared.constants.QueuePeekHeight
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.album_art
import com.metrolist.shared.generated.resources.cast
import com.metrolist.shared.generated.resources.collapse
import com.metrolist.shared.generated.resources.expand
import com.metrolist.shared.generated.resources.local
import com.metrolist.shared.generated.resources.lyrics_auto_scroll_btn
import com.metrolist.shared.generated.resources.lyrics_not_found
import com.metrolist.shared.generated.resources.lyrics_provided_by
import com.metrolist.shared.generated.resources.lyrics_written_by
import com.metrolist.shared.generated.resources.more_lyrics_options
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.playback_error_no_playable_stream
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.repeat
import com.metrolist.shared.generated.resources.repeat_mode_all
import com.metrolist.shared.generated.resources.repeat_mode_off
import com.metrolist.shared.generated.resources.repeat_mode_one
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.sleep_timer
import com.metrolist.shared.generated.resources.sleep_timer_end_current_song
import com.metrolist.shared.generated.resources.sleep_timer_remaining
import com.metrolist.shared.generated.resources.small_album_art
import com.metrolist.shared.generated.resources.song
import com.metrolist.shared.generated.resources.unknown
import com.metrolist.shared.generated.resources.unknown_artist
import com.metrolist.shared.generated.resources.video
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.MusicVideoType
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isVideoType
import com.metrolist.shared.model.parseMusicVideoType
import com.metrolist.shared.playback.SleepTimerState
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.PlayerThumbnailStyle
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.BottomSheet
import com.metrolist.shared.ui.components.COLLAPSED_ANCHOR
import com.metrolist.shared.ui.components.CastDeviceDialog
import com.metrolist.shared.ui.components.LiquidBackground
import com.metrolist.shared.ui.components.PlayerConnectedButtonGroup
import com.metrolist.shared.ui.components.PlayerLikeShareButtons
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.PlayerProgressSlider
import com.metrolist.shared.ui.components.SleepTimerDialog
import com.metrolist.shared.ui.components.VintagePlayerControls
import com.metrolist.shared.ui.components.VintagePlayerControlsText
import com.metrolist.shared.ui.components.formatSleepTimerRemaining
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.LyricsView
import com.metrolist.shared.ui.components.lyrics.rememberSmoothLyricsPosition
import com.metrolist.shared.ui.components.lyrics.words.LyricsAnimationStyle
import com.metrolist.shared.ui.components.lyrics.words.WordLevelLyrics
import com.metrolist.shared.ui.components.rememberBottomSheetState
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.LyricsMenu
import com.metrolist.shared.ui.menu.MediaMenuSheetContent
import com.metrolist.shared.ui.menu.songMediaMenuModel
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.playback.PlaybackUiState
import com.metrolist.shared.ui.playback.playbackPositionReachedSeekTarget
import com.metrolist.shared.ui.player.QueueSheetDragHandle
import com.metrolist.shared.ui.theme.getGradientColors
import com.metrolist.shared.ui.theme.rememberArtworkSeedColor
import com.metrolist.shared.viewmodels.LyricsUiState
import com.metrolist.shared.viewmodels.LyricsViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds
import androidx.compose.animation.core.RepeatMode as AnimationRepeatMode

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
    musicVideosEnabled: Boolean = Settings.shared.enableMusicVideos,
    hideVideoSongs: Boolean = Settings.shared.hideVideoSongs,
    isVideoAvailable: Boolean = false,
    songId: String? = null,
    musicVideoType: String? = null,
): Boolean {
    if (isListenTogetherGuest) return false
    if (hideVideoSongs) return false
    if (songId == null) return false
    if (parseMusicVideoType(musicVideoType) == MusicVideoType.PODCAST_EPISODE) return false
    if (songId.startsWith("local_")) return false
    val alreadyVideo = isVideoType(musicVideoType)
    if (alreadyVideo) return true
    return isVideoAvailable || musicVideosEnabled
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
    val song = state.currentSong ?: return
    val likedSongs by SongLikeState.likedSongsFlow.collectAsState()
    val isLiked = likedSongs.any { it.id == song.id }
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val isCastingEffective = isCasting || state.castState.isConnected
    var seekPosition by remember(song.id) { mutableStateOf(state.positionMs.toFloat()) }
    var isSeeking by remember(song.id) { mutableStateOf(false) }
    var pendingSeekTarget by remember(song.id) { mutableStateOf<Long?>(null) }
    var showQueue by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var isLyricsExpanded by remember { mutableStateOf(false) }
    var showLyricsMenu by remember { mutableStateOf(false) }
    var showPlayerMenu by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showCastDialog by remember { mutableStateOf(false) }
    val sleepTimerState = state.sleepTimerState
    val sleepTimerProgress =
        if (sleepTimerState.isActive) {
            val totalMs = sleepTimerState.totalDurationMs
            val remainingMs = sleepTimerState.remainingMs
            if (totalMs != null && remainingMs != null && totalMs > 0L) {
                (1f - (remainingMs.toFloat() / totalMs.toFloat())).coerceIn(0f, 1f)
            } else {
                null
            }
        } else {
            null
        }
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
            } else {
                emptyArray()
            }
        }

    LaunchedEffect(state.positionMs, isSeeking, pendingSeekTarget) {
        if (!isSeeking && playbackPositionReachedSeekTarget(state.positionMs, pendingSeekTarget)) pendingSeekTarget = null
    }
    LaunchedEffect(pendingSeekTarget) {
        if (pendingSeekTarget != null) {
            delay(1500L)
            pendingSeekTarget = null
        }
    }

    val shouldLoadLyrics = showLyrics || Settings.shared.showLyricsOnPlayer
    LaunchedEffect(song.id, shouldLoadLyrics) {
        if (shouldLoadLyrics) {
            lyricsViewModel.loadLyrics(song)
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

        BackHandler(enabled = queueSheetState.progress <= 0.2f) {
            coroutineScope.launch {
                playerTranslationY.animateTo(
                    targetValue = screenHeightPx,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                )
                onDismiss()
                playerTranslationY.snapTo(0f)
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
                                clipboard.setText(AnnotatedString("https://music.youtube.com/watch?v=${song.id}"))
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
                                clipboard.setText(AnnotatedString("https://music.youtube.com/watch?v=${song.id}"))
                            },
                            onOpenQueue = { showQueue = true },
                            onShowPlayerMenu = { showPlayerMenu = true },
                            onShowSleepTimer = { showSleepTimerDialog = true },
                            sleepTimerState = sleepTimerState,
                            sleepTimerProgress = sleepTimerProgress,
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
                                                        isVideoAvailable = state.isVideoAvailable,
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
                                                                    if (isVideoActive) {
                                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                        playbackController.toggleVideoMode()
                                                                    }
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
                                                                    if (isVideoActive) {
                                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                        playbackController.toggleVideoMode()
                                                                    }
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
                                                                    if (!isVideoActive) {
                                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                        playbackController.toggleVideoMode()
                                                                    }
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
                                                                    if (!isVideoActive) {
                                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                        playbackController.toggleVideoMode()
                                                                    }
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
                                            onClick = { showLyrics = true },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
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
                                        clipboard.setText(AnnotatedString("https://music.youtube.com/watch?v=${song.id}"))
                                    },
                                )
                            }

                            val controlsVisible = !isLyricsExpanded || !Settings.shared.lyricsHideStatusBarInFullscreen

                            Spacer(modifier = Modifier.height(24.dp))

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
                                    Spacer(modifier = Modifier.height(24.dp))

                                    if (Settings.shared.playerType == PlayerType.VINTAGE) {
                                        VintagePlayerControls(
                                            text =
                                                VintagePlayerControlsText(
                                                    shuffle = stringResource(Res.string.shuffle),
                                                    previous = stringResource(Res.string.previous),
                                                    play = stringResource(Res.string.play),
                                                    pause = stringResource(Res.string.pause),
                                                    next = stringResource(Res.string.next),
                                                    repeat = stringResource(Res.string.repeat),
                                                    repeatOff = stringResource(Res.string.repeat_mode_off),
                                                    repeatOne = stringResource(Res.string.repeat_mode_one),
                                                    repeatAll = stringResource(Res.string.repeat_mode_all),
                                                ),
                                            isPlaying = state.isPlaying,
                                            isShuffled = state.isShuffled,
                                            onShuffleClick = playbackController::toggleShuffle,
                                            onSkipPrevious =
                                                playbackController::skipToPrevious.takeIf {
                                                    playbackController.canSkipPrevious
                                                },
                                            onTogglePlay = playbackController::togglePlayPause,
                                            onSkipNext = playbackController::skipToNext.takeIf { playbackController.canSkipNext },
                                            repeatMode = state.repeatMode,
                                            onRepeatClick = playbackController::toggleRepeat,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    } else {
                                        PlayerPrimaryControls(
                                            isPlaying = state.isPlaying,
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
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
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
                                        clipboard.setText(AnnotatedString("https://music.youtube.com/watch?v=${song.id}"))
                                    },
                                ),
                        )
                    }
                }

                if (showLyricsMenu) {
                    LyricsMenu(
                        song = song,
                        lyricsUiState = lyricsUiState,
                        isPlaying = state.isPlaying,
                        isLiked = isLiked,
                        onToggleLike = { SongLikeState.toggleLike(song) },
                        onTogglePlayPause = playbackController::togglePlayPause,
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
                        onOffsetChange = { offset ->
                            lyricsViewModel.updateLyricsOffset(song.id, offset)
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

@Composable
private fun PlayerBottomControls(
    sleepTimerState: SleepTimerState,
    onShowSleepTimerChange: (Boolean) -> Unit,
    isShuffleOn: Boolean,
    onToggleShuffle: () -> Unit,
    repeatMode: RepeatMode,
    onToggleRepeat: () -> Unit,
    navigationBarBottomPadding: Dp,
    onOpenQueue: () -> Unit,
    onShowPlayerMenu: () -> Unit,
    isLyricsVisible: Boolean,
    onIsLyricsVisibleChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    touchTarget: Dp = 40.dp,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onOpenQueue,
                ).padding(bottom = navigationBarBottomPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier =
                Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val sleepTimerProgress =
                if (sleepTimerState.isActive) {
                    val totalMs = sleepTimerState.totalDurationMs
                    val remainingMs = sleepTimerState.remainingMs
                    if (totalMs != null && remainingMs != null && totalMs > 0L) {
                        (1f - (remainingMs.toFloat() / totalMs.toFloat())).coerceIn(0f, 1f)
                    } else {
                        null
                    }
                } else {
                    null
                }
            val sleepTimerDesc =
                if (sleepTimerState.isActive) {
                    if (sleepTimerState.stopAfterCurrentSong) {
                        stringResource(Res.string.sleep_timer_end_current_song)
                    } else {
                        stringResource(Res.string.sleep_timer_remaining, formatSleepTimerRemaining(sleepTimerState.remainingMs))
                    }
                } else {
                    stringResource(Res.string.sleep_timer)
                }

            PlayerConnectedButtonGroup(
                onQueueClick = onOpenQueue,
                onLyricsClick = { onIsLyricsVisibleChange(!isLyricsVisible) },
                isLyricsActive = isLyricsVisible,
                isQueueActive = false,
                modifier = Modifier,
                compact = false,
                onShuffleClick =
                    if (Settings.shared.playerType != PlayerType.VINTAGE) {
                        onToggleShuffle
                    } else {
                        null
                    },
                isShuffled = isShuffleOn,
                onRepeatClick =
                    if (Settings.shared.playerType != PlayerType.VINTAGE) {
                        onToggleRepeat
                    } else {
                        null
                    },
                repeatMode = repeatMode,
                onSleepTimerClick = { onShowSleepTimerChange(true) },
                isSleepTimerActive = sleepTimerState.isActive,
                sleepTimerProgress = sleepTimerProgress,
                sleepTimerContentDescription = sleepTimerDesc,
                touchTarget = touchTarget,
            )

            FilledTonalIconButton(
                onClick = onShowPlayerMenu,
                shape = CircleShape,
                modifier = Modifier.size(touchTarget),
            ) {
                Icon(
                    imageVector = MetrolistIcons.Default.MoreVert,
                    contentDescription = stringResource(Res.string.more_options),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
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
        val expandDescription = stringResource(Res.string.expand)
        val collapseDescription = stringResource(Res.string.collapse)
        val moreLyricsOptionsDescription = stringResource(Res.string.more_lyrics_options)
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
                        text = { Text(stringResource(if (isLyricsExpanded) Res.string.collapse else Res.string.expand)) },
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

private val LandscapePlayerHorizontalPadding = 28.dp
private val LandscapePlayerVerticalPadding = 20.dp
private val LandscapePlayerPaneGap = 56.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TabletPlayerContent(
    song: SongItem,
    state: PlaybackUiState,
    lyricsUiState: LyricsUiState,
    showLyrics: Boolean,
    onToggleLyrics: () -> Unit,
    isLyricsExpanded: Boolean,
    onToggleLyricsExpanded: () -> Unit,
    showLyricsMenu: () -> Unit,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    onShareSong: () -> Unit,
    onOpenQueue: () -> Unit,
    onShowPlayerMenu: () -> Unit,
    onShowSleepTimer: () -> Unit,
    sleepTimerState: SleepTimerState,
    onArtistClick: ((String) -> Unit)?,
    onAlbumClick: ((String) -> Unit)?,
    onDismiss: () -> Unit,
    playbackController: PlaybackController,
    displayedPosition: Float,
    onSeekChange: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    contentColor: Color,
    secondaryContentColor: Color,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val compactHeight = maxHeight < 520.dp
        val horizontalPadding = if (compactHeight) 16.dp else LandscapePlayerHorizontalPadding
        val verticalPadding = if (compactHeight) 8.dp else LandscapePlayerVerticalPadding
        val sectionGap = if (compactHeight) 12.dp else 28.dp
        val artworkSize = (minOf(maxWidth, maxHeight) * 0.45f).coerceIn(280.dp, 520.dp)
        val lyricsFraction by animateFloatAsState(
            targetValue = if (showLyrics) 1f else 0f,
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
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding),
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
                            if (song.thumbnail != null) {
                                AsyncImage(
                                    url = song.thumbnail,
                                    contentDescription = stringResource(Res.string.album_art),
                                    modifier =
                                        Modifier
                                            .size(artworkSize)
                                            .clip(RoundedCornerShape(4.dp))
                                            .artworkSwipe(
                                                enabled = Settings.shared.swipeThumbnail,
                                                sensitivity = Settings.shared.swipeSensitivity,
                                                onPrevious = playbackController::skipToPrevious,
                                                onNext = playbackController::skipToNext,
                                            ),
                                    contentScale = ContentScale.Crop,
                                )
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            Text(
                                text = song.title.ifBlank { stringResource(Res.string.unknown) },
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = contentColor,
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
                                        ).clickable(enabled = song.album?.id != null) {
                                            song.album?.id?.let { albumId ->
                                                onDismiss()
                                                onAlbumClick?.invoke(albumId)
                                            }
                                        },
                            )

                            Spacer(modifier = Modifier.height(6.dp))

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
                                textAlign = TextAlign.Center,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                        .clickable(enabled = primaryArtistId != null) {
                                            primaryArtistId?.let { artistId ->
                                                onDismiss()
                                                onArtistClick?.invoke(artistId)
                                            }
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
                                    positionMs = displayedPosition,
                                    durationMs = state.durationMs,
                                    isPlaying = state.isPlaying,
                                    enabled = state.durationMs > 0L && !state.isLoading,
                                    onValueChange = onSeekChange,
                                    onValueChangeFinished = onSeekFinished,
                                    textColor = contentColor,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            Spacer(modifier = Modifier.height(sectionGap))

                            Column(
                                modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (Settings.shared.playerType == PlayerType.VINTAGE) {
                                    VintagePlayerControls(
                                        text =
                                            VintagePlayerControlsText(
                                                shuffle = stringResource(Res.string.shuffle),
                                                previous = stringResource(Res.string.previous),
                                                play = stringResource(Res.string.play),
                                                pause = stringResource(Res.string.pause),
                                                next = stringResource(Res.string.next),
                                                repeat = stringResource(Res.string.repeat),
                                                repeatOff = stringResource(Res.string.repeat_mode_off),
                                                repeatOne = stringResource(Res.string.repeat_mode_one),
                                                repeatAll = stringResource(Res.string.repeat_mode_all),
                                            ),
                                        isPlaying = state.isPlaying,
                                        isShuffled = state.isShuffled,
                                        onShuffleClick = playbackController::toggleShuffle,
                                        onSkipPrevious = playbackController::skipToPrevious.takeIf { playbackController.canSkipPrevious },
                                        onTogglePlay = playbackController::togglePlayPause,
                                        onSkipNext = playbackController::skipToNext.takeIf { playbackController.canSkipNext },
                                        repeatMode = state.repeatMode,
                                        onRepeatClick = playbackController::toggleRepeat,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    PlayerPrimaryControls(
                                        isPlaying = state.isPlaying,
                                        playText = stringResource(Res.string.play),
                                        pauseText = stringResource(Res.string.pause),
                                        previousText = stringResource(Res.string.previous),
                                        nextText = stringResource(Res.string.next),
                                        onSkipPrevious = playbackController::skipToPrevious.takeIf { playbackController.canSkipPrevious },
                                        onTogglePlay = playbackController::togglePlayPause,
                                        onSkipNext = playbackController::skipToNext.takeIf { playbackController.canSkipNext },
                                        buttonHeight = if (compactHeight) 56.dp else 72.dp,
                                        showLabels = true,
                                        sideButtonContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        sideButtonContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        centerButtonContainerColor = MaterialTheme.colorScheme.primary,
                                        centerButtonContentColor = MaterialTheme.colorScheme.onPrimary,
                                        useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }

                                Spacer(modifier = Modifier.height(if (compactHeight) 8.dp else 18.dp))

                                PlayerBottomControls(
                                    sleepTimerState = sleepTimerState,
                                    onShowSleepTimerChange = { onShowSleepTimer() },
                                    isShuffleOn = state.isShuffled,
                                    onToggleShuffle = playbackController::toggleShuffle,
                                    repeatMode = state.repeatMode,
                                    onToggleRepeat = playbackController::toggleRepeat,
                                    navigationBarBottomPadding = 0.dp,
                                    onOpenQueue = onOpenQueue,
                                    onShowPlayerMenu = onShowPlayerMenu,
                                    isLyricsVisible = showLyrics,
                                    onIsLyricsVisibleChange = { onToggleLyrics() },
                                    modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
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
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LandscapePlayerContent(
    song: SongItem,
    state: PlaybackUiState,
    lyricsUiState: LyricsUiState,
    showLyrics: Boolean,
    onToggleLyrics: () -> Unit,
    isLyricsExpanded: Boolean,
    onToggleLyricsExpanded: () -> Unit,
    showLyricsMenu: () -> Unit,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    onShareSong: () -> Unit,
    onOpenQueue: () -> Unit,
    onShowPlayerMenu: () -> Unit,
    onShowSleepTimer: () -> Unit,
    sleepTimerState: SleepTimerState,
    sleepTimerProgress: Float?,
    sleepTimerContentDescription: String,
    onArtistClick: ((String) -> Unit)?,
    onAlbumClick: ((String) -> Unit)?,
    onDismiss: () -> Unit,
    playbackController: PlaybackController,
    displayedPosition: Float,
    onSeekChange: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    contentColor: Color,
    secondaryContentColor: Color,
    onCastClick: (() -> Unit)?,
    isCasting: Boolean,
    onOpenCast: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val controlsVisible = !isLyricsExpanded || !Settings.shared.lyricsHideStatusBarInFullscreen
    val haptic = LocalHapticFeedback.current
    val isCastingEffective = isCasting || state.castState.isConnected

    BoxWithConstraints(
        modifier =
            modifier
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
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding),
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
                    targetState = showLyrics,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "landscapeLyricsToggle",
                    modifier = Modifier.fillMaxSize(),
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
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else if (song.thumbnail != null) {
                        AsyncImage(
                            url = song.thumbnail,
                            contentDescription = stringResource(Res.string.album_art),
                            modifier =
                                Modifier
                                    .size(artworkSize)
                                    .clip(RoundedCornerShape(4.dp))
                                    .artworkSwipe(
                                        enabled = Settings.shared.swipeThumbnail,
                                        sensitivity = Settings.shared.swipeSensitivity,
                                        onPrevious = playbackController::skipToPrevious,
                                        onNext = playbackController::skipToNext,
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
                        .then(if (compactHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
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

                    Spacer(modifier = Modifier.width(16.dp))
                    if (showLyrics) {
                        FilledIconButton(
                            onClick = showLyricsMenu,
                            shape = CircleShape,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                MetrolistIcons.Default.MoreHoriz,
                                contentDescription = stringResource(Res.string.more_lyrics_options),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    } else {
                        PlayerLikeShareButtons(
                            isLiked = isLiked,
                            onLikeClick = onToggleLike,
                            onShareClick = onShareSong,
                            groupHeight = 40.dp,
                            buttonWidth = 48.dp,
                            iconSize = 20.dp,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(sectionGap))

                PlayerProgressSlider(
                    positionMs = displayedPosition,
                    durationMs = state.durationMs,
                    isPlaying = state.isPlaying,
                    enabled = state.durationMs > 0L && !state.isLoading,
                    onValueChange = onSeekChange,
                    onValueChangeFinished = onSeekFinished,
                    textColor = contentColor,
                    modifier = Modifier.fillMaxWidth(),
                )

                AnimatedVisibility(
                    visible = controlsVisible,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(sectionGap))

                        if (Settings.shared.playerType == PlayerType.VINTAGE) {
                            VintagePlayerControls(
                                text =
                                    VintagePlayerControlsText(
                                        shuffle = stringResource(Res.string.shuffle),
                                        previous = stringResource(Res.string.previous),
                                        play = stringResource(Res.string.play),
                                        pause = stringResource(Res.string.pause),
                                        next = stringResource(Res.string.next),
                                        repeat = stringResource(Res.string.repeat),
                                        repeatOff = stringResource(Res.string.repeat_mode_off),
                                        repeatOne = stringResource(Res.string.repeat_mode_one),
                                        repeatAll = stringResource(Res.string.repeat_mode_all),
                                    ),
                                isPlaying = state.isPlaying,
                                isShuffled = state.isShuffled,
                                onShuffleClick = playbackController::toggleShuffle,
                                onSkipPrevious = playbackController::skipToPrevious.takeIf { playbackController.canSkipPrevious },
                                onTogglePlay = playbackController::togglePlayPause,
                                onSkipNext = playbackController::skipToNext.takeIf { playbackController.canSkipNext },
                                repeatMode = state.repeatMode,
                                onRepeatClick = playbackController::toggleRepeat,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            PlayerPrimaryControls(
                                isPlaying = state.isPlaying,
                                playText = stringResource(Res.string.play),
                                pauseText = stringResource(Res.string.pause),
                                previousText = stringResource(Res.string.previous),
                                nextText = stringResource(Res.string.next),
                                onSkipPrevious = playbackController::skipToPrevious.takeIf { playbackController.canSkipPrevious },
                                onTogglePlay = playbackController::togglePlayPause,
                                onSkipNext = playbackController::skipToNext.takeIf { playbackController.canSkipNext },
                                buttonHeight = if (compactHeight) 56.dp else 72.dp,
                                showLabels = true,
                                sideButtonContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                sideButtonContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                centerButtonContainerColor = MaterialTheme.colorScheme.primary,
                                centerButtonContentColor = MaterialTheme.colorScheme.onPrimary,
                                useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Spacer(modifier = Modifier.height(if (compactHeight) 8.dp else 18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth().height(if (compactHeight) 44.dp else 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlayerConnectedButtonGroup(
                                onQueueClick = onOpenQueue,
                                onLyricsClick = onToggleLyrics,
                                isLyricsActive = showLyrics,
                                isQueueActive = false,
                                compact = compactHeight,
                                onShuffleClick =
                                    if (Settings.shared.playerType != PlayerType.VINTAGE) {
                                        playbackController::toggleShuffle
                                    } else {
                                        null
                                    },
                                isShuffled = state.isShuffled,
                                onRepeatClick =
                                    if (Settings.shared.playerType != PlayerType.VINTAGE) {
                                        playbackController::toggleRepeat
                                    } else {
                                        null
                                    },
                                repeatMode = state.repeatMode,
                                onSleepTimerClick = onShowSleepTimer,
                                isSleepTimerActive = sleepTimerState.isActive,
                                sleepTimerProgress = sleepTimerProgress,
                                sleepTimerContentDescription = sleepTimerContentDescription,
                                touchTarget = if (compactHeight) 36.dp else 40.dp,
                                modifier = Modifier,
                            )

                            if (playbackController.supportsVideoPlayback) {
                                val songText = stringResource(Res.string.song)
                                val videoText = stringResource(Res.string.video)
                                val isVideoActive = state.isVideoModeActive
                                val showVideoButton =
                                    shouldShowVideoButton(
                                        isVideoAvailable = state.isVideoAvailable,
                                        songId = song.id,
                                        musicVideoType = song.musicVideoType,
                                    )
                                ButtonGroup(
                                    overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
                                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                                    modifier = Modifier.height(if (compactHeight) 36.dp else 40.dp),
                                ) {
                                    val songSelected = !isVideoActive
                                    customItem(
                                        buttonGroupContent = {
                                            ToggleButton(
                                                checked = songSelected,
                                                onCheckedChange = {
                                                    if (isVideoActive) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        playbackController.toggleVideoMode()
                                                    }
                                                },
                                                shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                                                contentPadding = PaddingValues(0.dp),
                                                colors =
                                                    ToggleButtonDefaults.toggleButtonColors(
                                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                                        contentColor = secondaryContentColor,
                                                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                                                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                                                    ),
                                                modifier = Modifier.size(width = 46.dp, height = if (compactHeight) 36.dp else 40.dp),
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
                                                    if (isVideoActive) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        playbackController.toggleVideoMode()
                                                    }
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
                                                    if (!isVideoActive) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        playbackController.toggleVideoMode()
                                                    }
                                                },
                                                shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                                                contentPadding = PaddingValues(0.dp),
                                                colors =
                                                    ToggleButtonDefaults.toggleButtonColors(
                                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                                        contentColor = secondaryContentColor,
                                                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                                                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                                                        disabledContainerColor =
                                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                                        disabledContentColor = secondaryContentColor.copy(alpha = 0.25f),
                                                    ),
                                                modifier = Modifier.size(width = 46.dp, height = if (compactHeight) 36.dp else 40.dp),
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
                                                    if (!isVideoActive) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        playbackController.toggleVideoMode()
                                                    }
                                                },
                                            )
                                        },
                                    )
                                }
                            }

                            // Right: Cast and Meatballs
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (playbackController.supportsCasting || onCastClick != null) {
                                    FilledIconButton(
                                        onClick = {
                                            if (onCastClick != null) {
                                                onCastClick()
                                            } else {
                                                onOpenCast()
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
                                                        secondaryContentColor
                                                    },
                                            ),
                                        modifier = Modifier.size(if (compactHeight) 36.dp else 40.dp),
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

                                FilledIconButton(
                                    onClick = onShowPlayerMenu,
                                    shape = CircleShape,
                                    colors =
                                        IconButtonDefaults.filledIconButtonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            contentColor = contentColor,
                                        ),
                                    modifier = Modifier.size(if (compactHeight) 36.dp else 40.dp),
                                ) {
                                    Icon(
                                        imageVector = MetrolistIcons.Default.MoreVert,
                                        contentDescription = stringResource(Res.string.more_options),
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

@Composable
private fun ActiveLyricsLine(
    lyrics: List<LyricsEntry>,
    timingOffsetMs: Int,
    isPlaying: Boolean,
    currentPosition: Long,
    songId: String?,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val showLyrics = Settings.shared.showLyricsOnPlayer
    val lyricsPosition = rememberSmoothLyricsPosition(currentPosition, isPlaying, songId) - timingOffsetMs

    val currentLineIndex =
        remember(lyrics, lyricsPosition) {
            LyricsUtils.findCurrentLineIndex(lyrics, lyricsPosition)
        }

    val currentLine = if (showLyrics) lyrics.getOrNull(currentLineIndex) else null
    val nextLine = if (showLyrics) lyrics.getOrNull(currentLineIndex + 1) else null

    val lineEndTime =
        currentLine?.let {
            LyricsUtils.getLineEndTime(it, nextLine)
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
            modifier = Modifier.padding(top = 16.dp).fillMaxWidth().clickable { onClick() },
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
                                romanizedWords = if (romanizeAsMain) line.words else line.romanizedWords,
                                romanizedText = if (romanizeAsMain) line.text else line.romanizedText,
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
private fun LyricsPlayerBackground(
    playerBackground: PlayerBackgroundStyle,
    thumbnailUrl: String?,
    backgroundColor: Color,
    gradientColorStops: Array<Pair<Float, Color>>,
    alpha: Float,
) {
    if (alpha <= 0f) return
    when (playerBackground) {
        PlayerBackgroundStyle.BLURRED_ARTWORK -> {
            if (thumbnailUrl != null) {
                LyricsBlurredArtworkBackground(
                    thumbnailUrl = thumbnailUrl,
                    alpha = alpha,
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
) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .alpha(alpha),
    ) {
        Box(modifier = Modifier.fillMaxSize().scale(1.6f).blur(80.dp)) {
            AsyncImage(
                url = thumbnailUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.30f)),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .drawBehind {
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
        )
    }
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
