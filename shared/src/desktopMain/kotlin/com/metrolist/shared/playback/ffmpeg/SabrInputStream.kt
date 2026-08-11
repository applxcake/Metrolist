package com.metrolist.shared.playback.ffmpeg

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.DELETE_ON_CLOSE
import java.nio.file.StandardOpenOption.READ
import java.nio.file.StandardOpenOption.WRITE

internal interface SeekableMediaInput {
    val mediaSize: Long?
    val mediaPosition: Long

    fun seekToMediaPosition(position: Long): Long
}

internal interface PlaybackPositionInput {
    val streamFailure: Throwable?

    fun updatePlaybackPosition(positionMs: Long)

    fun beginPlaybackSeek(positionMs: Long) = updatePlaybackPosition(positionMs)

    fun endPlaybackSeek(positionMs: Long) = updatePlaybackPosition(positionMs)
}

@Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")
internal class SabrInputStream(
    override val mediaSize: Long?,
    streamFactory: (playbackPositionMs: () -> Long) -> Flow<ByteArray>,
    tempDirectory: Path = Path.of(System.getProperty("java.io.tmpdir")),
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

    private var availableBytes = 0L
    private var readPosition = 0L
    private var completed = false
    private var failureReported = false

    init {
        scope.launch {
            try {
                streamFactory { synchronized(playbackPositionLock) { playbackPositionMs } }.collect(::append)
                synchronized(stateLock) {
                    if (!closed && mediaSize != null && availableBytes != mediaSize) {
                        failure = IOException("SABR stream length was $availableBytes bytes, expected $mediaSize")
                    }
                    completed = true
                    stateLock.notifyAll()
                }
            } catch (cancelled: CancellationException) {
                if (!closed) recordFailure(cancelled)
            } catch (error: Throwable) {
                recordFailure(error)
            }
        }
    }

    override val mediaPosition: Long
        get() = synchronized(stateLock) { readPosition }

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

        val position: Long
        val count: Int
        synchronized(stateLock) {
            while (!closed && failure == null && !completed && readPosition >= availableBytes) {
                try {
                    stateLock.wait()
                } catch (error: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw InterruptedIOException("SABR read interrupted").apply { initCause(error) }
                }
            }
            failure?.let { error ->
                if (!failureReported) {
                    failureReported = true
                    throw IOException("SABR stream failed", error)
                }
                return -1
            }
            if (closed || readPosition >= availableBytes) return -1

            position = readPosition
            count = minOf(length.toLong(), availableBytes - readPosition).toInt()
            readPosition += count
        }

        synchronized(cacheLock) {
            val target = ByteBuffer.wrap(buffer, offset, count)
            var filePosition = position
            while (target.hasRemaining()) {
                val bytesRead = cacheChannel.read(target, filePosition)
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
        synchronized(cacheLock) { runCatching { cacheChannel.close() } }
        runCatching { Files.deleteIfExists(cacheFile) }
    }

    internal fun cacheFileForTest(): Path = cacheFile

    private fun append(chunk: ByteArray) {
        if (chunk.isEmpty()) return
        val newLength =
            synchronized(stateLock) {
                if (closed) throw CancellationException("SABR stream closed")
                availableBytes + chunk.size
            }
        if (mediaSize != null && newLength > mediaSize) {
            throw IOException("SABR stream exceeded its declared media size")
        }
        synchronized(cacheLock) {
            if (closed) throw CancellationException("SABR stream closed")
            val source = ByteBuffer.wrap(chunk)
            var filePosition = newLength - chunk.size
            while (source.hasRemaining()) {
                filePosition += cacheChannel.write(source, filePosition)
            }
        }
        synchronized(stateLock) {
            if (closed) return
            availableBytes = newLength
            stateLock.notifyAll()
        }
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

    private companion object {
        fun createCache(
            tempDirectory: Path,
            mediaSize: Long?,
        ): Pair<Path, FileChannel> {
            require(mediaSize == null || mediaSize >= 0L) { "SABR media size must not be negative" }
            val path = Files.createTempFile(tempDirectory, "metrolist-sabr-", ".media")
            return try {
                path to FileChannel.open(path, READ, WRITE, DELETE_ON_CLOSE)
            } catch (error: Throwable) {
                runCatching { Files.deleteIfExists(path) }
                throw error
            }
        }
    }
}
