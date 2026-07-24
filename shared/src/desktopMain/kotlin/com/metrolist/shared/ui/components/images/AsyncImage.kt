package com.metrolist.shared.ui.components.images

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage as CoilAsyncImage

@Composable
actual fun AsyncImage(
    url: String?,
    modifier: Modifier,
    contentDescription: String?,
    contentScale: ContentScale,
    shape: Shape?,
) {
    var loaded by remember(url) { mutableStateOf(url.isNullOrBlank()) }
    // Instantly hide the old image when the URL changes, only fade in once loaded.
    val imageAlpha by animateFloatAsState(
        targetValue = if (loaded) 1f else 0f,
        animationSpec = if (loaded) tween(220) else tween(0),
        label = "artworkFade",
    )
    Box(modifier = if (shape != null) modifier.clip(shape) else modifier) {
        ImageLoadingPlaceholder(Modifier.fillMaxSize().alpha(1f - imageAlpha))
        CoilAsyncImage(
            model = url,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize().alpha(imageAlpha),
            contentScale = contentScale,
            onLoading = { loaded = false },
            onSuccess = { loaded = true },
            onError = { loaded = false },
        )
    }
}
