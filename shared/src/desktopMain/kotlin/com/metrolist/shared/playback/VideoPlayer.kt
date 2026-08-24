package com.metrolist.shared.playback

import com.metrolist.shared.playback.ffmpeg.AudioRenderer
import com.metrolist.shared.playback.ffmpeg.FFmpegFrameGrabber
import com.metrolist.shared.playback.ffmpeg.Frame
import com.metrolist.shared.playback.ffmpeg.FrameGrabber
import com.metrolist.shared.playback.ffmpeg.HttpRangeInputStream
import com.metrolist.shared.state.GlobalYouTube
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
import org.bytedeco.ffmpeg.global.avutil.AV_SAMPLE_FMT_S16
import org.bytedeco.javacpp.Pointer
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
)

/**
 * Decodes a YouTube video stream (video + audio) with FFmpegFrameGrabber on the desktop.
 * Audio is rendered through an [AudioRenderer] from the same demuxer, so the
 * video frames are naturally synced to the audio clock that is actually heard.
 *
 * When the stream has no audio track, falls back to the [positionProvider] master clock.
 */
actual class VideoPlayer actual constructor(
    private val onFrame: (VideoFrame) -> Unit,
    private val onEnded: () -> Unit,
    private val onSeekLanded: ((Long) -> Unit)?,
    private val onVideoSizeChanged: (width: Int, height: Int) -> Unit,
    private val onRenderedFirstFrame: () -> Unit,
) {
    private var grabber: FFmpegFrameGrabber? = null
    private var audioRenderer: AudioRenderer? = null
    private var seekableSource: SeekableMediaSource? = null

    var currentUrl: String? = null
        private set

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
    private var anchorAudioMs = 0L

    @Volatile
    private var anchorNanos = 0L

    private fun resetMasterClock(initialMs: Long = 0L) {
        anchorAudioMs = initialMs
        anchorNanos = System.nanoTime()
    }

    private var decodeThread: Thread? = null

    private var targetWidth = 0
    private var targetHeight = 0

    @Volatile
    private var loadJobId = 0L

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

    private fun generateCpn(): String {
        val allowedChars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        val random =
            java.util.concurrent.ThreadLocalRandom
                .current()
        return (1..16)
            .map { allowedChars[random.nextInt(allowedChars.length)] }
            .joinToString("")
    }

    /** True when the loaded stream contains its own audio track. */
    actual val hasOwnAudio: Boolean
        get() = audioRenderer != null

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
        currentUrl = url
        currentVideoId = Regex("[?&]v=([a-zA-Z0-9_-]+)").find(url)?.groupValues?.get(1) ?: ""
        streamSourceDescription = if (url.startsWith("http", ignoreCase = true)) "HTTP Range (Direct Chunked)" else "Local File Stream"
        val isHttp = url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
        val grabberInput =
            if (isHttp) {
                val clen =
                    Regex("[?&]clen=([0-9]+)")
                        .find(url)
                        ?.groupValues
                        ?.get(1)
                        ?.toLongOrNull()
                HttpRangeInputStream(
                    httpClient = GlobalYouTube.client,
                    url = url,
                    requestHeaders = headers,
                    mediaSize = clen ?: 0L,
                    chunkSize = 8 * 1024 * 1024,
                    prefetchAhead = true,
                )
            } else {
                null
            }
        return prepare(positionProvider, grabberInput) {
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
        return prepare(positionProvider, source) {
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
        createGrabber: () -> FFmpegFrameGrabber,
    ): Boolean {
        close()
        seekableSource = source
        this.positionProvider = positionProvider
        resetMasterClock(0L)
        currentCpn = generateCpn()
        decodedFramesCount = 0L
        renderedFramesCount = 0L
        droppedFramesCount = 0L
        lastVideoPtsMs = 0L
        synchronized(frameRenderTimestamps) { frameRenderTimestamps.clear() }
        synchronized(renderDurations) { renderDurations.clear() }
        val currentLoadJobId = System.nanoTime()
        loadJobId = currentLoadJobId
        return try {
            val g =
                createGrabber().apply {
                    sampleFormat = AV_SAMPLE_FMT_S16
                    pixelFormat = AV_PIX_FMT_BGRA
                    imageMode = FrameGrabber.ImageMode.COLOR
                    start()
                }
            if (loadJobId != currentLoadJobId) {
                g.release()
                return false
            }
            if (!g.hasVideo()) {
                println("[VideoPlayer] prepare failed: stream has no video")
                g.release()
                return false
            }
            if (g.hasAudio()) {
                audioRenderer = AudioRenderer(g.sampleRate, g.audioChannels).also { it.setVolume(volume) }
            }
            val nativeWidth = g.imageWidth
            val nativeHeight = g.imageHeight
            val scale = if (nativeHeight > MAX_DECODE_HEIGHT) MAX_DECODE_HEIGHT.toFloat() / nativeHeight else 1f
            var calcW = (nativeWidth * scale).roundToInt().coerceAtLeast(4)
            var calcH = (nativeHeight * scale).roundToInt().coerceAtLeast(4)
            // Ensure width and height are divisible by 4 for SIMD accelerated swscale (NEON / AVX2)
            calcW = (calcW / 4) * 4
            calcH = (calcH / 4) * 4
            targetWidth = calcW
            targetHeight = calcH
            g.imageWidth = targetWidth
            g.imageHeight = targetHeight
            grabber = g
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
            cachedVideoCodec = (g.videoCodecName ?: "") + hwStr
            cachedAudioCodec = g.audioCodecName ?: ""
            cachedContainerFormat = g.formatName ?: ""
            cachedNativeResolution = if (nativeWidth > 0) "${nativeWidth}x$nativeHeight" else ""
            cachedTargetFps = g.frameRate
            cachedPixelFormat = g.rawPixelFormatName ?: ""
            cachedColorSpace = g.colorSpaceName ?: ""

            prepareBitmapPool(targetWidth, targetHeight)
            onVideoSizeChanged(targetWidth, targetHeight)
            println(
                "[VideoPlayer] prepare success: codec=$cachedVideoCodec res=$cachedNativeResolution" +
                    " target=${targetWidth}x$targetHeight fps=$cachedTargetFps",
            )
            true
        } catch (e: Exception) {
            println("[VideoPlayer] prepare failed with exception: ${e.message}")
            e.printStackTrace()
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
        audioRenderer?.pause()
        decodeThread =
            Thread {
                var initialVideoFrameRendered = false
                var lastResyncSeekTimeMs = 0L
                try {
                    val startMs = currentPositionProvider()
                    println("[VideoPlayer] decodeThread started: isPaused=$isPaused startMs=${startMs}ms")
                    if (isRunning) {
                        playbackSource?.updatePlaybackPosition(startMs)
                        if (startMs > INITIAL_SEEK_MIN_MS) {
                            try {
                                println("[VideoPlayer] Performing initial seek to ${startMs - INITIAL_SEEK_LEAD_MS}ms")
                                g.setTimestamp((startMs - INITIAL_SEEK_LEAD_MS) * 1000, false)
                                val landedMs = (g.timestamp / 1000).takeIf { it > 0 } ?: startMs
                                println("[VideoPlayer] Initial seek landed at ${landedMs}ms")
                                onSeekLanded?.invoke(landedMs)
                            } catch (e: Exception) {
                                println("[VideoPlayer] Initial seek failed: ${e.message}")
                            }
                        }
                        audioRenderer?.flush()
                        audioRenderer?.resetPosition(startMs)
                        discardAudioUntilMs = startMs
                        resetMasterClock(startMs)
                    }
                    while (isRunning) {
                        val seekTarget = pendingSeekMs
                        if (seekTarget != null) {
                            pendingSeekMs = null
                            println("[VideoPlayer] Processing user seek to ${seekTarget}ms")
                            playbackSource?.updatePlaybackPosition(seekTarget)
                            audioRenderer?.flush()
                            audioRenderer?.pause()
                            var landedMs = seekTarget
                            try {
                                g.setTimestamp(seekTarget * 1000, false)
                                landedMs = (g.timestamp / 1000).takeIf { it > 0 } ?: seekTarget
                                println("[VideoPlayer] User seek landed at ${landedMs}ms")
                            } catch (e: Exception) {
                                println("[VideoPlayer] Seek failed: ${e.message}")
                            }
                            onSeekLanded?.invoke(landedMs)
                            audioRenderer?.resetPosition(landedMs)
                            discardAudioUntilMs = landedMs
                            resetMasterClock(landedMs)
                            lastResyncSeekTimeMs = System.currentTimeMillis()
                            initialVideoFrameRendered = false
                        }
                        if (isPaused && initialVideoFrameRendered) {
                            if (audioRenderer == null) {
                                val currentPos = currentPositionProvider()
                                val now = System.nanoTime()
                                if (anchorNanos > 0L && currentPos > anchorAudioMs + 100L) {
                                    isPaused = false
                                    anchorAudioMs = currentPos
                                    anchorNanos = now
                                    continue
                                }
                            }
                            Thread.sleep(50)
                            continue
                        }
                        var frame = g.grabFrame(audioRenderer != null, true, false, false, false)
                        if (frame == null) {
                            if (isRunning && !isPaused) {
                                val startWaitMs = System.currentTimeMillis()
                                println("[VideoPlayer] Frame is null from grabber, waiting for buffer...")
                                while (frame == null &&
                                    isRunning &&
                                    !isPaused &&
                                    (System.currentTimeMillis() - startWaitMs) < MAX_WAIT_MS
                                ) {
                                    val source = playbackSource
                                    val streamFailure =
                                        (source as? com.metrolist.shared.playback.ffmpeg.PlaybackPositionInput)
                                            ?.streamFailure
                                    if (streamFailure != null) break
                                    val mediaSize = source?.mediaSize ?: 0L
                                    val pos = source?.mediaPosition ?: 0L
                                    if (mediaSize > 0L && pos >= mediaSize) break
                                    try {
                                        Thread.sleep(25)
                                    } catch (_: InterruptedException) {
                                        Thread.currentThread().interrupt()
                                        break
                                    }
                                    frame = g.grabFrame(audioRenderer != null, true, false, false, false)
                                }
                            }
                            if (frame == null) {
                                val streamErr =
                                    (playbackSource as? com.metrolist.shared.playback.ffmpeg.PlaybackPositionInput)
                                        ?.streamFailure
                                println(
                                    "[VideoPlayer] Decode loop exit: null frame after buffer wait" +
                                        " decoded=$decodedFramesCount rendered=$renderedFramesCount dropped=$droppedFramesCount" +
                                        " lastPts=${lastVideoPtsMs}ms streamError=$streamErr",
                                )
                                break
                            }
                        }
                        playbackSource?.updatePlaybackPosition(currentPositionProvider())
                        when {
                            frame.samples != null && audioRenderer != null -> {
                                if (!isPaused && initialVideoFrameRendered) writeAudio(frame)
                            }

                            frame.image != null || frame.type == Frame.Type.VIDEO -> {
                                decodedFramesCount++
                                val force = isPaused || !initialVideoFrameRendered
                                val framePtsMs = frame.timestamp / 1000
                                val currentAudioClock = audioClock()
                                val rendered = renderVideo(frame, forceRender = force, isInitialFrame = !initialVideoFrameRendered)
                                if (rendered) {
                                    if (!initialVideoFrameRendered) {
                                        println("[VideoPlayer] Rendered FIRST video frame at PTS=${framePtsMs}ms")
                                        if (!isPaused) {
                                            audioRenderer?.resume()
                                        }
                                        onRenderedFirstFrame()
                                    }
                                    initialVideoFrameRendered = true
                                }
                                if (decodedFramesCount % 30 == 0L) {
                                    Pointer.trimMemory()
                                }
                            }
                        }
                    }
                } catch (e: InterruptedException) {
                    println("[VideoPlayer] Interrupted: ${e.message}")
                } catch (e: Exception) {
                    println("[VideoPlayer] Exception in decode loop: ${e.stackTraceToString()}")
                } finally {
                    println("[VideoPlayer] decodeThread exiting (loadJobId matches=${loadJobId == playbackLoadJobId})")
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
        val currentMs = if (audioRenderer != null) audioRenderer!!.getPlayedPositionMs() else positionProvider()
        isPaused = true
        audioRenderer?.pause()
        anchorAudioMs = currentMs
        anchorNanos = System.nanoTime()
    }

    actual fun resume() {
        if (decodeThread?.isAlive != true) {
            play(startPaused = false)
        } else {
            val currentMs = if (audioRenderer != null) audioRenderer!!.getPlayedPositionMs() else positionProvider()
            anchorAudioMs = currentMs
            anchorNanos = System.nanoTime()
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
        currentUrl = null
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
        for (holder in frameHolders) {
            holder.reset()
        }
        audioPcmBuffer = null
        audioByteBuffer = null
        audioShortBuffer = null
        cachedW = 0
        cachedH = 0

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
        runCatching { Pointer.trimMemory() }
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
            val diff = clock - frameMs
            if (diff > DROP_THRESHOLD_MS && !isInitialFrame) {
                droppedFramesCount++
                if (droppedFramesCount <= 10L || droppedFramesCount % 30L == 0L) {
                    println(
                        "[VideoPlayer] [DROP] Frame #$decodedFramesCount PTS=${frameMs}ms" +
                            " AudioClock=${clock}ms Diff=${diff}ms > ${DROP_THRESHOLD_MS}ms",
                    )
                }
                return false
            }
        }

        val g = grabber ?: return false
        val currentTargetW =
            if (targetWidth > 0) {
                targetWidth
            } else if (frame.imageWidth > 0) {
                frame.imageWidth
            } else {
                g.imageWidth
            }
        val currentTargetH =
            if (targetHeight > 0) {
                targetHeight
            } else if (frame.imageHeight > 0) {
                frame.imageHeight
            } else {
                g.imageHeight
            }
        if (currentTargetW != cachedW || currentTargetH != cachedH) {
            prepareBitmapPool(currentTargetW, currentTargetH)
        }

        val holder = frameHolders[bufferIndex]
        bufferIndex = (bufferIndex + 1) % frameHolders.size
        if (holder.yAddr == 0L && holder.bgraAddr == 0L) return false

        val renderStartNanos = System.nanoTime()
        val planarInfo =
            g.processPlanarImageToAddresses(
                yAddress = holder.yAddr,
                yStride = holder.yStride,
                uAddress = holder.uvAddr,
                uStride = holder.uvStride,
                vAddress = holder.vAddr,
                vStride = holder.vStride,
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
                AV_PIX_FMT_NV12, AV_PIX_FMT_NV21 -> {
                    holder.planeY.notifyPixelsChanged()
                    holder.planeUV.notifyPixelsChanged()
                    videoFrame =
                        VideoFrame(
                            width = currentTargetW,
                            height = currentTargetH,
                            format = VideoPixelFormat.NV12,
                            colorSpace = colorSpace,
                            colorRange = colorRange,
                            planeY = holder.planeY,
                            planeUV = holder.planeUV,
                            timestampMs = frameMs,
                        )
                }

                AV_PIX_FMT_YUV420P, AV_PIX_FMT_YUVJ420P -> {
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
                        )
                }

                else -> {
                    videoFrame = null
                }
            }
        } else {
            // Fallback for non-planar or unsupported formats: rasterize directly to BGRA
            val success = g.processImageToAddress(holder.bgraAddr, holder.bgraStride)
            if (success) {
                holder.bgraBitmap.notifyPixelsChanged()
                videoFrame =
                    VideoFrame(
                        width = currentTargetW,
                        height = currentTargetH,
                        format = VideoPixelFormat.BGRA,
                        bgraBitmap = holder.bgraBitmap,
                        timestampMs = frameMs,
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
                    droppedFramesCount++
                    return false
                }
            }
        }

        val emitStartNanos = System.nanoTime()
        onFrame(videoFrame)
        val renderDuration = processDuration + (System.nanoTime() - emitStartNanos)

        lastRenderDurationNanos = renderDuration
        lastVideoPtsMs = frameMs
        renderedFramesCount++

        if (renderedFramesCount <= 10L || renderedFramesCount % 60L == 0L) {
            println(
                "[VideoPlayer] [RENDER] Frame #$renderedFramesCount PTS=${frameMs}ms" +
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

    private fun audioClock(): Long {
        if (isPaused) {
            return anchorAudioMs
        }
        val rawAudio =
            if (audioRenderer != null) {
                audioRenderer!!.getPlayedPositionMs()
            } else {
                positionProvider()
            }
        val now = System.nanoTime()
        if (anchorNanos == 0L) {
            anchorAudioMs = rawAudio
            anchorNanos = now
            return rawAudio
        }
        val expected = anchorAudioMs + (now - anchorNanos) / 1_000_000L
        val drift = rawAudio - expected
        if (kotlin.math.abs(drift) > 350L) {
            // Snaps on large jumps/seeks
            if (audioRenderer == null && (now - anchorNanos) < 1_500_000_000L && kotlin.math.abs(drift) > 1000L) {
                return expected
            }
            anchorAudioMs = rawAudio
            anchorNanos = now
            return rawAudio
        } else if (kotlin.math.abs(drift) > 15L) {
            // Gentle continuous phase slewing prevents clock jumps and eliminates jitter
            anchorAudioMs += (drift * 0.05).toLong()
        }
        return expected
    }

    private fun waitForAudioClock(frameMs: Long): Boolean {
        val startWaitNanos = System.nanoTime()
        while (isRunning && !isPaused) {
            if (pendingSeekMs != null) return false
            val clock = audioClock()
            val remainingMs = frameMs - clock
            if (remainingMs <= 0) return true
            if (remainingMs > 500L) {
                val waitedMs = (System.nanoTime() - startWaitNanos) / 1_000_000L
                if (waitedMs > MAX_WAIT_MS) {
                    resetMasterClock(frameMs)
                    return true
                }
                LockSupport.parkNanos(10_000_000L)
                continue
            }
            if (remainingMs > 1L) {
                LockSupport.parkNanos((remainingMs - 1L) * 1_000_000L)
            } else {
                LockSupport.parkNanos((remainingMs * 1_000_000L).coerceAtLeast(100_000L))
            }
        }
        return isRunning
    }

    private class PlanarBitmapHolder {
        val planeY = Bitmap()
        val planeU = Bitmap()
        val planeV = Bitmap()
        val planeUV = Bitmap()
        val bgraBitmap = Bitmap()

        var yAddr: Long = 0L
        var uAddr: Long = 0L
        var vAddr: Long = 0L
        var uvAddr: Long = 0L
        var bgraAddr: Long = 0L

        var yStride: Int = 0
        var uStride: Int = 0
        var vStride: Int = 0
        var uvStride: Int = 0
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
            // Skia R8G8 (RG_88) or fallback for interleaved UV
            if (planeUV.width != uvW || planeUV.height != uvH) {
                planeUV.allocPixels(ImageInfo(uvW, uvH, ColorType.R8G8_UNORM, ColorAlphaType.PREMUL, ColorSpace.sRGB))
                uvAddr = planeUV.peekPixels()?.addr ?: 0L
                uvStride = planeUV.rowBytes
            }
            // Direct rasterized BGRA bitmap fallback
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
            planeUV.reset()
            bgraBitmap.reset()
            yAddr = 0L
            uAddr = 0L
            vAddr = 0L
            uvAddr = 0L
            bgraAddr = 0L
            yStride = 0
            uStride = 0
            vStride = 0
            uvStride = 0
            bgraStride = 0
        }
    }

    private var bufferIndex = 0
    private val frameHolders = Array(2) { PlanarBitmapHolder() }
    private var cachedW = 0
    private var cachedH = 0

    private fun prepareBitmapPool(
        width: Int,
        height: Int,
    ) {
        if (width <= 0 || height <= 0) return
        cachedW = width
        cachedH = height
        for (holder in frameHolders) {
            holder.allocate(width, height)
        }
        bufferIndex = 0
    }

    private companion object {
        val OPTIMAL_VIDEO_THREADS = minOf(8, maxOf(4, Runtime.getRuntime().availableProcessors())).toString()
        const val MAX_DECODE_HEIGHT = 1080
        const val DROP_THRESHOLD_MS = 150L
        const val RESYNC_DRIFT_THRESHOLD_MS = 4_000L
        const val RESYNC_COOLDOWN_MS = 3_000L
        const val MAX_WAIT_MS = 3_000L
        const val INITIAL_SEEK_MIN_MS = 1_500L
        const val INITIAL_SEEK_LEAD_MS = 300L
    }
}
