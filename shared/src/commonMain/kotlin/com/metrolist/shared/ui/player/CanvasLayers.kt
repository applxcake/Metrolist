package com.metrolist.shared.ui.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ImageBitmap
import com.metrolist.shared.api.artwork.CanvasContentSource
import com.metrolist.shared.api.artwork.selectAnimatedCoverUrl
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.viewmodels.PlayerViewModel.MusicVideoCanvas
import com.metrolist.shared.viewmodels.PlayerViewModel.SongUiModel
import kotlinx.coroutines.delay

internal data class CanvasLayer(
    val songId: String,
    val url: String,
    val cacheKey: String?,
    val video: MusicVideoCanvas?,
) {
    val key get() = songId to url
}

internal class CanvasLayers {
    var ready by mutableStateOf(emptySet<Pair<String, String>>())
    var failed by mutableStateOf(emptySet<Pair<String, String>>())
    private var active by mutableStateOf<CanvasLayer?>(null)
    private var outgoing by mutableStateOf<CanvasLayer?>(null)

    fun select(
        song: SongUiModel?,
        platform: PlayerPlatform,
        failedUrls: Set<String> = emptySet(),
    ): CanvasLayer? {
        song ?: return null
        val url =
            selectAnimatedCoverUrl(
                canvasUrl = song.spotifyAnimatedCoverUrl,
                musicVideoUrl = song.musicVideoCanvas?.url,
                animatedCoverUrl = song.appleMusicAnimatedCoverUrl,
                canvasState = song.canvasState,
                canvasEnabled = Settings.shared.isPlayerCanvasEnabled,
                animatedCoversEnabled = Settings.shared.enableAnimatedCovers,
                failedUrls = failedUrls + failed.filter { it.first == song.id }.map { it.second },
                contentOrder = CanvasContentSource.parseOrder(Settings.shared.canvasContentOrder),
                enabledSources =
                    CanvasContentSource.parseEnabled(Settings.shared.canvasEnabledSources).let {
                        if (Settings.shared.musicVideoPlaybackEnabled) it else it - CanvasContentSource.YOUTUBE_MUSIC_VIDEO
                    },
            ) ?: return null
        val video = song.musicVideoCanvas?.takeIf { it.url == url }
        val cacheKey =
            when (url) {
                video?.url -> {
                    video.cacheKey
                }

                song.spotifyAnimatedCoverUrl -> {
                    platform.canvasCacheKey(song.id, CanvasContentSource.SPOTIFY_CANVAS, "")
                }

                else -> {
                    platform.canvasCacheKey(
                        song.id,
                        CanvasContentSource.APPLE_MUSIC,
                        Settings.shared.animatedCoverResolution.toString(),
                    )
                }
            }
        return CanvasLayer(song.id, url, cacheKey, video)
    }

    @Composable
    fun Render(
        current: CanvasLayer?,
        next: CanvasLayer?,
        previous: CanvasLayer?,
        durationMs: Int,
        modifier: Modifier = Modifier,
        onFrame: ((ImageBitmap?) -> Unit)? = null,
    ) {
        if (active?.key != current?.key) {
            outgoing = active?.takeIf { it.key in ready && current?.key in ready }
            active = current
        }
        val fading = outgoing?.takeIf { current?.key in ready }
        LaunchedEffect(fading?.key) {
            delay(durationMs.toLong())
            outgoing = null
        }
        Box(modifier) {
            listOfNotNull(
                current,
                next?.takeUnless {
                    it.key == fading?.key
                },
                previous?.takeUnless { it.key == fading?.key },
                fading,
            ).distinctBy { it.key }.forEach { layer ->
                key(layer.key) {
                    val fade by animateFloatAsState(
                        if (layer.key == fading?.key) 0f else 1f,
                        if (layer.key == fading?.key) tween(durationMs) else snap(),
                    )
                    AnimatedCoverVideo(
                        url = layer.url,
                        cacheKey = layer.cacheKey,
                        videoBytes = layer.video?.videoBytes,
                        playbackResource = layer.video?.resource,
                        headers =
                            layer.video
                                ?.resource
                                ?.headers
                                .orEmpty(),
                        playing = layer.key == current?.key || layer.key == fading?.key,
                        onFrame = if (layer.key == current?.key) onFrame else null,
                        onReadyChanged = { ready = if (it) ready + layer.key else ready - layer.key },
                        onError = { failed = failed + layer.key },
                        modifier = Modifier.fillMaxSize().alpha(if (layer.key == current?.key || layer.key == fading?.key) fade else 0f),
                    )
                }
            }
        }
    }
}
