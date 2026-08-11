package com.metrolist.shared.playback.ffmpeg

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

internal class LiveHttpRangeInputStream(
    private val httpClient: HttpClient,
    private val url: String,
    private val requestHeaders: Map<String, String>,
    override val mediaSize: Long,
    private val chunkSize: Int = DEFAULT_CHUNK_SIZE,
) : InputStream(),
    SeekableMediaInput {
    private var position = 0L
    private var cachedStart = -1L
    private var cachedBytes = byteArrayOf()
    private var closed = false

    init {
        require(mediaSize > 0L) { "Direct media size must be positive" }
        require(chunkSize > 0) { "Direct media chunk size must be positive" }
    }

    override val mediaPosition: Long
        get() = synchronized(this) { position }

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
        checkBounds(buffer, offset, length)
        check(!closed) { "Direct media stream is closed" }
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
        position += count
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
        val bytes =
            try {
                runBlocking {
                    val response =
                        httpClient.get(url) {
                            requestHeaders.forEach { (name, value) -> header(name, value) }
                            header(HttpHeaders.AcceptEncoding, "identity")
                            header(HttpHeaders.Range, "bytes=$start-$end")
                            timeout {
                                requestTimeoutMillis = REQUEST_TIMEOUT_MS
                                connectTimeoutMillis = REQUEST_TIMEOUT_MS
                                socketTimeoutMillis = REQUEST_TIMEOUT_MS
                            }
                        }
                    if (response.status.value != 206) {
                        response.bodyAsChannel().cancel(null)
                        throw IOException("Direct media range returned HTTP ${response.status.value}")
                    }
                    response.body<ByteArray>()
                }
            } catch (error: IOException) {
                throw error
            } catch (error: Exception) {
                throw IOException("Direct media range request failed", error)
            }
        if (bytes.size != expected) {
            throw IOException("Direct media range returned ${bytes.size}/$expected bytes")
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
        const val REQUEST_TIMEOUT_MS = 60_000L
    }
}
