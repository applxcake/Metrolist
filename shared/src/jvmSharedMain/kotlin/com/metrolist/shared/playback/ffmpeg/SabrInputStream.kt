package com.metrolist.shared.playback.ffmpeg

import com.metrolist.innertubex.sabr.SabrChunk
import com.metrolist.innertubex.sabr.findSabrProtocolException
import com.metrolist.shared.playback.SeekableMediaSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.nio.channels.ClosedChannelException
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption.DELETE_ON_CLOSE
import java.nio.file.StandardOpenOption.READ
import java.nio.file.StandardOpenOption.WRITE
import java.util.concurrent.TimeUnit
import kotlin.math.abs

internal interface SeekableMediaInput : SeekableMediaSource

internal interface PlaybackPositionInput {
    val streamFailure: Throwable?

    fun updatePlaybackPosition(positionMs: Long)

    fun beginPlaybackSeek(positionMs: Long) = updatePlaybackPosition(positionMs)

    fun endPlaybackSeek(positionMs: Long) = updatePlaybackPosition(positionMs)
}

@Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")
class SabrInputStream(
    override val mediaSize: Long?,
    private val streamFactory: (initialPlayerTimeMs: Long, playbackPositionMs: () -> Long) -> Flow<SabrChunk>,
    private val startupTimeoutMs: Long = DEFAULT_STARTUP_TIMEOUT_MS,
    private val readTimeoutMs: Long = DEFAULT_READ_TIMEOUT_MS,
    private val seekPrerollMs: Long = DEFAULT_SEEK_PREROLL_MS,
    startImmediately: Boolean = true,
    tempDirectory: File = File(checkNotNull(System.getProperty("java.io.tmpdir")) { "JVM temporary directory is unavailable" }),
) : InputStream(),
    SeekableMediaInput,
    PlaybackPositionInput {
    private val stateLock = Object()
    private val cacheLock = Object()
    private val playbackPositionLock = Object()
    private val cache = createCache(tempDirectory, mediaSize)
    private val cacheFile = cache.first
    private val cacheChannel = cache.second
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var playbackPositionMs = 0L
    private var playbackSeekInProgress = false

    @Volatile
    private var closed = false

    @Volatile
    private var failure: Throwable? = null

    private val cachedRanges = mutableListOf<LongRange>()
    private val cachedChunkEndTimes = mutableMapOf<Long, Long>()
    private var readPosition = 0L
    private var completed = false
    private var failureReported = false
    private var receivedMedia = false
    private var producerGeneration = 0L
    private var producer: Job? = null
    private var producerInitialPlayerTimeMs = 0L
    private var startupDeadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(startupTimeoutMs)

    init {
        require(startupTimeoutMs > 0L) { "SABR startup timeout must be positive" }
        require(readTimeoutMs > 0L) { "SABR read timeout must be positive" }
        require(seekPrerollMs >= 0L) { "SABR seek preroll must not be negative" }
        if (startImmediately) startProducer(0L)
    }

    /** Seed an unopened replacement with verified same-format bytes, without sharing stream ownership. */
    suspend fun copyCachedDataFrom(source: SabrInputStream) {
        check(synchronized(stateLock) { producer == null && !closed && cachedRanges.isEmpty() })
        if (mediaSize != source.mediaSize) return
        val (ranges, times, sourceComplete) =
            synchronized(source.stateLock) {
                if (source.closed || source.failure != null) return
                Triple(source.cachedRanges.toList(), source.cachedChunkEndTimes.toMap(), source.completed)
            }
        val context = currentCoroutineContext()
        for (range in ranges) {
            var position = range.first
            while (position <= range.last) {
                context.ensureActive()
                // Release the source lock between chunks so stopping playback does not wait for a full-file copy.
                val copied =
                    try {
                        synchronized(source.cacheLock) {
                            synchronized(cacheLock) {
                                if (closed || source.closed) return
                                cacheChannel.position(position)
                                source.cacheChannel.transferTo(position, minOf(range.last - position + 1, 1_048_576L), cacheChannel)
                            }
                        }
                    } catch (_: ClosedChannelException) {
                        return
                    }
                if (copied <= 0L) throw IOException("SABR cache copy made no progress")
                position += copied
            }
            synchronized(stateLock) {
                addCachedRange(range)
                receivedMedia = true
            }
        }
        synchronized(stateLock) {
            cachedChunkEndTimes.putAll(times)
            completed = isFullyCached() || (sourceComplete && ranges.singleOrNull()?.first == 0L)
        }
    }

    private fun startIfNeeded(position: Long) {
        if (producer != null || completed || closed) return
        val target = synchronized(playbackPositionLock) { (playbackPositionMs - seekPrerollMs).coerceAtLeast(0L) }
        val prefixEnd = cachedEndAt(0L)
        startProducer(if (position == 0L && prefixEnd == null) 0L else maxOf(target, cachedChunkEndTimes[prefixEnd] ?: 0L))
    }

    private fun startProducer(initialPlayerTimeMs: Long) {
        val generation =
            synchronized(stateLock) {
                producerGeneration++
                failure = null
                failureReported = false
                completed = false
                producerInitialPlayerTimeMs = initialPlayerTimeMs
                if (!receivedMedia) {
                    startupDeadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(startupTimeoutMs)
                }
                producerGeneration
            }
        producer?.cancel()
        producer =
            scope.launch {
                try {
                    streamFactory(initialPlayerTimeMs) { synchronized(playbackPositionLock) { playbackPositionMs } }
                        .collect { append(generation, it) }
                    synchronized(stateLock) {
                        if (closed || producerGeneration != generation) return@launch
                        completed = true
                        stateLock.notifyAll()
                    }
                } catch (cancelled: CancellationException) {
                    if (!closed && synchronized(stateLock) { producerGeneration == generation }) recordFailure(cancelled)
                } catch (error: Throwable) {
                    if (synchronized(stateLock) { producerGeneration == generation }) recordFailure(error)
                }
            }
    }

    override val mediaPosition: Long
        get() = synchronized(stateLock) { readPosition }

    override val bufferedBytePosition: Long
        get() = synchronized(stateLock) { cachedEndAt(readPosition) ?: readPosition }

    override val streamFailure: Throwable?
        get() = failure

    override fun read(): Int {
        val byte = ByteArray(1)
        return if (read(byte, 0, 1) < 0) -1 else byte[0].toInt() and 0xff
    }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        checkBounds(buffer, offset, length)
        if (length == 0) return 0
        val position = synchronized(stateLock) { readPosition }
        val count = readAtMediaPosition(position, buffer, offset, length)
        if (count > 0) {
            synchronized(stateLock) {
                if (readPosition == position) readPosition += count
            }
        }
        return count
    }

    override fun readAtMediaPosition(
        position: Long,
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        checkBounds(buffer, offset, length)
        require(position >= 0L) { "SABR read position must not be negative" }
        if (length == 0) return 0
        mediaSize?.let {
            require(position <= it) { "SABR read position exceeds media size" }
            if (position == it) return -1
        }

        val count: Int
        synchronized(stateLock) {
            startIfNeeded(position)
            var availableEnd = cachedEndAt(position)
            val readDeadlineNanos =
                if (receivedMedia) {
                    System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(readTimeoutMs)
                } else {
                    startupDeadlineNanos
                }
            while (!closed && failure == null && !completed && availableEnd == null) {
                try {
                    val remainingNanos = readDeadlineNanos - System.nanoTime()
                    if (remainingNanos <= 0L) {
                        failure =
                            SocketTimeoutException(
                                if (receivedMedia) {
                                    "SABR stream stalled while waiting for media"
                                } else {
                                    "SABR stream produced no media before the startup deadline"
                                },
                            )
                        completed = true
                        break
                    }
                    val remainingMillis =
                        TimeUnit.NANOSECONDS
                            .toMillis(remainingNanos)
                            .coerceAtLeast(1L)
                    stateLock.wait(remainingMillis)
                } catch (error: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw InterruptedIOException("SABR read interrupted").apply { initCause(error) }
                }
                availableEnd = cachedEndAt(position)
            }
            if (availableEnd == null) {
                // A finished sparse stream cannot fill this gap by replaying the same time range.
                if (!closed && completed && failure == null && mediaSize != null) {
                    failure = IOException("SABR stream ended before media byte $position")
                }
                failure?.let { error ->
                    if (!failureReported || error.findSabrProtocolException() != null) {
                        failureReported = true
                        throw IOException("SABR stream failed", error)
                    }
                    return -1
                }
            }
            if (closed || availableEnd == null) return -1

            count = minOf(length.toLong(), availableEnd - position).toInt()
        }

        synchronized(cacheLock) {
            if (closed || !cacheChannel.isOpen) return -1
            val target = ByteBuffer.wrap(buffer, offset, count)
            var filePosition = position
            while (target.hasRemaining()) {
                if (closed || !cacheChannel.isOpen) return -1
                val bytesRead =
                    try {
                        cacheChannel.read(target, filePosition)
                    } catch (_: ClosedChannelException) {
                        return -1
                    }
                if (bytesRead < 0) throw IOException("SABR cache ended before its available byte range")
                filePosition += bytesRead
            }
        }
        return count
    }

    override fun seekToMediaPosition(position: Long): Long {
        require(position >= 0L) { "SABR seek position must not be negative" }
        mediaSize?.let { require(position <= it) { "SABR seek position exceeds media size" } }
        synchronized(stateLock) {
            check(!closed) { "SABR stream is closed" }
            readPosition = position
            // A new bootstrap/client is required; reopening this source must not reset terminal protocol failures.
            if (failure?.findSabrProtocolException() != null) return position
            if (producer == null) {
                if (position < (mediaSize ?: Long.MAX_VALUE)) startIfNeeded(position)
                return position
            }
            if (position < (mediaSize ?: Long.MAX_VALUE) && !isFullyCached()) {
                val uncached = cachedEndAt(position) == null
                val targetTimeMs =
                    synchronized(playbackPositionLock) {
                        // An uncached container open needs startup media, even when resuming near the end.
                        if (position == 0L && uncached) 0L else (playbackPositionMs - seekPrerollMs).coerceAtLeast(0L)
                    }
                // A cached backward seek can still lead into a gap before the current producer's range.
                val shouldRestart =
                    (
                        targetTimeMs < producerInitialPlayerTimeMs &&
                            (cachedChunkEndTimes[cachedEndAt(position)] ?: Long.MIN_VALUE) < producerInitialPlayerTimeMs
                    ) ||
                        (
                            uncached && (
                                completed || producer?.isActive != true ||
                                    (producerInitialPlayerTimeMs == 0L && targetTimeMs > 0L) ||
                                    (targetTimeMs - producerInitialPlayerTimeMs) >= SEEK_RESTART_THRESHOLD_MS
                            )
                        )
                if (shouldRestart) {
                    startProducer(targetTimeMs)
                }
            }
        }
        return position
    }

    override fun updatePlaybackPosition(positionMs: Long) {
        synchronized(playbackPositionLock) {
            if (!playbackSeekInProgress) {
                playbackPositionMs = positionMs.coerceAtLeast(0L)
            }
        }
    }

    override fun beginPlaybackSeek(positionMs: Long) {
        synchronized(playbackPositionLock) {
            playbackSeekInProgress = true
            playbackPositionMs = positionMs.coerceAtLeast(0L)
        }
    }

    override fun endPlaybackSeek(positionMs: Long) {
        synchronized(playbackPositionLock) {
            playbackPositionMs = positionMs.coerceAtLeast(0L)
            playbackSeekInProgress = false
        }
    }

    override fun close() {
        synchronized(stateLock) {
            if (closed) return
            closed = true
            stateLock.notifyAll()
        }
        scope.cancel()
        synchronized(cacheLock) {
            runCatching { cacheChannel.close() }
            runCatching { cacheFile.delete() }
        }
    }

    internal fun cacheFileForTest(): File = cacheFile

    private fun append(
        generation: Long,
        chunk: SabrChunk,
    ) {
        if (chunk.data.isEmpty()) return
        val endRangeExclusive = chunk.endRangeExclusive
        if (mediaSize != null && endRangeExclusive > mediaSize) {
            throw IOException("SABR stream exceeded its declared media size")
        }
        synchronized(cacheLock) {
            if (closed || !cacheChannel.isOpen) return
            val source = ByteBuffer.wrap(chunk.data)
            var filePosition = chunk.startRange
            while (source.hasRemaining()) {
                if (closed || !cacheChannel.isOpen || synchronized(stateLock) { producerGeneration != generation }) {
                    throw CancellationException("SABR stream generation changed")
                }
                val written =
                    try {
                        cacheChannel.write(source, filePosition)
                    } catch (_: ClosedChannelException) {
                        return
                    }
                filePosition += written
            }
        }
        synchronized(stateLock) {
            if (closed || producerGeneration != generation) return
            receivedMedia = true
            addCachedRange(chunk.startRange until endRangeExclusive)
            val startMs = chunk.startMs
            val durationMs = chunk.durationMs
            if (!chunk.isInitialization && startMs != null && durationMs != null &&
                startMs >= 0L && durationMs > 0L && startMs <= Long.MAX_VALUE - durationMs
            ) {
                cachedChunkEndTimes[endRangeExclusive] = startMs + durationMs
            }
            cachedChunkEndTimes.keys.retainAll(cachedRanges.map { it.last + 1L }.toSet())
            if (mediaSize != null && isFullyCached()) {
                completed = true
            }
            stateLock.notifyAll()
        }
    }

    private fun isFullyCached(): Boolean {
        val size = mediaSize ?: return false
        return (cachedEndAt(0L) ?: 0L) >= size
    }

    private fun cachedEndAt(position: Long): Long? = cachedRanges.firstOrNull { position in it }?.let { it.last + 1L }

    private fun addCachedRange(range: LongRange) {
        if (range.isEmpty()) return
        cachedRanges += range
        cachedRanges.sortBy(LongRange::first)
        val merged = mutableListOf<LongRange>()
        cachedRanges.forEach { current ->
            val previous = merged.lastOrNull()
            if (previous != null && current.first <= previous.last + 1L) {
                merged[merged.lastIndex] = previous.first..maxOf(previous.last, current.last)
            } else {
                merged += current
            }
        }
        cachedRanges.clear()
        cachedRanges += merged
    }

    private fun recordFailure(error: Throwable) {
        synchronized(stateLock) {
            if (!closed) failure = error
            completed = true
            stateLock.notifyAll()
        }
    }

    private fun checkBounds(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ) {
        if (offset < 0 || length < 0 || length > buffer.size - offset) {
            throw IndexOutOfBoundsException("offset=$offset length=$length size=${buffer.size}")
        }
    }

    companion object {
        const val DEFAULT_SEEK_PREROLL_MS = 10_000L
        private const val SEEK_RESTART_THRESHOLD_MS = 15_000L
        private const val DEFAULT_STARTUP_TIMEOUT_MS = 15_000L

        // InnerTubeX permits 60s of intentional SABR readahead idle time; allow another 30s for transport.
        private const val DEFAULT_READ_TIMEOUT_MS = 90_000L

        fun createCache(
            tempDirectory: File,
            mediaSize: Long?,
        ): Pair<File, FileChannel> {
            require(mediaSize == null || mediaSize >= 0L) { "SABR media size must not be negative" }
            val file = File.createTempFile("metrolist-sabr-", ".media", tempDirectory)
            return try {
                file to FileChannel.open(file.toPath(), READ, WRITE, DELETE_ON_CLOSE)
            } catch (error: Throwable) {
                runCatching { file.delete() }
                throw error
            }
        }
    }
}
