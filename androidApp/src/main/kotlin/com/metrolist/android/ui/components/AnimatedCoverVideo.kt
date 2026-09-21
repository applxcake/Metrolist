package com.metrolist.android.ui.components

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
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.metrolist.android.R
import com.metrolist.android.ui.player.AnimatedCoverCache
import com.metrolist.shared.youtube.logging.YtLogger
import java.util.concurrent.atomic.AtomicReference
import android.R as AndroidR

private const val TAG = "ArtworkVideo"

@OptIn(UnstableApi::class)
@Composable
fun AnimatedCoverVideo(
    url: String,
    modifier: Modifier = Modifier,
    onError: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val currentOnError = rememberUpdatedState(onError)
    val playerView = remember(url) { AtomicReference<PlayerView>() }
    val videoPlayer =
        remember(url) {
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
                    AnimatedCoverCache.createDataSourceFactory(context),
                )
            ExoPlayer
                .Builder(context)
                .setTrackSelector(trackSelector)
                .setLoadControl(loadControl)
                .setMediaSourceFactory(mediaSourceFactory)
                .build()
                .apply {
                    volume = 0f
                    repeatMode = Player.REPEAT_MODE_ALL
                    setMediaItem(MediaItem.fromUri(url))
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
