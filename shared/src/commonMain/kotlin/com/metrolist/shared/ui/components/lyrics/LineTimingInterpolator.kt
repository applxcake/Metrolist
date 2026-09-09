package com.metrolist.shared.ui.components.lyrics

import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.WordTimestamp
import com.metrolist.shared.ui.components.lyrics.words.codePointAt

internal fun interpolateLineTiming(entries: List<LyricsEntry>): List<LyricsEntry> {
    if (entries.none { it.time > 0L }) return entries
    return entries.mapIndexed { index, entry ->
        if (!entry.words.isNullOrEmpty() || entry.text.isBlank()) return@mapIndexed entry
        val tokens = timingTokens(entry.text)
        if (tokens.isEmpty()) return@mapIndexed entry
        val nextStart = entries.drop(index + 1).firstOrNull { it.time > entry.time }?.time
        val end = entry.endTime?.takeIf { it > entry.time } ?: nextStart ?: (entry.time + 5_000L)
        if (end <= entry.time) return@mapIndexed entry
        val weights = tokens.map { token -> token.text.codePointCount().coerceAtLeast(1) }
        val totalWeight = weights.sum()
        var elapsedWeight = 0
        val words =
            tokens.mapIndexed { tokenIndex, token ->
                val start = entry.time + (end - entry.time) * elapsedWeight / totalWeight
                elapsedWeight += weights[tokenIndex]
                val tokenEnd = entry.time + (end - entry.time) * elapsedWeight / totalWeight
                WordTimestamp(
                    text = token.text,
                    startTime = start / 1000.0,
                    endTime = tokenEnd / 1000.0,
                    hasTrailingSpace = token.hasTrailingSpace,
                )
            }
        entry.copy(words = words)
    }
}

private data class TimingToken(
    val text: String,
    val hasTrailingSpace: Boolean,
)

private fun timingTokens(text: String): List<TimingToken> {
    val result = mutableListOf<TimingToken>()
    val current = StringBuilder()

    fun flush(hasTrailingSpace: Boolean = false) {
        if (current.isEmpty()) return
        result += TimingToken(current.toString(), hasTrailingSpace)
        current.clear()
    }

    var index = 0
    while (index < text.length) {
        val codePoint = text.codePointAt(index)
        val length = if (codePoint > 0xFFFF) 2 else 1
        val value = text.substring(index, index + length)
        when {
            value.all { it.isWhitespace() } -> {
                if (current.isNotEmpty()) {
                    flush(hasTrailingSpace = true)
                } else if (result.isNotEmpty() && !result.last().hasTrailingSpace) {
                    result[result.lastIndex] = result.last().copy(hasTrailingSpace = true)
                }
            }

            codePoint.isCjk() -> {
                flush()
                result += TimingToken(value, false)
            }

            else -> {
                current.append(value)
            }
        }
        index += length
    }
    flush()
    return result
}

private fun String.codePointCount(): Int {
    var count = 0
    var index = 0
    while (index < length) {
        val codePoint = codePointAt(index)
        index += if (codePoint > 0xFFFF) 2 else 1
        count++
    }
    return count
}

private fun Int.isCjk(): Boolean =
    this in 0x4E00..0x9FFF ||
        this in 0x3400..0x4DBF ||
        this in 0x20000..0x2A6DF ||
        this in 0x3040..0x30FF ||
        this in 0xAC00..0xD7AF
