package com.metrolist.shared.playback.ffmpeg

import com.metrolist.shared.playback.PlaybackHttpStatusCarrier
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.youtube.playback.PlaybackBandwidthMeter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

private const val STARTUP_PROBE_CHUNK_SIZE = 2_097_152
private const val DEFAULT_CHUNK_SIZE = 4_194_304
private const val DEFAULT_STARTUP_REQUEST_TIMEOUT_MS = 15_000L
private const val DEFAULT_REQUEST_TIMEOUT_MS = 20_000L
private const val DEFAULT_ESTIMATED_MEDIA_SIZE = 100_000_000L
private const val MAX_CONCURRENT_CHUNK_REQUESTS = 3

private val directMediaHttpClient =
    OkHttpClient
        .Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(true)
        .build()

internal class HttpRangeInputStream(
    private val httpClient: OkHttpClient = directMediaHttpClient,
    private val url: String,
    private val requestHeaders: Map<String, String>,
    mediaSize: Long = DEFAULT_ESTIMATED_MEDIA_SIZE,
    private val chunkSize: Int = DEFAULT_CHUNK_SIZE,
    private val startupRequestTimeoutMs: Long = DEFAULT_STARTUP_REQUEST_TIMEOUT_MS,
    private val requestTimeoutMs: Long = DEFAULT_REQUEST_TIMEOUT_MS,
    private val prefetchAhead: Boolean = false,
    private val onResponseStatus: (Int) -> Unit = {},
    private val onStreamExpired: ((Int?) -> Unit)? = null,
) : InputStream(),
    SeekableMediaInput,
    PlaybackPositionInput {
    private val prefetchScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val chunkSemaphore = Semaphore(MAX_CONCURRENT_CHUNK_REQUESTS)
    private var position = 0L
    private val chunkCache = LinkedHashMap<Long, ByteArray>(6, 0.75f, true)
    private val inFlightChunks = mutableMapOf<Long, Deferred<ByteArray>>()
    private var activeChunkStart = -1L
    private var activeChunkBytes = byteArrayOf()
    private var prefetchJob: Job? = null
    private val activeCalls = mutableSetOf<Call>()
    private val createdAtMs = System.currentTimeMillis()
    private var chunkRequestCount = 0
    private val streamTag = Integer.toHexString(System.identityHashCode(this))

    @Volatile
    private var streamExpired = false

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
        val hasPot = url.contains("&pot=") || url.contains("?pot=")
        val host = runCatching { java.net.URI(url).host }.getOrNull() ?: "unknown"
        val headerNames = requestHeaders.keys.toList()
        Logger.d(
            "HttpRange",
            "Created: host=$host mediaSize=${this.mediaSize}" +
                " chunkSize=$chunkSize hasPot=$hasPot headers=$headerNames",
        )
    }

    override val mediaPosition: Long
        get() = position

    override val bufferedBytePosition: Long
        get() =
            synchronized(this) {
                var end =
                    if (activeChunkStart >= 0L && position in activeChunkStart..(activeChunkStart + activeChunkBytes.size)) {
                        activeChunkStart + activeChunkBytes.size
                    } else {
                        position
                    }
                synchronized(chunkCache) {
                    while (true) {
                        val nextChunkBytes = chunkCache[end] ?: break
                        if (nextChunkBytes.isEmpty()) break
                        end += nextChunkBytes.size
                    }
                }
                if (mediaSize > 0L) end.coerceAtMost(mediaSize) else end
            }

    override val streamFailure: Throwable?
        get() = failure

    override fun updatePlaybackPosition(positionMs: Long) = Unit

    override fun read(): Int {
        val byte = ByteArray(1)
        return if (read(byte, 0, 1) < 0) -1 else byte[0].toInt() and 0xff
    }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        val count = readAtMediaPosition(position, buffer, offset, length)
        if (count > 0) {
            synchronized(this) {
                position += count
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
        check(!closed) { "Direct media stream is closed" }
        require(position >= 0L && (mediaSize <= 0L || position <= mediaSize)) {
            "Direct media read position is outside the stream"
        }
        if (length == 0) return 0
        if (mediaSize > 0L && position >= mediaSize) return -1

        synchronized(this) {
            val cacheOffset = (position - activeChunkStart).toInt()
            if (position in activeChunkStart until activeChunkStart + activeChunkBytes.size) {
                val count =
                    minOf(
                        length.toLong(),
                        (activeChunkBytes.size - cacheOffset).toLong(),
                        if (mediaSize > 0L) mediaSize - position else Long.MAX_VALUE,
                    ).toInt()
                if (count > 0) {
                    activeChunkBytes.copyInto(buffer, offset, cacheOffset, cacheOffset + count)
                    return count
                }
            }
        }

        val (start, bytes) = fetchChunk(position)

        synchronized(this) {
            if (closed) return -1
            activeChunkStart = start
            activeChunkBytes = bytes
            if (prefetchAhead && !closed) {
                triggerPrefetchLoop(start, bytes.size.toLong())
            }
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
    }

    override fun seekToMediaPosition(position: Long): Long {
        require(position >= 0L) { "Direct media seek position cannot be negative" }
        check(!closed) { "Direct media stream is closed" }
        val bounded = if (mediaSize > 0L) position.coerceAtMost(mediaSize) else position
        synchronized(this) {
            this.position = bounded
            if (bounded < activeChunkStart || bounded >= activeChunkStart + activeChunkBytes.size) {
                activeChunkBytes = byteArrayOf()
                activeChunkStart = -1L
            }
        }
        return bounded
    }

    override fun skip(n: Long): Long {
        if (n <= 0L) return 0L
        val oldPos = position
        val target = position + n
        val bounded = if (mediaSize > 0L) minOf(target, mediaSize) else target
        seekToMediaPosition(bounded)
        return bounded - oldPos
    }

    override fun available(): Int {
        if (closed || (mediaSize > 0L && position >= mediaSize)) return 0
        val offsetInChunk = (position - activeChunkStart).toInt()
        val inChunk = (activeChunkBytes.size - offsetInChunk).coerceAtLeast(0)
        val bounded = if (mediaSize > 0L) minOf(inChunk.toLong(), mediaSize - position).toInt() else inChunk
        return bounded
    }

    override fun close() {
        closed = true
        prefetchScope.cancel()
        val calls = synchronized(activeCalls) { activeCalls.toList() }
        calls.forEach(Call::cancel)
        synchronized(inFlightChunks) {
            inFlightChunks.values.forEach { it.cancel() }
            inFlightChunks.clear()
        }
        synchronized(this) {
            chunkCache.clear()
            prefetchJob?.cancel()
            activeChunkBytes = byteArrayOf()
            activeChunkStart = -1L
        }
    }

    private fun chunkStartForPosition(pos: Long): Long {
        val firstChunkSize = chunkSizeForPosition(0L).toLong()
        if (pos < firstChunkSize) return 0L
        val relPos = pos - firstChunkSize
        return firstChunkSize + (relPos / chunkSize) * chunkSize
    }

    private fun chunkSizeForPosition(pos: Long): Int {
        val initialSize = minOf(STARTUP_PROBE_CHUNK_SIZE, chunkSize)
        if (pos < initialSize) return initialSize
        return chunkSize
    }

    private suspend fun getOrDownloadChunk(
        start: Long,
        sizeToFetch: Int,
        acquirePermit: Boolean = true,
    ): ByteArray {
        val cached = synchronized(chunkCache) { chunkCache[start] }
        if (cached != null) return cached

        val deferred =
            synchronized(inFlightChunks) {
                inFlightChunks[start] ?: prefetchScope
                    .async(Dispatchers.IO) {
                        try {
                            val downloaded = downloadChunkSuspend(start, sizeToFetch, acquirePermit)
                            putChunk(start, downloaded)
                            downloaded
                        } finally {
                            synchronized(inFlightChunks) {
                                inFlightChunks.remove(start)
                            }
                        }
                    }.also { inFlightChunks[start] = it }
            }

        return deferred.await()
    }

    private fun fetchChunk(requestedPosition: Long): Pair<Long, ByteArray> {
        val start = chunkStartForPosition(requestedPosition)
        val effectiveSize = chunkSizeForPosition(requestedPosition)

        // On discontinuous seek, cancel old prefetch immediately
        if (activeChunkStart >= 0L && (start < activeChunkStart || start > activeChunkStart + chunkSize * 3)) {
            prefetchJob?.cancel()
        }

        val bytes = runBlocking { getOrDownloadChunk(start, effectiveSize, acquirePermit = false) }
        return start to bytes
    }

    private fun triggerPrefetchLoop(
        currentStart: Long,
        currentChunkLen: Long,
    ) {
        prefetchJob?.cancel()
        val prefetchStarts = mutableListOf<Long>()
        var nextStart = currentStart + currentChunkLen
        for (i in 0 until 3) {
            if (mediaSize > 0L && nextStart >= mediaSize) break
            val isCached = synchronized(chunkCache) { chunkCache.containsKey(nextStart) }
            if (!isCached) {
                prefetchStarts.add(nextStart)
            }
            nextStart += chunkSize.toLong()
        }
        if (prefetchStarts.isNotEmpty()) {
            prefetchJob =
                prefetchScope.launch {
                    for (start in prefetchStarts) {
                        if (closed) break
                        try {
                            getOrDownloadChunk(start, chunkSize)
                        } catch (_: CancellationException) {
                            break
                        } catch (_: Exception) {
                        }
                        if (prefetchStarts.size > 1) delay(50)
                    }
                }
        }
    }

    private fun putChunk(
        start: Long,
        bytes: ByteArray,
    ) {
        synchronized(chunkCache) {
            val pastKeys = chunkCache.keys.filter { it < activeChunkStart }
            if (pastKeys.isNotEmpty() && chunkCache.size >= 12) {
                val oldestPast = pastKeys.minOrNull()
                if (oldestPast != null) chunkCache.remove(oldestPast)
            } else if (chunkCache.size >= 30) {
                // If forward buffer is massive, evict the farthest chunk from the end, never upcoming chunks
                val farthestFuture = chunkCache.keys.filter { it > activeChunkStart }.maxOrNull()
                if (farthestFuture != null) chunkCache.remove(farthestFuture)
            }
            chunkCache[start] = bytes
        }
    }

    private suspend fun downloadChunkSuspend(
        start: Long,
        sizeToFetch: Int = chunkSize,
        acquirePermit: Boolean = true,
    ): ByteArray {
        val end =
            if (mediaSize > 0L) {
                minOf(start + sizeToFetch.toLong() - 1L, mediaSize - 1L)
            } else {
                start + sizeToFetch.toLong() - 1L
            }
        val expected = (end - start + 1L).toInt()
        val timeoutMs = if (activeChunkStart < 0L) startupRequestTimeoutMs else requestTimeoutMs
        val reqNum = ++chunkRequestCount
        val elapsedSec = (System.currentTimeMillis() - createdAtMs) / 1000.0
        var lastError: Throwable? = null

        Logger.d(
            "HttpRange",
            "Chunk #$reqNum START: range=$start-$end expected=$expected timeout=${timeoutMs}ms",
        )

        for (attempt in 0..1) {
            if (closed) break
            val fetchStart = System.currentTimeMillis()
            try {
                val bytes =
                    withContext(Dispatchers.IO) {
                        val request =
                            Request
                                .Builder()
                                .url(url)
                                .apply {
                                    requestHeaders.forEach { (name, value) -> header(name, value) }
                                }.header("Accept", "*/*")
                                .header("Accept-Encoding", "identity")
                                .header("Range", "bytes=$start-$end")
                                .build()
                        val call = httpClient.newCall(request)
                        call.timeout().timeout(timeoutMs, TimeUnit.MILLISECONDS)
                        val cancellationHandle =
                            coroutineContext.job.invokeOnCompletion { cause ->
                                if (cause is CancellationException) call.cancel()
                            }
                        synchronized(activeCalls) {
                            check(!closed) { "Direct media stream is closed" }
                            activeCalls += call
                        }
                        try {
                            fun performGet(): ByteArray =
                                call.execute().use { response ->
                                    onResponseStatus(response.code)
                                    if (response.code != 200 && response.code != 206) {
                                        throw HttpMediaStatusException(response.code)
                                    }
                                    val total =
                                        response
                                            .header("Content-Range")
                                            ?.substringAfterLast('/')
                                            ?.trim()
                                            ?.toLongOrNull()
                                    if (total != null && total > mediaSize) {
                                        mediaSize = total
                                    }
                                    response.body.bytes()
                                }

                            if (acquirePermit) {
                                chunkSemaphore.withPermit { performGet() }
                            } else {
                                performGet()
                            }
                        } finally {
                            cancellationHandle.dispose()
                            synchronized(activeCalls) {
                                activeCalls -= call
                            }
                        }
                    }

                val fetchDurationMs = System.currentTimeMillis() - fetchStart
                if (fetchDurationMs > 0 && bytes.isNotEmpty()) {
                    PlaybackBandwidthMeter.recordSample(bytes.size.toLong(), fetchDurationMs)
                }

                val isEof = (mediaSize > 0L && start + bytes.size >= mediaSize) || bytes.isEmpty()
                if (bytes.isEmpty() && mediaSize <= 0L) {
                    mediaSize = start
                } else if (!isEof && bytes.size != expected && mediaSize <= 0L) {
                    val error = IOException("Direct media range returned ${bytes.size}/$expected bytes")
                    failure = error
                    throw error
                }
                Logger.d(
                    "HttpRange",
                    "Chunk #$reqNum OK: range=$start-$end size=${bytes.size}" +
                        " elapsed=${"%.2f".format(elapsedSec)}s totalSize=$mediaSize",
                )
                failure = null
                return bytes
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Logger.w(
                    "HttpRange",
                    "Chunk #$reqNum ERROR (attempt $attempt):" +
                        " range=$start-$end ${e::class.simpleName}: ${e.message}",
                )
                if (closed) break
                val isFatalClientError =
                    e is HttpMediaStatusException &&
                        e.playbackHttpStatusCode in 400..499 &&
                        e.playbackHttpStatusCode != 403 &&
                        e.playbackHttpStatusCode != 408 &&
                        e.playbackHttpStatusCode != 429
                if (isFatalClientError) {
                    failure = e
                    throw e
                }
                val isExpirableStatus =
                    e is HttpMediaStatusException &&
                        e.playbackHttpStatusCode in setOf(401, 403, 404, 410, 416)
                if (isExpirableStatus && !streamExpired) {
                    streamExpired = true
                    onStreamExpired?.invoke(e.playbackHttpStatusCode)
                }
                if (attempt < 1 && !closed) {
                    try {
                        delay((attempt + 1) * 200L)
                    } catch (_: CancellationException) {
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
