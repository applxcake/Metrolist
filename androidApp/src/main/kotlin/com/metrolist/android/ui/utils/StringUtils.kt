/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.utils

import java.text.DecimalFormat
import kotlin.math.absoluteValue
import kotlin.math.ln
import kotlin.math.pow

fun formatFileSize(sizeBytes: Long): String {
    if (sizeBytes == 0L) return "0 B"
    val prefix = if (sizeBytes < 0) "-" else ""
    val bytes = sizeBytes.absoluteValue

    val units = arrayOf("B", "KB", "MB", "GB", "TB", "PB")
    val exp = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceIn(0, units.size - 1)
    val value = bytes / 1024.0.pow(exp.toDouble())

    val df = DecimalFormat("#.##")
    return "$prefix${df.format(value)} ${units[exp]}"
}

fun numberFormatter(n: Int) =
    DecimalFormat("#,###")
        .format(n)
        .replace(",", ".")
