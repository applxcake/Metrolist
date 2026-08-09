package com.metrolist.android.playback.sabr

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.metrolist.shared.api.innertube.sabr.ExperimentalSabrApi
import com.metrolist.shared.api.innertube.sabr.SabrBootstrap
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.io.InterruptedIOException

@OptIn(ExperimentalSabrApi::class)
class SabrDataSource(
    private val resourceProvider: (Uri) -> PlaybackResource?,
    private val streamProvider: (SabrBootstrap) -> Flow<ByteArray>,
) : BaseDataSource(true) {
    private var uri: Uri? = null
    private var opened = false
    private var scope: CoroutineScope? = null
    private var producer: Job? = null
    private var chunks: Channel<ByteArray>? = null
    private var currentChunk: ByteArray? = null
    private var currentOffset = 0
    private var skipRemaining = 0L
    private var bytesRemaining: Long? = null

    override fun open(dataSpec: DataSpec): Long {
        check(!opened) { "SABR data source is already open" }
        transferInitializing(dataSpec)
        val resource =
            resourceProvider(dataSpec.uri)
                ?: throw IOException("No playback resource is available for ${dataSpec.uri}")
        val bootstrap =
            resource.sabrBootstrap
                ?: throw IOException("Playback resource is not a SABR stream")
        val contentLength = bootstrap.contentLengthBytes?.takeIf { it >= 0 }
        if (contentLength != null && dataSpec.position > contentLength) {
            throw IOException("SABR byte position ${dataSpec.position} exceeds content length $contentLength")
        }

        val availableLength = contentLength?.minus(dataSpec.position)
        val requestedLength = dataSpec.length.takeUnless { it == C.LENGTH_UNSET.toLong() }
        val resolvedLength =
            when {
                requestedLength != null && availableLength != null -> minOf(requestedLength, availableLength)
                requestedLength != null -> requestedLength
                else -> availableLength
            }

        uri = dataSpec.uri
        skipRemaining = dataSpec.position
        bytesRemaining = resolvedLength
        val channel = Channel<ByteArray>(capacity = CHANNEL_CAPACITY)
        chunks = channel
        val producerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = producerScope
        if (resolvedLength != 0L) {
            producer =
                producerScope.launch {
                    try {
                        streamProvider(bootstrap).collect(channel::send)
                        channel.close()
                    } catch (error: Throwable) {
                        channel.close(error)
                    }
                }
        } else {
            channel.close()
        }
        opened = true
        transferStarted(dataSpec)
        return resolvedLength ?: C.LENGTH_UNSET.toLong()
    }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        while (currentChunk == null || currentOffset >= requireNotNull(currentChunk).size) {
            val result =
                try {
                    runBlocking { requireNotNull(chunks).receiveCatching() }
                } catch (error: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw InterruptedIOException("SABR read interrupted").apply { initCause(error) }
                }
            result.exceptionOrNull()?.let { throw IOException("SABR stream failed", it) }
            val chunk = result.getOrNull()
            if (chunk == null) {
                if (skipRemaining > 0) throw IOException("SABR stream ended before the requested byte position")
                return C.RESULT_END_OF_INPUT
            }
            if (skipRemaining >= chunk.size) {
                skipRemaining -= chunk.size
                continue
            }
            currentChunk = chunk
            currentOffset = skipRemaining.toInt()
            skipRemaining = 0
        }

        val chunk = requireNotNull(currentChunk)
        val count =
            minOf(
                length.toLong(),
                (chunk.size - currentOffset).toLong(),
                bytesRemaining ?: Long.MAX_VALUE,
            ).toInt()
        chunk.copyInto(
            destination = buffer,
            destinationOffset = offset,
            startIndex = currentOffset,
            endIndex = currentOffset + count,
        )
        currentOffset += count
        bytesRemaining = bytesRemaining?.minus(count)
        bytesTransferred(count)
        return count
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        producer?.cancel()
        scope?.cancel()
        chunks?.cancel()
        producer = null
        scope = null
        chunks = null
        currentChunk = null
        currentOffset = 0
        skipRemaining = 0
        bytesRemaining = null
        uri = null
        if (opened) {
            opened = false
            transferEnded()
        }
    }

    class Factory(
        private val resourceProvider: (Uri) -> PlaybackResource?,
        private val streamProvider: (SabrBootstrap) -> Flow<ByteArray>,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = SabrDataSource(resourceProvider, streamProvider)
    }

    private companion object {
        const val CHANNEL_CAPACITY = 1
    }
}
