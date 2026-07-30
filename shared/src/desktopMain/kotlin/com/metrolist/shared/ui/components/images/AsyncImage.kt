package com.metrolist.shared.ui.components.images

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage as CoilAsyncImage

@Composable
actual fun AsyncImage(
    url: String?,
    modifier: Modifier,
    contentDescription: String?,
    contentScale: ContentScale,
    alignment: androidx.compose.ui.Alignment,
    shape: Shape?,
    error: Painter?,
) {
    var loaded by remember(url) { mutableStateOf(url.isNullOrBlank()) }
    var failed by remember(url) { mutableStateOf(false) }
    // Instantly hide the old image when the URL changes, only fade in once loaded.
    val imageAlpha by animateFloatAsState(
        targetValue = if (loaded || (failed && error != null)) 1f else 0f,
        animationSpec = if (loaded || (failed && error != null)) tween(220) else tween(0),
        label = "artworkFade",
    )
    Box(
        modifier =
            (if (shape != null) modifier.clip(shape) else modifier)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        if (!loaded && !(failed && error != null)) {
            ImageLoadingPlaceholder(
                modifier = Modifier.fillMaxSize(),
                animated = !failed,
            )
        }
        if (failed && error != null) {
            Image(
                painter = error,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize().alpha(imageAlpha),
                contentScale = contentScale,
                alignment = alignment,
            )
        }
        CoilAsyncImage(
            model = url,
            contentDescription = contentDescription.takeIf { loaded },
            modifier = Modifier.fillMaxSize().alpha(if (loaded) imageAlpha else 0f),
            contentScale = contentScale,
            alignment = alignment,
            onLoading = {
                loaded = false
                failed = false
            },
            onSuccess = {
                loaded = true
                failed = false
            },
            onError = {
                loaded = false
                failed = true
            },
        )
    }
}
