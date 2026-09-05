package com.metrolist.shared.utils

actual fun md5Hex(input: String): String {
    val bytes = input.encodeToByteArray()
    val state = intArrayOf(0x67452301, 0xEFCDAB89, 0x98BADCFE, 0x10325476)
    val x = IntArray(16)

    fun round(block: IntArray) {
        var (a, b, c, d) = state
        for (i in 0..63) {
            val f: Int
            val g: Int
            when {
                i < 16 -> {
                    f = (b and c) or (b.inv() and d)
                    g = i
                }
                i < 32 -> {
                    f = (d and b) or (d.inv() and c)
                    g = (5 * i + 1) % 16
                }
                i < 48 -> {
                    f = b xor c xor d
                    g = (3 * i + 5) % 16
                }
                else -> {
                    f = c xor (b or d.inv())
                    g = (7 * i) % 16
                }
            }
            val temp = d
            d = c
            c = b
            b += (a + f + K[i] + x[g]) rotateLeft S[i]
            a = temp
        }
        state[0] += a; state[1] += b; state[2] += c; state[3] += d
    }

    val messageLength = bytes.size.toLong()
    val bitLength = messageLength * 8

    var offset = 0
    while (offset < bytes.size) {
        val remaining = bytes.size - offset
        val chunkSize = minOf(remaining, 64)
        for (i in 0 until chunkSize) {
            x[i / 4] = x[i / 4] or ((bytes[offset + i].toInt() and 0xFF) shl ((i % 4) * 8))
        }
        if (chunkSize == 64) {
            round(x)
            x.fill(0)
        }
        offset += chunkSize
    }

    val padded = ByteArray(56)
    bytes.copyInto(padded, 0, bytes.size - (bytes.size % 64), bytes.size)
    padded[bytes.size % 64] = 0x80.toByte()
    val msgLenBytes = bitLength.toByteArrayLittleEndian()
    msgLenBytes.copyInto(padded, 56)

    for (i in padded.indices step 4) {
        x[i / 4] = (padded[i].toInt() and 0xFF) or
            ((padded[i + 1].toInt() and 0xFF) shl 8) or
            ((padded[i + 2].toInt() and 0xFF) shl 16) or
            ((padded[i + 3].toInt() and 0xFF) shl 24)
    }
    round(x)

    return state.joinToString("") { word ->
        word.toByteArrayLittleEndian().joinToString("") { "%02x".format(it) }
    }
}

private fun Int.toByteArrayLittleEndian(): ByteArray =
    byteArrayOf(
        (this and 0xFF).toByte(),
        ((this shr 8) and 0xFF).toByte(),
        ((this shr 16) and 0xFF).toByte(),
        ((this shr 24) and 0xFF).toByte(),
    )

private fun Long.toByteArrayLittleEndian(): ByteArray =
    ByteArray(8) { i -> ((this shr (i * 8)) and 0xFF).toByte() }

private infix fun Int.rotateLeft(bits: Int): Int = (this shl bits) or (this ushr (32 - bits))

private val K =
    intArrayOf(
        0xD76AA478, 0xE8C7B756, 0x242070DB, 0xC1BDCEEE,
        0xF57C0FAF, 0x4787C62A, 0xA8304613, 0xFD469501,
        0x698098D8, 0x8B44F7AF, 0xFFFF5BB1, 0x895CD7BE,
        0x6B901122, 0xFD987193, 0xA679438E, 0x49B40821,
        0xF61E2562, 0xC040B340, 0x265E5A51, 0xE9B6C7AA,
        0xD62F105D, 0x02441453, 0xD8A1E681, 0xE7D3FBC8,
        0x21E1CDE6, 0xC33707D7, 0xF4D50D87, 0x455A14ED,
        0xA9E3E905, 0xFCEFA3F8, 0x676F02D9, 0x8D2A4C8A,
        0xFFFA3942, 0x8771F681, 0x6D9D6122, 0xFDE5380C,
        0xA4BEEA44, 0x4BDECFA9, 0xF6BB4B60, 0xBEBFBC70,
        0x289B7EC6, 0xEAA127FA, 0xD4EF3085, 0x04881D05,
        0xD9D4D039, 0xE6DB99E5, 0x1FA27CF8, 0xC4AC5665,
        0xF4292244, 0x432AFF97, 0xAB9423A7, 0xFC93A039,
        0x655B59C3, 0x8F0CCC92, 0xFFEFF47D, 0x85845DD1,
        0x6FA87E4F, 0xFE2CE6E0, 0xA3014314, 0x4E0811A1,
        0xF7537E82, 0xBD3AF235, 0x2AD7D2BB, 0xEB86D391,
    )

private val S =
    intArrayOf(
        7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22,
        5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20,
        4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23,
        6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21,
    )
