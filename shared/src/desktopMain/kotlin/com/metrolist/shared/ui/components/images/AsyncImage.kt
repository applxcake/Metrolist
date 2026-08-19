package com.metrolist.shared.ui.components.images

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.compose.rememberConstraintsSizeResolver
import coil3.request.ImageRequest
import com.metrolist.shared.utils.canonicalArtworkUrl

private const val CROSSFADE_DURATION_MS = 220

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
    val context = LocalPlatformContext.current
    val sizeResolver = rememberConstraintsSizeResolver()
    val canonicalUrl = remember(url) { url?.let(::canonicalArtworkUrl) }
    val request =
        remember(canonicalUrl, context, sizeResolver) {
            ImageRequest
                .Builder(context)
                .data(canonicalUrl)
                .size(sizeResolver)
                .build()
        }
    val painter = rememberAsyncImagePainter(model = request)
    val state by painter.state.collectAsState()
    val errorPainter = error.takeIf { state is AsyncImagePainter.State.Error }
    val showImage = state is AsyncImagePainter.State.Success || errorPainter != null
    val imageAlpha by animateFloatAsState(
        targetValue = if (showImage) 1f else 0f,
        animationSpec = if (showImage) tween(CROSSFADE_DURATION_MS) else tween(0),
        label = "artworkFade",
    )

    Box(
        modifier =
            (if (shape != null) modifier.clip(shape) else modifier)
                .then(sizeResolver)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        if (!canonicalUrl.isNullOrBlank() && !showImage) {
            ImageLoadingPlaceholder(
                modifier = Modifier.fillMaxSize(),
                animated = state !is AsyncImagePainter.State.Error,
            )
        }
        Image(
            painter = errorPainter ?: painter,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize().alpha(imageAlpha),
            contentScale = contentScale,
            alignment = alignment,
        )
    }
}
