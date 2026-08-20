package com.metrolist.shared.playback

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import com.metrolist.shared.playback.ffmpeg.AudioRenderer
import com.metrolist.shared.playback.ffmpeg.FFmpegFrameGrabber
import com.metrolist.shared.playback.ffmpeg.Frame
import com.metrolist.shared.playback.ffmpeg.FrameGrabber
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_RGBA
import org.bytedeco.ffmpeg.global.avutil.AV_SAMPLE_FMT_S16
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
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
    private val onVideoSizeChanged: (width: Int, height: Int) -> Unit,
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

    @Volatile
    private var lastMasterClockMs = 0L

    @Volatile
    private var lastMasterClockNanos = 0L

    @Volatile
    private var lastReturnedClockMs = 0L

    private fun resetMasterClock(initialMs: Long = 0L) {
        lastMasterClockMs = initialMs
        lastMasterClockNanos = System.nanoTime()
        lastReturnedClockMs = initialMs
    }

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
                options["hwaccel"] = "auto"
                videoOptions["threads"] = "auto"
                videoOptions["flags"] = "low_delay"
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

                    options["probesize"] = "1000000"
                    options["analyzeduration"] = "1000000"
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
        resetMasterClock(0L)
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
            prepareBitmapPool(targetWidth, targetHeight)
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
                        resetMasterClock(startMs)
                    }
                    while (isRunning) {
                        if (isPaused && initialVideoFrameRendered) {
                            Thread.sleep(50)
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
                            resetMasterClock(landedMs)
                            initialVideoFrameRendered = false
                        }
                        val frame = g.grabFrame(audioRenderer != null, true, false, false, false)
                        if (frame == null) {
                            break
                        }
                        playbackSource?.updatePlaybackPosition(currentPositionProvider())
                        when {
                            frame.samples != null && audioRenderer != null -> {
                                if (!isPaused) writeAudio(frame)
                            }

                            frame.image != null || frame.type == Frame.Type.VIDEO -> {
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
                priority = Thread.NORM_PRIORITY + 1
                name = "VideoDecode-Thread"
                isDaemon = true
                start()
            }
    }

    actual fun pause() {
        isPaused = true
        audioRenderer?.pause()
        lastMasterClockMs = audioClock()
        lastMasterClockNanos = System.nanoTime()
        lastReturnedClockMs = lastMasterClockMs
    }

    actual fun resume() {
        if (decodeThread?.isAlive != true) {
            play(startPaused = false)
        } else {
            audioRenderer?.resume()
            lastMasterClockNanos = System.nanoTime()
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
        resetMasterClock(0L)
        val activeDecodeThread = decodeThread?.also { it.interrupt() }
        decodeThread = null
        val activeRenderer = audioRenderer
        audioRenderer = null
        val activeGrabber = grabber
        grabber = null
        val activeSource = seekableSource
        seekableSource = null
        pendingSeekMs = null
        for (i in bitmapPool.indices) {
            bitmapPool[i].reset()
            bitmapAddresses[i] = 0L
            imageBitmaps[i] = null
        }
        audioPcmBuffer = null
        audioByteBuffer = null
        audioShortBuffer = null
        cachedW = 0
        cachedH = 0
        currentStride = 0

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

    private var audioPcmBuffer: ByteArray? = null
    private var audioByteBuffer: ByteBuffer? = null
    private var audioShortBuffer: ShortBuffer? = null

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
                val neededBytes = buffer.remaining() * 2
                var byteArray = audioPcmBuffer
                if (byteArray == null || byteArray.size < neededBytes) {
                    byteArray = ByteArray(neededBytes)
                    audioPcmBuffer = byteArray
                    val byteBuf = ByteBuffer.wrap(byteArray).order(ByteOrder.LITTLE_ENDIAN)
                    audioByteBuffer = byteBuf
                    audioShortBuffer = byteBuf.asShortBuffer()
                }
                buffer.position(0)
                val targetShorts = audioShortBuffer
                if (targetShorts != null) {
                    targetShorts.position(0)
                    targetShorts.put(buffer)
                }
                renderer.writePcmData(byteArray)
            }

            is ByteBuffer -> {
                val neededBytes = buffer.remaining()
                var byteArray = audioPcmBuffer
                if (byteArray == null || byteArray.size < neededBytes) {
                    byteArray = ByteArray(neededBytes)
                    audioPcmBuffer = byteArray
                }
                buffer.position(0)
                buffer.get(byteArray, 0, neededBytes)
                renderer.writePcmData(byteArray)
            }

            else -> {}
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
        val g = grabber ?: return false
        val targetWidth = frame.imageWidth
        val targetHeight = frame.imageHeight
        if (currentStride == 0 || targetWidth != cachedW || targetHeight != cachedH) {
            prepareBitmapPool(targetWidth, targetHeight)
        }
        val stride = currentStride
        if (stride <= 0) return false

        bufferIndex = (bufferIndex + 1) % 3
        val dstAddr = bitmapAddresses[bufferIndex]
        if (dstAddr == 0L) return false

        val success = g.processImageToAddress(dstAddr, stride)
        if (!success) return false

        val bitmap = bitmapPool[bufferIndex]
        bitmap.notifyPixelsChanged()
        val imageBitmap = imageBitmaps[bufferIndex] ?: return false
        onFrame(imageBitmap)
        return true
    }

    private fun audioClock(): Long {
        val renderer = audioRenderer
        val rawClock =
            if (renderer != null) {
                renderer.getPlayedPositionMs()
            } else {
                positionProvider()
            }
        val now = System.nanoTime()
        if (isPaused) {
            lastMasterClockMs = rawClock
            lastMasterClockNanos = now
            lastReturnedClockMs = rawClock
            return rawClock
        }
        if (kotlin.math.abs(rawClock - lastMasterClockMs) > 500L) {
            lastMasterClockMs = rawClock
            lastMasterClockNanos = now
            lastReturnedClockMs = rawClock
            return rawClock
        }
        if (rawClock != lastMasterClockMs) {
            lastMasterClockMs = rawClock
            lastMasterClockNanos = now
        }
        val elapsedMs = ((now - lastMasterClockNanos) / 1_000_000L).coerceIn(0L, 150L)
        val interpolated = rawClock + elapsedMs
        val clock = if (interpolated >= lastReturnedClockMs) interpolated else lastReturnedClockMs
        lastReturnedClockMs = clock
        return clock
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

    private var bufferIndex = 0
    private val bitmapPool = Array(3) { Bitmap() }
    private val bitmapAddresses = LongArray(3) { 0L }
    private val imageBitmaps = arrayOfNulls<ImageBitmap>(3)
    private var cachedW = 0
    private var cachedH = 0
    private var currentStride = 0

    private fun prepareBitmapPool(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        cachedW = width
        cachedH = height
        val stride = width * 4
        currentStride = stride
        val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL, ColorSpace.sRGB)
        for (i in bitmapPool.indices) {
            val bitmap = bitmapPool[i]
            bitmap.reset()
            bitmap.allocPixels(info, stride)
            bitmapAddresses[i] = bitmap.peekPixels()?.addr ?: 0L
            imageBitmaps[i] = bitmap.asComposeImageBitmap()
        }
        bufferIndex = 0
    }

    private companion object {
        const val MAX_DECODE_HEIGHT = 2160
        const val SYNC_AHEAD_ALLOWANCE_MS = 2L
        const val DROP_THRESHOLD_MS = 60L
        const val MAX_WAIT_MS = 5_000L
        const val INITIAL_SEEK_MIN_MS = 1_000L
        const val INITIAL_SEEK_LEAD_MS = 0L
    }
}
