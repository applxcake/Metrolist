package com.metrolist.android.ui.player

import android.view.LayoutInflater
import android.widget.FrameLayout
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
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.metrolist.android.R

@Composable
fun AnimatedCoverBackground(
    coverUrl: String?,
    modifier: Modifier = Modifier,
    onReady: ((Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    var hasFrame by remember(coverUrl) { mutableStateOf(false) }

    val player =
        remember(coverUrl) {
            coverUrl?.let {
                val cacheDataSourceFactory = AnimatedCoverCache.createDataSourceFactory(context)
                val dataSourceFactory =
                    cacheDataSourceFactory
                        ?: DefaultHttpDataSource
                            .Factory()
                            .setConnectTimeoutMs(30_000)
                            .setReadTimeoutMs(60_000)

                ExoPlayer
                    .Builder(context)
                    .setLooper(android.os.Looper.getMainLooper())
                    .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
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
                override fun onRenderedFirstFrame() {
                    hasFrame = true
                    onReady?.invoke(true)
                }

                override fun onPlayerError(error: PlaybackException) {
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

    AndroidView(
        factory = { ctx ->
            LayoutInflater
                .from(ctx)
                .inflate(R.layout.animated_cover_player_view, FrameLayout(ctx), false)
                .let { it as PlayerView }
                .apply {
                    this.player = player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
        },
        modifier = modifier.alpha(if (hasFrame) 1f else 0f),
    )
}
