/**
 * Centered artist banner with max width and edge fades for wide screens.
 */
package com.metrolist.desktop.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun ArtistBanner(
    imageUrl: String,
    modifier: Modifier = Modifier,
    height: Dp? = null,
    maxContentWidth: Dp = 1200.dp,
    edgeFadeWidth: Dp = 96.dp,
    blurMode: Boolean = false,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = BiasAlignment(0f, -0.65f),
    // Separate (typically lower-res) URL for the blurred background layer.
    // Avoids decoding the full-res image twice when the source is YouTube.
    backgroundUrl: String = imageUrl,
) {
    val boxModifier = if (height != null) modifier.fillMaxWidth().height(height) else modifier
    Box(modifier = boxModifier) {
        // Softly blurred background — uses backgroundUrl (can be lower-res) to reduce decode cost
        AsyncImage(
            url = backgroundUrl,
            modifier = Modifier.fillMaxSize().blur(48.dp),
            contentScale = contentScale,
            alignment = alignment,
            extractColor = false,
            shape = RectangleShape,
            maxDecodeWidth = 640, // 48dp blur makes anything above 640px indistinguishable
        )

        // Centered artwork with soft edge mask to remove sharp vertical lines
        val centerBlur by animateDpAsState(targetValue = if (blurMode) 8.dp else 0.dp, animationSpec = tween(320))

        Box(
            modifier =
                Modifier
                    .align(Alignment.Center)
                    .widthIn(max = maxContentWidth)
                    .fillMaxHeight()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        // Softly blend left and right outer edges into blurred background
                        drawRect(
                            brush =
                                Brush.horizontalGradient(
                                    0.0f to Color.Black,
                                    0.12f to Color.Transparent,
                                    0.88f to Color.Transparent,
                                    1.0f to Color.Black,
                                ),
                            blendMode = BlendMode.DstOut,
                        )
                    },
        ) {
            if (blurMode) {
                Box(modifier = Modifier.fillMaxSize().graphicsLayer(scaleX = 1.03f, scaleY = 1.03f, alpha = 0.92f)) {
                    AsyncImage(
                        url = imageUrl,
                        modifier = Modifier.fillMaxSize().blur(24.dp),
                        contentScale = contentScale,
                        alignment = alignment,
                        extractColor = false,
                        shape = RectangleShape,
                    )
                }
            }

            AsyncImage(
                url = imageUrl,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
                alignment = alignment,
                extractColor = false,
                shape = RectangleShape,
            )
        }

        // Soft horizontal side gradients to blend into dark edges
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color.Black.copy(alpha = 0.60f),
                            0.15f to Color.Transparent,
                            0.85f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.60f),
                        ),
                    ),
        )
    }
}
