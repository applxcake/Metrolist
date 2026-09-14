package com.metrolist.shared.playback

import com.metrolist.shared.playback.ffmpeg.FFmpegFrameGrabber
import com.metrolist.shared.playback.ffmpeg.Frame
import com.metrolist.shared.playback.ffmpeg.FrameGrabber
import com.metrolist.shared.playback.ffmpeg.HttpRangeInputStream
import com.metrolist.shared.playback.ffmpeg.PlaybackPositionInput
import com.metrolist.shared.playback.ffmpeg.isTrustedDirectMediaEndpoint
import com.metrolist.shared.utils.Logger
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.bytedeco.ffmpeg.global.avutil.AVCOL_RANGE_JPEG
import org.bytedeco.ffmpeg.global.avutil.AVCOL_SPC_BT2020_CL
import org.bytedeco.ffmpeg.global.avutil.AVCOL_SPC_BT2020_NCL
import org.bytedeco.ffmpeg.global.avutil.AVCOL_SPC_BT470BG
import org.bytedeco.ffmpeg.global.avutil.AVCOL_SPC_BT709
import org.bytedeco.ffmpeg.global.avutil.AVCOL_SPC_SMPTE170M
import org.bytedeco.ffmpeg.global.avutil.AVCOL_SPC_SMPTE240M
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_BGRA
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_NV12
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_NV21
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_YUV420P
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_YUVJ420P
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import java.io.InputStream
import java.util.concurrent.locks.LockSupport
import kotlin.math.roundToInt

enum class VideoPixelFormat {
    NV12,
    YUV420P,
    BGRA,
}

enum class VideoColorSpace {
    BT709,
    BT601,
    BT2020,
}

enum class VideoColorRange {
    LIMITED,
    FULL,
}

actual class VideoFrame(
    val width: Int,
    val height: Int,
    val format: VideoPixelFormat,
    val colorSpace: VideoColorSpace = VideoColorSpace.BT709,
    val colorRange: VideoColorRange = VideoColorRange.LIMITED,
    val planeY: Bitmap? = null,
    val planeU: Bitmap? = null,
    val planeV: Bitmap? = null,
    val planeUV: Bitmap? = null,
    val bgraBitmap: Bitmap? = null,
    val timestampMs: Long = 0L,
    private val imageLock: Any = Any(),
) {
    private var closed = false

    fun drawSafely(block: VideoFrame.() -> Unit): Boolean =
        synchronized(imageLock) {
            if (closed) {
                false
            } else {
                block()
                true
            }
        }

    fun close() {
        synchronized(imageLock) {
            if (closed) return
            closed = true
        }
    }
}

/**
 * Decodes a YouTube video stream with FFmpegFrameGrabber on the desktop.
 * Frames are synchronized to the app audio player's [positionProvider] master clock.
 */
actual class VideoPlayer actual constructor(
    private val onFrame: (VideoFrame) -> Unit,
    private val onEnded: () -> Unit,
    private val onSeekLanded: ((Long) -> Unit)?,
    private val onVideoSizeChanged: (width: Int, height: Int) -> Unit,
    private val onRenderedFirstFrame: () -> Unit,
    private val looping: Boolean,
) {
    private var grabber: FFmpegFrameGrabber? = null
    private var seekableSource: SeekableMediaSource? = null

    var currentUrl: String? = null
        private set

    /** Notifies when the underlying HTTP stream reports an expired/token-403 status, with the HTTP status code. */
    var onStreamExpired: ((Int?) -> Unit)? = null

    fun getBufferedPositionMs(overrideDurationMs: Long = 0L): Long {
        val dur =
            overrideDurationMs.takeIf { it > 0L }
                ?: runCatching { grabber?.getLengthInTime()?.let { it / 1000L } }.getOrNull()
                ?: 0L
        val source = seekableSource
        if (source != null) {
            val totalSize = source.mediaSize ?: 0L
            if (totalSize > 0L && dur > 0L) {
                val bufferedBytes = source.bufferedBytePosition
                val fraction = (bufferedBytes.toDouble() / totalSize.toDouble()).coerceIn(0.0, 1.0)
                return (fraction * dur).toLong().coerceIn(0L, dur)
            }
        }
        val videoPts = lastVideoPtsMs
        return if (dur > 0L) videoPts.coerceIn(0L, dur) else videoPts
    }

    @Volatile
    private var isRunning = false

    @Volatile
    private var isPaused = false

    @Volatile
    private var pendingSeekMs: Long? = null

    @Volatile
    private var positionProvider: () -> Long = { 0L }

    @Volatile
    private var volume = 1.0f

    @Volatile
    private var playbackSpeed = 1.0f

    private val clockLock = Any()

    @Volatile
    private var masterClock = ClockAnchor()

    @Volatile
    private var loopClock = LoopClockAnchor()

    private val loopingTimeline = LoopingVideoTimeline()

    private fun resetLoopClock(positionMs: Long) {
        loopClock = LoopClockAnchor(positionMs.coerceAtLeast(0L), System.nanoTime())
    }

    private fun resetMasterClock(initialMs: Long = 0L) {
        synchronized(clockLock) {
            masterClock = ClockAnchor(initialMs, System.nanoTime())
        }
    }

    private var decodeThread: Thread? = null

    @Volatile
    private var targetWidth = 0

    @Volatile
    private var targetHeight = 0

    @Volatile
    private var nativeVideoWidth = 0

    @Volatile
    private var nativeVideoHeight = 0

    @Volatile
    private var requestedTargetWidth = 0

    @Volatile
    private var requestedTargetHeight = 0

    @Volatile
    private var requestedFillViewport = false

    private var publishedFrame: VideoFrame? = null

    @Volatile
    private var loadJobId = 0L

    private val lifecycleLock = Any()
    private val teardownLock = Any()

    @Volatile
    private var currentVideoId: String = ""

    @Volatile
    private var currentCpn: String = ""

    @Volatile
    private var decodedFramesCount = 0L

    @Volatile
    private var renderedFramesCount = 0L

    @Volatile
    private var droppedFramesCount = 0L

    @Volatile
    private var lastRenderDurationNanos = 0L

    @Volatile
    private var lastVideoPtsMs = 0L

    @Volatile
    private var streamSourceDescription = ""

    @Volatile
    private var cachedVideoCodec = ""

    @Volatile
    private var cachedAudioCodec = ""

    @Volatile
    private var cachedContainerFormat = ""

    @Volatile
    private var cachedNativeResolution = ""

    @Volatile
    private var cachedTargetFps = 0.0

    @Volatile
    private var cachedPixelFormat = ""

    @Volatile
    private var cachedColorSpace = ""

    private val frameRenderTimestamps = ArrayDeque<Long>(120)
    private val renderDurations = ArrayDeque<Long>(60)
    private var lastResyncMs = 0L

    private fun generateCpn(): String {
        val allowedChars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        val random =
            java.util.concurrent.ThreadLocalRandom
                .current()
        return (1..16)
            .map { allowedChars[random.nextInt(allowedChars.length)] }
            .joinToString("")
    }

    actual val hasOwnAudio: Boolean = false

    actual fun getStats(): VideoPlayerStats {
        val g = grabber
        val now = System.nanoTime()
        val currentFps =
            synchronized(frameRenderTimestamps) {
                val cutoff = now - 1_000_000_000L
                while (frameRenderTimestamps.isNotEmpty() && frameRenderTimestamps.first() < cutoff) {
                    frameRenderTimestamps.removeFirst()
                }
                frameRenderTimestamps.size.toDouble()
            }
        val avgRenderDurationMs =
            synchronized(renderDurations) {
                if (renderDurations.isEmpty()) 0.0 else renderDurations.average() / 1_000_000.0
            }

        val nativeW = g?.imageWidth ?: 0
        val nativeH = g?.imageHeight ?: 0
        val isHw = g?.isHardwareAccelerated ?: false
        val hwName = g?.hardwareDeviceName
        val hwStr =
            if (isHw && !hwName.isNullOrBlank()) {
                " (HW: $hwName)"
            } else if (isHw) {
                " (HW)"
            } else {
                ""
            }
        val vCodec = g?.videoCodecName?.let { it + hwStr } ?: cachedVideoCodec
        val aCodec = g?.audioCodecName ?: cachedAudioCodec
        val container = g?.formatName ?: cachedContainerFormat
        val rawPixFmt = g?.rawPixelFormatName ?: cachedPixelFormat
        val colorSpace = g?.colorSpaceName ?: cachedColorSpace
        val vBitrate = (g?.videoBitrate ?: 0) / 1000L
        val aBitrate = (g?.audioBitrate ?: 0) / 1000L
        val masterClock = audioClock()
        val pts = lastVideoPtsMs
        val syncOffset = masterClock - pts
        val mediaSize = seekableSource?.mediaSize ?: 0L
        val mediaPos = seekableSource?.mediaPosition ?: 0L
        val resStr = if (nativeW > 0) "${nativeW}x$nativeH" else cachedNativeResolution
        val tFps = if (g != null && g.frameRate > 0.0) g.frameRate else cachedTargetFps

        return VideoPlayerStats(
            videoId = currentVideoId,
            cpn = currentCpn,
            videoCodec = vCodec,
            audioCodec = aCodec,
            containerFormat = container,
            videoResolution = resStr,
            optimalResolution = if (targetWidth > 0) "${targetWidth}x$targetHeight" else "",
            viewportResolution = if (requestedTargetWidth > 0) "${requestedTargetWidth}x$requestedTargetHeight" else "",
            fps = currentFps,
            targetFps = tFps,
            videoBitrateKbps = vBitrate,
            audioBitrateKbps = aBitrate,
            audioSampleRate = g?.sampleRate ?: 0,
            audioChannels = g?.audioChannels ?: 0,
            pixelFormat = rawPixFmt,
            colorSpace = colorSpace,
            colorConversion = "",
            decodedFrames = decodedFramesCount,
            renderedFrames = renderedFramesCount,
            droppedFrames = droppedFramesCount,
            videoPtsMs = pts,
            audioClockMs = masterClock,
            avSyncOffsetMs = syncOffset,
            renderDurationMs = avgRenderDurationMs.takeIf { it > 0.0 } ?: (lastRenderDurationNanos / 1_000_000.0),
            streamSource = streamSourceDescription,
            mediaSizeBytes = mediaSize,
            streamPositionBytes = mediaPos,
            bufferHealthMs = 0L,
            volume = volume,
            isPaused = isPaused,
            isResolving = !isRunning && loadJobId != 0L,
        )
    }

    actual fun load(
        url: String,
        headers: Map<String, String>,
        positionProvider: () -> Long,
    ): Boolean {
        if (url.startsWith("sabr-video://", ignoreCase = true)) {
            return false
        }
        currentVideoId = Regex("[?&]v=([a-zA-Z0-9_-]+)").find(url)?.groupValues?.get(1) ?: ""
        val useRangeStream = shouldUseRangeStreamForVideoUrl(url)
        streamSourceDescription =
            when {
                useRangeStream -> "HTTP Range (Direct Chunked)"
                url.startsWith("http", ignoreCase = true) -> "HTTP URL Stream"
                else -> "Local File Stream"
            }
        val grabberInput =
            if (useRangeStream) {
                val clen =
                    Regex("[?&]clen=([0-9]+)")
                        .find(url)
                        ?.groupValues
                        ?.get(1)
                        ?.toLongOrNull()
                HttpRangeInputStream(
                    url = url,
                    requestHeaders = headers,
                    mediaSize = clen ?: 0L,
                    chunkSize = 4 * 1024 * 1024,
                    prefetchAhead = true,
                    onStreamExpired = this.onStreamExpired,
                )
            } else {
                null
            }
        return prepare(positionProvider, grabberInput, url) {
            if (grabberInput != null) {
                FFmpegFrameGrabber(grabberInput).apply {
                    options["hwaccel"] = "auto"
                    options["probesize"] = "500000"
                    options["analyzeduration"] = "500000"
                    videoOptions["threads"] = OPTIMAL_VIDEO_THREADS
                    videoOptions["flags"] = "low_delay"
                    imageScalingFlags = 1
                }
            } else {
                FFmpegFrameGrabber(url).apply {
                    options["hwaccel"] = "auto"
                    videoOptions["threads"] = OPTIMAL_VIDEO_THREADS
                    videoOptions["flags"] = "low_delay"
                    imageScalingFlags = 1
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

                        options["probesize"] = "500000"
                        options["analyzeduration"] = "500000"
                    }
                }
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
        streamSourceDescription = if (source is HttpRangeInputStream) "HTTP Range (Direct Chunked)" else "SABR Video Stream"
        return prepare(positionProvider, source, null) {
            FFmpegFrameGrabber(input).apply {
                options["hwaccel"] = "auto"
                options["probesize"] = "500000"
                options["analyzeduration"] = "500000"
                videoOptions["threads"] = OPTIMAL_VIDEO_THREADS
                videoOptions["flags"] = "low_delay"
                imageScalingFlags = 1
            }
        }
    }

    private fun prepare(
        positionProvider: () -> Long,
        source: SeekableMediaSource?,
        mediaUrl: String?,
        createGrabber: () -> FFmpegFrameGrabber,
    ): Boolean {
        close()
        val currentLoadJobId =
            synchronized(lifecycleLock) {
                loadJobId = nextLoadJobId(loadJobId)
                seekableSource = source
                this.positionProvider = positionProvider
                resetMasterClock(0L)
                resetLoopClock(0L)
                loopingTimeline.reset()
                currentCpn = generateCpn()
                decodedFramesCount = 0L
                renderedFramesCount = 0L
                droppedFramesCount = 0L
                lastVideoPtsMs = 0L
                synchronized(frameRenderTimestamps) { frameRenderTimestamps.clear() }
                synchronized(renderDurations) { renderDurations.clear() }
                loadJobId
            }
        var preparedGrabber: FFmpegFrameGrabber? = null
        return try {
            val g =
                createGrabber().apply {
                    pixelFormat = AV_PIX_FMT_BGRA
                    imageMode = FrameGrabber.ImageMode.COLOR
                    start()
                }
            preparedGrabber = g
            if (loadJobId != currentLoadJobId) {
                return false
            }
            if (!g.hasVideo()) {
                Logger.w("VideoPlayer", "prepare failed: stream has no video")
                return false
            }
            val nativeWidth = g.imageWidth
            val nativeHeight = g.imageHeight
            val (viewportWidth, viewportHeight, fillViewport) =
                synchronized(lifecycleLock) {
                    Triple(requestedTargetWidth, requestedTargetHeight, requestedFillViewport)
                }
            val (calcW, calcH) =
                scaledVideoSize(
                    nativeWidth = nativeWidth,
                    nativeHeight = nativeHeight,
                    viewportWidth = viewportWidth,
                    viewportHeight = viewportHeight,
                    maxDecodeHeight = MAX_DECODE_HEIGHT,
                    fillViewport = fillViewport,
                )
            val isHw = g.isHardwareAccelerated
            val hwName = g.hardwareDeviceName
            val hwStr =
                if (isHw && !hwName.isNullOrBlank()) {
                    " (HW: $hwName)"
                } else if (isHw) {
                    " (HW)"
                } else {
                    ""
                }
            val accepted =
                synchronized(lifecycleLock) {
                    if (loadJobId != currentLoadJobId) {
                        false
                    } else {
                        targetWidth = calcW
                        targetHeight = calcH
                        nativeVideoWidth = nativeWidth
                        nativeVideoHeight = nativeHeight
                        g.imageWidth = targetWidth
                        g.imageHeight = targetHeight
                        cachedVideoCodec = (g.videoCodecName ?: "") + hwStr
                        cachedAudioCodec = g.audioCodecName ?: ""
                        cachedContainerFormat = g.formatName ?: ""
                        cachedNativeResolution = if (nativeWidth > 0) "${nativeWidth}x$nativeHeight" else ""
                        cachedTargetFps = g.frameRate
                        cachedPixelFormat = g.rawPixelFormatName ?: ""
                        cachedColorSpace = g.colorSpaceName ?: ""
                        prepareBitmapPool(targetWidth, targetHeight)
                        grabber = g
                        currentUrl = mediaUrl
                        true
                    }
                }
            if (!accepted) return false
            preparedGrabber = null
            onVideoSizeChanged(calcW, calcH)
            if (synchronized(lifecycleLock) { loadJobId != currentLoadJobId || grabber !== g }) {
                return false
            }
            Logger.i(
                "VideoPlayer",
                "prepare success: codec=$cachedVideoCodec res=$cachedNativeResolution" +
                    " target=${calcW}x$calcH fps=$cachedTargetFps",
            )
            true
        } catch (e: Exception) {
            if (loadJobId == currentLoadJobId) {
                Logger.w("VideoPlayer", "prepare failed type=${e::class.simpleName ?: "unknown"}")
            }
            runCatching { close() }
            false
        } finally {
            runCatching { preparedGrabber?.release() }
        }
    }

    actual fun play(startPaused: Boolean) {
        if (decodeThread?.isAlive == true) return
        val g = grabber ?: return
        if (looping) {
            resetLoopClock(0L)
            loopingTimeline.reset()
            resetMasterClock(0L)
        }
        val playbackLoadJobId = loadJobId
        val playbackSource = seekableSource
        val currentPositionProvider = positionProvider
        isRunning = true
        isPaused = startPaused
        decodeThread =
            Thread {
                var initialVideoFrameRendered = false
                try {
                    val startMs = currentPositionProvider()
                    Logger.i("VideoPlayer", "decodeThread started: isPaused=$isPaused startMs=${startMs}ms")
                    if (isRunning) {
                        playbackSource?.updatePlaybackPosition(startMs)
                        if (startMs > INITIAL_SEEK_MIN_MS) {
                            try {
                                val target = (startMs - INITIAL_SEEK_LEAD_MS).coerceAtLeast(0L)
                                Logger.d("VideoPlayer", "Performing initial seek to ${target}ms")
                                g.setTimestamp(target * 1000, false)
                                val landedMs = (g.timestamp / 1000).takeIf { it > 0 } ?: target
                                Logger.d("VideoPlayer", "Initial seek landed at ${landedMs}ms")
                                onSeekLanded?.invoke(landedMs)
                            } catch (e: Exception) {
                                Logger.w("VideoPlayer", "Initial seek failed type=${e::class.simpleName ?: "unknown"}")
                            }
                        }
                        if (looping) resetLoopClock(startMs)
                        resetMasterClock(startMs)
                    }
                    while (isRunning) {
                        val seekTarget = pendingSeekMs
                        if (seekTarget != null) {
                            pendingSeekMs = null
                            Logger.d("VideoPlayer", "Processing user seek to ${seekTarget}ms")
                            playbackSource?.updatePlaybackPosition(seekTarget)
                            var landedMs = seekTarget
                            try {
                                g.setTimestamp(seekTarget * 1000, false)
                                landedMs = (g.timestamp / 1000).takeIf { it > 0 } ?: seekTarget
                                Logger.d("VideoPlayer", "User seek landed at ${landedMs}ms")
                            } catch (e: Exception) {
                                Logger.w("VideoPlayer", "Seek failed type=${e::class.simpleName ?: "unknown"}")
                            }
                            onSeekLanded?.invoke(landedMs)
                            if (looping) resetLoopClock(landedMs)
                            resetMasterClock(landedMs)
                            initialVideoFrameRendered = false
                        }
                        if (isPaused && initialVideoFrameRendered) {
                            val currentPos = currentPositionProvider()
                            val now = System.nanoTime()
                            val anchor = masterClock
                            if (anchor.startedNanos > 0L && currentPos > anchor.positionMs + 30L) {
                                isPaused = false
                                resetMasterClock(currentPos)
                                continue
                            }
                            Thread.sleep(20)
                            continue
                        }
                        var frame = g.grabFrame(false, true, false, false, false)
                        if (frame == null) {
                            if (looping && isRunning) {
                                try {
                                    val restartAction = loopRestartAction(playbackSource != null)
                                    when (restartAction) {
                                        LoopRestartAction.REOPEN_GRABBER -> {
                                            g.restart()
                                        }

                                        LoopRestartAction.SEEK_TO_START -> {
                                            playbackSource?.updatePlaybackPosition(0L)
                                            g.setTimestamp(0L, false)
                                        }
                                    }
                                    resetLoopClock(0L)
                                    loopingTimeline.reset()
                                    resetMasterClock(0L)
                                    initialVideoFrameRendered = false
                                    println("[VideoPlayer] Loop restarted using $restartAction")
                                    continue
                                } catch (e: Exception) {
                                    Logger.w("VideoPlayer", "Loop restart failed type=${e::class.simpleName ?: "unknown"}")
                                }
                            }
                            if (isRunning && !isPaused) {
                                val startWaitMs = System.currentTimeMillis()
                                Logger.d("VideoPlayer", "Frame is null from grabber, waiting for buffer...")
                                while (frame == null &&
                                    isRunning &&
                                    !isPaused &&
                                    (System.currentTimeMillis() - startWaitMs) < MAX_WAIT_MS
                                ) {
                                    val source = playbackSource
                                    val streamFailure =
                                        (source as? PlaybackPositionInput)
                                            ?.streamFailure
                                    if (streamFailure != null) break
                                    try {
                                        Thread.sleep(25)
                                    } catch (_: InterruptedException) {
                                        Thread.currentThread().interrupt()
                                        break
                                    }
                                    frame = g.grabFrame(false, true, false, false, false)
                                }
                            }
                            if (frame == null) {
                                val streamErr =
                                    (playbackSource as? PlaybackPositionInput)
                                        ?.streamFailure
                                Logger.i(
                                    "VideoPlayer",
                                    "Decode loop exit: null frame after buffer wait" +
                                        " decoded=$decodedFramesCount rendered=$renderedFramesCount dropped=$droppedFramesCount" +
                                        " lastPts=${lastVideoPtsMs}ms streamError=${streamErr != null}",
                                )
                                break
                            }
                        }
                        playbackSource?.updatePlaybackPosition(currentPositionProvider())
                        when {
                            frame.image != null || frame.type == Frame.Type.VIDEO -> {
                                val framePtsMs = frame.timestamp / 1000
                                if (!initialVideoFrameRendered) {
                                    val clock = audioClock()
                                    if (clock > 300L && framePtsMs < (clock - 80L)) {
                                        // Skip pre-roll catchup frames without recording as playback drops
                                        continue
                                    }
                                }
                                decodedFramesCount++
                                val force = isPaused || !initialVideoFrameRendered
                                val rendered = renderVideo(frame, forceRender = force, isInitialFrame = !initialVideoFrameRendered)
                                if (rendered) {
                                    if (!initialVideoFrameRendered) {
                                        Logger.i(
                                            "VideoPlayer",
                                            "Rendered FIRST video frame at PTS=${framePtsMs}ms (AudioClock=${audioClock()}ms)",
                                        )
                                        droppedFramesCount = 0L
                                        decodedFramesCount = 1L
                                        renderedFramesCount = 1L
                                        onRenderedFirstFrame()
                                    }
                                    initialVideoFrameRendered = true
                                }
                            }
                        }
                    }
                } catch (_: InterruptedException) {
                    Logger.d("VideoPlayer", "Decode loop interrupted")
                } catch (e: Exception) {
                    Logger.e("VideoPlayer", "Decode loop failed type=${e::class.simpleName ?: "unknown"}")
                } finally {
                    Logger.i("VideoPlayer", "decodeThread exiting (loadJobId matches=${loadJobId == playbackLoadJobId})")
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
        synchronized(clockLock) {
            val currentPosition = audioClock()
            isPaused = true
            masterClock = ClockAnchor(currentPosition, System.nanoTime())
        }
    }

    actual fun resume() {
        if (decodeThread?.isAlive != true) {
            play(startPaused = false)
        } else {
            synchronized(clockLock) {
                val currentPosition = if (looping) masterClock.positionMs else positionProvider()
                if (looping) resetLoopClock(currentPosition)
                masterClock = ClockAnchor(currentPosition, System.nanoTime())
                isPaused = false
            }
        }
    }

    actual fun seekTo(positionMs: Long) {
        val seekTargetMs = positionMs.coerceAtLeast(0L)
        seekableSource?.updatePlaybackPosition(seekTargetMs)
        pendingSeekMs = seekTargetMs
    }

    actual fun setVolume(volume: Float) {
        this.volume = volume.coerceIn(0.0f, 1.0f)
    }

    fun setPlaybackSpeed(speed: Float) {
        synchronized(clockLock) {
            val currentPosition = audioClock()
            if (looping) resetLoopClock(currentPosition)
            masterClock = ClockAnchor(currentPosition, System.nanoTime())
            playbackSpeed = speed.coerceIn(0.5f, 2.0f)
        }
    }

    fun setTargetSize(
        width: Int,
        height: Int,
        fillViewport: Boolean = false,
    ) {
        val viewportWidth = width.coerceAtLeast(0)
        val viewportHeight = height.coerceAtLeast(0)
        val (nativeWidth, nativeHeight) =
            synchronized(lifecycleLock) {
                requestedTargetWidth = viewportWidth
                requestedTargetHeight = viewportHeight
                requestedFillViewport = fillViewport
                nativeVideoWidth to nativeVideoHeight
            }
        if (nativeWidth > 0 && nativeHeight > 0) {
            val (scaledWidth, scaledHeight) =
                scaledVideoSize(
                    nativeWidth = nativeWidth,
                    nativeHeight = nativeHeight,
                    viewportWidth = viewportWidth,
                    viewportHeight = viewportHeight,
                    maxDecodeHeight = MAX_DECODE_HEIGHT,
                    fillViewport = fillViewport,
                )
            synchronized(lifecycleLock) {
                if (nativeVideoWidth == nativeWidth &&
                    nativeVideoHeight == nativeHeight &&
                    requestedTargetWidth == viewportWidth &&
                    requestedTargetHeight == viewportHeight &&
                    requestedFillViewport == fillViewport
                ) {
                    targetWidth = scaledWidth
                    targetHeight = scaledHeight
                }
            }
        }
    }

    actual fun setSurface(surface: Any?) {
        // No-op on desktop as it renders to ImageBitmap via onFrame
    }

    actual fun close() {
        synchronized(teardownLock) {
            val closeJobId: Long
            val activeSource: SeekableMediaSource?
            val activeGrabber: FFmpegFrameGrabber?
            val activeDecodeThread: Thread?
            synchronized(lifecycleLock) {
                loadJobId = nextLoadJobId(loadJobId)
                closeJobId = loadJobId
                currentUrl = null
                isRunning = false
                isPaused = false
                resetMasterClock(0L)
                resetLoopClock(0L)
                nativeVideoWidth = 0
                nativeVideoHeight = 0
                activeSource = seekableSource
                seekableSource = null
                activeGrabber = grabber
                grabber = null
                activeDecodeThread = decodeThread?.also { it.interrupt() }
                decodeThread = null
                pendingSeekMs = null
            }
            // Unblock native reads, then wait until no decode write can still target the bitmap pool.
            runCatching { activeSource?.close() }
            var interrupted = false
            while (activeDecodeThread?.isAlive == true) {
                try {
                    activeDecodeThread.join()
                } catch (_: InterruptedException) {
                    interrupted = true
                }
            }
            if (interrupted) Thread.currentThread().interrupt()

            runCatching { activeGrabber?.release() }
            synchronized(lifecycleLock) {
                if (loadJobId == closeJobId) {
                    publishedFrame?.close()
                    publishedFrame = null
                    frameHolders.forEach { it.reset() }
                    nextFrameHolderIndex = 0
                    cachedW = 0
                    cachedH = 0
                }
            }
        }
    }

    private fun renderVideo(
        frame: Frame,
        forceRender: Boolean = false,
        isInitialFrame: Boolean = false,
    ): Boolean {
        val rawFrameMs = frame.timestamp / 1000
        val frameMs = if (looping) loopingTimeline.normalize(rawFrameMs) else rawFrameMs
        val clock = audioClock()
        if (!forceRender) {
            val diff = clock - frameMs
            if (diff > 200L && !isInitialFrame) {
                droppedFramesCount++
                if (droppedFramesCount <= 10L || droppedFramesCount % 60L == 0L) {
                    Logger.d(
                        "VideoPlayer",
                        "[DROP] Frame #$decodedFramesCount PTS=${frameMs}ms" +
                            " AudioClock=${clock}ms Diff=${diff}ms > 200ms",
                    )
                }
                return false
            }
        }

        val g = grabber ?: return false
        val (configuredTargetWidth, configuredTargetHeight) =
            synchronized(lifecycleLock) { targetWidth to targetHeight }
        val currentTargetW =
            if (configuredTargetWidth > 0) {
                configuredTargetWidth
            } else if (frame.imageWidth > 0) {
                frame.imageWidth
            } else {
                g.imageWidth
            }
        val currentTargetH =
            if (configuredTargetHeight > 0) {
                configuredTargetHeight
            } else if (frame.imageHeight > 0) {
                frame.imageHeight
            } else {
                g.imageHeight
            }
        if (currentTargetW != cachedW || currentTargetH != cachedH) {
            cachedW = currentTargetW
            cachedH = currentTargetH
        }

        val holder = frameHolders[nextFrameHolderIndex]
        holder.allocate(cachedW, cachedH)
        if (holder.yAddr == 0L) return false

        val renderStartNanos = System.nanoTime()
        val planarInfo =
            g.processPlanarImageToAddresses(
                yAddress = holder.yAddr,
                yStride = holder.yStride,
                uAddress = holder.uAddr,
                uStride = holder.uStride,
                vAddress = holder.vAddr,
                vStride = holder.vStride,
                destinationWidth = cachedW,
                destinationHeight = cachedH,
            )

        val videoFrame: VideoFrame?
        if (planarInfo != null) {
            val colorSpace =
                when (planarInfo.colorSpace) {
                    AVCOL_SPC_BT709 -> VideoColorSpace.BT709
                    AVCOL_SPC_BT470BG, AVCOL_SPC_SMPTE170M, AVCOL_SPC_SMPTE240M -> VideoColorSpace.BT601
                    AVCOL_SPC_BT2020_NCL, AVCOL_SPC_BT2020_CL -> VideoColorSpace.BT2020
                    else -> if (planarInfo.height >= 720) VideoColorSpace.BT709 else VideoColorSpace.BT601
                }
            val colorRange = if (planarInfo.colorRange == AVCOL_RANGE_JPEG) VideoColorRange.FULL else VideoColorRange.LIMITED

            when (planarInfo.pixelFormat) {
                AV_PIX_FMT_YUV420P, AV_PIX_FMT_YUVJ420P, AV_PIX_FMT_NV12, AV_PIX_FMT_NV21 -> {
                    holder.planeY.notifyPixelsChanged()
                    holder.planeU.notifyPixelsChanged()
                    holder.planeV.notifyPixelsChanged()
                    videoFrame =
                        VideoFrame(
                            width = currentTargetW,
                            height = currentTargetH,
                            format = VideoPixelFormat.YUV420P,
                            colorSpace = colorSpace,
                            colorRange = colorRange,
                            planeY = holder.planeY,
                            planeU = holder.planeU,
                            planeV = holder.planeV,
                            timestampMs = frameMs,
                            imageLock = holder.imageLock,
                        )
                }

                else -> {
                    videoFrame = null
                }
            }
        } else {
            // Allocate the larger BGRA scratch buffer only when planar conversion is unavailable.
            holder.ensureBgra(currentTargetW, currentTargetH)
            val success =
                g.processImageToAddress(
                    dstAddress = holder.bgraAddr,
                    dstStride = holder.bgraStride,
                    destinationWidth = currentTargetW,
                    destinationHeight = currentTargetH,
                )
            if (success) {
                holder.bgraBitmap.notifyPixelsChanged()
                videoFrame =
                    VideoFrame(
                        width = currentTargetW,
                        height = currentTargetH,
                        format = VideoPixelFormat.BGRA,
                        bgraBitmap = holder.bgraBitmap,
                        timestampMs = frameMs,
                        imageLock = holder.imageLock,
                    )
            } else {
                videoFrame = null
            }
        }

        val processDuration = System.nanoTime() - renderStartNanos

        if (videoFrame == null) {
            droppedFramesCount++
            return false
        }

        if (!forceRender) {
            val currentClock = audioClock()
            if (currentClock < frameMs) {
                if (!waitForAudioClock(frameMs)) {
                    videoFrame.close()
                    droppedFramesCount++
                    return false
                }
            }
        }

        val emitStartNanos = System.nanoTime()
        publishedFrame?.close()
        publishedFrame = videoFrame
        nextFrameHolderIndex = (nextFrameHolderIndex + 1) % frameHolders.size
        onFrame(videoFrame)
        val renderDuration = processDuration + (System.nanoTime() - emitStartNanos)

        lastRenderDurationNanos = renderDuration
        lastVideoPtsMs = frameMs
        renderedFramesCount++

        if (renderedFramesCount <= 10L || renderedFramesCount % 60L == 0L) {
            Logger.d(
                "VideoPlayer",
                "[RENDER] Frame #$renderedFramesCount PTS=${frameMs}ms" +
                    " AudioClock=${clock}ms Diff=${clock - frameMs}ms format=${videoFrame.format}",
            )
        }

        val now = System.nanoTime()
        synchronized(frameRenderTimestamps) {
            frameRenderTimestamps.addLast(now)
            val cutoff = now - 1_000_000_000L
            while (frameRenderTimestamps.isNotEmpty() && frameRenderTimestamps.first() < cutoff) {
                frameRenderTimestamps.removeFirst()
            }
        }
        synchronized(renderDurations) {
            renderDurations.addLast(renderDuration)
            if (renderDurations.size > 60) renderDurations.removeFirst()
        }

        return true
    }

    private fun audioClock(): Long =
        synchronized(clockLock) {
            if (isPaused) {
                return@synchronized masterClock.positionMs
            }
            val now = System.nanoTime()
            val rawAudio =
                if (looping) {
                    val loopAnchor = loopClock
                    advancedClockPositionMs(loopAnchor.positionMs, now - loopAnchor.startedNanos, playbackSpeed)
                } else {
                    positionProvider()
                }
            val anchor = masterClock
            if (anchor.startedNanos == 0L) {
                masterClock = ClockAnchor(rawAudio, now)
                return@synchronized rawAudio
            }
            val expected = anchor.positionMs + scaledClockElapsedMs(now - anchor.startedNanos, playbackSpeed)
            val drift = rawAudio - expected
            if (kotlin.math.abs(drift) > 350L) {
                // Snaps on large jumps/seeks
                if ((now - anchor.startedNanos) < 1_500_000_000L && kotlin.math.abs(drift) > 1000L) {
                    return@synchronized expected
                }
                masterClock = ClockAnchor(rawAudio, now)
                return@synchronized rawAudio
            } else if (kotlin.math.abs(drift) > 15L) {
                // Gentle continuous phase slewing prevents clock jumps and eliminates jitter
                masterClock = anchor.copy(positionMs = anchor.positionMs + (drift * 0.05).toLong())
            }
            expected
        }

    private fun waitForAudioClock(frameMs: Long): Boolean {
        val startWaitNanos = System.nanoTime()
        while (isRunning && !isPaused) {
            if (pendingSeekMs != null) return false
            val now = System.nanoTime()
            val clock = audioClock()
            val remainingMs = frameMs - clock
            if (remainingMs <= 0) return true
            if (remainingMs > 500L) {
                val waitedMs = (now - startWaitNanos) / 1_000_000L
                if (waitedMs > MAX_WAIT_MS) {
                    resetMasterClock(frameMs)
                    return true
                }
                LockSupport.parkNanos(10_000_000L)
                continue
            }

            val (anchor, speed) = synchronized(clockLock) { masterClock to playbackSpeed }
            val targetNanos = anchor.startedNanos + frameDelayNanos(frameMs - anchor.positionMs, speed)
            val nanosLeft = targetNanos - System.nanoTime()
            if (nanosLeft <= 0L) return true

            if (nanosLeft > 2_000_000L) {
                // Coarse park leaving 1.5ms buffer for fine spin-wait
                LockSupport.parkNanos(nanosLeft - 1_500_000L)
            } else {
                // High-precision spin wait eliminates macOS timer oversleeping jitter
                while (isRunning && !isPaused && System.nanoTime() < targetNanos) {
                    Thread.onSpinWait()
                }
                return true
            }
        }
        return isRunning
    }

    private class FrameBitmapHolder {
        val imageLock = Any()
        val planeY = Bitmap()
        val planeU = Bitmap()
        val planeV = Bitmap()
        val bgraBitmap = Bitmap()

        var yAddr: Long = 0L
        var uAddr: Long = 0L
        var vAddr: Long = 0L
        var bgraAddr: Long = 0L

        var yStride: Int = 0
        var uStride: Int = 0
        var vStride: Int = 0
        var bgraStride: Int = 0

        fun allocate(
            width: Int,
            height: Int,
        ) {
            val uvW = (width + 1) / 2
            val uvH = (height + 1) / 2

            // Skia Alpha8 bitmaps for planar Y, U, V
            if (planeY.width != width || planeY.height != height) {
                planeY.allocPixels(ImageInfo(width, height, ColorType.ALPHA_8, ColorAlphaType.PREMUL, ColorSpace.sRGB))
                yAddr = planeY.peekPixels()?.addr ?: 0L
                yStride = planeY.rowBytes
            }
            if (planeU.width != uvW || planeU.height != uvH) {
                planeU.allocPixels(ImageInfo(uvW, uvH, ColorType.ALPHA_8, ColorAlphaType.PREMUL, ColorSpace.sRGB))
                uAddr = planeU.peekPixels()?.addr ?: 0L
                uStride = planeU.rowBytes
            }
            if (planeV.width != uvW || planeV.height != uvH) {
                planeV.allocPixels(ImageInfo(uvW, uvH, ColorType.ALPHA_8, ColorAlphaType.PREMUL, ColorSpace.sRGB))
                vAddr = planeV.peekPixels()?.addr ?: 0L
                vStride = planeV.rowBytes
            }
        }

        fun ensureBgra(
            width: Int,
            height: Int,
        ) {
            if (bgraBitmap.width != width || bgraBitmap.height != height) {
                bgraBitmap.allocPixels(ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.PREMUL, ColorSpace.sRGB))
                bgraAddr = bgraBitmap.peekPixels()?.addr ?: 0L
                bgraStride = bgraBitmap.rowBytes
            }
        }

        fun reset() {
            planeY.reset()
            planeU.reset()
            planeV.reset()
            bgraBitmap.reset()
            yAddr = 0L
            uAddr = 0L
            vAddr = 0L
            bgraAddr = 0L
            yStride = 0
            uStride = 0
            vStride = 0
            bgraStride = 0
        }
    }

    private val frameHolders = Array(2) { FrameBitmapHolder() }
    private var nextFrameHolderIndex = 0
    private var cachedW = 0
    private var cachedH = 0

    private fun prepareBitmapPool(
        width: Int,
        height: Int,
    ) {
        if (width <= 0 || height <= 0) return
        cachedW = width
        cachedH = height
        frameHolders.forEach { it.allocate(width, height) }
    }

    private companion object {
        val OPTIMAL_VIDEO_THREADS = minOf(8, maxOf(4, Runtime.getRuntime().availableProcessors())).toString()
        const val MAX_DECODE_HEIGHT = 2160
        const val DROP_THRESHOLD_MS = 1500L
        const val RESYNC_DRIFT_THRESHOLD_MS = 2500L
        const val RESYNC_COOLDOWN_MS = 3000L
        const val MAX_WAIT_MS = 20_000L
        const val INITIAL_SEEK_MIN_MS = 3500L
        const val INITIAL_SEEK_LEAD_MS = 300L
    }
}

private data class ClockAnchor(
    val positionMs: Long = 0L,
    val startedNanos: Long = 0L,
)

private data class LoopClockAnchor(
    val positionMs: Long = 0L,
    val startedNanos: Long = 0L,
)

internal fun scaledClockElapsedMs(
    elapsedNanos: Long,
    playbackSpeed: Float,
): Long = (elapsedNanos / 1_000_000.0 * playbackSpeed.coerceAtLeast(0f)).toLong()

internal fun frameDelayNanos(
    mediaDeltaMs: Long,
    playbackSpeed: Float,
): Long = (mediaDeltaMs * 1_000_000.0 / playbackSpeed.coerceAtLeast(0.01f)).toLong()

internal fun advancedClockPositionMs(
    anchorPositionMs: Long,
    elapsedNanos: Long,
    playbackSpeed: Float,
): Long = anchorPositionMs + scaledClockElapsedMs(elapsedNanos, playbackSpeed)

internal fun scaledVideoSize(
    nativeWidth: Int,
    nativeHeight: Int,
    viewportWidth: Int,
    viewportHeight: Int,
    maxDecodeHeight: Int,
    fillViewport: Boolean = false,
): Pair<Int, Int> {
    require(nativeWidth > 0 && nativeHeight > 0)
    val widthScale = if (viewportWidth > 0) viewportWidth.toDouble() / nativeWidth else null
    val heightScale = if (viewportHeight > 0) viewportHeight.toDouble() / nativeHeight else null
    val viewportScale =
        when {
            widthScale != null && heightScale != null -> {
                if (fillViewport) maxOf(widthScale, heightScale) else minOf(widthScale, heightScale)
            }

            widthScale != null -> {
                widthScale
            }

            heightScale != null -> {
                heightScale
            }

            else -> {
                1.0
            }
        }
    val scale =
        minOf(
            1.0,
            maxDecodeHeight.toDouble() / nativeHeight,
            viewportScale,
        )
    val width = ((nativeWidth * scale).roundToInt().coerceAtLeast(2) / 2) * 2
    val height = ((nativeHeight * scale).roundToInt().coerceAtLeast(2) / 2) * 2
    return width to height
}

internal fun shouldUseRangeStreamForVideoUrl(url: String): Boolean = url.toHttpUrlOrNull()?.let(::isTrustedDirectMediaEndpoint) == true

internal enum class LoopRestartAction {
    REOPEN_GRABBER,
    SEEK_TO_START,
}

internal fun loopRestartAction(hasSeekableSource: Boolean): LoopRestartAction =
    if (hasSeekableSource) LoopRestartAction.SEEK_TO_START else LoopRestartAction.REOPEN_GRABBER

internal fun nextLoadJobId(current: Long): Long = if (current == Long.MAX_VALUE) 1L else current + 1L

internal class LoopingVideoTimeline {
    private var firstFrameTimestampMs: Long? = null

    fun normalize(frameTimestampMs: Long): Long {
        val firstTimestamp = firstFrameTimestampMs ?: frameTimestampMs.also { firstFrameTimestampMs = it }
        return (frameTimestampMs - firstTimestamp).coerceAtLeast(0L)
    }

    fun reset() {
        firstFrameTimestampMs = null
    }
}
