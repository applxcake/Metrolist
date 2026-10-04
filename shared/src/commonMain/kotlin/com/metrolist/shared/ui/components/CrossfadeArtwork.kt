package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.compose.rememberConstraintsSizeResolver
import coil3.request.ImageRequest
import coil3.size.Scale
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Material 3 Expressive motion curve for emphasized transitions.
 */
private val M3EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * Artwork that fades smoothly between the playing and the upcoming track.
 * Uses a persistent two-slot ping-pong buffer so painters are never disposed during transitions,
 * eliminating start blinks and end refreshes.
 */
@Composable
fun CrossfadeArtwork(
    currentUrl: String?,
    nextUrl: String?,
    progress: Float,
    contentDescription: String?,
    contentScale: ContentScale,
    modifier: Modifier,
) {
    val isQueueCrossfading = nextUrl != null && progress > 0f

    var slot0Url by remember { mutableStateOf(currentUrl) }
    var slot1Url by remember { mutableStateOf<String?>(null) }
    var activeSlot by remember { mutableIntStateOf(0) }
    val manualAnimatable = remember { Animatable(1f) }

    val incomingSlot = 1 - activeSlot
    val incomingUrl = if (incomingSlot == 0) slot0Url else slot1Url
    val activeUrl = if (activeSlot == 0) slot0Url else slot1Url

    val effectiveActiveSlot =
        if (currentUrl != null && currentUrl == incomingUrl) {
            incomingSlot
        } else {
            activeSlot
        }

    LaunchedEffect(nextUrl, isQueueCrossfading) {
        if (isQueueCrossfading && nextUrl != null) {
            val targetIncomingSlot = 1 - effectiveActiveSlot
            if (targetIncomingSlot == 0) {
                slot0Url = nextUrl
            } else {
                slot1Url = nextUrl
            }
        }
    }

    LaunchedEffect(currentUrl) {
        if (currentUrl != activeUrl) {
            if (currentUrl != null && currentUrl == incomingUrl) {
                // Audio queue crossfade just completed into incomingSlot.
                // Promote incomingSlot to activeSlot seamlessly without re-animating.
                activeSlot = incomingSlot
                manualAnimatable.snapTo(1f)
            } else if (activeUrl != null && currentUrl != null) {
                // Manual track change: smoothly animate from activeSlot to targetIncoming.
                val targetIncoming = 1 - activeSlot
                if (targetIncoming == 0) {
                    slot0Url = currentUrl
                } else {
                    slot1Url = currentUrl
                }
                manualAnimatable.snapTo(0f)
                manualAnimatable.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 450, easing = M3EmphasizedEasing),
                )
                activeSlot = targetIncoming
            } else {
                // Initial load
                if (activeSlot == 0) slot0Url = currentUrl else slot1Url = currentUrl
                manualAnimatable.snapTo(1f)
            }
        }
    }

    val (slot0Alpha, slot1Alpha) =
        when {
            isQueueCrossfading -> {
                val p = progress.coerceIn(0f, 1f)
                val angle = p * (PI.toFloat() / 2f)
                val aAlpha = cos(angle).coerceIn(0f, 1f)
                val iAlpha = sin(angle).coerceIn(0f, 1f)
                if (effectiveActiveSlot == 0) aAlpha to iAlpha else iAlpha to aAlpha
            }

            manualAnimatable.value < 1f -> {
                val p = manualAnimatable.value.coerceIn(0f, 1f)
                val angle = p * (PI.toFloat() / 2f)
                val aAlpha = cos(angle).coerceIn(0f, 1f)
                val iAlpha = sin(angle).coerceIn(0f, 1f)
                if (activeSlot == 0) aAlpha to iAlpha else iAlpha to aAlpha
            }

            else -> {
                if (effectiveActiveSlot == 0) 1f to 0f else 0f to 1f
            }
        }

    Box(modifier, contentAlignment = Alignment.Center) {
        if (slot0Url != null) {
            LoadingArtwork(
                url = slot0Url,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier =
                    Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = slot0Alpha },
            )
        }
        if (slot1Url != null) {
            LoadingArtwork(
                url = slot1Url,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier =
                    Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = slot1Alpha },
            )
        }
    }
}

@Composable
private fun LoadingArtwork(
    url: String?,
    contentDescription: String?,
    contentScale: ContentScale,
    modifier: Modifier,
) {
    val context = LocalPlatformContext.current
    val sizeResolver = rememberConstraintsSizeResolver()
    val decodeScale = if (contentScale == ContentScale.Fit || contentScale == ContentScale.Inside) Scale.FIT else Scale.FILL
    val request =
        remember(url, context, sizeResolver, decodeScale) {
            ImageRequest
                .Builder(context)
                .data(url)
                .size(sizeResolver)
                .scale(decodeScale)
                .build()
        }
    val painter = rememberAsyncImagePainter(model = request)
    val state by painter.state.collectAsState()

    Box(modifier.then(sizeResolver), contentAlignment = Alignment.Center) {
        Image(
            painter = painter,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = Modifier.fillMaxSize(),
        )
        if (state is AsyncImagePainter.State.Error) {
            Icon(
                imageVector = MetrolistIcons.Outlined.MusicNote,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}
