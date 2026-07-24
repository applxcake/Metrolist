package com.metrolist.shared.ui.components.images

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import java.util.Collections

private const val LOADED_URLS_CAP = 512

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
    shape: Shape?,
) {
    val painter = rememberAsyncImagePainter(model = url)
    val state by painter.state.collectAsState()
    val previouslyLoaded = remember(url) { url != null && loadedUrls.contains(url) }
    val success = state is AsyncImagePainter.State.Success
    val loaded = success || url.isNullOrBlank()
    SideEffect {
        if (success && url != null) loadedUrls.add(url)
    }
    // A URL that has loaded before (e.g. the destination copy of a shared-element
    // transition) must never fade or drop opacity, otherwise it visibly blinks
    // during the morph. It renders at full opacity immediately; the memory cache
    // resolves within a frame and any gap is covered by the source copy.
    val skipFade = previouslyLoaded || url.isNullOrBlank()
    // Instantly hide the old image when the URL changes (the painter still draws the
    // stale bitmap while Coil fetches the new one).  Only fade IN gradually once the
    // fresh image has actually loaded so the user never sees a ghost of the previous
    // artwork.
    val imageAlpha by animateFloatAsState(
        targetValue = if (loaded || skipFade) 1f else 0f,
        animationSpec = if (skipFade || !loaded) tween(0) else tween(220),
        label = "artworkFade",
    )
    Box(modifier = if (shape != null) modifier.clip(shape) else modifier) {
        // Show the placeholder underneath while the image has no content yet.
        // For faded (first-time) loads it cross-fades out; for skip-fade loads it
        // stays visible only until the cached bitmap is drawn on top (no opacity dip).
        if (!loaded) {
            ImageLoadingPlaceholder(
                Modifier.fillMaxSize().alpha(if (skipFade) 1f else 1f - imageAlpha),
            )
        }
        Image(
            painter = painter,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize().alpha(imageAlpha),
            contentScale = contentScale,
        )
    }
}
