/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics

import com.metrolist.shared.model.LyricsEntry

sealed interface LyricsListItem {
    data class Line(
        val index: Int,
        val entry: LyricsEntry,
    ) : LyricsListItem

    data class Indicator(
        val gapStartMs: Long,
        val gapEndMs: Long,
        val afterLineIndex: Int,
    ) : LyricsListItem

    data class Provider(
        val name: String? = null,
        val songwriters: List<String> = emptyList(),
    ) : LyricsListItem
}

data class LyricsGapIndex(
    val listIndex: Int,
    val gapStartMs: Long,
    val gapEndMs: Long,
    val afterLineIndex: Int,
)

internal const val LYRICS_GAP_MIN_MS = 7000L
internal const val LYRICS_GAP_START_LAG_MS = 310L
internal const val LYRICS_GAP_END_LEAD_MS = 800L

class LyricsItemIndex(
    val firstLineListIndex: Int,
    val lineListIndices: IntArray,
    val gaps: List<LyricsGapIndex>,
)

fun buildLyricsItemIndex(
    processedItems: List<LyricsListItem>,
    lineCount: Int,
): LyricsItemIndex {
    var firstLineListIndex = -1
    val lineListIndices = IntArray(lineCount) { -1 }
    val gaps = mutableListOf<LyricsGapIndex>()

    processedItems.forEachIndexed { listIndex, item ->
        when (item) {
            is LyricsListItem.Line -> {
                if (firstLineListIndex == -1) firstLineListIndex = listIndex
                if (item.index in lineListIndices.indices) {
                    lineListIndices[item.index] = listIndex
                }
            }

            is LyricsListItem.Indicator -> {
                gaps.add(LyricsGapIndex(listIndex, item.gapStartMs, item.gapEndMs, item.afterLineIndex))
            }

            is LyricsListItem.Provider -> {}
        }
    }

    return LyricsItemIndex(
        firstLineListIndex = firstLineListIndex.coerceAtLeast(0),
        lineListIndices = lineListIndices,
        gaps = gaps,
    )
}

internal fun calculateLyricsPlaybackListIndex(
    itemIndex: LyricsItemIndex,
    predictiveLineIndex: Int,
    currentPosition: Long,
    shouldFollowPlayback: Boolean,
    scrollLookAheadMs: Long = SCROLL_LOOK_AHEAD_MAX_MS,
): Int {
    val firstLineIndex = itemIndex.firstLineListIndex
    if (!shouldFollowPlayback) return firstLineIndex

    var low = 0
    var high = itemIndex.gaps.lastIndex
    var gapCandidateIndex = -1
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (itemIndex.gaps[mid].gapStartMs <= currentPosition) {
            gapCandidateIndex = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }

    val gap = itemIndex.gaps.getOrNull(gapCandidateIndex)
    if (gap != null && currentPosition + scrollLookAheadMs < gap.gapEndMs + LYRICS_GAP_END_LEAD_MS) {
        return gap.listIndex
    }

    return if (predictiveLineIndex in itemIndex.lineListIndices.indices) {
        itemIndex.lineListIndices[predictiveLineIndex].coerceAtLeast(firstLineIndex)
    } else {
        firstLineIndex
    }
}
