/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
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
import com.metrolist.shared.api.artwork.YouTubeCanvasClip
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.ui.components.LiquidBackground
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.utils.nativeBlurCompat
import com.metrolist.shared.ui.utils.offscreenCompat
import com.metrolist.shared.ui.utils.supportsNativeBlur
import com.metrolist.shared.ui.utils.toImageBitmap
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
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

@Composable
internal fun LyricsPlayerBackground(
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
internal fun FullscreenThumbnailBackground(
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
    crossfadeNextThumbnailUrl: String? = null,
    artworkCrossfadeProgress: Float = 0f,
) {
    if (isLandscape) {
        LandscapeFullscreenThumbnailBackground(
            thumbnailUrl = thumbnailUrl,
            playerBackground = playerBackground,
            backgroundColor = backgroundColor,
            gradientColorStops = gradientColorStops,
            alpha = alpha,
            reduceVisualEffects = reduceVisualEffects,
            animatedCoverUrl = animatedCoverUrl,
            animatedCoverHeaders = animatedCoverHeaders,
            animatedCoverPlaybackResource = animatedCoverPlaybackResource,
            animatedCoverClips = animatedCoverClips,
            useActualDurationForAnimatedCoverClips = useActualDurationForAnimatedCoverClips,
            onAnimatedCoverError = onAnimatedCoverError,
            crossfadeNextThumbnailUrl = crossfadeNextThumbnailUrl,
            artworkCrossfadeProgress = artworkCrossfadeProgress,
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
                    nextArtworkUrl = crossfadeNextThumbnailUrl,
                    progress = artworkCrossfadeProgress,
                    modifier = Modifier.fillMaxSize(),
                    reduceVisualEffects = reduceVisualEffects,
                )
            }

            PlayerBackgroundStyle.ANIMATED_GRADIENT,
            PlayerBackgroundStyle.SOLID,
            PlayerBackgroundStyle.BLURRED_ARTWORK,
            -> {}
        }

        val isQueueCrossfading = crossfadeNextThumbnailUrl != null && artworkCrossfadeProgress > 0f
        var lastCompletedCrossfadeThumbnail by remember { mutableStateOf<String?>(null) }
        if (isQueueCrossfading && artworkCrossfadeProgress >= 0.95f) {
            lastCompletedCrossfadeThumbnail = crossfadeNextThumbnailUrl
        } else if (!isQueueCrossfading && thumbnailUrl != lastCompletedCrossfadeThumbnail) {
            lastCompletedCrossfadeThumbnail = null
        }
        val skipReanimation = thumbnailUrl == lastCompletedCrossfadeThumbnail

        val currentCanvasAlpha =
            if (isQueueCrossfading) {
                cos(artworkCrossfadeProgress.coerceIn(0f, 1f) * (PI.toFloat() / 2f)).coerceIn(0f, 1f)
            } else if (lastCompletedCrossfadeThumbnail != null && thumbnailUrl != lastCompletedCrossfadeThumbnail) {
                0f
            } else {
                1f
            }

        Crossfade(
            targetState = thumbnailUrl,
            animationSpec = if (skipReanimation) tween(0) else tween(500, easing = M3EmphasizedEasing),
            label = "artworkCrossfade",
        ) { currentUrl ->
            val artworkBitmap = rememberFullscreenArtworkBitmap(currentUrl, reduceVisualEffects)
            if (artworkBitmap != null) {
                Box(modifier = Modifier.fillMaxSize().alpha(currentCanvasAlpha)) {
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
                                BLURRED_ARTWORK_SCRIM_ALPHA
                            } else {
                                0f
                            },
                        reduceVisualEffects = reduceVisualEffects,
                    )
                }
            }
        }
        if (isQueueCrossfading) {
            val nextArtworkBitmap = rememberFullscreenArtworkBitmap(crossfadeNextThumbnailUrl, reduceVisualEffects)
            if (nextArtworkBitmap != null) {
                val nextCanvasAlpha =
                    sin(artworkCrossfadeProgress.coerceIn(0f, 1f) * (PI.toFloat() / 2f)).coerceIn(0f, 1f)
                Box(modifier = Modifier.fillMaxSize().alpha(nextCanvasAlpha)) {
                    if (playerBackground == PlayerBackgroundStyle.BLURRED_ARTWORK && nativeBlur) {
                        FullscreenBlurredBackdropCanvas(
                            artwork = nextArtworkBitmap,
                            scrimAlpha = BLURRED_ARTWORK_SCRIM_ALPHA,
                            reduceVisualEffects = reduceVisualEffects,
                        )
                    }

                    FullscreenSharpArtworkCanvas(
                        artwork = nextArtworkBitmap,
                        mirrorSeamFraction = mirrorSeam,
                        alphaMask = artworkFadeMask,
                    )
                }
            }
        }

        AnimatedContent(
            targetState = animatedCoverUrl,
            transitionSpec = {
                fadeIn(animationSpec = tween(400, easing = M3EmphasizedEasing)) togetherWith
                    fadeOut(animationSpec = tween(350, easing = M3EmphasizedEasing))
            },
            label = "fullscreenArtworkAnimatedCover",
        ) { coverUrl ->
            if (coverUrl != null) {
                AnimatedCoverVideo(
                    url = coverUrl,
                    headers = animatedCoverHeaders,
                    playbackResource = animatedCoverPlaybackResource,
                    clips = animatedCoverClips,
                    useActualDurationForClips = useActualDurationForAnimatedCoverClips,
                    onError = { onAnimatedCoverError(coverUrl) },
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
    animatedCoverUrl: String? = null,
    animatedCoverHeaders: Map<String, String> = emptyMap(),
    animatedCoverPlaybackResource: PlaybackResource? = null,
    animatedCoverClips: List<YouTubeCanvasClip> = emptyList(),
    useActualDurationForAnimatedCoverClips: Boolean = false,
    onAnimatedCoverError: (String) -> Unit = {},
    crossfadeNextThumbnailUrl: String? = null,
    artworkCrossfadeProgress: Float = 0f,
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
                nextArtworkUrl = crossfadeNextThumbnailUrl,
                progress = artworkCrossfadeProgress,
                modifier = Modifier.fillMaxSize(),
                reduceVisualEffects = reduceVisualEffects,
            )
        }

        val isLandscapeQueueCrossfading = crossfadeNextThumbnailUrl != null && artworkCrossfadeProgress > 0f
        var lastLandscapeCompletedCrossfade by remember { mutableStateOf<String?>(null) }
        if (isLandscapeQueueCrossfading && artworkCrossfadeProgress >= 0.95f) {
            lastLandscapeCompletedCrossfade = crossfadeNextThumbnailUrl
        } else if (!isLandscapeQueueCrossfading && thumbnailUrl != lastLandscapeCompletedCrossfade) {
            lastLandscapeCompletedCrossfade = null
        }
        val skipLandscapeReanimation = thumbnailUrl == lastLandscapeCompletedCrossfade

        val currentLandscapeAlpha =
            if (isLandscapeQueueCrossfading) {
                cos(artworkCrossfadeProgress.coerceIn(0f, 1f) * (PI.toFloat() / 2f)).coerceIn(0f, 1f)
            } else if (lastLandscapeCompletedCrossfade != null && thumbnailUrl != lastLandscapeCompletedCrossfade) {
                0f
            } else {
                1f
            }

        Crossfade(
            targetState = thumbnailUrl,
            animationSpec = if (skipLandscapeReanimation) tween(0) else tween(500, easing = M3EmphasizedEasing),
            label = "artworkCrossfade",
        ) { currentUrl ->
            val artworkBitmap = rememberFullscreenArtworkBitmap(currentUrl, reduceVisualEffects)
            if (artworkBitmap != null) {
                Box(modifier = Modifier.fillMaxSize().alpha(currentLandscapeAlpha)) {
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
        }
        if (isLandscapeQueueCrossfading) {
            val nextArtworkBitmap = rememberFullscreenArtworkBitmap(crossfadeNextThumbnailUrl, reduceVisualEffects)
            if (nextArtworkBitmap != null) {
                val nextLandscapeAlpha =
                    sin(artworkCrossfadeProgress.coerceIn(0f, 1f) * (PI.toFloat() / 2f)).coerceIn(0f, 1f)
                Box(modifier = Modifier.fillMaxSize().alpha(nextLandscapeAlpha)) {
                    if (playerBackground == PlayerBackgroundStyle.BLURRED_ARTWORK) {
                        FullscreenBlurredBackdropCanvas(
                            artwork = nextArtworkBitmap,
                            scrimAlpha = BLURRED_ARTWORK_FULL_SCRIM_ALPHA,
                            reduceVisualEffects = reduceVisualEffects,
                        )
                    } else if (playerBackground == PlayerBackgroundStyle.LIQUID) {
                        FullscreenBlurredBackdropCanvas(
                            artwork = nextArtworkBitmap,
                            scrimAlpha = BLURRED_ARTWORK_SCRIM_ALPHA,
                            reduceVisualEffects = reduceVisualEffects,
                        )
                    } else {
                        FullscreenArtworkBackdropCanvas(
                            artwork = nextArtworkBitmap,
                            scrimAlpha = LANDSCAPE_FULLSCREEN_ARTWORK_BACKDROP_SCRIM_ALPHA,
                        )
                    }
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

        AnimatedContent(
            targetState = animatedCoverUrl,
            transitionSpec = {
                fadeIn(animationSpec = tween(400, easing = M3EmphasizedEasing)) togetherWith
                    fadeOut(animationSpec = tween(350, easing = M3EmphasizedEasing))
            },
            label = "landscapeFullscreenArtworkAnimatedCover",
        ) { coverUrl ->
            if (coverUrl != null) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .clipToBounds(),
                ) {
                    AnimatedCoverVideo(
                        url = coverUrl,
                        headers = animatedCoverHeaders,
                        playbackResource = animatedCoverPlaybackResource,
                        clips = animatedCoverClips,
                        useActualDurationForClips = useActualDurationForAnimatedCoverClips,
                        onError = { onAnimatedCoverError(coverUrl) },
                        modifier = Modifier.fillMaxSize(),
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
    reduceVisualEffects: Boolean,
): ImageBitmap? {
    val context = LocalPlatformContext.current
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

internal const val FULLSCREEN_TITLE_TRANSITION_OFFSET_FRACTION = 0.08f
internal const val FULLSCREEN_MIN_FADE_SPAN_FRACTION = 0.18f
internal val LandscapePlayerHorizontalPadding = 28.dp
internal val LandscapePlayerVerticalPadding = 20.dp
internal val LandscapePlayerPaneGap = 56.dp
internal val LandscapePlayerArtworkSize = 392.dp
internal val LandscapePlayerArtworkCornerRadius = 28.dp
private const val LANDSCAPE_FULLSCREEN_ARTWORK_BACKDROP_SCRIM_ALPHA = 0.48f
internal const val PLAYER_BACKGROUND_BLUR_RADIUS_PX = 100f
internal const val PLAYER_BACKGROUND_REDUCED_BLUR_RADIUS_PX = 36f
private const val LYRICS_BACKGROUND_BLUR_RADIUS_PX = 180f
private const val LYRICS_BACKGROUND_REDUCED_BLUR_RADIUS_PX = 56f
private val FullscreenBackdropBlurRadius = 48.dp
private val FullscreenBottomBlurRadius = 96.dp
private val FullscreenReducedBlurRadius = 32.dp
private const val BLURRED_ARTWORK_SCRIM_ALPHA = 0.12f
internal const val BLURRED_ARTWORK_FULL_SCRIM_ALPHA = 0.30f
internal const val LEGACY_BLUR_FALLBACK_SCRIM_ALPHA = 0.56f
private val M3EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Vertical gradient behind the player; [animate] slowly cycles through [colors]. */
@Composable
fun PlayerGradientBackground(
    colors: List<Color>,
    animate: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {},
) {
    val stops = rememberAnimatedGradientStops(remember(colors) { playerGradientStops(colors) }, animate)
    Box(modifier.fillMaxSize().then(if (stops.isEmpty()) Modifier else Modifier.background(Brush.verticalGradient(colorStops = stops)))) {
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
): Array<Pair<Float, Color>> {
    if (!animate) return gradientColorStops
    if (gradientColorStops.size < 2) return gradientColorStops

    val colors = remember(gradientColorStops) { gradientColorStops.map { it.second } }
    var gradientPhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(colors) {
        var lastUpdateTime = withFrameMillis { it }
        while (true) {
            delay(50.milliseconds)
            // Frame clock suspends while the activity is stopped, so the loop idles in the background.
            val updateTime = withFrameMillis { it }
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
        return interpolatePlayerGradientColor(start, stop, fraction)
    }

    return arrayOf(
        0.0f to colorAt(0),
        0.5f to colorAt(1),
        1.0f to colorAt(2),
    )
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
