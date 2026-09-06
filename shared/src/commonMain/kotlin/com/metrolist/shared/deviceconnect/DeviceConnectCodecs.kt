/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Pure-Kotlin Base64 (no platform dependencies) used by DeviceConnect to encode
 * binary crypto material (public keys, ciphertext) inside JSON text frames.
 */

package com.metrolist.shared.deviceconnect

private val BASE64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

fun ByteArray.toBase64(): String {
    val sb = StringBuilder()
    var i = 0
    while (i < size) {
        val b0 = this[i].toInt() and 0xFF
        val b1 = if (i + 1 < size) this[i + 1].toInt() and 0xFF else 0
        val b2 = if (i + 2 < size) this[i + 2].toInt() and 0xFF else 0
        val triple = (b0 shl 16) or (b1 shl 8) or b2
        sb.append(BASE64_ALPHABET[(triple ushr 18) and 0x3F])
        sb.append(BASE64_ALPHABET[(triple ushr 12) and 0x3F])
        sb.append(if (i + 1 < size) BASE64_ALPHABET[(triple ushr 6) and 0x3F] else '=')
        sb.append(if (i + 2 < size) BASE64_ALPHABET[triple and 0x3F] else '=')
        i += 3
    }
    return sb.toString()
}

fun String.fromBase64(): ByteArray {
    require(length % 4 == 0) { "invalid base64 length" }
    require(all { it in BASE64_ALPHABET || it == '=' }) { "invalid base64 character" }
    val padding = takeLastWhile { it == '=' }.length
    require(padding <= 2 && dropLast(padding).none { it == '=' }) { "invalid base64 padding" }
    val encoded = dropLast(padding)
    val out = ByteArray((length / 4) * 3 - padding)
    var bitBuffer = 0
    var bitCount = 0
    var outIndex = 0
    for (c in encoded) {
        val value = BASE64_ALPHABET.indexOf(c)
        bitBuffer = (bitBuffer shl 6) or value
        bitCount += 6
        if (bitCount >= 8) {
            bitCount -= 8
            out[outIndex++] = (bitBuffer ushr bitCount).toByte()
        }
    }
    require(outIndex == out.size) { "invalid base64 encoding" }
    require(out.toBase64() == this) { "non-canonical base64 encoding" }
    return out
}
