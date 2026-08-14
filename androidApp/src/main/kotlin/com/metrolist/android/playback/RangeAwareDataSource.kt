package com.metrolist.android.playback

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import com.metrolist.shared.youtube.playback.PlaybackResource
import java.io.EOFException
import java.io.IOException

internal class RangeAwareDataSource(
    private val fallbackDataSource: DataSource,
    private val chunkDataSourceFactory: DataSource.Factory,
    private val resourceProvider: (Uri) -> PlaybackResource?,
) : DataSource {
    private val transferListeners = mutableListOf<TransferListener>()
    private var chunkDataSource: DataSource? = null
    private var originalDataSpec: DataSpec? = null
    private var resource: PlaybackResource? = null
    private var position = 0L
    private var bytesRemaining = 0L
    private var chunkBytesRemaining = 0L
    private var resolvedUri: Uri? = null
    private var lastResponseHeaders = emptyMap<String, List<String>>()
    private var usingChunks = false

    override fun addTransferListener(transferListener: TransferListener) {
        transferListeners += transferListener
        fallbackDataSource.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        check(originalDataSpec == null) { "Data source is already open" }
        val resolvedResource = resourceProvider(dataSpec.uri)
        if (resolvedResource?.useRangeChunks != true) return fallbackDataSource.open(dataSpec)

        val contentLength =
            resolvedResource.contentLengthBytes?.takeIf { it > 0L }
                ?: throw IOException("Chunked media resource is missing its content length")
        if (dataSpec.position > contentLength) {
            throw IOException("Chunked media position is outside the resource")
        }
        val available = contentLength - dataSpec.position
        val requested = dataSpec.length.takeIf { it != C.LENGTH_UNSET.toLong() } ?: available

        originalDataSpec = dataSpec
        resource = resolvedResource
        position = dataSpec.position
        bytesRemaining = minOf(requested, available)
        resolvedUri = Uri.parse(resolvedResource.url)
        usingChunks = true
        return bytesRemaining
    }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        if (!usingChunks) return fallbackDataSource.read(buffer, offset, length)
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
        if (chunkDataSource == null) openNextChunk()

        val bytesRead =
            checkNotNull(chunkDataSource).read(
                buffer,
                offset,
                minOf(length.toLong(), chunkBytesRemaining).toInt(),
            )
        if (bytesRead == C.RESULT_END_OF_INPUT) {
            throw EOFException("Chunked media response ended before the requested range")
        }
        position += bytesRead
        bytesRemaining -= bytesRead
        chunkBytesRemaining -= bytesRead
        if (chunkBytesRemaining == 0L) closeChunk()
        return bytesRead
    }

    override fun getUri(): Uri? = if (usingChunks) resolvedUri else fallbackDataSource.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        if (usingChunks) chunkDataSource?.responseHeaders ?: lastResponseHeaders else fallbackDataSource.responseHeaders

    override fun close() {
        try {
            if (usingChunks) closeChunk() else fallbackDataSource.close()
        } finally {
            originalDataSpec = null
            resource = null
            position = 0L
            bytesRemaining = 0L
            chunkBytesRemaining = 0L
            resolvedUri = null
            lastResponseHeaders = emptyMap()
            usingChunks = false
        }
    }

    private fun openNextChunk() {
        val dataSpec = checkNotNull(originalDataSpec)
        val playbackResource = checkNotNull(resource)
        val chunkLength = minOf(playbackResource.rangeChunkSizeBytes, bytesRemaining).coerceAtLeast(1L)
        val headers =
            buildMap {
                putAll(dataSpec.httpRequestHeaders)
                putAll(playbackResource.headers)
                keys.removeAll { it.equals("Range", ignoreCase = true) }
            }
        val nextDataSource = chunkDataSourceFactory.createDataSource()
        transferListeners.forEach(nextDataSource::addTransferListener)
        val chunkDataSpec =
            dataSpec
                .buildUpon()
                .setUri(playbackResource.url)
                .setPosition(position)
                .setLength(chunkLength)
                .setHttpRequestHeaders(headers)
                .build()
        try {
            nextDataSource.open(chunkDataSpec)
        } catch (error: Exception) {
            nextDataSource.close()
            throw error
        }
        chunkDataSource = nextDataSource
        chunkBytesRemaining = chunkLength
        lastResponseHeaders = nextDataSource.responseHeaders
    }

    private fun closeChunk() {
        chunkDataSource?.let { dataSource ->
            lastResponseHeaders = dataSource.responseHeaders
            dataSource.close()
        }
        chunkDataSource = null
        chunkBytesRemaining = 0L
    }
}
