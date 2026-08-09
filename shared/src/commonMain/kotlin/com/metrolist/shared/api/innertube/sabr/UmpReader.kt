package com.metrolist.shared.api.innertube.sabr

data class UmpPart(
    val type: Int,
    val data: ByteArray,
) {
    override fun equals(other: Any?): Boolean = other is UmpPart && type == other.type && data.contentEquals(other.data)

    override fun hashCode(): Int = 31 * type + data.contentHashCode()
}

/** Incremental reader for YouTube's UMP framing. */
class UmpReader(
    private val maxPartSize: Int = DEFAULT_MAX_PART_SIZE,
) {
    private var pending = ByteArray(0)

    fun feed(chunk: ByteArray): List<UmpPart> {
        if (pending.size.toLong() + chunk.size > MAX_PENDING_BYTES) {
            throw SabrProtocolException("Incomplete UMP part exceeded the pending byte limit")
        }
        if (chunk.isNotEmpty()) pending += chunk
        if (pending.isEmpty()) return emptyList()

        val parts = mutableListOf<UmpPart>()
        var offset = 0
        while (offset < pending.size) {
            val type = readUmpVarint(pending, offset) ?: break
            val size = readUmpVarint(pending, type.nextOffset) ?: break
            if (size.value > maxPartSize) {
                throw SabrProtocolException("UMP part is too large: ${size.value} bytes")
            }
            val end = size.nextOffset.toLong() + size.value
            if (end > pending.size) break
            parts += UmpPart(type.value, pending.copyOfRange(size.nextOffset, end.toInt()))
            offset = end.toInt()
        }

        if (offset > 0) pending = pending.copyOfRange(offset, pending.size)
        return parts
    }

    fun finish() {
        if (pending.isNotEmpty()) throw SabrProtocolException("Truncated UMP response (${pending.size} bytes remain)")
    }

    private fun readUmpVarint(
        data: ByteArray,
        offset: Int,
    ): UmpVarint? {
        if (offset >= data.size) return null
        val first = data[offset].toInt() and 0xff
        val byteLength =
            when {
                first < 0x80 -> 1
                first < 0xc0 -> 2
                first < 0xe0 -> 3
                first < 0xf0 -> 4
                else -> 5
            }
        if (data.size - offset < byteLength) return null

        fun byte(index: Int): Int = data[offset + index].toInt() and 0xff

        val value =
            when (byteLength) {
                1 -> first
                2 -> (first and 0x3f) + 64 * byte(1)
                3 -> (first and 0x1f) + 32 * (byte(1) + 256 * byte(2))
                4 -> (first and 0x0f) + 16 * (byte(1) + 256 * (byte(2) + 256 * byte(3)))
                else -> byte(1) + 256 * (byte(2) + 256 * (byte(3) + 256 * byte(4)))
            }
        if (value < 0) throw SabrProtocolException("UMP varint exceeds Int.MAX_VALUE")
        return UmpVarint(value, offset + byteLength)
    }

    private data class UmpVarint(
        val value: Int,
        val nextOffset: Int,
    )

    companion object {
        const val DEFAULT_MAX_PART_SIZE: Int = 8 * 1024 * 1024
        private const val MAX_PENDING_BYTES: Long = 16L * 1024 * 1024
    }
}

internal object UmpPartType {
    const val MEDIA_HEADER = 20
    const val MEDIA = 21
    const val MEDIA_END = 22
    const val NEXT_REQUEST_POLICY = 35
    const val FORMAT_INITIALIZATION_METADATA = 42
    const val SABR_REDIRECT = 43
    const val SABR_ERROR = 44
    const val RELOAD_PLAYER_RESPONSE = 46
    const val SABR_CONTEXT_UPDATE = 57
    const val STREAM_PROTECTION_STATUS = 58
    const val SABR_CONTEXT_SENDING_POLICY = 59
    const val END_OF_TRACK = 62
}
