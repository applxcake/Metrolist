package com.metrolist.shared.playback

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.metrolist.shared.playback.ffmpeg.AudioRenderer
import com.metrolist.shared.playback.ffmpeg.FFmpegFrameGrabber
import com.metrolist.shared.playback.ffmpeg.Frame
import com.metrolist.shared.playback.ffmpeg.FrameGrabber
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_RGBA
import org.bytedeco.ffmpeg.global.avutil.AV_SAMPLE_FMT_S16
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.ShortBuffer
import java.util.concurrent.locks.LockSupport
import kotlin.math.roundToInt

/**
 * Decodes a YouTube video stream (video + audio) with FFmpegFrameGrabber on the desktop.
 * Audio is rendered through an [AudioRenderer] from the same demuxer, so the
 * video frames are naturally synced to the audio clock that is actually heard.
 *
 * When the stream has no audio track, falls back to the [positionProvider] master clock.
 */
actual class VideoPlayer actual constructor(
    private val onFrame: (ImageBitmap) -> Unit,
    private val onEnded: () -> Unit,
    private val onSeekLanded: ((Long) -> Unit)?,
    private val onVideoSizeChanged: (Int, Int) -> Unit,
    private val onRenderedFirstFrame: () -> Unit,
) {
    private var grabber: FFmpegFrameGrabber? = null
    private var audioRenderer: AudioRenderer? = null
    private var seekableSource: SeekableMediaSource? = null

    @Volatile
    private var isRunning = false

    @Volatile
    private var isPaused = false

    @Volatile
    private var pendingSeekMs: Long? = null

    @Volatile
    private var discardAudioUntilMs: Long? = null

    @Volatile
    private var positionProvider: () -> Long = { 0L }

    @Volatile
    private var volume = 1.0f

    private var decodeThread: Thread? = null

    private var targetWidth = 0
    private var targetHeight = 0

    @Volatile
    private var loadJobId = 0L

    /** True when the loaded stream contains its own audio track. */
    actual val hasOwnAudio: Boolean
        get() = audioRenderer != null

    actual fun load(
        url: String,
        headers: Map<String, String>,
        positionProvider: () -> Long,
    ): Boolean =
        prepare(positionProvider, null) {
            FFmpegFrameGrabber(url).apply {
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    options["reconnect"] = "1"
                    options["reconnect_streamed"] = "1"
                    options["reconnect_delay_max"] = "5"
                    options["timeout"] = "15000000"
                    options["rw_timeout"] = "15000000"
                    options["user_agent"] =
                        headers.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
                            ?: "Mozilla/5.0 (Windows NT 10.0; Win64; x64)"
                    headers
                        .filterKeys { !it.equals("User-Agent", ignoreCase = true) }
                        .takeIf { it.isNotEmpty() }
                        ?.entries
                        ?.joinToString(separator = "\r\n", postfix = "\r\n") { "${it.key}: ${it.value}" }
                        ?.let { options["headers"] = it }

                    options["probesize"] = "2000000"
                    options["analyzeduration"] = "2000000"
                }
            }
        }

    actual fun load(
        source: SeekableMediaSource,
        positionProvider: () -> Long,
    ): Boolean {
        val input = source as? InputStream
        if (input == null) {
            source.close()
            return false
        }
        val maximumSize = source.mediaSize?.coerceIn(1L, Int.MAX_VALUE.toLong() - 8L)?.toInt() ?: 1
        return prepare(positionProvider, source) { FFmpegFrameGrabber(input, maximumSize) }
    }

    private fun prepare(
        positionProvider: () -> Long,
        source: SeekableMediaSource?,
        createGrabber: () -> FFmpegFrameGrabber,
    ): Boolean {
        close()
        seekableSource = source
        this.positionProvider = positionProvider
        val currentLoadJobId = System.nanoTime()
        loadJobId = currentLoadJobId
        return try {
            val g =
                createGrabber().apply {
                    sampleFormat = AV_SAMPLE_FMT_S16
                    pixelFormat = AV_PIX_FMT_RGBA
                    imageMode = FrameGrabber.ImageMode.COLOR
                    start()
                }
            if (loadJobId != currentLoadJobId) {
                g.release()
                return false
            }
            if (!g.hasVideo()) {
                g.release()
                return false
            }
            if (g.hasAudio()) {
                audioRenderer = AudioRenderer(g.sampleRate, g.audioChannels).also { it.setVolume(volume) }
            }
            val nativeWidth = g.imageWidth
            val nativeHeight = g.imageHeight
            val scale = if (nativeHeight > MAX_DECODE_HEIGHT) MAX_DECODE_HEIGHT.toFloat() / nativeHeight else 1f
            targetWidth = (nativeWidth * scale).roundToInt().coerceAtLeast(2)
            targetHeight = (nativeHeight * scale).roundToInt().coerceAtLeast(2)
            g.imageWidth = targetWidth
            g.imageHeight = targetHeight
            grabber = g
            onVideoSizeChanged(targetWidth, targetHeight)
            true
        } catch (e: Exception) {
            runCatching { close() }
            false
        }
    }

    actual fun play(startPaused: Boolean) {
        if (decodeThread?.isAlive == true) return
        val g = grabber ?: return
        val playbackLoadJobId = loadJobId
        val playbackSource = seekableSource
        val currentPositionProvider = positionProvider
        isRunning = true
        isPaused = startPaused
        if (!startPaused) {
            audioRenderer?.resume()
        } else {
            audioRenderer?.pause()
        }
        decodeThread =
            Thread {
                var initialVideoFrameRendered = false
                try {
                    if (isRunning) {
                        val startMs = currentPositionProvider()
                        playbackSource?.updatePlaybackPosition(startMs)
                        if (startMs > INITIAL_SEEK_MIN_MS) {
                            try {
                                g.setTimestamp((startMs - INITIAL_SEEK_LEAD_MS) * 1000, false)
                                onSeekLanded?.invoke(g.timestamp / 1000)
                            } catch (e: Exception) {
                                println("[VideoPlayer] Initial seek failed: ${e.message}")
                            }
                        }
                        audioRenderer?.resetPosition(startMs)
                        discardAudioUntilMs = startMs
                    }
                    while (isRunning) {
                        if (isPaused && initialVideoFrameRendered) {
                            Thread.sleep(10)
                            continue
                        }
                        val seekTarget = pendingSeekMs
                        if (seekTarget != null) {
                            pendingSeekMs = null
                            playbackSource?.updatePlaybackPosition(seekTarget)
                            var landedMs = seekTarget
                            try {
                                g.setTimestamp(seekTarget * 1000, false)
                                landedMs = g.timestamp / 1000
                            } catch (e: Exception) {
                                println("[VideoPlayer] Seek failed: ${e.message}")
                            }
                            onSeekLanded?.invoke(landedMs)
                            audioRenderer?.resetPosition(landedMs)
                            discardAudioUntilMs = landedMs
                            initialVideoFrameRendered = false
                        }
                        val frame = g.grabFrame(audioRenderer != null, true, true, false, false)
                        if (frame == null) {
                            break
                        }
                        playbackSource?.updatePlaybackPosition(currentPositionProvider())
                        when {
                            frame.samples != null && audioRenderer != null -> {
                                if (!isPaused) writeAudio(frame)
                            }

                            frame.image != null -> {
                                val force = isPaused || !initialVideoFrameRendered
                                val rendered = renderVideo(frame, forceRender = force, isInitialFrame = !initialVideoFrameRendered)
                                if (rendered) {
                                    if (!initialVideoFrameRendered) {
                                        onRenderedFirstFrame()
                                    }
                                    initialVideoFrameRendered = true
                                }
                            }
                        }
                    }
                } catch (e: InterruptedException) {
                    println("[VideoPlayer] Interrupted: ${e.message}")
                } catch (e: Exception) {
                    println("[VideoPlayer] Exception in decode loop: ${e.stackTraceToString()}")
                } finally {
                    if (loadJobId == playbackLoadJobId) {
                        isRunning = false
                        onEnded()
                    }
                }
            }.apply {
                priority = Thread.MAX_PRIORITY
                name = "VideoDecode-Thread"
                isDaemon = true
                start()
            }
    }

    actual fun pause() {
        isPaused = true
        audioRenderer?.pause()
    }

    actual fun resume() {
        if (decodeThread?.isAlive != true) {
            play(startPaused = false)
        } else {
            audioRenderer?.resume()
            isPaused = false
        }
    }

    actual fun seekTo(positionMs: Long) {
        val seekTargetMs = positionMs.coerceAtLeast(0L)
        seekableSource?.updatePlaybackPosition(seekTargetMs)
        pendingSeekMs = seekTargetMs
    }

    actual fun setVolume(volume: Float) {
        this.volume = volume.coerceIn(0.0f, 1.0f)
        audioRenderer?.setVolume(this.volume)
    }

    actual fun setSurface(surface: Any?) {
        // No-op on desktop as it renders to ImageBitmap via onFrame
    }

    actual fun close() {
        isRunning = false
        isPaused = false
        val activeDecodeThread = decodeThread?.also { it.interrupt() }
        decodeThread = null
        val activeRenderer = audioRenderer
        audioRenderer = null
        val activeGrabber = grabber
        grabber = null
        val activeSource = seekableSource
        seekableSource = null
        currentSkiaImage?.close()
        currentSkiaImage = null
        pendingSeekMs = null
        pixelBuffer = null

        try {
            activeDecodeThread?.join(300)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }

        if (activeDecodeThread?.isAlive == true) {
            Thread {
                runCatching { activeDecodeThread.join() }
                runCatching { activeRenderer?.close() }
                runCatching { activeGrabber?.release() }
                runCatching { activeSource?.close() }
            }.apply {
                name = "VideoCleanup-Thread"
                isDaemon = true
                start()
            }
        } else {
            runCatching { activeRenderer?.close() }
            runCatching { activeGrabber?.release() }
            runCatching { activeSource?.close() }
        }
    }

    private fun writeAudio(frame: Frame) {
        val frameMs = frame.timestamp / 1000
        val discardUntil = discardAudioUntilMs
        if (discardUntil != null && frameMs < discardUntil) {
            return
        }

        val samples = frame.samples ?: return
        if (samples.isEmpty()) return
        val renderer = audioRenderer ?: return
        when (val buffer = samples[0]) {
            is ShortBuffer -> {
                val byteArray = ByteArray(buffer.remaining() * 2)
                ByteBuffer
                    .wrap(byteArray)
                    .order(ByteOrder.LITTLE_ENDIAN)
                    .asShortBuffer()
                    .put(buffer)
                renderer.writePcmData(byteArray)
            }

            is ByteBuffer -> {
                val byteArray = ByteArray(buffer.remaining())
                buffer.get(byteArray)
                renderer.writePcmData(byteArray)
            }

            else -> {
                Unit
            }
        }
    }

    private fun renderVideo(
        frame: Frame,
        forceRender: Boolean = false,
        isInitialFrame: Boolean = false,
    ): Boolean {
        val frameMs = frame.timestamp / 1000
        val clock = audioClock()
        if (!forceRender) {
            if (clock < frameMs - SYNC_AHEAD_ALLOWANCE_MS) {
                if (!waitForAudioClock(frameMs)) return false
            }
            val diff = clock - frameMs
            if (diff > DROP_THRESHOLD_MS && !isInitialFrame) {
                return false
            }
        }
        val bitmap = toBitmap(frame)
        if (bitmap == null) {
            return false
        }
        onFrame(bitmap)
        return true
    }

    private fun audioClock(): Long {
        val renderer = audioRenderer
        return if (renderer != null) {
            renderer.getPlayedPositionMs()
        } else {
            positionProvider()
        }
    }

    private fun waitForAudioClock(frameMs: Long): Boolean {
        while (isRunning && !isPaused) {
            if (pendingSeekMs != null) return false
            val clock = audioClock()
            val remainingMs = frameMs - clock
            if (remainingMs <= 0) return true
            if (remainingMs > MAX_WAIT_MS) return true
            val parkNanos = (remainingMs * 1_000_000L).coerceAtMost(10_000_000L)
            LockSupport.parkNanos(parkNanos)
        }
        return isRunning
    }

    private var currentSkiaImage: Image? = null
    private var pixelBuffer: ByteArray? = null

    private fun toBitmap(frame: Frame): ImageBitmap? {
        val buffer = frame.image?.get(0) as? ByteBuffer ?: return null
        val width = frame.imageWidth
        val height = frame.imageHeight
        val stride = frame.imageStride
        if (width <= 0 || height <= 0 || stride <= 0) return null

        val requiredPixelSize = stride * height
        if (pixelBuffer?.size != requiredPixelSize) {
            pixelBuffer = ByteArray(requiredPixelSize)
        }
        val pixels = pixelBuffer!!

        buffer.position(0)
        val readBytes = buffer.remaining().coerceAtMost(requiredPixelSize)
        buffer.get(pixels, 0, readBytes)

        val newImage =
            Image.makeRaster(
                ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL, ColorSpace.sRGB),
                pixels,
                stride,
            )
        val composeBitmap = newImage.toComposeImageBitmap()
        currentSkiaImage?.close()
        currentSkiaImage = newImage
        return composeBitmap
    }

    private companion object {
        const val MAX_DECODE_HEIGHT = 1080
        const val SYNC_AHEAD_ALLOWANCE_MS = 1L
        const val DROP_THRESHOLD_MS = 150L
        const val MAX_WAIT_MS = 5_000L
        const val INITIAL_SEEK_MIN_MS = 1_000L
        const val INITIAL_SEEK_LEAD_MS = 0L
    }
}
