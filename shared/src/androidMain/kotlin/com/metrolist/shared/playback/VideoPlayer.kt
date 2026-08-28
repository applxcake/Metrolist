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
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.metrolist.shared.youtube.playback.AndroidContextProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

actual typealias VideoFrame = Any

/**
 * A native Android video player implementation using Media3 ExoPlayer.
 * This provides hardware acceleration and full quality support (1080p, 4K).
 * It synchronizes to the provided master clock (usually the primary audio clock).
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
                    .setConnectTimeoutMs(8_000)
                    .setReadTimeoutMs(15_000)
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
            val renderersFactory =
                DefaultRenderersFactory(context)
                    .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
                    .setEnableDecoderFallback(true)
                    .setMediaCodecSelector(MediaCodecSelector.DEFAULT)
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
                    .setBufferDurationsMs(
                        2_500,
                        15_000,
                        500,
                        1_000,
                    ).setPrioritizeTimeOverSizeThresholds(true)
                    .setBackBuffer(
                        2_000,
                        true,
                    ).build()

            exoPlayer =
                ExoPlayer
                    .Builder(context, renderersFactory)
                    .setMediaSourceFactory(mediaSourceFactory)
                    .setTrackSelector(trackSelector)
                    .setLoadControl(loadControl)
                    .build()
                    .apply {
                        setMediaItem(mediaItem)
                        volume = 0f // Audio is handled by the primary playback engine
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
                var currentAppliedSpeed = 1.0f
                while (isActive) {
                    val player = exoPlayer ?: break
                    val masterClock = positionProvider()
                    seekableSource?.updatePlaybackPosition(masterClock)
                    val nowNanos = System.nanoTime()

                    if (
                        player.playbackState == Player.STATE_BUFFERING ||
                        player.playbackState == Player.STATE_IDLE ||
                        nowNanos < syncSuppressedUntilNanos
                    ) {
                        delay(150)
                        continue
                    }
                    if (!player.isPlaying && !player.playWhenReady) {
                        if (currentAppliedSpeed != 1.0f) {
                            currentAppliedSpeed = 1.0f
                            player.setPlaybackSpeed(1.0f)
                        }
                        delay(150)
                        continue
                    }

                    val videoClock = player.currentPosition
                    val diff = masterClock - videoClock
                    val absDiff = abs(diff)

                    // If video was paused by user, allow slight drift without seeking on resume
                    if (isPausedByUser && absDiff < 5000) {
                        if (currentAppliedSpeed != 1.0f) {
                            currentAppliedSpeed = 1.0f
                            player.setPlaybackSpeed(1.0f)
                        }
                    } else {
                        when {
                            absDiff > 2500 -> {
                                // Large drift (e.g. major stall or sleep wake): hard seek to audio position
                                player.seekTo(masterClock)
                                if (currentAppliedSpeed != 1.0f) {
                                    currentAppliedSpeed = 1.0f
                                    player.setPlaybackSpeed(1.0f)
                                }
                                syncSuppressedUntilNanos = nowNanos + SYNC_AFTER_SEEK_DELAY_NANOS
                            }

                            absDiff <= 120 -> {
                                // Within comfortable deadband: perfect sync, keep 1.0x
                                if (currentAppliedSpeed != 1.0f) {
                                    currentAppliedSpeed = 1.0f
                                    player.setPlaybackSpeed(1.0f)
                                }
                            }

                            absDiff <= 600 -> {
                                // Mild drift: apply subtle speed adjustment (+/- 3%)
                                val targetSpeed = if (diff > 0) 1.03f else 0.97f
                                if (currentAppliedSpeed != targetSpeed) {
                                    currentAppliedSpeed = targetSpeed
                                    player.setPlaybackSpeed(targetSpeed)
                                }
                            }

                            else -> {
                                // Moderate drift: apply moderate speed adjustment (+/- 7%)
                                val targetSpeed = if (diff > 0) 1.07f else 0.93f
                                if (currentAppliedSpeed != targetSpeed) {
                                    currentAppliedSpeed = targetSpeed
                                    player.setPlaybackSpeed(targetSpeed)
                                }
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
