/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.sliders

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.Settings
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.InternalResourceApi
import org.jetbrains.compose.resources.ResourceItem
import org.jetbrains.compose.resources.painterResource

@OptIn(InternalResourceApi::class)
private val metroCabDrawable =
    DrawableResource(
        id = "drawable:metro_cab",
        items =
            setOf(
                ResourceItem(
                    qualifiers = setOf(),
                    path = "composeResources/com.metrolist.shared.generated.resources/drawable/metro_cab.png",
                    offset = -1,
                    size = -1,
                ),
            ),
    )

@OptIn(InternalResourceApi::class)
private val metroCabDarkDrawable =
    DrawableResource(
        id = "drawable:metro_cab_dark",
        items =
            setOf(
                ResourceItem(
                    qualifiers = setOf(),
                    path = "composeResources/com.metrolist.shared.generated.resources/drawable/metro_cab_dark.png",
                    offset = -1,
                    size = -1,
                ),
            ),
    )

@OptIn(InternalResourceApi::class)
private val metroCartDrawable =
    DrawableResource(
        id = "drawable:metro_cart",
        items =
            setOf(
                ResourceItem(
                    qualifiers = setOf(),
                    path = "composeResources/com.metrolist.shared.generated.resources/drawable/metro_cart.png",
                    offset = -1,
                    size = -1,
                ),
            ),
    )

@OptIn(InternalResourceApi::class)
private val metroCartDarkDrawable =
    DrawableResource(
        id = "drawable:metro_cart_dark",
        items =
            setOf(
                ResourceItem(
                    qualifiers = setOf(),
                    path = "composeResources/com.metrolist.shared.generated.resources/drawable/metro_cart_dark.png",
                    offset = -1,
                    size = -1,
                ),
            ),
    )

@Composable
internal fun MetroProgress(
    progress: () -> Float,
    bufferedFraction: Float,
    color: Color,
    isPlaying: Boolean,
    isDragging: Boolean,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
    val isDark = Settings.shared.getCurrentThemeIsDark()
    val cabPainter = painterResource(if (isDark) metroCabDarkDrawable else metroCabDrawable)
    val cartPainter = painterResource(if (isDark) metroCartDarkDrawable else metroCartDrawable)

    Canvas(
        modifier =
            modifier
                .fillMaxWidth()
                .height(52.dp),
    ) {
        val currentProgress = progress().coerceIn(0f, 1f)
        val isRtl = layoutDirection == LayoutDirection.Rtl

        scale(scaleX = if (isRtl) -1f else 1f, scaleY = 1f) {
            val railY = size.height - 10.dp.toPx()
            val trackThickness = 4.dp.toPx()
            val trainHeight = 24.dp.toPx()

            // Dimensions matching pixel aspect ratios: cab is 751x165, cart is 405x165
            val cabWidth = trainHeight * (751f / 165f)
            val cartWidth = trainHeight * (405f / 165f)

            // Front nose of train aligns precisely with the current playback progress
            val progressX = size.width * currentProgress
            val bufferedX = size.width * bufferedFraction.coerceIn(0f, 1f)

            val inactiveTrackColor = color.copy(alpha = 0.28f)
            val bufferedTrackColor = color.copy(alpha = 0.45f)

            // 1. Inactive Track ahead of the train
            if (progressX < size.width) {
                drawLine(
                    color = inactiveTrackColor,
                    start = Offset(progressX, railY),
                    end = Offset(size.width, railY),
                    strokeWidth = trackThickness,
                    cap = StrokeCap.Round,
                )
            }

            // 2. Buffered portion ahead of train
            if (bufferedX > progressX) {
                drawLine(
                    color = bufferedTrackColor,
                    start = Offset(progressX, railY),
                    end = Offset(bufferedX, railY),
                    strokeWidth = trackThickness,
                    cap = StrokeCap.Round,
                )
            }

            // 3. Dynamic Train filling the progress bar from 0 to progressX (no fixed cart limit)
            // At 00:00 (progressX == 0), clipRect width is 0 so the entire train is not visible.
            if (progressX > 0f) {
                val trainTopY = railY - trainHeight + 1.dp.toPx()
                val cabX = progressX - cabWidth

                clipRect(left = 0f, top = 0f, right = progressX, bottom = size.height) {
                    // Front lead driving cab at the head of the train
                    translate(left = cabX, top = trainTopY) {
                        with(cabPainter) {
                            draw(size = Size(cabWidth, trainHeight))
                        }
                    }

                    // Dynamically tile connected passenger carts backwards to 0
                    var cartX = cabX - cartWidth
                    while (cartX > -cartWidth) {
                        translate(left = cartX, top = trainTopY) {
                            with(cartPainter) {
                                draw(size = Size(cartWidth, trainHeight))
                            }
                        }
                        cartX -= cartWidth
                    }
                }

                // In dark mode: cast light ahead of the train into the darkness
                if (isDark) {
                    val lightX = progressX
                    val lightY = trainTopY + trainHeight * 0.70f
                    val beamLength = 80.dp.toPx()

                    // Forward headlight beam
                    val beamPath =
                        Path().apply {
                            moveTo(lightX, lightY - 1.5.dp.toPx())
                            lineTo(lightX + beamLength, lightY - 7.dp.toPx())
                            lineTo(lightX + beamLength, lightY + 7.dp.toPx())
                            lineTo(lightX, lightY + 1.5.dp.toPx())
                            close()
                        }
                    drawPath(
                        path = beamPath,
                        brush =
                            Brush.horizontalGradient(
                                colors =
                                    listOf(
                                        Color(0xFFFFF9C4).copy(alpha = 0.75f),
                                        Color(0xFFFFEE58).copy(alpha = 0.35f),
                                        Color(0x00FFEE58),
                                    ),
                                startX = lightX,
                                endX = lightX + beamLength,
                            ),
                    )

                    // Headlight lens flare
                    drawCircle(
                        color = Color(0xFFFFFDE7),
                        radius = 2.5.dp.toPx(),
                        center = Offset(lightX - 0.5.dp.toPx(), lightY),
                    )
                    drawCircle(
                        color = Color(0x66FFF59D),
                        radius = 6.dp.toPx(),
                        center = Offset(lightX, lightY),
                    )
                }
            }
        }
    }
}
