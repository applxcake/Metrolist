package com.metrolist.android.utils

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import kotlin.math.roundToInt

internal const val MAX_PLAYLIST_COVER_BYTES = 16 * 1024 * 1024
private const val MAX_PLAYLIST_COVER_PIXELS = 16_777_216L
private const val PLAYLIST_COVER_SIZE = 1024

internal fun readPlaylistCover(input: InputStream): ByteArray {
    val bytes = requireNotNull(input.readBoundedBytes(MAX_PLAYLIST_COVER_BYTES))
    val bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
            val width = info.size.width
            val height = info.size.height
            require(width > 0 && height > 0 && width.toLong() * height <= MAX_PLAYLIST_COVER_PIXELS)
            val scale = minOf(1.0, PLAYLIST_COVER_SIZE.toDouble() / maxOf(width, height))
            decoder.setTargetSize((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    return try {
        ByteArrayOutputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output))
            output.toByteArray()
        }
    } finally {
        bitmap.recycle()
    }
}
