package com.metrolist.shared.listentogether.network

interface ListenTogetherMessageCodec {
    var compressionEnabled: Boolean

    fun encode(
        msgType: String,
        payload: Any?,
    ): ByteArray

    fun decode(data: ByteArray): Pair<String, ByteArray>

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
