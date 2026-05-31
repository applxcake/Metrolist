package com.metrolist.shared.utils

fun formatFileSize(bytes: Long): String =
    when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${(bytes.toDouble() / 1024.0).format(1)} KB"
        bytes < 1024 * 1024 * 1024 -> "${(bytes.toDouble() / (1024.0 * 1024.0)).format(1)} MB"
        else -> "${(bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)).format(1)} GB"
    }

private fun Double.format(digits: Int): String {
    val s = this.toString()
    val dotIndex = s.indexOf('.')
    if (dotIndex == -1) return s
    val end = (dotIndex + digits + 1).coerceAtMost(s.length)
    return s.substring(0, end).removeSuffix(".")
}
