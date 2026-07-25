package com.metrolist.shared.ui.components.lyrics.words

internal fun playbackTimestampProgress(
    currentPosition: Long,
    startTimeMs: Long,
    endTimeMs: Long,
): Float {
    if (endTimeMs <= startTimeMs) return if (currentPosition >= startTimeMs) 1f else 0f
    val duration = endTimeMs - startTimeMs
    return (currentPosition - startTimeMs).coerceIn(0L, duration).toFloat() / duration.toFloat()
}
