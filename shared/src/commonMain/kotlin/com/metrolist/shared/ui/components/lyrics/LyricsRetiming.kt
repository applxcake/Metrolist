/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Some UI stuff inside of this file are using YouLyPlus code under MIT code
 */

package com.metrolist.shared.ui.components.lyrics

import com.metrolist.shared.model.LyricsEntry
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal const val SCROLL_LOOK_AHEAD_MIN_MS = 350L
internal const val SCROLL_LOOK_AHEAD_MAX_MS = 500L
internal const val SCROLL_ANIMATION_MAX_DURATION_MS = 450L
internal const val SCROLL_DELAY_INCREMENT_RATIO = 0.1f
internal const val HIGHLIGHT_LOOK_AHEAD_MS = 190L

private const val RETIMING_OVERLAP_THRESHOLD_MS = 5L
private const val RETIMING_GAP_THRESHOLD_MS = 1L
private const val RETIMING_MAX_EXTENSION_MS = 1300L

internal fun calculateScrollDuration(scrollLookAheadMs: Long): Long =
    minOf(SCROLL_ANIMATION_MAX_DURATION_MS, scrollLookAheadMs)

internal fun calculateScrollDelayIncrement(scrollDurationMs: Long): Float =
    scrollDurationMs * SCROLL_DELAY_INCREMENT_RATIO

internal data class RetimedEntry(
    val entry: LyricsEntry,
    val actualEndTimeMs: Long,
    val adjustedEndTimeMs: Long,
)

internal fun buildAdjustedEndMaxByIndex(retimedLyrics: List<RetimedEntry>): LongArray {
    var maxEnd = Long.MIN_VALUE
    return LongArray(retimedLyrics.size) { index ->
        maxEnd = max(maxEnd, retimedLyrics[index].adjustedEndTimeMs)
        maxEnd
    }
}

private fun findLastStartedLineIndex(
    retimedLyrics: List<RetimedEntry>,
    positionMs: Long,
): Int {
    var low = 0
    var high = retimedLyrics.lastIndex
    var result = -1

    while (low <= high) {
        val mid = (low + high) ushr 1
        if (retimedLyrics[mid].entry.time <= positionMs) {
            result = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }

    return result
}

internal fun findActiveRetimedLineIndices(
    retimedLyrics: List<RetimedEntry>,
    adjustedEndMaxByIndex: LongArray,
    positionMs: Long,
    endToleranceMs: Long = 0L,
): List<Int> {
    val lastStartedIndex = findLastStartedLineIndex(retimedLyrics, positionMs)
    if (lastStartedIndex < 0) return emptyList()

    val activeIndices = mutableListOf<Int>()
    var index = lastStartedIndex
    while (index >= 0 && adjustedEndMaxByIndex[index] + endToleranceMs >= positionMs) {
        val retimed = retimedLyrics[index]
        if (positionMs <= retimed.adjustedEndTimeMs + endToleranceMs) {
            activeIndices.add(index)
        }
        index--
    }

    activeIndices.reverse()
    return activeIndices
}

internal class ActiveLineScanner(
    private val retimedLyrics: List<RetimedEntry>,
    private val adjustedEndMaxByIndex: LongArray,
    private val endToleranceMs: Long = 0L,
) {
    private var hint = 0
    private var previous: List<Int> = emptyList()

    fun scan(positionMs: Long): List<Int> {
        val lastStarted = lastStartedIndex(positionMs)
        val before = previous
        var count = 0
        var unchanged = true
        var index = lastStarted
        while (index >= 0 && adjustedEndMaxByIndex[index] + endToleranceMs >= positionMs) {
            if (positionMs <= retimedLyrics[index].adjustedEndTimeMs + endToleranceMs) {
                if (unchanged && (count >= before.size || before[before.size - 1 - count] != index)) unchanged = false
                count++
            }
            index--
        }
        if (unchanged && count == before.size) return before
        if (count == 0) return emptyList<Int>().also { previous = it }

        val result = ArrayList<Int>(count)
        index = lastStarted
        while (index >= 0 && adjustedEndMaxByIndex[index] + endToleranceMs >= positionMs) {
            if (positionMs <= retimedLyrics[index].adjustedEndTimeMs + endToleranceMs) result.add(index)
            index--
        }
        result.reverse()
        previous = result
        return result
    }

    private fun lastStartedIndex(positionMs: Long): Int {
        val last = retimedLyrics.lastIndex
        if (last < 0) return -1
        val h = hint
        if (h in 0..last) {
            if (retimedLyrics[h].entry.time <= positionMs) {
                if (h == last || retimedLyrics[h + 1].entry.time > positionMs) return h
                if (h + 1 == last || retimedLyrics[h + 2].entry.time > positionMs) {
                    hint = h + 1
                    return h + 1
                }
            } else if (h > 0 && retimedLyrics[h - 1].entry.time <= positionMs) {
                hint = h - 1
                return h - 1
            }
        }
        val found = findLastStartedLineIndex(retimedLyrics, positionMs)
        if (found >= 0) hint = found
        return found
    }
}

internal fun calculatePrimaryRetimedLineIndex(
    retimedLyrics: List<RetimedEntry>,
    activeIndices: List<Int>,
    positionMs: Long,
    lastActiveIndex: Int,
): Int {
    if (retimedLyrics.isEmpty()) return -1

    var primaryIndex = activeIndices.lastOrNull() ?: -1
    if (primaryIndex != -1 && positionMs > retimedLyrics[primaryIndex].adjustedEndTimeMs + 10L) {
        primaryIndex = -1
    }

    if (primaryIndex != -1 && activeIndices.isNotEmpty()) {
        val groupEnd = activeIndices.size - 1
        var groupStart = groupEnd
        while (groupStart > 0 && activeIndices[groupStart] - activeIndices[groupStart - 1] == 1) {
            groupStart--
        }

        val candidateIndex = max(activeIndices[groupStart], activeIndices[groupEnd] - 2)
        val lastPrimaryStillActive = activeIndices.contains(lastActiveIndex)
        primaryIndex =
            if (candidateIndex < lastActiveIndex && lastPrimaryStillActive) {
                lastActiveIndex
            } else {
                candidateIndex
            }
    } else {
        val firstStart = retimedLyrics.first().entry.time
        primaryIndex =
            if (positionMs < firstStart) {
                0
            } else {
                findLastStartedLineIndex(retimedLyrics, positionMs).coerceIn(0, retimedLyrics.lastIndex)
            }
    }

    val currentPrimaryRetimed = retimedLyrics.getOrNull(lastActiveIndex)
    val candidateRetimed = retimedLyrics.getOrNull(primaryIndex)
    return if (primaryIndex > lastActiveIndex &&
        candidateRetimed != null &&
        currentPrimaryRetimed != null &&
        candidateRetimed.adjustedEndTimeMs == currentPrimaryRetimed.adjustedEndTimeMs &&
        activeIndices.size <= 3
    ) {
        lastActiveIndex
    } else {
        primaryIndex
    }
}

internal fun retimeLyrics(
    lyrics: List<LyricsEntry>,
    gapAfterIndex: Set<Int> = emptySet(),
): List<RetimedEntry> {
    if (lyrics.isEmpty()) return emptyList()

    data class Work(
        val entry: LyricsEntry,
        val startMs: Long,
        val originalEndMs: Long,
        var newEndMs: Long,
    )

    val lines =
        lyrics.map { e ->
            val endMs =
                when {
                    e.endTime != null -> e.endTime
                    !e.words.isNullOrEmpty() -> (e.words.last().endTime * 1000).toLong()
                    else -> e.time
                }
            Work(entry = e, startMs = e.time, originalEndMs = endMs, newEndMs = endMs)
        }

    val len = lines.size
    var i = 0
    while (i < len) {
        var clusterEnd = i
        var maxEndInRange = lines[i].originalEndMs

        while (clusterEnd < len - 1) {
            val next = lines[clusterEnd + 1]
            val overlap = maxEndInRange - next.startMs
            if (overlap > RETIMING_OVERLAP_THRESHOLD_MS) {
                clusterEnd++
                maxEndInRange = max(maxEndInRange, next.originalEndMs)
            } else {
                break
            }
        }

        val clusterBaseEnd = lines.subList(i, clusterEnd + 1).maxOf { it.originalEndMs }
        var clusterFinalEnd = clusterBaseEnd

        val lineAfter = lines.getOrNull(clusterEnd + 1)
        if (lineAfter != null) {
            val gap = lineAfter.startMs - clusterBaseEnd
            val hasManualGap = gapAfterIndex.contains(clusterEnd)
            if (gap > RETIMING_GAP_THRESHOLD_MS && !hasManualGap) {
                clusterFinalEnd += min(RETIMING_MAX_EXTENSION_MS, gap)
            }
        }

        for (j in i..clusterEnd) {
            var cutoff: Long? = null
            for (k in (j + 1)..clusterEnd) {
                val jClearsK = lines[j].originalEndMs - lines[k].startMs <= RETIMING_OVERLAP_THRESHOLD_MS
                val chainBrokenAtK = lines[k - 1].originalEndMs - lines[k].startMs <= RETIMING_OVERLAP_THRESHOLD_MS
                if (jClearsK || chainBrokenAtK) {
                    cutoff = lines[k].startMs
                    break
                }
            }
            lines[j].newEndMs = cutoff ?: clusterFinalEnd
        }

        i = clusterEnd + 1
    }

    return lines.map { w ->
        RetimedEntry(
            entry = w.entry,
            actualEndTimeMs = w.originalEndMs,
            adjustedEndTimeMs =
                if (abs(w.newEndMs - w.originalEndMs) > RETIMING_GAP_THRESHOLD_MS) {
                    w.newEndMs
                } else {
                    w.originalEndMs
                },
        )
    }
}
