/**
 * Centered artist banner with max width and edge fades for wide screens.
 */
package com.metrolist.desktop.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

@Composable
fun ArtistBanner(
    imageUrl: String,
    modifier: Modifier = Modifier,
    height: Dp? = null,
    maxContentWidth: Dp = 1200.dp,
    edgeFadeWidth: Dp = 96.dp,
    blurMode: Boolean = false,
) {
    val boxModifier = if (height != null) modifier.fillMaxWidth().height(height) else modifier
    Box(modifier = boxModifier) {
        // Softly blurred background version of the image to fill full width seamlessly
        AsyncImage(
            url = imageUrl,
            modifier = Modifier.fillMaxSize().blur(48.dp),
            extractColor = false,
            shape = RectangleShape,
        )

        // Centered artwork
        val centerBlur by animateDpAsState(targetValue = if (blurMode) 8.dp else 0.dp, animationSpec = tween(320))

        Box(
            modifier =
                Modifier
                    .align(Alignment.Center)
                    .widthIn(max = maxContentWidth)
                    .fillMaxHeight(),
        ) {
            if (blurMode) {
                Box(modifier = Modifier.fillMaxSize().graphicsLayer(scaleX = 1.03f, scaleY = 1.03f, alpha = 0.92f)) {
                    AsyncImage(url = imageUrl, modifier = Modifier.fillMaxSize().blur(24.dp), extractColor = false, shape = RectangleShape)
                }
            }

            AsyncImage(url = imageUrl, modifier = Modifier.fillMaxSize(), extractColor = false, shape = RectangleShape)
        }

        // Soft horizontal side gradients to blend the central artwork naturally into the wide background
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
                        )
                    )
        )
    }
}
