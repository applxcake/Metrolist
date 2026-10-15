package com.metrolist.android.utils

import java.io.ByteArrayOutputStream
import java.io.InputStream

internal fun InputStream.readBoundedText(maxBytes: Int): String? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = read(buffer, 0, minOf(buffer.size, maxBytes - output.size() + 1))
        if (count < 0) return output.toString(Charsets.UTF_8.name())
        if (output.size() + count > maxBytes) return null
        output.write(buffer, 0, count)
    }
}
