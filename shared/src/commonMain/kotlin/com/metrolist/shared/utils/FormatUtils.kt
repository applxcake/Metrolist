package com.metrolist.shared.utils

import kotlin.math.absoluteValue
import kotlin.math.roundToLong

fun formatFileSize(bytes: Long): String =
    when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${(bytes.toDouble() / 1024.0).format(1)} KB"
        bytes < 1024 * 1024 * 1024 -> "${(bytes.toDouble() / (1024.0 * 1024.0)).format(1)} MB"
        else -> "${(bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)).format(1)} GB"
    }

private fun Double.format(digits: Int): String {
    if (!isFinite()) return toString()
    if (digits <= 0) return roundToLong().toString()

    val factor = (1..digits).fold(1L) { acc, _ -> acc * 10L }
    val scaled = (this * factor).roundToLong()
    val whole = scaled / factor
    val fraction =
        (scaled % factor)
            .absoluteValue
            .toString()
            .padStart(digits, '0')
            .trimEnd('0')
    return if (fraction.isEmpty()) whole.toString() else "$whole.$fraction"
}
