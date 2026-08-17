package com.metrolist.shared.playback.ffmpeg

import java.io.InputStream
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

internal enum class AudioPlayerFailureSource {
    DECODER,
    RENDERER,
    STREAM,
}

class AudioPlayer(
    private val onPlaybackCompleted: (AudioPlayer) -> Unit = {},
    private val onPlaybackFailed: (AudioPlayer, Throwable) -> Unit = { _, _ -> },
) {
    private var decoder: AudioDecoder? = null
    private var renderer: AudioRenderer? = null

    private var decodeThread: Thread? = null
    private var renderThread: Thread? = null
    private var seekThread: Thread? = null
    private val seekLock = Any()
    private var pendingSeek: Pair<Long, Long>? = null
    private var seekRequestVersion = 0L

    @Volatile
    private var isRunning = false

    @Volatile
    private var isPaused = false

    @Volatile
    private var playbackWasRequested = false

    @Volatile
    private var isSeeking = false

    @Volatile
    private var frameQueue = LinkedBlockingQueue<ByteArray>(15) // ~300ms frame buffer
    private val eofSentinel = ByteArray(0)

    private var currentVolume = 1.0f
    private val playbackFailed = AtomicBoolean(false)

    var videoFrameListener: ((Frame) -> Unit)? = null
    var videoEnabled = false
        set(value) {
            field = value
            decoder?.wantVideo = value
        }

    @Volatile
    private var lastPrepareFailure: Throwable? = null

    internal val hasFailed: Boolean
        get() = playbackFailed.get()

    internal val prepareFailure: Throwable?
        get() = lastPrepareFailure

    @Volatile
    internal var failureSource: AudioPlayerFailureSource? = null
        private set

    fun loadFile(
        path: String,
        headers: Map<String, String> = emptyMap(),
    ): Boolean = prepareFile(path, headers, startPaused = false).also { prepared -> if (prepared) play() }

    fun prepareFile(
        path: String,
        headers: Map<String, String> = emptyMap(),
        startPaused: Boolean = true,
    ): Boolean = prepareDecoder(startPaused) { AudioDecoder(path, headers) }

    internal fun loadStream(
        inputStream: InputStream,
        maximumSize: Int,
    ): Boolean = prepareStream(inputStream, maximumSize, startPaused = false).also { prepared -> if (prepared) play() }

    internal fun prepareStream(
        inputStream: InputStream,
        maximumSize: Int,
        startPaused: Boolean = true,
    ): Boolean {
        val prepared = prepareDecoder(startPaused) { AudioDecoder(inputStream, maximumSize) }
        if (!prepared) {
            (inputStream as? PlaybackPositionInput)?.streamFailure?.let { lastPrepareFailure = it }
            runCatching { inputStream.close() }
        }
        return prepared
    }

    private inline fun prepareDecoder(
        startPaused: Boolean,
        createDecoder: () -> AudioDecoder,
    ): Boolean {
        close()
        playbackFailed.set(false)
        lastPrepareFailure = null
        failureSource = null
        return try {
            val d = createDecoder()
            decoder = d
            isPaused = startPaused
            isRunning = false
            true
        } catch (error: Exception) {
            runCatching { decoder?.close() }
            decoder = null
            isRunning = false
            lastPrepareFailure = error
            false
        }
    }

    private fun ensureRenderer(decoder: AudioDecoder): AudioRenderer? {
        renderer?.let { return it }
        return try {
            AudioRenderer(decoder.sampleRate, decoder.audioChannels).also {
                it.setVolume(currentVolume)
                renderer = it
            }
        } catch (error: Exception) {
            lastPrepareFailure = error
            reportPlaybackFailure(error, AudioPlayerFailureSource.RENDERER)
            null
        }
    }

    fun play() {
        if (decodeThread?.isAlive == true || renderThread?.isAlive == true) return

        val d = decoder ?: return
        val r = ensureRenderer(d) ?: return

        isRunning = true
        isPaused = false
        playbackWasRequested = true
        val playbackQueue = LinkedBlockingQueue<ByteArray>(15)
        frameQueue = playbackQueue

        // 1. Decoder Thread (Producer): decodes audio into buffer
        decodeThread =
            Thread {
                try {
                    println(
                        "AudioPlayer: decode start; " +
                            "videoFrameListener=${videoFrameListener != null} videoEnabled=$videoEnabled",
                    )
                    val reachedEnd =
                        playDecodedFrames(
                            isRunning = { isRunning && decoder === d },
                            readFrame = {
                                while (isRunning && decoder === d && (isSeeking || isPaused)) {
                                    Thread.sleep(10)
                                }
                                if (isRunning && decoder === d) {
                                    d.readPCMFrame(videoFrameListener)
                                } else null
                            },
                            writeFrame = { frame ->
                                var pushed = false
                                while (isRunning && decoder === d && !isSeeking && !isPaused && !pushed) {
                                    pushed = playbackQueue.offer(frame, 50, TimeUnit.MILLISECONDS)
                                }
                            },
                        )
                    if (reachedEnd) {
                        if (decoder !== d) return@Thread
                        d.streamFailure?.let { error ->
                            reportPlaybackFailure(error, AudioPlayerFailureSource.STREAM)
                            return@Thread
                        }
                        while (isRunning && decoder === d && !playbackQueue.offer(eofSentinel, 50, TimeUnit.MILLISECONDS)) {
                            // Wait until the renderer has room for the completion marker.
                        }
                    }
                } catch (_: InterruptedException) {
                    // Thread interrupted on stop/close
                } catch (e: Exception) {
                    if (decoder === d && isRunning) {
                        val streamFailure = d.streamFailure
                        reportPlaybackFailure(
                            streamFailure ?: e,
                            if (streamFailure != null) AudioPlayerFailureSource.STREAM else AudioPlayerFailureSource.DECODER,
                        )
                    }
                }
            }.apply {
                priority = Thread.MAX_PRIORITY
                name = "AudioDecoder-Thread"
                start()
            }

        // 2. Renderer Thread (Consumer): pulls from buffer and plays audio
        renderThread =
            Thread {
                var reachedEnd = false
                try {
                    while (isRunning && renderer === r) {
                        if (isPaused || isSeeking) {
                            Thread.sleep(10)
                            continue
                        }

                        val frame = playbackQueue.poll(50, TimeUnit.MILLISECONDS)
                        if (frame == null) continue

                        if (frame === eofSentinel) {
                            reachedEnd = true
                            break
                        }

                        if (frame.isNotEmpty()) {
                            r.writePcmData(frame)
                        }
                    }
                } catch (_: InterruptedException) {
                    // Thread interrupted on stop/close
                } catch (e: Exception) {
                    if (renderer === r && isRunning) reportPlaybackFailure(e, AudioPlayerFailureSource.RENDERER)
                } finally {
                    if (renderer === r) {
                        isRunning = false
                        if (reachedEnd) {
                            onPlaybackCompleted(this)
                        }
                    }
                }
            }.apply {
                priority = Thread.MAX_PRIORITY
                name = "AudioRenderer-Thread"
                start()
            }
    }

    fun pause() {
        isPaused = true
        playbackWasRequested = false
        renderer?.pause()
    }

    fun resume() {
        playbackWasRequested = true
        if (decodeThread?.isAlive != true && renderThread?.isAlive != true) {
            play()
        } else {
            renderer?.resume()
            isPaused = false
        }
    }

    fun seekTo(position: Long) {
        val d = decoder ?: return
        val r = renderer
        val playbackQueue = frameQueue
        val dur = getDuration()
        if (dur == 0L || position <= dur) {
            synchronized(seekLock) {
                val requestVersion = ++seekRequestVersion
                d.updatePlaybackSeekTarget(position)
                pendingSeek = position to requestVersion
                if (seekThread?.isAlive == true) return
                isSeeking = true
                seekThread =
                    Thread {
                        try {
                            while (!Thread.currentThread().isInterrupted) {
                                var shouldExit = false
                                val request =
                                    synchronized(seekLock) {
                                        pendingSeek.also { pendingSeek = null }
                                            ?: run {
                                                seekThread = null
                                                isSeeking = false
                                                shouldExit = true
                                                0L to 0L
                                            }
                                    }
                                if (shouldExit) return@Thread
                                val (target, requestVersion) = request
                                if (decoder !== d) return@Thread
                                playbackQueue.clear()
                                r?.flush()
                                d.seekTo(target, managePlaybackPosition = false)
                                if (decoder !== d) return@Thread
                                playbackQueue.clear()
                                r?.flush()
                                synchronized(seekLock) {
                                    if (seekRequestVersion == requestVersion && decoder === d) {
                                        d.finishPlaybackSeek()
                                    }
                                }
                            }
                        } catch (_: InterruptedException) {
                            Thread.currentThread().interrupt()
                        } catch (error: Exception) {
                            if (decoder === d && isRunning) {
                                val streamFailure = d.streamFailure
                                reportPlaybackFailure(
                                    streamFailure ?: error,
                                    if (streamFailure != null) AudioPlayerFailureSource.STREAM else AudioPlayerFailureSource.DECODER,
                                )
                            }
                        } finally {
                            synchronized(seekLock) {
                                if (seekThread === Thread.currentThread()) {
                                    seekThread = null
                                    isSeeking = false
                                }
                            }
                        }
                    }.apply {
                        name = "AudioSeek-Thread"
                        isDaemon = true
                        start()
                    }
            }
        }
    }

    fun setVolume(volume: Float) {
        currentVolume = volume
        renderer?.setVolume(volume)
    }

    fun getVolume(): Float = renderer?.getVolume() ?: currentVolume

    fun setPreferredDevice(device: Any?) {
        renderer?.setPreferredDevice(device)
    }

    fun getAudioSessionId(): Int = renderer?.getAudioSessionId() ?: 0

    fun getDuration(): Long = decoder?.duration ?: 0L

    fun getCurrentPosition(): Long {
        val rawPos = decoder?.getCurrentPosition() ?: 0L
        val bufferedMs = frameQueue.size * 20L
        return (rawPos - bufferedMs).coerceAtLeast(0L)
    }

    fun isPlaying(): Boolean = isRunning && !isPaused && (renderer?.isPlaying() ?: false)

    internal val shouldResumeAfterFailure: Boolean
        get() = playbackWasRequested

    internal val isPrepared: Boolean
        get() = decoder != null

    internal val workersActive: Boolean
        get() = decodeThread?.isAlive == true || renderThread?.isAlive == true

    fun close() {
        isRunning = false
        isPaused = false
        playbackWasRequested = false
        val activeSeek =
            synchronized(seekLock) {
                pendingSeek = null
                seekRequestVersion++
                seekThread?.also { it.interrupt() }
            }
        val activeDecoder = decodeThread?.also { it.interrupt() }
        val activeRenderer = renderThread?.also { it.interrupt() }
        val currentDecoder = decoder
        val currentRenderer = renderer
        currentDecoder?.cancelPendingReads()

        frameQueue.clear()

        try {
            val deadlineNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(1)
            listOfNotNull(activeSeek, activeDecoder, activeRenderer).forEach { thread ->
                if (thread !== Thread.currentThread()) {
                    val remainingMillis = TimeUnit.NANOSECONDS.toMillis(deadlineNanos - System.nanoTime()).coerceAtLeast(1L)
                    thread.join(remainingMillis)
                }
            }
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
        }

        val activeWorkers = listOfNotNull(activeSeek, activeDecoder, activeRenderer).filter { it.isAlive }
        if (activeWorkers.isEmpty()) {
            currentRenderer?.close()
            currentDecoder?.close()
        } else {
            Thread {
                activeWorkers.forEach { runCatching { it.join() } }
                runCatching { currentRenderer?.close() }
                runCatching { currentDecoder?.close() }
            }.apply {
                name = "AudioCleanup-Thread"
                isDaemon = true
                start()
            }
        }

        renderer = null
        decoder = null
        decodeThread = null
        renderThread = null
        synchronized(seekLock) {
            if (seekThread === activeSeek) seekThread = null
            isSeeking = false
        }
    }

    private fun reportPlaybackFailure(
        error: Throwable,
        source: AudioPlayerFailureSource,
    ) {
        if (playbackFailed.compareAndSet(false, true)) {
            failureSource = source
            isRunning = false
            onPlaybackFailed(this, error)
        }
    }
}

internal inline fun playDecodedFrames(
    isRunning: () -> Boolean,
    readFrame: () -> ByteArray?,
    writeFrame: (ByteArray) -> Unit,
): Boolean {
    while (isRunning()) {
        val data = readFrame() ?: return isRunning()
        writeFrame(data)
    }
    return false
}
