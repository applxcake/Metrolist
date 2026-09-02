/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.metrolist.shared.playback.VideoFrame
import com.metrolist.shared.playback.VideoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val animatedCoverCleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

@Composable
fun AnimatedCover(
    url: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    var frame by remember(url) { mutableStateOf<VideoFrame?>(null, neverEqualPolicy()) }
    val player =
        remember(url) {
            VideoPlayer(
                onFrame = { frame = it },
                looping = true,
            )
        }

    LaunchedEffect(player, url) {
        val loaded =
            withContext(Dispatchers.IO) {
                player.load(
                    url = url,
                    positionProvider = { 0L },
                )
            }
        if (loaded) {
            player.setVolume(0f)
            player.play()
        }
    }

    DisposableEffect(player) {
        onDispose {
            animatedCoverCleanupScope.launch {
                player.close()
            }
        }
    }

    if (frame != null) {
        VideoRenderer(
            modifier = modifier,
            contentScale = contentScale,
            frameProvider = { frame },
            onViewportSizeChanged = { width, height ->
                player.setTargetSize(width, height, fillViewport = contentScale == ContentScale.Crop)
            },
        )
    }
}

@Composable
fun ArtistHeaderAnimatedVideo(
    url: String,
    modifier: Modifier = Modifier,
) {
    var frame by remember(url) { mutableStateOf<VideoFrame?>(null, neverEqualPolicy()) }
    val videoAlpha by animateFloatAsState(
        targetValue = if (frame != null) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.slowEffectsSpec(),
        label = "artistHeaderVideoAlpha",
    )
    val player =
        remember(url) {
            VideoPlayer(
                onFrame = { frame = it },
                looping = true,
            )
        }

    LaunchedEffect(player, url) {
        val loaded =
            withContext(Dispatchers.IO) {
                player.load(url = url, positionProvider = { 0L })
            }
        if (loaded) {
            player.setVolume(0f)
            player.play()
        }
    }

    DisposableEffect(player) {
        onDispose {
            animatedCoverCleanupScope.launch { player.close() }
        }
    }

    if (frame != null) {
        Box(modifier.graphicsLayer(alpha = videoAlpha)) {
            VideoRenderer(
                modifier = Modifier.fillMaxSize().blur(48.dp),
                contentScale = ContentScale.Crop,
                frameProvider = { frame },
            )
            Box(
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 1400.dp)
                        .fillMaxHeight()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush =
                                    Brush.horizontalGradient(
                                        0f to Color.Black,
                                        0.12f to Color.Transparent,
                                        0.88f to Color.Transparent,
                                        1f to Color.Black,
                                    ),
                                blendMode = BlendMode.DstOut,
                            )
                        },
            ) {
                VideoRenderer(
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    frameProvider = { frame },
                    onViewportSizeChanged = { width, height ->
                        player.setTargetSize(width, height, fillViewport = true)
                    },
                )
            }
        }
    }
}
