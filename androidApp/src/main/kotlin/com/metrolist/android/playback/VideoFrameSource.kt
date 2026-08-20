package com.metrolist.android.playback

import android.util.Log
import com.metrolist.shared.playback.ffmpeg.FFmpegFrameGrabber
import com.metrolist.shared.playback.ffmpeg.Frame
import com.metrolist.shared.playback.ffmpeg.FrameGrabber
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_RGBA
import java.util.concurrent.locks.LockSupport
import kotlin.math.roundToInt

/**
 * Decodes the separate video-only stream that the resolver returns as the resource's
 * `videoUrl` in video mode. The audio engine keeps playing the full-quality adaptive
 * audio stream, so frames are synchronized to the audio clock provided by
 * [positionProvider].
 *
 * Mirrors the desktop `VideoPlayer` model: one grabber per video, decode on a
 * background thread, drop or hold frames based on the audio position.
 */
class VideoFrameSource(
    private val onFrame: (Frame) -> Unit,
    private val positionProvider: () -> Long,
) {
    private var grabber: FFmpegFrameGrabber? = null

    @Volatile
    private var isRunning = false

    @Volatile
    private var isPaused = false

    @Volatile
    private var pendingSeekMs: Long? = null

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

    fun load(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): Boolean {
        close()
        resetMasterClock(0L)
        val currentLoadJobId = System.nanoTime()
        loadJobId = currentLoadJobId
        return try {
            val g =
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
                        options["probesize"] = "2000000" // 2MB
                        options["analyzeduration"] = "2000000" // 2 seconds
                    }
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
            val nativeWidth = g.imageWidth
            val nativeHeight = g.imageHeight
            val scale = if (nativeHeight > MAX_DECODE_HEIGHT) MAX_DECODE_HEIGHT.toFloat() / nativeHeight else 1f
            targetWidth = (nativeWidth * scale).roundToInt().coerceAtLeast(2)
            targetHeight = (nativeHeight * scale).roundToInt().coerceAtLeast(2)
            g.imageWidth = targetWidth
            g.imageHeight = targetHeight
            grabber = g
            true
        } catch (e: Exception) {
            runCatching { close() }
            Log.w(TAG, "video load failed: ${e.message}")
            false
        }
    }

    fun play(startPaused: Boolean = false) {
        if (decodeThread?.isAlive == true) return
        val g = grabber ?: return
        isRunning = true
        isPaused = startPaused
        decodeThread =
            Thread {
                var initialFrameRendered = false
                try {
                    if (isRunning) {
                        val startMs = positionProvider()
                        if (startMs > INITIAL_SEEK_MIN_MS) {
                            try {
                                g.setTimestamp((startMs - INITIAL_SEEK_LEAD_MS) * 1000, false)
                            } catch (e: Exception) {
                                Log.w(TAG, "video initial seek failed: ${e.message}")
                            }
                        }
                        resetMasterClock(startMs)
                    }
                    while (isRunning) {
                        if (isPaused && initialFrameRendered) {
                            Thread.sleep(10)
                            continue
                        }
                        val seekTarget = pendingSeekMs
                        if (seekTarget != null) {
                            pendingSeekMs = null
                            try {
                                g.setTimestamp(seekTarget * 1000, false)
                            } catch (e: Exception) {
                                Log.w(TAG, "video seek failed: ${e.message}")
                            }
                            resetMasterClock(seekTarget)
                            initialFrameRendered = false
                        }
                        val frame = g.grabFrame(false, true, true, false, false) ?: break
                        if (frame.image != null) {
                            val force = isPaused || !initialFrameRendered
                            val rendered = renderVideo(frame, forceRender = force, isInitialFrame = !initialFrameRendered)
                            if (rendered) initialFrameRendered = true
                        }
                    }
                } catch (_: InterruptedException) {
                    // Thread interrupted on stop/close
                } catch (e: Exception) {
                    Log.w(TAG, "video decode loop failed", e)
                } finally {
                    isRunning = false
                }
            }.apply {
                priority = Thread.MAX_PRIORITY
                name = "VideoFrameSource-Thread"
                isDaemon = true
                start()
            }
    }

    fun pause() {
        isPaused = true
        lastMasterClockMs = clock()
        lastMasterClockNanos = System.nanoTime()
        lastReturnedClockMs = lastMasterClockMs
    }

    fun resume() {
        if (decodeThread?.isAlive != true) {
            play(startPaused = false)
        } else {
            lastMasterClockNanos = System.nanoTime()
            isPaused = false
        }
    }

    fun seekTo(positionMs: Long) {
        pendingSeekMs = positionMs.coerceAtLeast(0L)
    }

    fun videoSizeLabel(): String = "${targetWidth}x$targetHeight"

    fun isPlaying(): Boolean = isRunning && !isPaused

    fun close() {
        isRunning = false
        isPaused = false
        resetMasterClock(0L)
        val activeDecodeThread = decodeThread?.also { it.interrupt() }
        decodeThread = null
        val activeGrabber = grabber
        grabber = null
        pendingSeekMs = null
        try {
            activeDecodeThread?.join(300)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        if (activeDecodeThread?.isAlive == true) {
            Thread {
                runCatching { activeDecodeThread.join() }
                runCatching { activeGrabber?.release() }
            }.apply {
                name = "VideoFrameSource-Cleanup-Thread"
                isDaemon = true
                start()
            }
        } else {
            runCatching { activeGrabber?.release() }
        }
    }

    private fun clock(): Long {
        val rawClock = positionProvider()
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
        val currentClock = if (interpolated >= lastReturnedClockMs) interpolated else lastReturnedClockMs
        lastReturnedClockMs = currentClock
        return currentClock
    }

    private fun renderVideo(
        frame: Frame,
        forceRender: Boolean = false,
        isInitialFrame: Boolean = false,
    ): Boolean {
        val frameMs = frame.timestamp / 1000
        val clock = clock()
        if (!forceRender) {
            if (clock < frameMs - SYNC_AHEAD_ALLOWANCE_MS) {
                if (!waitForClock(frameMs)) return false
            }
            val diff = clock - frameMs
            if (diff > DROP_THRESHOLD_MS && !isInitialFrame) {
                return false
            }
        }
        onFrame(frame)
        return true
    }

    private fun waitForClock(frameMs: Long): Boolean {
        while (isRunning && !isPaused) {
            if (pendingSeekMs != null) return false
            val clock = clock()
            val remainingMs = frameMs - clock
            if (remainingMs <= 0) return true
            if (remainingMs > MAX_WAIT_MS) return true
            val parkNanos = (remainingMs * 1_000_000L).coerceAtMost(10_000_000L)
            LockSupport.parkNanos(parkNanos)
        }
        return isRunning
    }

    private companion object {
        const val TAG = "FFmpegPlayer"
        const val MAX_DECODE_HEIGHT = 720
        const val SYNC_AHEAD_ALLOWANCE_MS = 1L
        const val DROP_THRESHOLD_MS = 60L
        const val MAX_WAIT_MS = 5_000L
        const val INITIAL_SEEK_MIN_MS = 1_000L
        const val INITIAL_SEEK_LEAD_MS = 0L
    }
}
