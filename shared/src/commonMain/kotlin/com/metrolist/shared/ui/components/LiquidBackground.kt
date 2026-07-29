package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import kotlin.math.max

@Composable
fun LiquidBackground(
    artworkUrl: String?,
    modifier: Modifier = Modifier,
    reduceVisualEffects: Boolean = false,
    isLyricsVisible: Boolean = false,
) {
    val scaleFactor = if (reduceVisualEffects) 48f else 24f

    val colorFilter = remember(reduceVisualEffects) {
        ColorFilter.colorMatrix(
            ColorMatrix().apply {
                setToSaturation(2.5f)
            },
        )
    }

    val painter = rememberAsyncImagePainter(model = artworkUrl)
    val painterState by painter.state.collectAsState()

    var activePainter by remember { mutableStateOf<Painter?>(null) }
    var previousPainter by remember { mutableStateOf<Painter?>(null) }
    val crossfadeAlpha = remember { Animatable(1f) }

    LaunchedEffect(painterState) {
        val state = painterState
        if (state is AsyncImagePainter.State.Success) {
            val newPainter = state.painter
            if (activePainter != null && activePainter != newPainter) {
                previousPainter = activePainter
                activePainter = newPainter
                crossfadeAlpha.snapTo(0f)
                crossfadeAlpha.animateTo(1f, tween(1000))
                previousPainter = null
            } else if (activePainter == null) {
                activePainter = newPainter
                crossfadeAlpha.snapTo(1f)
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "LiquidRotations")

    val rotM by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -360f,
        animationSpec = infiniteRepeatable(tween(120_000, easing = LinearEasing)),
        label = "rotM",
    )
    val rotN by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(90_000, easing = LinearEasing)),
        label = "rotN",
    )
    val rotO by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(70_000, easing = LinearEasing)),
        label = "rotO",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds(),
    ) {
        val currentActive = activePainter
        val currentPrev = previousPainter
        val alphaVal = crossfadeAlpha.value

        if (currentActive != null) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val density = LocalDensity.current

                val fullW = with(density) { maxWidth.toPx() }
                val fullH = with(density) { maxHeight.toPx() }

                val padPx = 30f
                val padDp = with(density) { padPx.toDp() }
                val tinyW: Dp = with(density) { (fullW / scaleFactor).toDp() } + (padDp * 2)
                val tinyH: Dp = with(density) { (fullH / scaleFactor).toDp() } + (padDp * 2)

                val blurRadius = with(density) { 25f.toDp() }

                Canvas(
                    modifier = Modifier
                        .size(tinyW, tinyH)
                        .graphicsLayer {
                            scaleX = scaleFactor
                            scaleY = scaleFactor
                            translationX = -padPx * scaleFactor
                            translationY = -padPx * scaleFactor
                            transformOrigin = TransformOrigin(0f, 0f)
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .blur(blurRadius),
                ) {
                    val w = size.width
                    val h = size.height
                    val maxDim = max(w, h) * 2.5f

                    fun DrawScope.drawLiquidLayer(targetPainter: Painter, layerAlpha: Float) {
                        if (layerAlpha <= 0f) return
                        val intrinsicW = targetPainter.intrinsicSize.width.takeIf { it > 0f } ?: w
                        val intrinsicH = targetPainter.intrinsicSize.height.takeIf { it > 0f } ?: h
                        val artScale = maxDim / intrinsicH
                        val artW = intrinsicW * artScale
                        val artH = intrinsicH * artScale

                        val offsetX = -(maxDim - w) / 2f
                        val offsetY = -(maxDim - h) / 2f
                        val pivotX = maxDim / 2f
                        val pivotY = maxDim / 2f

                        val artSize = Size(artW, artH)

                        withTransform({
                            translate(left = offsetX, top = offsetY)
                            rotate(degrees = rotM, pivot = Offset(pivotX, pivotY))
                        }) {
                            with(targetPainter) { draw(size = artSize, colorFilter = colorFilter, alpha = layerAlpha) }
                        }

                        withTransform({
                            translate(left = offsetX - (0.95f * w), top = offsetY - (0.7f * h))
                            rotate(degrees = rotN, pivot = Offset(pivotX, pivotY))
                        }) {
                            with(targetPainter) { draw(size = artSize, colorFilter = colorFilter, alpha = layerAlpha) }
                        }

                        withTransform({
                            rotate(degrees = rotO, pivot = Offset(w / 2f, h / 2f))
                            translate(left = offsetX - (0.5f * w), top = offsetY + (0.7f * h))
                            rotate(degrees = rotO, pivot = Offset(pivotX, pivotY))
                        }) {
                            with(targetPainter) { draw(size = artSize, colorFilter = colorFilter, alpha = layerAlpha) }
                        }
                    }

                    if (currentPrev != null && alphaVal < 1f) {
                        drawLiquidLayer(currentPrev, 1f - alphaVal)
                    }
                    drawLiquidLayer(currentActive, alphaVal)

                    drawRect(color = Color(0x80000000))
                    drawRect(color = Color(0x0DFFFFFF))
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            )
        }
    }
}
