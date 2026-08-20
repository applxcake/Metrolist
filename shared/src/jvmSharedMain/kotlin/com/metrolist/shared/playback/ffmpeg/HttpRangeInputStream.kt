package com.metrolist.shared.playback.ffmpeg

import com.metrolist.shared.playback.PlaybackHttpStatusCarrier
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.utils.io.cancel
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.io.InputStream

internal class HttpRangeInputStream(
    private val httpClient: HttpClient,
    private val url: String,
    private val requestHeaders: Map<String, String>,
    override val mediaSize: Long,
    private val chunkSize: Int = DEFAULT_CHUNK_SIZE,
    private val startupRequestTimeoutMs: Long = DEFAULT_STARTUP_REQUEST_TIMEOUT_MS,
    private val requestTimeoutMs: Long = DEFAULT_REQUEST_TIMEOUT_MS,
    private val onResponseStatus: (Int) -> Unit = {},
) : InputStream(),
    SeekableMediaInput,
    PlaybackPositionInput {
    private var position = 0L
    private var cachedStart = -1L
    private var cachedBytes = byteArrayOf()
    private var closed = false

    @Volatile
    private var failure: Throwable? = null

    init {
        require(mediaSize > 0L) { "Direct media size must be positive" }
        require(chunkSize > 0) { "Direct media chunk size must be positive" }
        require(startupRequestTimeoutMs > 0L) { "Direct media startup timeout must be positive" }
        require(requestTimeoutMs > 0L) { "Direct media request timeout must be positive" }
    }

    override val mediaPosition: Long
        get() = synchronized(this) { position }

    override val streamFailure: Throwable?
        get() = failure

    override fun updatePlaybackPosition(positionMs: Long) = Unit

    override fun read(): Int {
        val byte = ByteArray(1)
        return if (read(byte, 0, 1) < 0) -1 else byte[0].toInt() and 0xff
    }

    @Synchronized
    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        val count = readAtMediaPosition(position, buffer, offset, length)
        if (count > 0) position += count
        return count
    }

    @Synchronized
    override fun readAtMediaPosition(
        position: Long,
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        checkBounds(buffer, offset, length)
        check(!closed) { "Direct media stream is closed" }
        require(position in 0L..mediaSize) { "Direct media read position is outside the stream" }
        if (length == 0) return 0
        if (position >= mediaSize) return -1
        if (position !in cachedStart until cachedStart + cachedBytes.size) fetchChunk(position)

        val cacheOffset = (position - cachedStart).toInt()
        val count =
            minOf(
                length.toLong(),
                (cachedBytes.size - cacheOffset).toLong(),
                mediaSize - position,
            ).toInt()
        cachedBytes.copyInto(buffer, offset, cacheOffset, cacheOffset + count)
        return count
    }

    @Synchronized
    override fun seekToMediaPosition(position: Long): Long {
        require(position in 0L..mediaSize) { "Direct media seek position is outside the stream" }
        check(!closed) { "Direct media stream is closed" }
        this.position = position
        return position
    }

    @Synchronized
    override fun close() {
        closed = true
        cachedBytes = byteArrayOf()
        cachedStart = -1L
    }

    private fun fetchChunk(requestedPosition: Long) {
        val start = (requestedPosition / chunkSize) * chunkSize
        val end = minOf(start + chunkSize - 1L, mediaSize - 1L)
        val expected = (end - start + 1L).toInt()
        val timeoutMs = if (cachedStart < 0L) startupRequestTimeoutMs else requestTimeoutMs
        val bytes =
            try {
                runBlocking {
                    val response =
                        httpClient.get(url) {
                            requestHeaders.forEach { (name, value) -> header(name, value) }
                            header(HttpHeaders.AcceptEncoding, "identity")
                            header(HttpHeaders.Range, "bytes=$start-$end")
                            timeout {
                                requestTimeoutMillis = timeoutMs
                                connectTimeoutMillis = timeoutMs
                                socketTimeoutMillis = timeoutMs
                            }
                        }
                    onResponseStatus(response.status.value)
                    if (response.status.value != 206) {
                        response.bodyAsChannel().cancel(null)
                        throw HttpMediaStatusException(response.status.value)
                    }
                    response.body<ByteArray>()
                }
            } catch (error: IOException) {
                failure = error
                throw error
            } catch (error: Exception) {
                val wrapped = IOException("Direct media range request failed", error)
                failure = wrapped
                throw wrapped
            }
        if (bytes.size != expected) {
            val error = IOException("Direct media range returned ${bytes.size}/$expected bytes")
            failure = error
            throw error
        }
        cachedStart = start
        cachedBytes = bytes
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
        const val DEFAULT_CHUNK_SIZE = 1_048_576
        const val DEFAULT_STARTUP_REQUEST_TIMEOUT_MS = 15_000L
        const val DEFAULT_REQUEST_TIMEOUT_MS = 30_000L
    }
}

internal class HttpMediaStatusException(
    override val playbackHttpStatusCode: Int,
) : IOException("Direct media range returned HTTP $playbackHttpStatusCode"),
    PlaybackHttpStatusCarrier
