package com.metrolist.shared.ui.components.images

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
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
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.compose.rememberConstraintsSizeResolver
import coil3.request.ImageRequest
import java.util.Collections

private const val LOADED_URLS_CAP = 512
private const val CROSSFADE_DURATION_MS = 300

private val loadedUrls: MutableSet<String> =
    Collections.synchronizedSet(
        Collections.newSetFromMap(
            object : LinkedHashMap<String, Boolean>(LOADED_URLS_CAP, 0.75f, true) {
                override fun removeEldestEntry(eldest: Map.Entry<String, Boolean>): Boolean = size > LOADED_URLS_CAP
            },
        ),
    )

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
    val request =
        remember(url, context, sizeResolver) {
            ImageRequest
                .Builder(context)
                .data(url)
                .size(sizeResolver)
                .build()
        }
    val painter = rememberAsyncImagePainter(model = request)
    val state by painter.state.collectAsState()
    val previouslyLoaded = remember(url) { url != null && loadedUrls.contains(url) }
    val success = state is AsyncImagePainter.State.Success
    val errorPainter = error.takeIf { state is AsyncImagePainter.State.Error }
    val loaded = success || errorPainter != null || url.isNullOrBlank()
    val skipFade = previouslyLoaded || url.isNullOrBlank()

    var cachedSuccessPainter by remember { mutableStateOf<Painter?>(null) }
    SideEffect {
        if (success && url != null) {
            cachedSuccessPainter = (state as AsyncImagePainter.State.Success).painter
            loadedUrls.add(url)
        }
    }

    val crossfadeAlpha = remember(url) { Animatable(0f) }
    LaunchedEffect(url, loaded) {
        if (skipFade || loaded) {
            crossfadeAlpha.animateTo(
                targetValue = 1f,
                animationSpec = if (skipFade) tween(0) else tween(CROSSFADE_DURATION_MS),
            )
        }
    }

    Box(modifier = (if (shape != null) modifier.clip(shape) else modifier).then(sizeResolver)) {
        if (!loaded && cachedSuccessPainter == null) {
            ImageLoadingPlaceholder(Modifier.fillMaxSize())
        }
        val previousPainter = cachedSuccessPainter
        if (crossfadeAlpha.value < 1f && previousPainter != null) {
            Image(
                painter = previousPainter,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().alpha(1f - crossfadeAlpha.value),
                contentScale = contentScale,
                alignment = alignment,
            )
        }
        Image(
            painter = errorPainter ?: painter,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize().alpha(crossfadeAlpha.value),
            contentScale = contentScale,
            alignment = alignment,
        )
    }
}
