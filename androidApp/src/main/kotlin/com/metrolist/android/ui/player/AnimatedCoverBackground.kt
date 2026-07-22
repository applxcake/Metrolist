package com.metrolist.android.ui.player

import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.metrolist.android.R

@Composable
fun AnimatedCoverBackground(
    coverUrl: String?,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    onReady: ((Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    var isReady by remember(coverUrl) { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (isReady && visible) 1f else 0f,
        animationSpec = tween(durationMillis = 500),
        label = "animatedCoverAlpha",
    )

    val player =
        remember(coverUrl) {
            coverUrl?.let {
                val cacheDataSourceFactory = AnimatedCoverCache.createDataSourceFactory(context)
                val mediaSourceFactory =
                    if (cacheDataSourceFactory != null) {
                        ProgressiveMediaSource.Factory(cacheDataSourceFactory)
                    } else {
                        DefaultMediaSourceFactory(
                            DefaultHttpDataSource
                                .Factory()
                                .setConnectTimeoutMs(30_000)
                                .setReadTimeoutMs(60_000),
                        )
                    }

                ExoPlayer
                    .Builder(context)
                    .setLooper(android.os.Looper.getMainLooper())
                    .setMediaSourceFactory(mediaSourceFactory)
                    .build()
                    .apply {
                        repeatMode = Player.REPEAT_MODE_ONE
                        setMediaItem(MediaItem.fromUri(it))
                        prepare()
                        playWhenReady = true
                    }
            }
        }

    DisposableEffect(coverUrl) {
        val listener =
            object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY) {
                        isReady = true
                        onReady?.invoke(true)
                    }
                }

                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    onReady?.invoke(false)
                }
            }
        player?.addListener(listener)

        onDispose {
            player?.removeListener(listener)
            player?.stop()
            player?.release()
        }
    }

    if (coverUrl == null || player == null) return

    if (isReady) {
        AndroidView(
            factory = { ctx ->
                val layout =
                    LayoutInflater
                        .from(ctx)
                        .inflate(R.layout.animated_cover_player_view, FrameLayout(ctx), false) as PlayerView
                layout.apply {
                    this.player = player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
            },
            modifier = modifier.alpha(alpha),
        )
    }
}
