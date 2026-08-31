/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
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
