package com.metrolist.shared.storage

fun storageUsageFraction(
    usedBytes: Long,
    totalBytes: Long,
): Float = if (totalBytes <= 0) 0f else (usedBytes.coerceAtLeast(0).toDouble() / totalBytes).coerceIn(0.0, 1.0).toFloat()
