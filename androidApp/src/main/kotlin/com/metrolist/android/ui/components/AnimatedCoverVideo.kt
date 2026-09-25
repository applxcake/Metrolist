package com.metrolist.android.ui.components

import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ClippingMediaSource
import androidx.media3.exoplayer.source.ConcatenatingMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.metrolist.android.R
import com.metrolist.android.playback.buildDirectVideoMediaSource
import com.metrolist.android.ui.player.AnimatedCoverCache
import com.metrolist.shared.api.artwork.YouTubeCanvasClip
import com.metrolist.shared.api.artwork.youtubeCanvasClips
import com.metrolist.shared.youtube.logging.YtLogger
import com.metrolist.shared.youtube.playback.PlaybackResource
import java.util.concurrent.atomic.AtomicReference
import android.R as AndroidR

private const val TAG = "ArtworkVideo"

@OptIn(UnstableApi::class)
private fun buildCanvasMediaSource(
    context: Context,
    url: String,
    playbackResource: PlaybackResource?,
    mediaSourceFactory: DefaultMediaSourceFactory,
    clips: List<YouTubeCanvasClip>,
): MediaSource {
    fun source(): MediaSource =
        if (playbackResource != null) {
            buildDirectVideoMediaSource(context, playbackResource)
        } else {
            mediaSourceFactory.createMediaSource(MediaItem.fromUri(url))
        }
    return if (clips.isEmpty()) {
        source()
    } else {
        ConcatenatingMediaSource(
            *clips
                .map { clip ->
                    ClippingMediaSource(source(), clip.startMs * 1_000L, clip.endMs * 1_000L)
                }.toTypedArray(),
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
fun AnimatedCoverVideo(
    url: String,
    modifier: Modifier = Modifier,
    headers: Map<String, String> = emptyMap(),
    playbackResource: PlaybackResource? = null,
    clips: List<YouTubeCanvasClip> = emptyList(),
    useActualDurationForClips: Boolean = false,
    onError: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val currentOnError = rememberUpdatedState(onError)
    val playerView =
        remember(url, headers, playbackResource, clips, useActualDurationForClips) { AtomicReference<PlayerView>() }
    val videoPlayer =
        remember(url, headers, playbackResource, clips, useActualDurationForClips) {
            val trackSelector =
                DefaultTrackSelector(context).apply {
                    parameters =
                        buildUponParameters()
                            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            .setTrackTypeDisabled(C.TRACK_TYPE_METADATA, true)
                            .build()
                }
            val loadControl =
                DefaultLoadControl
                    .Builder()
                    .setBufferDurationsMs(10_000, 30_000, 1_000, 2_000)
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build()
            val mediaSourceFactory =
                DefaultMediaSourceFactory(context).setDataSourceFactory(
                    AnimatedCoverCache.createDataSourceFactory(context, headers),
                )
            val builder =
                ExoPlayer
                    .Builder(context)
                    .setTrackSelector(trackSelector)
                    .setLoadControl(loadControl)
            builder.setMediaSourceFactory(mediaSourceFactory)
            builder.build().apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ALL
                setMediaSource(
                    buildCanvasMediaSource(context, url, playbackResource, mediaSourceFactory, clips),
                )
                prepare()
                YtLogger.d(TAG, "Prepared artwork video player")
            }
        }

    DisposableEffect(videoPlayer) {
        val listener =
            object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    YtLogger.d(TAG, "Rendered first artwork video frame")
                    playerView.get()?.videoSurfaceView?.run {
                        animate()
                            .alpha(1f)
                            .setDuration(resources.getInteger(AndroidR.integer.config_longAnimTime).toLong())
                            .start()
                    }
                }

                var actualClipsApplied = false

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState != Player.STATE_READY || !useActualDurationForClips || clips.isNotEmpty() ||
                        actualClipsApplied
                    ) {
                        return
                    }
                    val duration = videoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: return
                    val actualClips = youtubeCanvasClips(duration)
                    if (actualClips.isEmpty()) return
                    actualClipsApplied = true
                    val mediaSourceFactory =
                        DefaultMediaSourceFactory(context).setDataSourceFactory(
                            AnimatedCoverCache.createDataSourceFactory(context, headers),
                        )
                    videoPlayer.setMediaSource(
                        buildCanvasMediaSource(context, url, playbackResource, mediaSourceFactory, actualClips),
                    )
                    videoPlayer.prepare()
                }

                override fun onPlayerError(error: PlaybackException) {
                    YtLogger.e(TAG, "Artwork video playback failed: ${error.errorCodeName}", error)
                    currentOnError.value?.invoke()
                }
            }
        videoPlayer.addListener(listener)
        onDispose {
            playerView
                .get()
                ?.videoSurfaceView
                ?.animate()
                ?.cancel()
            videoPlayer.removeListener(listener)
            videoPlayer.release()
            YtLogger.d(TAG, "Released artwork video player")
        }
    }
    LifecycleStartEffect(videoPlayer) {
        videoPlayer.play()
        onStopOrDispose { videoPlayer.pause() }
    }

    key(url) {
        AndroidView(
            factory = {
                (LayoutInflater.from(it).inflate(R.layout.music_video_player_view, null, false) as PlayerView).apply {
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    setShutterBackgroundColor(Color.TRANSPARENT)
                    videoSurfaceView?.alpha = 0f
                    player = videoPlayer
                    playerView.set(this)
                }
            },
            update = { it.player = videoPlayer },
            onRelease = {
                it.videoSurfaceView?.animate()?.cancel()
                playerView.compareAndSet(it, null)
                it.player = null
            },
            modifier = modifier,
        )
    }
}
