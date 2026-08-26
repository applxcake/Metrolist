package com.metrolist.shared.playback

import android.net.Uri
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.TextureView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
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

actual typealias VideoFrame = Any

/**
 * A native Android video player implementation using Media3 ExoPlayer.
 * This provides hardware acceleration and full quality support (1080p, 4K).
 * It synchronizes to the provided master clock (usually the FFmpeg audio clock).
 */
@UnstableApi
@Suppress("UNUSED_PARAMETER")
actual class VideoPlayer actual constructor(
    private val onFrame: (VideoFrame) -> Unit,
    private val onEnded: () -> Unit,
    private val onSeekLanded: ((Long) -> Unit)?,
    private val onVideoSizeChanged: (width: Int, height: Int) -> Unit,
    private val onRenderedFirstFrame: () -> Unit,
    private val looping: Boolean,
) {
    private val context = AndroidContextProvider.applicationContext
    private var exoPlayer: ExoPlayer? = null
    private var positionProvider: () -> Long = { 0L }
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var syncJob: Job? = null
    private var surface: Any? = null
    private var seekableSource: SeekableMediaSource? = null
    private var syncSuppressedUntilNanos = 0L

    actual val hasOwnAudio: Boolean = false

    actual fun getStats(): VideoPlayerStats {
        val player = exoPlayer
        val format = player?.videoFormat
        return VideoPlayerStats(
            videoCodec = format?.sampleMimeType ?: "",
            videoResolution = if (format != null) "${format.width}x${format.height}" else "",
            fps = format?.frameRate?.toDouble() ?: 0.0,
            targetFps = format?.frameRate?.toDouble() ?: 0.0,
            videoBitrateKbps = (format?.bitrate?.toLong() ?: 0L) / 1000L,
            videoPtsMs = player?.currentPosition ?: 0L,
            audioClockMs = positionProvider(),
            volume = player?.volume ?: 0f,
            isPaused = player?.isPlaying == false,
        )
    }

    actual fun load(
        url: String,
        headers: Map<String, String>,
        positionProvider: () -> Long,
    ): Boolean =
        prepare(
            dataSourceFactory =
                DefaultHttpDataSource
                    .Factory()
                    .setDefaultRequestProperties(headers)
                    .setAllowCrossProtocolRedirects(true),
            mediaItem = MediaItem.fromUri(url),
            source = null,
            positionProvider = positionProvider,
        )

    actual fun load(
        source: SeekableMediaSource,
        positionProvider: () -> Long,
    ): Boolean =
        prepare(
            dataSourceFactory = DataSource.Factory { SeekableMediaDataSource(source) },
            mediaItem = MediaItem.fromUri(SABR_VIDEO_URI),
            source = source,
            positionProvider = positionProvider,
        )

    private fun prepare(
        dataSourceFactory: DataSource.Factory,
        mediaItem: MediaItem,
        source: SeekableMediaSource?,
        positionProvider: () -> Long,
    ): Boolean {
        this.positionProvider = positionProvider
        syncJob?.cancel()
        val previousSource = seekableSource
        seekableSource = null
        previousSource?.close()
        exoPlayer?.release()
        exoPlayer = null
        seekableSource = source

        return try {
            val mediaSourceFactory = DefaultMediaSourceFactory(context).setDataSourceFactory(dataSourceFactory)
            exoPlayer =
                ExoPlayer
                    .Builder(context)
                    .setMediaSourceFactory(mediaSourceFactory)
                    .build()
                    .apply {
                        setMediaItem(mediaItem)
                        volume = 0f // We use the shared FFmpeg engine for audio
                        repeatMode = if (looping) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF

                        addListener(
                            object : Player.Listener {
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
                            },
                        )

                        applySurface(this, this@VideoPlayer.surface)
                        prepare()
                    }
            true
        } catch (e: Exception) {
            source?.close()
            if (seekableSource === source) seekableSource = null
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
        seekableSource?.updatePlaybackPosition(positionMs)
        syncSuppressedUntilNanos = System.nanoTime() + SYNC_AFTER_SEEK_DELAY_NANOS
        exoPlayer?.let {
            it.setPlaybackSpeed(1.0f)
            it.seekTo(positionMs)
        }
    }

    actual fun setVolume(volume: Float) {
        exoPlayer?.volume = volume
    }

    actual fun setSurface(surface: Any?) {
        this.surface = surface
        exoPlayer?.let { applySurface(it, surface) }
    }

    private fun applySurface(
        player: Player,
        surface: Any?,
    ) {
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
        val activeSource = seekableSource
        seekableSource = null
        activeSource?.close()
        exoPlayer?.release()
        exoPlayer = null
    }

    private fun startSync() {
        syncJob?.cancel()
        syncJob =
            scope.launch {
                while (isActive) {
                    val player = exoPlayer ?: break
                    val masterClock = positionProvider()
                    seekableSource?.updatePlaybackPosition(masterClock)
                    val nowNanos = System.nanoTime()
                    if (
                        player.playbackState == Player.STATE_BUFFERING ||
                        nowNanos < syncSuppressedUntilNanos
                    ) {
                        delay(100)
                        continue
                    }
                    if (!player.isPlaying && !player.playWhenReady && player.playbackState != Player.STATE_BUFFERING) {
                        delay(100)
                        continue
                    }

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
                                syncSuppressedUntilNanos = nowNanos + SYNC_AFTER_SEEK_DELAY_NANOS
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

    private class SeekableMediaDataSource(
        private val source: SeekableMediaSource,
    ) : BaseDataSource(false) {
        private var opened = false
        private var uri = Uri.EMPTY
        private var readPosition = 0L
        private var bytesRemaining = C.LENGTH_UNSET.toLong()

        override fun open(dataSpec: DataSpec): Long {
            uri = dataSpec.uri
            transferInitializing(dataSpec)
            source.seekToMediaPosition(dataSpec.position)
            readPosition = dataSpec.position
            val availableBytes = source.mediaSize?.minus(dataSpec.position)?.coerceAtLeast(0L)
            bytesRemaining =
                when {
                    dataSpec.length != C.LENGTH_UNSET.toLong() -> {
                        availableBytes?.let { minOf(dataSpec.length, it) } ?: dataSpec.length
                    }

                    availableBytes != null -> {
                        availableBytes
                    }

                    else -> {
                        C.LENGTH_UNSET.toLong()
                    }
                }
            opened = true
            transferStarted(dataSpec)
            return bytesRemaining
        }

        override fun read(
            buffer: ByteArray,
            offset: Int,
            length: Int,
        ): Int {
            if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
            val requestedLength =
                if (bytesRemaining == C.LENGTH_UNSET.toLong()) {
                    length
                } else {
                    minOf(length.toLong(), bytesRemaining).toInt()
                }
            val count = source.readAtMediaPosition(readPosition, buffer, offset, requestedLength)
            if (count <= 0) return C.RESULT_END_OF_INPUT
            readPosition += count
            if (bytesRemaining != C.LENGTH_UNSET.toLong()) bytesRemaining -= count
            bytesTransferred(count)
            return count
        }

        override fun getUri(): Uri = uri

        override fun close() {
            if (opened) {
                opened = false
                transferEnded()
            }
        }
    }

    private companion object {
        val SABR_VIDEO_URI: Uri = Uri.parse("sabr-video://stream")
        const val SYNC_AFTER_SEEK_DELAY_NANOS = 3_000_000_000L
    }
}
