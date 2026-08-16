package com.metrolist.shared.playback

import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.TextureView
import androidx.compose.ui.graphics.ImageBitmap
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.metrolist.shared.youtube.playback.AndroidContextProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * A native Android video player implementation using Media3 ExoPlayer.
 * This provides hardware acceleration and full quality support (1080p, 4K).
 * It synchronizes to the provided master clock (usually the FFmpeg audio clock).
 */
@UnstableApi
actual class VideoPlayer actual constructor(
    private val onFrame: (ImageBitmap) -> Unit,
    private val onEnded: () -> Unit,
    private val onSeekLanded: ((Long) -> Unit)?,
    private val onVideoSizeChanged: (Int, Int) -> Unit,
    private val onRenderedFirstFrame: () -> Unit,
) {
    private val context = AndroidContextProvider.applicationContext
    private var exoPlayer: ExoPlayer? = null
    private var positionProvider: () -> Long = { 0L }
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var syncJob: Job? = null
    private var surface: Any? = null

    actual val hasOwnAudio: Boolean = false

    actual fun load(
        url: String,
        headers: Map<String, String>,
        positionProvider: () -> Long,
    ): Boolean {
        this.positionProvider = positionProvider
        
        // Cleanup existing
        syncJob?.cancel()
        exoPlayer?.release()

        return try {
            val dataSourceFactory = DefaultHttpDataSource.Factory()
                .setDefaultRequestProperties(headers)
                .setAllowCrossProtocolRedirects(true)
            
            val mediaSourceFactory = DefaultMediaSourceFactory(context)
                .setDataSourceFactory(dataSourceFactory)

            exoPlayer = ExoPlayer.Builder(context)
                .setMediaSourceFactory(mediaSourceFactory)
                .build().apply {
                    setMediaItem(MediaItem.fromUri(url))
                    volume = 0f // We use the shared FFmpeg engine for audio
                    repeatMode = Player.REPEAT_MODE_OFF
                    
                    addListener(object : Player.Listener {
                        override fun onPlaybackStateChanged(state: Int) {
                            if (state == Player.STATE_ENDED) onEnded()
                        }

                        override fun onPositionDiscontinuity(
                            oldPosition: Player.PositionInfo,
                            newPosition: Player.PositionInfo,
                            reason: Int,
                        ) {
                            if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                                onSeekLanded?.invoke(exoPlayer?.currentPosition ?: 0L)
                            }
                        }

                        override fun onVideoSizeChanged(videoSize: VideoSize) {
                            this@VideoPlayer.onVideoSizeChanged(videoSize.width, videoSize.height)
                        }

                        override fun onRenderedFirstFrame() {
                            this@VideoPlayer.onRenderedFirstFrame()
                        }
                    })
                    
                    applySurface(this, this@VideoPlayer.surface)
                    prepare()
                }
            true
        } catch (e: Exception) {
            false
        }
    }

    actual fun play(startPaused: Boolean) {
        exoPlayer?.let {
            it.playWhenReady = !startPaused
            startSync()
        }
    }

    private var isPausedByUser = false

    actual fun pause() {
        isPausedByUser = true
        exoPlayer?.pause()
        syncJob?.cancel()
    }

    actual fun resume() {
        isPausedByUser = false
        exoPlayer?.play()
        startSync()
    }

    actual fun seekTo(positionMs: Long) {
        exoPlayer?.seekTo(positionMs)
    }

    actual fun setVolume(volume: Float) {
        exoPlayer?.volume = volume
    }

    actual fun setSurface(surface: Any?) {
        this.surface = surface
        exoPlayer?.let { applySurface(it, surface) }
    }

    private fun applySurface(player: Player, surface: Any?) {
        when (surface) {
            is Surface -> player.setVideoSurface(surface)
            is SurfaceHolder -> player.setVideoSurfaceHolder(surface)
            is SurfaceView -> player.setVideoSurfaceView(surface)
            is TextureView -> player.setVideoTextureView(surface)
            else -> player.setVideoSurface(null)
        }
    }

    actual fun close() {
        syncJob?.cancel()
        exoPlayer?.release()
        exoPlayer = null
    }

    private fun startSync() {
        syncJob?.cancel()
        syncJob = scope.launch {
            while (isActive) {
                val player = exoPlayer ?: break
                if (!player.isPlaying && !player.playWhenReady && player.playbackState != Player.STATE_BUFFERING) {
                    delay(100)
                    continue
                }
                
                val masterClock = positionProvider()
                val videoClock = player.currentPosition
                val diff = masterClock - videoClock
                
                // If video was paused by user, allow slight drift without seeking on resume
                if (isPausedByUser && Math.abs(diff) < 5000) {
                    player.setPlaybackSpeed(1.0f)
                } else {
                    // If drift is significant, seek. If minor, adjust playback speed.
                    when {
                        Math.abs(diff) > 2000 -> {
                            player.seekTo(masterClock)
                            player.setPlaybackSpeed(1.0f)
                        }
                        Math.abs(diff) > 500 -> {
                            // Coarse sync via seek
                            player.seekTo(masterClock)
                            player.setPlaybackSpeed(1.0f)
                        }
                        Math.abs(diff) > 50 -> {
                            // Fine sync via speed adjustment (5% increments)
                            val speed = if (diff > 0) 1.05f else 0.95f
                            player.setPlaybackSpeed(speed)
                        }
                        else -> {
                            player.setPlaybackSpeed(1.0f)
                        }
                    }
                }
                delay(200)
            }
        }
    }
}
