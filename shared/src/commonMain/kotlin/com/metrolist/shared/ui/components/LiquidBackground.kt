package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import coil3.BitmapImage
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

private val M3EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private data class LayerArt(
    val painter: Painter,
    val pixelWidth: Float?,
    val pixelHeight: Float?,
)

@Composable
fun LiquidBackground(
    artworkUrl: String?,
    modifier: Modifier = Modifier,
    reduceVisualEffects: Boolean = false,
    isLyricsVisible: Boolean = false,
    nextArtworkUrl: String? = null,
    progress: Float = 0f,
) {
    val isHighDpi = LocalDensity.current.density >= 2.625f
    val scaleFactor =
        if (reduceVisualEffects) {
            if (isHighDpi) 72f else 48f
        } else {
            if (isHighDpi) 24f else 16f
        }

    val colorFilter =
        remember(reduceVisualEffects) {
            ColorFilter.colorMatrix(
                ColorMatrix().apply {
                    setToSaturation(if (reduceVisualEffects) 3.5f else 2.5f)
                },
            )
        }

    var slot0Url by remember { mutableStateOf(artworkUrl) }
    var slot1Url by remember { mutableStateOf<String?>(null) }
    var activeSlot by remember { mutableIntStateOf(0) }
    val manualAnimatable = remember { Animatable(1f) }

    val incomingSlot = 1 - activeSlot
    val incomingUrl = if (incomingSlot == 0) slot0Url else slot1Url
    val activeUrl = if (activeSlot == 0) slot0Url else slot1Url

    val effectiveActiveSlot =
        if (artworkUrl != null && artworkUrl == incomingUrl) {
            incomingSlot
        } else {
            activeSlot
        }

    val isQueueCrossfading = nextArtworkUrl != null && progress > 0f

    LaunchedEffect(nextArtworkUrl, isQueueCrossfading) {
        if (isQueueCrossfading && nextArtworkUrl != null) {
            val targetIncoming = 1 - effectiveActiveSlot
            if (targetIncoming == 0) {
                slot0Url = nextArtworkUrl
            } else {
                slot1Url = nextArtworkUrl
            }
        }
    }

    LaunchedEffect(artworkUrl) {
        if (artworkUrl != activeUrl) {
            if (artworkUrl != null && artworkUrl == incomingUrl) {
                activeSlot = incomingSlot
                manualAnimatable.snapTo(1f)
            } else if (activeUrl != null && artworkUrl != null) {
                val targetIncoming = 1 - activeSlot
                if (targetIncoming == 0) {
                    slot0Url = artworkUrl
                } else {
                    slot1Url = artworkUrl
                }
                manualAnimatable.snapTo(0f)
                manualAnimatable.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(500, easing = M3EmphasizedEasing),
                )
                activeSlot = targetIncoming
            } else {
                if (activeSlot == 0) slot0Url = artworkUrl else slot1Url = artworkUrl
                manualAnimatable.snapTo(1f)
            }
        }
    }

    val slot0Painter = rememberAsyncImagePainter(model = slot0Url)
    val slot0State by slot0Painter.state.collectAsState()
    val slot1Painter = rememberAsyncImagePainter(model = slot1Url)
    val slot1State by slot1Painter.state.collectAsState()

    val slot0Art =
        remember(slot0State) {
            (slot0State as? AsyncImagePainter.State.Success)?.let { state ->
                val bitmap = state.result.image as? BitmapImage
                LayerArt(state.painter, bitmap?.width?.toFloat(), bitmap?.height?.toFloat())
            }
        }
    val slot1Art =
        remember(slot1State) {
            (slot1State as? AsyncImagePainter.State.Success)?.let { state ->
                val bitmap = state.result.image as? BitmapImage
                LayerArt(state.painter, bitmap?.width?.toFloat(), bitmap?.height?.toFloat())
            }
        }

    val (slot0Alpha, slot1Alpha) =
        when {
            isQueueCrossfading -> {
                val p = progress.coerceIn(0f, 1f)
                val angle = p * (PI.toFloat() / 2f)
                val aAlpha = cos(angle).coerceIn(0f, 1f)
                val iAlpha = sin(angle).coerceIn(0f, 1f)
                if (effectiveActiveSlot == 0) aAlpha to iAlpha else iAlpha to aAlpha
            }

            manualAnimatable.value < 1f -> {
                val p = manualAnimatable.value.coerceIn(0f, 1f)
                val angle = p * (PI.toFloat() / 2f)
                val aAlpha = cos(angle).coerceIn(0f, 1f)
                val iAlpha = sin(angle).coerceIn(0f, 1f)
                if (activeSlot == 0) aAlpha to iAlpha else iAlpha to aAlpha
            }

            else -> {
                if (effectiveActiveSlot == 0) 1f to 0f else 0f to 1f
            }
        }

    // Rotations take over a minute per turn, so 20fps is visually identical and lets the display idle between frames.
    var rotationTimeMs by remember { mutableLongStateOf(0L) }
    if (!reduceVisualEffects) {
        LaunchedEffect(Unit) {
            val origin = withFrameMillis { it } - rotationTimeMs
            while (true) {
                withPlaybackAnimationFrame(50.milliseconds) { rotationTimeMs = it - origin }
            }
        }
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .clipToBounds(),
    ) {
        if (slot0Art != null || slot1Art != null) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val density = LocalDensity.current

                val fullW = with(density) { maxWidth.toPx() }
                val fullH = with(density) { maxHeight.toPx() }

                val scaledW = (fullW * 1.3f / scaleFactor).roundToInt().toFloat()
                val scaledH = (fullH * 1.3f / scaleFactor).roundToInt().toFloat()
                val tinyW: Dp = with(density) { scaledW.toDp() }
                val tinyH: Dp = with(density) { scaledH.toDp() }

                val blurEffect = remember { BlurEffect(20f, 20f, TileMode.Clamp) }

                Canvas(
                    modifier =
                        Modifier
                            .size(tinyW, tinyH)
                            .graphicsLayer {
                                renderEffect = blurEffect
                                scaleX = scaleFactor
                                scaleY = scaleFactor
                                val bw = scaledW * scaleFactor
                                val bh = scaledH * scaleFactor
                                translationX = -(bw - bw / 1.3f) / 2f
                                translationY = -(bh - bh / 1.3f) / 2f
                                transformOrigin = TransformOrigin(0f, 0f)
                                compositingStrategy = CompositingStrategy.Offscreen
                            },
                ) {
                    val w = size.width
                    val h = size.height
                    val maxDim = (max(w, h) * 1.3f).roundToInt().toFloat()

                    fun DrawScope.drawLiquidLayer(
                        art: LayerArt,
                        layerAlpha: Float,
                    ) {
                        if (layerAlpha <= 0f) return
                        val targetPainter = art.painter
                        val intrinsicH =
                            art.pixelHeight
                                ?: targetPainter.intrinsicSize.height.takeIf { it > 0f } ?: h
                        val intrinsicW =
                            art.pixelWidth
                                ?: targetPainter.intrinsicSize.width.takeIf { it > 0f } ?: w
                        val scale = maxDim / intrinsicH
                        val artW = intrinsicW * scale
                        val artH = intrinsicH * scale
                        val artSize = Size(artW, artH)

                        val offsetX = -(maxDim - w) / 2f
                        val offsetY = -(maxDim - h) / 2f
                        val pivot = maxDim / 2f

                        val curRotM = -360f * (rotationTimeMs % 130_000L) / 130_000f
                        val curRotN = 360f * (rotationTimeMs % 90_000L) / 90_000f
                        val curRotO = 360f * (rotationTimeMs % 70_000L) / 70_000f

                        withTransform({
                            translate(left = offsetX, top = offsetY)
                            rotate(degrees = curRotM, pivot = Offset(pivot, pivot))
                        }) {
                            with(targetPainter) { draw(size = artSize, colorFilter = colorFilter, alpha = layerAlpha) }
                        }

                        withTransform({
                            translate(left = offsetX - 0.95f * w, top = offsetY - 0.7f * h)
                            rotate(degrees = curRotN, pivot = Offset(pivot, pivot))
                        }) {
                            with(targetPainter) { draw(size = artSize, colorFilter = colorFilter, alpha = layerAlpha) }
                        }

                        withTransform({
                            rotate(degrees = curRotO, pivot = Offset(w / 2f, h / 2f))
                            translate(left = offsetX - 0.5f * w, top = offsetY + 0.7f * h)
                            rotate(degrees = curRotO, pivot = Offset(pivot, pivot))
                        }) {
                            with(targetPainter) { draw(size = artSize, colorFilter = colorFilter, alpha = layerAlpha) }
                        }
                    }

                    if (slot0Art != null && slot0Alpha > 0f) {
                        drawLiquidLayer(slot0Art, slot0Alpha)
                    }
                    if (slot1Art != null && slot1Alpha > 0f) {
                        drawLiquidLayer(slot1Art, slot1Alpha)
                    }

                    drawRect(color = Color(0x80000000))
                    drawRect(color = Color(0x0DFFFFFF))
                }
            }
        } else {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black),
            )
        }
    }
}
