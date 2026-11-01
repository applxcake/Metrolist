package com.metrolist.shared.listentogether.network

/** A decoded envelope; [requestId] is the request this message answers, or 0. */
class ListenTogetherEnvelope(
    val type: String,
    val payload: ByteArray,
    val requestId: Long = 0L,
)

interface ListenTogetherMessageCodec {
    var compressionEnabled: Boolean

    /** [requestId] correlates replies and errors with this request (feature request_id). */
    fun encode(
        msgType: String,
        payload: Any?,
        requestId: Long = 0L,
    ): ByteArray

    fun decodeEnvelope(data: ByteArray): ListenTogetherEnvelope

    fun decode(data: ByteArray): Pair<String, ByteArray> = decodeEnvelope(data).let { it.type to it.payload }

    fun decodePayload(
        msgType: String,
        payloadBytes: ByteArray,
    ): Any?
}

internal expect fun createListenTogetherMessageCodec(): ListenTogetherMessageCodec

internal expect fun compressListenTogetherPayload(data: ByteArray): ByteArray

internal expect fun decompressListenTogetherPayload(
    data: ByteArray,
    limit: Int,
): ByteArray
