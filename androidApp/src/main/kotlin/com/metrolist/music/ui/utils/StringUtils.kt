/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.utils

import java.text.DecimalFormat
import kotlin.math.absoluteValue

fun formatFileSize(sizeBytes: Long): String {
    if (sizeBytes == 0L) return "0 B"
    val prefix = if (sizeBytes < 0) "-" else ""
    val bytes = sizeBytes.absoluteValue
    
    val units = arrayOf("B", "KB", "MB", "GB", "TB", "PB")
    val exp = (Math.log(bytes.toDouble()) / Math.log(1024.0)).toInt().coerceIn(0, units.size - 1)
    val value = bytes / Math.pow(1024.0, exp.toDouble())
    
    val df = DecimalFormat("#.##")
    return "$prefix${df.format(value)} ${units[exp]}"
}

fun numberFormatter(n: Int) =
    DecimalFormat("#,###")
        .format(n)
        .replace(",", ".")
