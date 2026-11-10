/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Scale
import com.metrolist.shared.api.artwork.YouTubeCanvasClip
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.ui.components.BlurredArtworkBackground
import com.metrolist.shared.ui.components.LiquidBackground
import com.metrolist.shared.ui.components.LocalVisualWorkActive
import com.metrolist.shared.ui.components.PrefetchPlayerArtwork
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.theme.uiEnhanced
import com.metrolist.shared.ui.utils.artworkHorizontalProgressiveBlur
import com.metrolist.shared.ui.utils.artworkVerticalProgressiveBlur
import com.metrolist.shared.ui.utils.nativeBlurCompat
import com.metrolist.shared.ui.utils.rememberBlurredBackdropImage
import com.metrolist.shared.ui.utils.supportsNativeBlur
import com.metrolist.shared.ui.utils.toImageBitmap
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

internal fun lerp(
    start: Float,
    stop: Float,
    fraction: Float,
): Float = start + fraction * (stop - start)

internal data class FullscreenTransitionBounds(
    val bottomTransitionStartFraction: Float,
    val bottomTransitionEndFraction: Float,
)

@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun PlayerBackgroundArtwork(
    thumbnailUrl: String,
    artworkCrossfade: PlayerArtworkCrossfade,
    content: @Composable (String) -> Unit,
) {
    val prepared = LocalPlayerTrackArtwork.current
    val transitionState = remember { SeekableTransitionState(thumbnailUrl) }
    val transition = rememberTransition(transitionState)
    LaunchedEffect(thumbnailUrl, artworkCrossfade.nextArtworkUrl, artworkCrossfade.progress) {
        when (val next = playerBackgroundTransition(thumbnailUrl, transitionState.targetState, artworkCrossfade)) {
            is PlayerBackgroundTransition.Animate -> transitionState.animateTo(next.artworkUrl)
            is PlayerBackgroundTransition.Snap -> transitionState.snapTo(next.artworkUrl)
            is PlayerBackgroundTransition.Seek -> transitionState.seekTo(next.fraction, next.artworkUrl)
        }
    }
    transition.Crossfade(
        modifier = Modifier.fillMaxSize(),
        animationSpec = tween(500, easing = LinearEasing),
    ) { currentUrl ->
        // Keep each fading layer's decoded cover instead of requesting the outgoing artwork again.
        var retained by remember { mutableStateOf<PlayerTrackArtwork?>(null) }
        retained = retainPlayerBackgroundArtwork(currentUrl, prepared, retained)
        CompositionLocalProvider(LocalPlayerTrackArtwork provides retained) {
            content(currentUrl)
        }
    }
}

@Composable
internal fun LyricsPlayerBackground(
    playerBackground: PlayerBackgroundStyle,
    thumbnailUrl: String?,
    backgroundColor: Color,
    gradientColorStops: Array<Pair<Float, Color>>,
    alpha: Float,
    artworkCrossfade: PlayerArtworkCrossfade = PlayerArtworkCrossfade(),
) {
    if (alpha <= 0f) return

    when (playerBackground) {
        PlayerBackgroundStyle.BLURRED_ARTWORK -> {
            if (thumbnailUrl != null) {
                PlayerBackgroundArtwork(thumbnailUrl, artworkCrossfade) { currentUrl ->
                    PlayerBlurredArtworkBackground(
                        thumbnailUrl = currentUrl,
                        alpha = alpha,
                    )
                }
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
                        .drawBehind {
                            drawRect(
                                if (gradientColorStops.isNotEmpty()) {
                                    Brush.verticalGradient(
                                        colorStops = stops(),
                                    )
                                } else {
                                    Brush.verticalGradient(listOf(backgroundColor, backgroundColor))
                                },
                            )
                        }.background(Color.Black.copy(alpha = 0.2f)),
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
                    animate = LocalPlayerBackgroundAnimating.current,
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
internal fun PlayerBlurredArtworkBackground(
    thumbnailUrl: String,
    alpha: Float,
    isLyricsVisible: Boolean = true,
) {
    val density = LocalDensity.current
    val playerBackgroundBlurRadiusPx = with(density) { 150.dp.toPx() }
    val lyricsBackgroundBlurRadiusPx = with(density) { 180.dp.toPx() }
    BlurredArtworkBackground(
        url = thumbnailUrl,
        modifier = Modifier.fillMaxSize(),
        blurRadiusPx = if (isLyricsVisible) lyricsBackgroundBlurRadiusPx else playerBackgroundBlurRadiusPx,
        scrimAlpha = 0.3f,
        lyricsGradient = isLyricsVisible,
        pendingScrimAlpha = 0.5f,
    )
}

@Composable
internal fun FullscreenThumbnailBackground(
    thumbnailUrl: String,
    playerBackground: PlayerBackgroundStyle,
    backgroundColor: Color,
    gradientColorStops: Array<Pair<Float, Color>>,
    alpha: Float,
    transitionBounds: FullscreenTransitionBounds?,
    isLandscape: Boolean,
    animatedCoverUrl: String? = null,
    animatedCoverHeaders: Map<String, String> = emptyMap(),
    animatedCoverPlaybackResource: PlaybackResource? = null,
    animatedCoverClips: List<YouTubeCanvasClip> = emptyList(),
    animatedCoverCacheKey: String? = null,
    animatedCoverVideoBytes: ByteArray? = null,
    onAnimatedCoverError: (String) -> Unit = {},
    canvasContent: (@Composable (Modifier, ((ImageBitmap?) -> Unit)?) -> Unit)? = null,
    canvasReady: Boolean = false,
    canvasKey: Pair<String, String>? = null,
    canvasTall: Boolean = false,
    artworkCrossfade: PlayerArtworkCrossfade = PlayerArtworkCrossfade(),
    isVideoExpected: Boolean = false,
) {
    if (isLandscape) {
        LandscapeFullscreenThumbnailBackground(
            thumbnailUrl = thumbnailUrl,
            playerBackground = playerBackground,
            backgroundColor = backgroundColor,
            gradientColorStops = gradientColorStops,
            alpha = alpha,
            animatedCoverUrl = animatedCoverUrl,
            animatedCoverHeaders = animatedCoverHeaders,
            animatedCoverPlaybackResource = animatedCoverPlaybackResource,
            animatedCoverClips = animatedCoverClips,
            animatedCoverCacheKey = animatedCoverCacheKey,
            animatedCoverVideoBytes = animatedCoverVideoBytes,
            onAnimatedCoverError = onAnimatedCoverError,
            canvasContent = canvasContent,
            canvasReady = canvasReady,
            canvasKey = canvasKey,
            artworkCrossfade = artworkCrossfade,
            isVideoExpected = isVideoExpected,
        )
        return
    }

    var coverReady by remember(thumbnailUrl, animatedCoverUrl) { mutableStateOf(false) }
    var canvasFrame by remember(animatedCoverUrl, canvasKey, canvasContent != null) { mutableStateOf<ImageBitmap?>(null) }
    val videoVisible by key(thumbnailUrl, canvasKey, animatedCoverUrl) {
        animateFloatAsState(if (canvasReady || coverReady) 1f else 0f, tween(CANVAS_CROSSFADE_DURATION_MS))
    }

    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .alpha(alpha)
                .background(Color.Black),
    ) {
        val containerWidth = maxWidth
        val containerHeight = maxHeight
        val density = LocalDensity.current
        val fullWidthPx = with(density) { containerWidth.toPx() }
        val fullHeightPx = with(density) { containerHeight.toPx() }

        val squareSidePx = with(density) { containerWidth.roundToPx().coerceAtLeast(1) }
        val hasVideo = isVideoExpected || animatedCoverUrl != null || canvasContent != null
        val artTopPx = 0f
        val artBottomPx = fullWidthPx * (4f / 3f)
        val artworkSize = IntSize(squareSidePx, artBottomPx.roundToInt().coerceAtLeast(1))

        val statusBarTop =
            maxOf(
                WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
                WindowInsets.systemBars.asPaddingValues().calculateTopPadding(),
            )

        // Atmospheric curved alpha fade mask: gentle optical lens arc across the bottom edge
        val fadeLeadPx = with(density) { 48.dp.toPx() }
        val fadeTailPx = with(density) { 36.dp.toPx() }
        val fadeStartY = (artBottomPx - fadeLeadPx).coerceAtLeast(0f)
        val fadeEndY = (artBottomPx + fadeTailPx).coerceAtMost(fullHeightPx)

        val verticalFadeMask =
            remember(fadeStartY, fadeEndY, fullWidthPx) {
                val arcOriginY = -fullWidthPx * 2.2f
                val arcCenter = Offset(fullWidthPx / 2f, arcOriginY)
                val innerRadius = (fadeStartY - arcOriginY).coerceAtLeast(1f)
                val outerRadius = (fadeEndY - arcOriginY).coerceAtLeast(innerRadius + 1f)
                val rRatio = (innerRadius / outerRadius).coerceIn(0f, 0.99f)
                val span = 1f - rRatio

                val stops =
                    Array(16) { i ->
                        val t = i / 15f
                        val factor = t * t * t * (t * (t * 6f - 15f) + 10f)
                        val alpha = (1f - factor).coerceIn(0f, 1f)
                        (rRatio + span * t) to Color.Black.copy(alpha = alpha)
                    }

                Brush.radialGradient(
                    colorStops =
                        arrayOf(
                            0.00f to Color.Black,
                            *stops,
                            1.00f to Color.Transparent,
                        ),
                    center = arcCenter,
                    radius = outerRadius,
                )
            }

        val ambientStops =
            remember(gradientColorStops, backgroundColor) {
                if (gradientColorStops.isNotEmpty()) {
                    val topColor = gradientColorStops.first().second
                    val midColor =
                        if (gradientColorStops.size > 1) {
                            gradientColorStops[1].second
                        } else {
                            topColor
                        }
                    val bottomColor = gradientColorStops.last().second
                    arrayOf(
                        0.00f to topColor,
                        0.40f to topColor,
                        0.68f to midColor,
                        1.00f to bottomColor,
                    )
                } else {
                    arrayOf(
                        0.00f to backgroundColor,
                        0.40f to backgroundColor,
                        0.70f to backgroundColor.copy(alpha = 0.7f),
                        1.00f to Color.Black,
                    )
                }
            }

        if (playerBackground == PlayerBackgroundStyle.LIQUID) {
            LiquidBackground(
                artworkUrl = thumbnailUrl,
                modifier = Modifier.fillMaxSize(),
                animate = LocalPlayerBackgroundAnimating.current,
            )
        } else {
            val stops =
                rememberAnimatedGradientStops(
                    gradientColorStops = ambientStops,
                    animate = playerBackground == PlayerBackgroundStyle.ANIMATED_GRADIENT,
                )
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind { drawRect(Brush.verticalGradient(colorStops = stops())) },
            )
        }

        PlayerBackgroundArtwork(thumbnailUrl, artworkCrossfade) { currentUrl ->
            val artworkBitmap = rememberFullscreenArtworkBitmap(currentUrl, artworkSize)
            val backdropBitmap = canvasFrame ?: artworkBitmap
            if (backdropBitmap != null) {
                FullscreenEnlargedStretchedBackdropCanvas(
                    artwork = backdropBitmap,
                    fullWidthPx = fullWidthPx,
                    fullHeightPx = fullHeightPx,
                    artBottomPx = artBottomPx,
                )
            }

            if (!hasVideo) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                drawRect(brush = verticalFadeMask, blendMode = BlendMode.DstIn)
                            },
                ) {
                    val staticModifier =
                        Modifier
                            .fillMaxWidth()
                            .height(with(density) { artBottomPx.toDp() })
                            .align(Alignment.TopCenter)
                            .artworkVerticalProgressiveBlur(
                                bottomStartFraction = 0.72f,
                                bottomEndFraction = 1.0f,
                                maxRadius = 48.dp,
                            )
                    if (artworkBitmap != null) {
                        FullscreenSharpArtworkCanvas(
                            artwork = artworkBitmap,
                            fullWidthPx = fullWidthPx,
                            artBottomPx = artBottomPx,
                            modifier = staticModifier,
                        )
                    } else {
                        AsyncImage(
                            url = currentUrl,
                            contentDescription = null,
                            modifier = staticModifier,
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
            }
        }

        if (animatedCoverUrl != null || canvasContent != null) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            this.alpha = if (canvasContent != null) 1f else videoVisible
                            compositingStrategy = CompositingStrategy.Offscreen
                        }.drawWithContent {
                            drawContent()
                            drawRect(brush = verticalFadeMask, blendMode = BlendMode.DstIn)
                        },
            ) {
                val videoModifier =
                    Modifier
                        .fillMaxWidth()
                        .height(with(density) { artBottomPx.toDp() })
                        .align(Alignment.TopCenter)
                        .artworkVerticalProgressiveBlur(
                            bottomStartFraction = 0.72f,
                            bottomEndFraction = 1.0f,
                            maxRadius = 48.dp,
                        )
                if (canvasContent != null) {
                    canvasContent(videoModifier) { canvasFrame = it }
                } else if (animatedCoverUrl != null) {
                    AnimatedCoverVideo(
                        url = animatedCoverUrl,
                        cacheKey = animatedCoverCacheKey,
                        videoBytes = animatedCoverVideoBytes,
                        headers = animatedCoverHeaders,
                        playbackResource = animatedCoverPlaybackResource,
                        clips = animatedCoverClips,
                        onError = {
                            coverReady = false
                            onAnimatedCoverError(animatedCoverUrl)
                        },
                        onReadyChanged = { coverReady = it },
                        modifier = videoModifier,
                        onFrame = { canvasFrame = it },
                    )
                }
            }
        }

        // Bottom darkening gradient to maintain Apple Music-style contrast for playback controls
        Box(
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.48f)
                    .background(
                        Brush.verticalGradient(
                            colorStops =
                                arrayOf(
                                    0.0f to Color.Transparent,
                                    0.45f to Color.Black.copy(alpha = 0.20f),
                                    0.75f to Color.Black.copy(alpha = 0.50f),
                                    1.0f to Color.Black.copy(alpha = 0.75f),
                                ),
                        ),
                    ),
        )

        // Subtle top gradient for status bar icons (clock, notifications, battery)
        if (statusBarTop > 0.dp) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(statusBarTop + 20.dp)
                        .background(
                            Brush.verticalGradient(
                                colorStops =
                                    arrayOf(
                                        0.0f to Color.Black.copy(alpha = 0.40f),
                                        0.65f to Color.Black.copy(alpha = 0.14f),
                                        1.0f to Color.Transparent,
                                    ),
                            ),
                        ),
            )
        }
    }
}

@Composable
private fun LandscapeFullscreenThumbnailBackground(
    thumbnailUrl: String,
    playerBackground: PlayerBackgroundStyle,
    backgroundColor: Color,
    gradientColorStops: Array<Pair<Float, Color>>,
    alpha: Float,
    animatedCoverUrl: String? = null,
    animatedCoverHeaders: Map<String, String> = emptyMap(),
    animatedCoverPlaybackResource: PlaybackResource? = null,
    animatedCoverClips: List<YouTubeCanvasClip> = emptyList(),
    animatedCoverCacheKey: String? = null,
    animatedCoverVideoBytes: ByteArray? = null,
    onAnimatedCoverError: (String) -> Unit = {},
    canvasContent: (@Composable (Modifier, ((ImageBitmap?) -> Unit)?) -> Unit)? = null,
    canvasReady: Boolean = false,
    canvasKey: Pair<String, String>? = null,
    artworkCrossfade: PlayerArtworkCrossfade = PlayerArtworkCrossfade(),
    isVideoExpected: Boolean = false,
) {
    var coverReady by remember(thumbnailUrl, animatedCoverUrl) { mutableStateOf(false) }
    var canvasFrame by remember(animatedCoverUrl, canvasKey, canvasContent != null) { mutableStateOf<ImageBitmap?>(null) }
    val videoVisible by key(thumbnailUrl, canvasKey, animatedCoverUrl) {
        animateFloatAsState(if (canvasReady || coverReady) 1f else 0f, tween(CANVAS_CROSSFADE_DURATION_MS))
    }
    val hasVideo = isVideoExpected || animatedCoverUrl != null || canvasContent != null

    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .alpha(alpha)
                .background(backgroundColor),
    ) {
        val density = LocalDensity.current
        val fullWidthPx = with(density) { maxWidth.roundToPx().coerceAtLeast(1) }
        val fullHeightPx = with(density) { maxHeight.roundToPx().coerceAtLeast(1) }
        val artworkSize = IntSize(fullWidthPx, fullHeightPx)

        if (playerBackground == PlayerBackgroundStyle.GRADIENT || playerBackground == PlayerBackgroundStyle.ANIMATED_GRADIENT) {
            val stops = rememberAnimatedGradientStops(gradientColorStops, playerBackground == PlayerBackgroundStyle.ANIMATED_GRADIENT)
            if (gradientColorStops.isNotEmpty()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawBehind { drawRect(Brush.horizontalGradient(colorStops = stops())) },
                )
            }
        } else if (playerBackground == PlayerBackgroundStyle.LIQUID) {
            LiquidBackground(
                artworkUrl = thumbnailUrl,
                modifier = Modifier.fillMaxSize(),
                animate = LocalPlayerBackgroundAnimating.current,
            )
        }

        val artWidth = (maxHeight * 1.10f).coerceAtMost(maxWidth * 0.55f)
        val artWidthPx = with(density) { artWidth.toPx() }

        PlayerBackgroundArtwork(thumbnailUrl, artworkCrossfade) { currentUrl ->
            val artworkBitmap = rememberFullscreenArtworkBitmap(currentUrl, artworkSize)
            val backdropBitmap = canvasFrame ?: artworkBitmap
            if (backdropBitmap != null) {
                val bw = backdropBitmap.width.toFloat()
                val bh = backdropBitmap.height.toFloat()
                val cropOverride =
                    if (bw > 0f && bh > 0f) {
                        val scale = maxOf(fullWidthPx.toFloat() / bw, fullHeightPx.toFloat() / bh)
                        val imgW = bw * scale
                        val imgH = bh * scale
                        floatArrayOf(
                            (fullWidthPx.toFloat() - imgW) / 2f,
                            (fullHeightPx.toFloat() - imgH) / 2f,
                            imgW,
                            imgH,
                        )
                    } else {
                        null
                    }
                FullscreenBlurredBackdropCanvas(
                    artwork = backdropBitmap,
                    blurRadius = FullscreenBackdropBlurRadius,
                    scrimAlpha = 0.10f,
                    cropOverride = cropOverride,
                )
            }
        }

        // Subtle gradient on the far right to maintain contrast for playback controls
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colorStops =
                                arrayOf(
                                    0.0f to Color.Transparent,
                                    0.50f to Color.Transparent,
                                    0.78f to Color.Black.copy(alpha = 0.12f),
                                    1.0f to Color.Black.copy(alpha = 0.22f),
                                ),
                        ),
                    ),
        )

        // Subtle top gradient for status bar icons (clock, notifications, battery)
        val statusBarFadeHeight = WindowInsets.systemBars.asPaddingValues().calculateTopPadding() + 24.dp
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
                                    0.0f to Color.Black.copy(alpha = 0.35f),
                                    0.60f to Color.Black.copy(alpha = 0.12f),
                                    1.0f to Color.Transparent,
                                ),
                        ),
                    ),
        )

        val fadeStartFraction = 0.85f
        val fadeEndFraction = 1.0f
        val artworkFadeMask =
            remember(fadeStartFraction, fadeEndFraction) {
                Brush.horizontalGradient(
                    colorStops =
                        arrayOf(
                            0.00f to Color.Black,
                            fadeStartFraction to Color.Black,
                            0.89f to Color.Black.copy(alpha = 0.90f),
                            0.94f to Color.Black.copy(alpha = 0.60f),
                            0.97f to Color.Black.copy(alpha = 0.25f),
                            fadeEndFraction to Color.Transparent,
                        ),
                )
            }

        Box(
            modifier =
                Modifier
                    .fillMaxHeight()
                    .width(artWidth)
                    .align(Alignment.CenterStart)
                    .artworkHorizontalProgressiveBlur(
                        leftStartFraction = 0f,
                        leftEndFraction = 0f,
                        rightStartFraction = 0.82f,
                        rightEndFraction = 0.98f,
                        maxRadius = 36.dp,
                    ),
        ) {
            PlayerBackgroundArtwork(thumbnailUrl, artworkCrossfade) { currentUrl ->
                if (hasVideo) {
                    val videoReady = (canvasContent != null && canvasReady) || (animatedCoverUrl != null && coverReady)
                    if (!videoReady) {
                        AsyncImage(
                            url = currentUrl,
                            contentDescription = null,
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                    .drawWithContent {
                                        drawContent()
                                        drawRect(brush = artworkFadeMask, blendMode = BlendMode.DstIn)
                                    },
                            contentScale = ContentScale.Crop,
                        )
                    }
                } else {
                    AsyncImage(
                        url = currentUrl,
                        contentDescription = null,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                .drawWithContent {
                                    drawContent()
                                    drawRect(brush = artworkFadeMask, blendMode = BlendMode.DstIn)
                                },
                        contentScale = ContentScale.Crop,
                    )
                }
            }

            if (animatedCoverUrl != null || canvasContent != null) {
                val videoModifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            this.alpha = if (canvasContent != null) 1f else videoVisible
                            compositingStrategy = CompositingStrategy.Offscreen
                        }.drawWithContent {
                            drawContent()
                            drawRect(brush = artworkFadeMask, blendMode = BlendMode.DstIn)
                        }
                if (canvasContent != null) {
                    canvasContent(videoModifier) { canvasFrame = it }
                } else if (animatedCoverUrl != null) {
                    AnimatedCoverVideo(
                        url = animatedCoverUrl,
                        cacheKey = animatedCoverCacheKey,
                        videoBytes = animatedCoverVideoBytes,
                        headers = animatedCoverHeaders,
                        playbackResource = animatedCoverPlaybackResource,
                        clips = animatedCoverClips,
                        onError = {
                            coverReady = false
                            onAnimatedCoverError(animatedCoverUrl)
                        },
                        onReadyChanged = { coverReady = it },
                        modifier = videoModifier,
                        onFrame = { canvasFrame = it },
                    )
                }
            }
        }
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
    targetSize: IntSize,
): ImageBitmap? {
    LocalPlayerTrackArtwork.current?.takeIf { it.url == thumbnailUrl }?.let { return it.bitmap }
    val context = LocalPlatformContext.current
    var artwork by remember { mutableStateOf<ImageBitmap?>(null) }

    val request =
        remember(context, thumbnailUrl, targetSize) {
            ImageRequest
                .Builder(context)
                .data(thumbnailUrl)
                .size(targetSize.width, targetSize.height)
                .scale(Scale.FILL)
                .build()
        }
    PrefetchPlayerArtwork(request, targetSize)
    LaunchedEffect(request) {
        val loaded =
            withContext(Dispatchers.IO) {
                val result = runCatching { SingletonImageLoader.get(context).execute(request) }.getOrNull()
                (result as? SuccessResult)?.image?.toImageBitmap()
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

private fun calculateFullscreenCropTransform(
    imageWidth: Float,
    imageHeight: Float,
    dstWidth: Float,
    dstHeight: Float,
): FullscreenCropTransform {
    if (imageWidth <= 0f || imageHeight <= 0f) {
        return FullscreenCropTransform(0f, 0f, dstWidth, dstHeight)
    }
    val scale = max(dstWidth / imageWidth, dstHeight / imageHeight)
    val width = imageWidth * scale
    val height = imageHeight * scale
    return FullscreenCropTransform(
        offsetX = (dstWidth - width) / 2f,
        offsetY = 0f,
        width = width,
        height = height,
    )
}

private fun DrawScope.drawFullscreenCrop(
    artwork: ImageBitmap,
    transform: FullscreenCropTransform,
) {
    val w = transform.width.roundToInt()
    val h = transform.height.roundToInt()
    val ox = transform.offsetX.roundToInt()
    val oy = transform.offsetY.roundToInt()
    drawImage(
        image = artwork,
        dstOffset = IntOffset(ox, oy),
        dstSize = IntSize(w, h),
    )
}

@Composable
private fun FullscreenSharpArtworkCanvas(
    artwork: ImageBitmap,
    fullWidthPx: Float,
    artBottomPx: Float,
    alphaMask: Brush? = null,
    modifier: Modifier = Modifier,
) {
    val artworkTransform =
        remember(artwork, fullWidthPx, artBottomPx) {
            calculateFullscreenCropTransform(
                imageWidth = artwork.width.toFloat(),
                imageHeight = artwork.height.toFloat(),
                dstWidth = fullWidthPx,
                dstHeight = artBottomPx,
            )
        }
    Box(
        modifier =
            modifier
                .then(
                    if (alphaMask != null) {
                        Modifier
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                drawRect(brush = alphaMask, blendMode = BlendMode.DstIn)
                            }
                    } else {
                        Modifier
                    },
                ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawFullscreenCrop(artwork, artworkTransform)
        }
    }
}

@Composable
private fun FullscreenEnlargedStretchedBackdropCanvas(
    artwork: ImageBitmap,
    fullWidthPx: Float,
    fullHeightPx: Float,
    artBottomPx: Float,
    blurRadius: Dp = FullscreenBackdropBlurRadius,
) {
    val blurredArtwork = rememberBlurredBackdropImage(artwork) ?: artwork
    val blurRadiusPx = with(LocalDensity.current) { blurRadius.toPx() }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .nativeBlurCompat(radiusPx = blurRadiusPx),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (blurredArtwork.width <= 0 || blurredArtwork.height <= 0) return@Canvas
            val bw = blurredArtwork.width.toFloat()
            val bh = blurredArtwork.height.toFloat()

            // 1. Enlarge artwork by 1.25x (Apple Music style backdrop enlargement)
            val zoomFactor = 1.25f
            val enlargedW = fullWidthPx * zoomFactor
            val ox = (fullWidthPx - enlargedW) / 2f
            val scale = enlargedW / bw
            val scaledH = bh * scale

            // The upper part covers from y = 0 to artBottomPx
            // In the source artwork, the top ~88% contains the cover subject;
            // the bottom ~12% is the lower background region.
            val splitFraction = 0.88f
            val srcSplitY = (bh * splitFraction).roundToInt().coerceIn(1, blurredArtwork.height - 1)
            val dstSplitY = (artBottomPx * 0.95f).coerceAtMost(scaledH * splitFraction)

            // Draw enlarged upper artwork
            drawImage(
                image = blurredArtwork,
                srcOffset = IntOffset(0, 0),
                srcSize = IntSize(blurredArtwork.width, srcSplitY),
                dstOffset = IntOffset(ox.roundToInt(), 0),
                dstSize = IntSize(enlargedW.roundToInt(), dstSplitY.roundToInt().coerceAtLeast(1)),
            )

            // Draw stretched bottom: only the bottom strip is stretched heightwise to match screen
            val bottomSliceH = (blurredArtwork.height - srcSplitY).coerceAtLeast(1)
            val stretchH = (fullHeightPx - dstSplitY).roundToInt().coerceAtLeast(1)
            drawImage(
                image = blurredArtwork,
                srcOffset = IntOffset(0, srcSplitY),
                srcSize = IntSize(blurredArtwork.width, bottomSliceH),
                dstOffset = IntOffset(ox.roundToInt(), dstSplitY.roundToInt()),
                dstSize = IntSize(enlargedW.roundToInt(), stretchH),
            )
        }
    }
}

@Composable
private fun FullscreenBlurredBackdropCanvas(
    artwork: ImageBitmap,
    blurRadius: Dp = FullscreenBackdropBlurRadius,
    scrimAlpha: Float = 0f,
    cropOverride: FloatArray? = null,
) {
    BlurredArtworkBackground(
        artwork = artwork,
        modifier = Modifier.fillMaxSize(),
        blurRadiusPx = with(LocalDensity.current) { blurRadius.toPx() },
        scrimAlpha = if (supportsNativeBlur()) scrimAlpha else max(scrimAlpha, 0.34f),
        cropOverride = cropOverride,
    )
}

internal const val FULLSCREEN_TITLE_TRANSITION_OFFSET_FRACTION = 0.08f
internal const val FULLSCREEN_MIN_FADE_SPAN_FRACTION = 0.18f
internal val LandscapePlayerHorizontalPadding = 28.dp
internal val LandscapePlayerVerticalPadding = 20.dp
internal val LandscapePlayerPaneGap = 56.dp
internal val LandscapePlayerArtworkSize = 392.dp
internal const val LANDSCAPE_ARTWORK_HEIGHT_FRACTION = 0.82f
internal const val LANDSCAPE_ARTWORK_CONTROLS_WIDTH_FRACTION = 0.85f
internal val PlayerArtworkCornerRadius = 12.dp
private const val LANDSCAPE_FULLSCREEN_ARTWORK_BACKDROP_SCRIM_ALPHA = 0.48f
private val FullscreenBackdropBlurRadius = 110.dp
private const val BLURRED_ARTWORK_SCRIM_ALPHA = 0.12f
internal const val BLURRED_ARTWORK_FULL_SCRIM_ALPHA = 0.5f
internal const val LEGACY_BLUR_FALLBACK_SCRIM_ALPHA = 0.56f

/** Vertical gradient behind the player; [animate] slowly cycles through [colors]. */
@Composable
fun PlayerGradientBackground(
    colors: List<Color>,
    animate: Boolean,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    content: @Composable () -> Unit = {},
) {
    val stops = rememberAnimatedGradientStops(remember(colors) { playerGradientStops(colors) }, animate, active)
    Box(
        modifier.fillMaxSize().drawBehind {
            val colorStops = stops()
            if (colorStops.isNotEmpty()) drawRect(Brush.verticalGradient(colorStops = colorStops))
        },
    ) {
        content()
    }
}

internal fun playerGradientStops(colors: List<Color>): Array<Pair<Float, Color>> =
    when {
        colors.size >= 3 -> arrayOf(0.0f to colors[0], 0.5f to colors[1], 1.0f to colors[2])
        colors.isNotEmpty() -> arrayOf(0.0f to colors[0], 0.6f to colors[0].copy(alpha = 0.7f), 1.0f to Color.Black)
        else -> emptyArray()
    }

@Composable
internal fun rememberAnimatedGradientStops(
    gradientColorStops: Array<Pair<Float, Color>>,
    animate: Boolean,
    active: Boolean = true,
): () -> Array<Pair<Float, Color>> {
    val transitioningStops =
        gradientColorStops
            .map { (position, color) ->
                val animatedColor by animateColorAsState(color, tween(500))
                position to animatedColor
            }.toTypedArray()
    if (!animate || transitioningStops.size < 2) return { transitioningStops }
    val motionEnabled = LocalPlayerBackgroundAnimating.current && active
    val visibility = LocalVisualWorkActive.current

    val colors = transitioningStops.map { it.second }
    var gradientPhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(colors.size, motionEnabled, visibility) {
        if (!motionEnabled) return@LaunchedEffect
        visibility.collectLatest { shown ->
            if (!shown) return@collectLatest
            var lastUpdateTime = withFrameMillis { it }
            while (true) {
                delay(50.milliseconds)
                val updateTime = withFrameMillis { it }
                val elapsedMillis = (updateTime - lastUpdateTime).coerceIn(0L, 100L)
                gradientPhase = (gradientPhase + elapsedMillis * 0.00025f) % colors.size
                lastUpdateTime = updateTime
            }
        }
    }

    return {
        val baseIndex = gradientPhase.toInt()
        val fraction = gradientPhase - baseIndex

        fun colorAt(offset: Int): Color {
            val start = colors[(baseIndex + offset) % colors.size]
            val stop = colors[(baseIndex + offset + 1) % colors.size]
            return interpolatePlayerGradientColor(start, stop, fraction)
        }

        arrayOf(
            0.0f to colorAt(0),
            0.5f to colorAt(1),
            1.0f to colorAt(2),
        )
    }
}

internal const val ALBUM_ART_SHARED_KEY = "player_album_art"

internal fun Shape.asStaticShape(): Shape =
    object : Shape {
        override fun createOutline(
            size: Size,
            layoutDirection: LayoutDirection,
            density: Density,
        ): Outline = this@asStaticShape.createOutline(size, layoutDirection, density)
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun staticConnectedLeadingButtonShapes(): ToggleButtonShapes {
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
internal fun staticConnectedTrailingButtonShapes(): ToggleButtonShapes {
    val shape = ButtonGroupDefaults.connectedTrailingButtonShape.asStaticShape()
    val pressShape = ButtonGroupDefaults.connectedTrailingButtonPressShape.asStaticShape()
    return ButtonGroupDefaults.connectedTrailingButtonShapes(
        shape = shape,
        pressedShape = pressShape,
        checkedShape = shape,
    )
}
