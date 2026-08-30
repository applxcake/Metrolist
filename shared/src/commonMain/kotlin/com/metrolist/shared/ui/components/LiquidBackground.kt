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
import kotlin.math.max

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
    animate: Boolean = true,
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

    val painter = rememberAsyncImagePainter(model = artworkUrl)
    val painterState by painter.state.collectAsState()

    var activeArt by remember { mutableStateOf<LayerArt?>(null) }
    var previousArt by remember { mutableStateOf<LayerArt?>(null) }
    val crossfadeAlpha = remember { Animatable(1f) }

    LaunchedEffect(painterState) {
        val state = painterState
        if (state is AsyncImagePainter.State.Success) {
            val newPainter = state.painter
            val bitmapImage = state.result.image as? BitmapImage
            val pixelW = bitmapImage?.width?.toFloat()
            val pixelH = bitmapImage?.height?.toFloat()
            val newArt = LayerArt(newPainter, pixelW, pixelH)

            if (activeArt != null && activeArt?.painter != newPainter) {
                previousArt = activeArt
                activeArt = newArt
                crossfadeAlpha.snapTo(0f)
                crossfadeAlpha.animateTo(1f, tween(1000))
                previousArt = null
            } else if (activeArt == null) {
                activeArt = newArt
                crossfadeAlpha.snapTo(1f)
            }
        }
    }

    val infiniteTransition =
        if (animate && !reduceVisualEffects) {
            rememberInfiniteTransition(label = "LiquidRotations")
        } else {
            null
        }
    val rotM =
        infiniteTransition?.animateFloat(
            initialValue = 0f,
            targetValue = -360f,
            animationSpec = infiniteRepeatable(tween(130_000, easing = LinearEasing)),
            label = "rotM",
        )
    val rotN =
        infiniteTransition?.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(90_000, easing = LinearEasing)),
            label = "rotN",
        )
    val rotO =
        infiniteTransition?.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(70_000, easing = LinearEasing)),
            label = "rotO",
        )

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .clipToBounds(),
    ) {
        val currentActive = activeArt
        val currentPrev = previousArt
        val alphaVal = crossfadeAlpha.value

        if (currentActive != null) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val density = LocalDensity.current

                val fullW = with(density) { maxWidth.toPx() }
                val fullH = with(density) { maxHeight.toPx() }

                val scaledW = Math.round(fullW * 1.3f / scaleFactor).toFloat()
                val scaledH = Math.round(fullH * 1.3f / scaleFactor).toFloat()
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
                    val maxDim = Math.round(max(w, h) * 1.3f).toFloat()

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

                        val curRotM = rotM?.value ?: 0f
                        val curRotN = rotN?.value ?: 0f
                        val curRotO = rotO?.value ?: 0f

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
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black),
            )
        }
    }
}
