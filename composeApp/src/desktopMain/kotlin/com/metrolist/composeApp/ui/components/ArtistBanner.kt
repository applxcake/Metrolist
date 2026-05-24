/**
 * Centered artist banner with max width and edge fades for wide screens.
 */
package com.metrolist.composeApp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.blur
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun ArtistBanner(
    imageUrl: String,
    modifier: Modifier = Modifier,
    height: Dp = 220.dp,
    maxContentWidth: Dp = 1200.dp,
    edgeFadeWidth: Dp = 96.dp,
    blurMode: Boolean = false,
) {
    Box(modifier = modifier.fillMaxWidth().height(height)) {
        // Stretched, blurred background version of the image to fill full width (subtle backdrop)
        AsyncImage(
            url = imageUrl,
            modifier = Modifier.fillMaxSize().blur(32.dp),
            extractColor = false,
            shape = RectangleShape,
        )

        // Centered, constrained main artwork (clearly visible on wide screens)
        // When blurMode is enabled, render a slightly scaled blurred duplicate behind the center
        val centerBlur by animateDpAsState(targetValue = if (blurMode) 8.dp else 0.dp, animationSpec = tween(320))

        Box(
            modifier = Modifier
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

        // No side fades: blurred backdrop fills entire width of the screen
    }
}
