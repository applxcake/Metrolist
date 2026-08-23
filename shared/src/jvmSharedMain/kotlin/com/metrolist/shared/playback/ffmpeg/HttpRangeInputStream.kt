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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.io.InputStream

private const val DEFAULT_CHUNK_SIZE = 1_048_576
private const val DEFAULT_STARTUP_REQUEST_TIMEOUT_MS = 15_000L
private const val DEFAULT_REQUEST_TIMEOUT_MS = 30_000L
private const val DEFAULT_ESTIMATED_MEDIA_SIZE = 100_000_000L

internal class HttpRangeInputStream(
    private val httpClient: HttpClient,
    private val url: String,
    private val requestHeaders: Map<String, String>,
    mediaSize: Long = DEFAULT_ESTIMATED_MEDIA_SIZE,
    private val chunkSize: Int = DEFAULT_CHUNK_SIZE,
    private val startupRequestTimeoutMs: Long = DEFAULT_STARTUP_REQUEST_TIMEOUT_MS,
    private val requestTimeoutMs: Long = DEFAULT_REQUEST_TIMEOUT_MS,
    private val prefetchAhead: Boolean = false,
    private val onResponseStatus: (Int) -> Unit = {},
) : InputStream(),
    SeekableMediaInput,
    PlaybackPositionInput {
    private val prefetchScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var position = 0L
    private val chunkCache = LinkedHashMap<Long, ByteArray>(8, 0.75f, true)
    private var activeChunkStart = -1L
    private var activeChunkBytes = byteArrayOf()
    private var nextPrefetchDeferred: Deferred<ByteArray>? = null
    private var nextPrefetchStart = -1L
    private val activeRequestJobs = mutableSetOf<Job>()

    @Volatile
    private var closed = false

    @Volatile
    override var mediaSize: Long = mediaSize
        private set

    @Volatile
    private var failure: Throwable? = null

    init {
        require(mediaSize >= 0L) { "Direct media size cannot be negative" }
        require(chunkSize > 0) { "Direct media chunk size must be positive" }
        require(startupRequestTimeoutMs > 0L) { "Direct media startup timeout must be positive" }
        require(requestTimeoutMs > 0L) { "Direct media request timeout must be positive" }
        if (this.mediaSize <= 0L) {
            val clen =
                Regex("[?&]clen=([0-9]+)")
                    .find(url)
                    ?.groupValues
                    ?.get(1)
                    ?.toLongOrNull()
            if (clen != null && clen > 0L) {
                this.mediaSize = clen
            }
        }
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
        require(position >= 0L && (mediaSize <= 0L || position <= mediaSize)) { "Direct media read position is outside the stream" }
        if (length == 0) return 0
        if (mediaSize > 0L && position >= mediaSize) return -1
        if (position !in activeChunkStart until activeChunkStart + activeChunkBytes.size) fetchChunk(position)

        val cacheOffset = (position - activeChunkStart).toInt()
        val count =
            minOf(
                length.toLong(),
                (activeChunkBytes.size - cacheOffset).toLong(),
                if (mediaSize > 0L) mediaSize - position else Long.MAX_VALUE,
            ).toInt()
        if (count <= 0) return -1
        activeChunkBytes.copyInto(buffer, offset, cacheOffset, cacheOffset + count)
        return count
    }

    @Synchronized
    override fun seekToMediaPosition(position: Long): Long {
        require(position >= 0L) { "Direct media seek position cannot be negative" }
        check(!closed) { "Direct media stream is closed" }
        val bounded = if (mediaSize > 0L) position.coerceAtMost(mediaSize) else position
        this.position = bounded
        val chunkStart = (bounded / chunkSize) * chunkSize
        if (!chunkCache.containsKey(chunkStart)) {
            nextPrefetchDeferred?.cancel()
            nextPrefetchDeferred = null
            nextPrefetchStart = -1L
        }
        return bounded
    }

    override fun close() {
        closed = true
        prefetchScope.cancel()
        val requests = synchronized(activeRequestJobs) { activeRequestJobs.toList() }
        requests.forEach { it.cancel() }
        synchronized(this) {
            chunkCache.clear()
            activeChunkBytes = byteArrayOf()
            activeChunkStart = -1L
            nextPrefetchDeferred = null
            nextPrefetchStart = -1L
        }
    }

    private fun fetchChunk(requestedPosition: Long) {
        val start = (requestedPosition / chunkSize) * chunkSize
        val cached = chunkCache[start]
        val bytes =
            if (cached != null) {
                cached
            } else if (nextPrefetchStart == start && nextPrefetchDeferred != null) {
                try {
                    val deferred = nextPrefetchDeferred!!
                    nextPrefetchDeferred = null
                    nextPrefetchStart = -1L
                    val downloaded = runBlocking { deferred.await() }
                    putChunk(start, downloaded)
                    downloaded
                } catch (e: Exception) {
                    val downloaded = downloadChunk(start)
                    putChunk(start, downloaded)
                    downloaded
                }
            } else {
                nextPrefetchDeferred?.cancel()
                nextPrefetchDeferred = null
                nextPrefetchStart = -1L
                val downloaded = downloadChunk(start)
                putChunk(start, downloaded)
                downloaded
            }

        activeChunkStart = start
        activeChunkBytes = bytes

        // Trigger prefetch for next sequential chunk in the background if enabled
        val nextStart = start + bytes.size
        if (prefetchAhead && !closed && !chunkCache.containsKey(nextStart) && (mediaSize <= 0L || nextStart < mediaSize)) {
            nextPrefetchStart = nextStart
            nextPrefetchDeferred =
                prefetchScope.async {
                    downloadChunk(nextStart)
                }
        }
    }

    private fun putChunk(
        start: Long,
        bytes: ByteArray,
    ) {
        if (chunkCache.size >= 6) {
            val oldest = chunkCache.keys.firstOrNull()
            if (oldest != null) chunkCache.remove(oldest)
        }
        chunkCache[start] = bytes
    }

    private var requestCount = 0L

    private fun buildChunkUrl(): String {
        if (!url.contains("googlevideo.com", ignoreCase = true)) return url
        val base = url.replace(Regex("[?&]rn=[^&]*"), "")
        val separator = if (base.contains('?')) '&' else '?'
        val rn = ++requestCount
        return "$base${separator}rn=$rn"
    }

    private fun downloadChunk(start: Long): ByteArray {
        val end = if (mediaSize > 0L) minOf(start + chunkSize - 1L, mediaSize - 1L) else (start + chunkSize - 1L)
        val expected = (end - start + 1L).toInt()
        val isStartupRequest = activeChunkStart < 0L
        val timeoutMs = if (isStartupRequest) startupRequestTimeoutMs else requestTimeoutMs
        val maxRetries = 3
        var lastError: Throwable? = null

        for (attempt in 0..maxRetries) {
            if (closed) break
            val chunkUrl = buildChunkUrl()
            try {
                val bytes =
                    runBlocking {
                        val requestJob = coroutineContext[Job] ?: error("Direct media request has no coroutine job")
                        synchronized(activeRequestJobs) {
                            check(!closed) { "Direct media stream is closed" }
                            activeRequestJobs += requestJob
                        }
                        try {
                            val response =
                                httpClient.get(chunkUrl) {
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
                            if (response.status.value != 200 && response.status.value != 206) {
                                response.bodyAsChannel().cancel(null)
                                throw HttpMediaStatusException(response.status.value)
                            }
                            val contentRange = response.headers[HttpHeaders.ContentRange]
                            val total = contentRange?.substringAfterLast('/')?.trim()?.toLongOrNull()
                            if (total != null && total > 0L && total != mediaSize) {
                                mediaSize = total
                            }
                            response.body<ByteArray>()
                        } finally {
                            synchronized(activeRequestJobs) {
                                activeRequestJobs -= requestJob
                            }
                        }
                    }

                val isEof = (mediaSize > 0L && start + bytes.size >= mediaSize) || bytes.isEmpty()
                if (isEof && (mediaSize <= 0L || mediaSize > start + bytes.size)) {
                    mediaSize = start + bytes.size
                } else if (!isEof && bytes.size != expected) {
                    val error = IOException("Direct media range returned ${bytes.size}/$expected bytes")
                    failure = error
                    throw error
                }
                failure = null
                return bytes
            } catch (e: Exception) {
                lastError = e
                if (closed) break
                // Terminal HTTP status codes (e.g. 403, 404, 410) indicate expired/invalid URL; fail fast for URL refresh
                val isFatalClientError =
                    e is HttpMediaStatusException &&
                        e.playbackHttpStatusCode in 400..499 &&
                        e.playbackHttpStatusCode != 408 &&
                        e.playbackHttpStatusCode != 429
                if (isFatalClientError) {
                    failure = e
                    throw e
                }
                if (attempt < maxRetries && !isStartupRequest) {
                    try {
                        Thread.sleep((attempt + 1) * 500L)
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                        break
                    }
                }
            }
        }

        val finalError =
            when (lastError) {
                is IOException -> lastError
                null -> IOException("Direct media range request closed or failed")
                else -> IOException("Direct media range request failed", lastError)
            }
        failure = finalError
        throw finalError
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
}

internal class HttpMediaStatusException(
    override val playbackHttpStatusCode: Int,
) : IOException("Direct media range returned HTTP $playbackHttpStatusCode"),
    PlaybackHttpStatusCarrier
