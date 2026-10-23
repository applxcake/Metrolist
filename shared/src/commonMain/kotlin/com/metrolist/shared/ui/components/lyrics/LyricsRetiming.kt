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
import kotlin.math.roundToLong

internal const val SCROLL_LOOK_AHEAD_MIN_MS = 350L
internal const val SCROLL_LOOK_AHEAD_MAX_MS = 500L
internal const val SCROLL_ANIMATION_MAX_DURATION_MS = 450L
internal const val SCROLL_DELAY_INCREMENT_RATIO = 0.1f
internal const val HIGHLIGHT_LOOK_AHEAD_MS = 190L

internal const val SCROLL_LEAD_GAP_MIN_MS = 200L
internal const val SCROLL_LEAD_GAP_MAX_MS = 750L
internal const val SCROLL_LEAD_MIN_MS = 480L
internal const val SCROLL_LEAD_MAX_MS = 750L
internal const val SPRING_GAP_MIN_MS = 0L
internal const val SPRING_GAP_MAX_MS = 2500L
internal const val SPRING_ZETA_TIGHT_GAP = 0.85f
internal const val SPRING_ZETA_WIDE_GAP = 0.73f
internal const val SPRING_ZETA_DEFAULT = 0.78f
internal const val DEFAULT_SUGGESTED_LINE_OFFSET_MS = -500L
internal const val DEFAULT_APPLE_SCROLL_DURATION_MS = 750L
internal const val WORD_DEACTIVATION_EXTENSION_MS = 1300L
private const val POST_LINE_HOLD_MS = 1000L
private const val LAST_LINE_HOLD_MS = 800L
private const val BACKWARD_SEEK_THRESHOLD_MS = 80L
private const val FORWARD_SEEK_THRESHOLD_MS = 1000L

private const val RETIMING_OVERLAP_THRESHOLD_MS = 5L
private const val RETIMING_GAP_THRESHOLD_MS = 1L
private const val RETIMING_MAX_EXTENSION_MS = 1300L

internal fun calculateScrollDuration(scrollLookAheadMs: Long): Long = minOf(SCROLL_ANIMATION_MAX_DURATION_MS, scrollLookAheadMs)

internal fun calculateScrollDelayIncrement(scrollDurationMs: Long): Float = scrollDurationMs * SCROLL_DELAY_INCREMENT_RATIO

internal fun calculateAppleScrollDuration(appleScrollDurationMs: Long): Long =
    (appleScrollDurationMs * 0.65f).roundToLong().coerceIn(SCROLL_LOOK_AHEAD_MIN_MS, SCROLL_LOOK_AHEAD_MAX_MS)

internal fun resolveDynamicSpringZeta(scrollGapT: Float?): Float {
    val rawZeta =
        if (scrollGapT != null) {
            SPRING_ZETA_TIGHT_GAP + (SPRING_ZETA_WIDE_GAP - SPRING_ZETA_TIGHT_GAP) * scrollGapT.coerceIn(0f, 1f)
        } else {
            SPRING_ZETA_DEFAULT
        }
    return (kotlin.math.round(rawZeta.coerceIn(0.3f, 0.97f) * 50f) / 50f)
}

internal class LyricsTimelineItem(
    val listIndex: Int,
    val lineIndex: Int,
    val afterLineIndex: Int,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val gapEndMs: Long = endTimeMs,
    val isGap: Boolean,
    val hasBg: Boolean,
    private val mainWordRangesMs: LongArray,
) {
    fun hasActiveMainVocals(currentTimeMs: Long): Boolean {
        var i = 0
        while (i < mainWordRangesMs.size) {
            if (currentTimeMs >= mainWordRangesMs[i] && currentTimeMs < mainWordRangesMs[i + 1]) {
                return true
            }
            i += 2
        }
        return false
    }
}

internal data class LyricsSyncSnapshot(
    val playbackListIndex: Int,
    val primaryLineIndex: Int,
    val lastActiveGroupEndListIndex: Int,
    val activeLineIndices: List<Int>,
    val activeGapListIndices: Set<Int>,
    val scrollLookAheadMs: Long,
    val scrollDurationMs: Long,
    val scrollGapT: Float?,
    val isSeek: Boolean,
)

internal fun buildLyricsTimelineItems(
    processedItems: List<LyricsListItem>,
    lyrics: List<LyricsEntry>,
): List<LyricsTimelineItem> {
    if (processedItems.isEmpty() || lyrics.isEmpty()) return emptyList()
    val out = ArrayList<LyricsTimelineItem>(processedItems.size)

    for (listIdx in processedItems.indices) {
        when (val item = processedItems[listIdx]) {
            is LyricsListItem.Indicator -> {
                out.add(
                    LyricsTimelineItem(
                        listIndex = listIdx,
                        lineIndex = -1,
                        afterLineIndex = item.afterLineIndex,
                        startTimeMs = item.gapStartMs,
                        endTimeMs = item.gapEndMs + LYRICS_GAP_END_LEAD_MS,
                        gapEndMs = item.gapEndMs,
                        isGap = true,
                        hasBg = false,
                        mainWordRangesMs = LongArray(0),
                    ),
                )
            }

            is LyricsListItem.Line -> {
                val entry = item.entry
                val lineIdx = item.index
                val startMs = entry.time
                val words = entry.words
                val romanWords = entry.romanizedWords
                val wordsEndMs =
                    max(
                        words?.maxOfOrNull { (it.endTime * 1000.0).roundToLong() } ?: Long.MIN_VALUE,
                        romanWords?.maxOfOrNull { (it.endTime * 1000.0).roundToLong() } ?: Long.MIN_VALUE,
                    )
                val explicitEndMs =
                    when {
                        entry.endTime != null && wordsEndMs != Long.MIN_VALUE -> max(entry.endTime, wordsEndMs)
                        entry.endTime != null -> entry.endTime
                        wordsEndMs != Long.MIN_VALUE -> wordsEndMs
                        else -> null
                    }
                val rawEndMs =
                    explicitEndMs ?: run {
                        val nextLineStart = lyrics.getOrNull(lineIdx + 1)?.time
                        if (nextLineStart != null && nextLineStart > startMs) {
                            if (nextLineStart - startMs >= LYRICS_GAP_MIN_MS) startMs + 4000L else nextLineStart
                        } else {
                            startMs + 4000L
                        }
                    }
                val nextIndicator = processedItems.getOrNull(listIdx + 1) as? LyricsListItem.Indicator
                val endMs =
                    if (nextIndicator != null) {
                        min(rawEndMs, (nextIndicator.gapStartMs - LYRICS_GAP_START_LAG_MS).coerceAtLeast(startMs))
                    } else {
                        rawEndMs
                    }
                val hasBg =
                    words?.any { it.isBackground && it.text.replace("(", "").replace(")", "").isNotBlank() } == true ||
                        romanWords?.any { it.isBackground && it.text.replace("(", "").replace(")", "").isNotBlank() } == true

                val mainWordsSource = words?.takeIf { it.isNotEmpty() } ?: romanWords.orEmpty()
                val mainWordsCount = mainWordsSource.count { !it.isBackground }
                val ranges = LongArray(mainWordsCount * 2)
                var wIdx = 0
                for (w in mainWordsSource) {
                    if (!w.isBackground) {
                        ranges[wIdx++] = (w.startTime * 1000.0).roundToLong()
                        ranges[wIdx++] = (w.endTime * 1000.0).roundToLong()
                    }
                }

                out.add(
                    LyricsTimelineItem(
                        listIndex = listIdx,
                        lineIndex = lineIdx,
                        afterLineIndex = lineIdx,
                        startTimeMs = startMs,
                        endTimeMs = max(startMs, endMs),
                        isGap = false,
                        hasBg = hasBg,
                        mainWordRangesMs = ranges,
                    ),
                )
            }

            is LyricsListItem.Provider -> {}
        }
    }

    return out
}

internal class LyricsSyncEngine(
    private val items: List<LyricsTimelineItem>,
    private val firstLineListIndex: Int,
) {
    private var suggestedLineOffsetMs: Long = DEFAULT_SUGGESTED_LINE_OFFSET_MS
    private var appleScrollDurationMs: Long = DEFAULT_APPLE_SCROLL_DURATION_MS
    private var scrollGapT: Float? = null
    private var lastHighlightTime: Long = Long.MIN_VALUE
    private var lastShouldFollow: Boolean = true
    private var lastWordByWord: Boolean = false
    private var lastActiveItemIndex: Int = 0
    private var lastActiveGroupEndItemIndex: Int = 0
    private var currentPrimaryItemIndex: Int = -1

    private val currentActiveIndices = ArrayList<Int>(4)
    private val prevActiveIndices = ArrayList<Int>(4)
    private val activeItemIndicesSet = HashSet<Int>(8)
    private val rawActiveIndices = ArrayList<Int>(4)

    private var cachedSnapshot: LyricsSyncSnapshot? = null

    fun update(
        currentTimeMs: Long,
        shouldFollowPlayback: Boolean,
        isWordByWord: Boolean,
        forceScroll: Boolean = false,
    ): LyricsSyncSnapshot {
        if (items.isEmpty()) {
            return LyricsSyncSnapshot(
                playbackListIndex = -1,
                primaryLineIndex = -1,
                lastActiveGroupEndListIndex = 0,
                activeLineIndices = emptyList(),
                activeGapListIndices = emptySet(),
                scrollLookAheadMs = -DEFAULT_SUGGESTED_LINE_OFFSET_MS,
                scrollDurationMs = calculateScrollDuration(calculateAppleScrollDuration(DEFAULT_APPLE_SCROLL_DURATION_MS)),
                scrollGapT = null,
                isSeek = false,
            )
        }

        val existing = cachedSnapshot
        if (!forceScroll &&
            existing != null &&
            currentTimeMs == lastHighlightTime &&
            shouldFollowPlayback == lastShouldFollow &&
            isWordByWord == lastWordByWord
        ) {
            return existing
        }

        val isInitial = lastHighlightTime == Long.MIN_VALUE
        val timeDelta = if (isInitial) 0L else currentTimeMs - lastHighlightTime
        val isBackwardSeek = !isInitial && (-timeDelta) > BACKWARD_SEEK_THRESHOLD_MS
        val isForwardJump = !isInitial && timeDelta > FORWARD_SEEK_THRESHOLD_MS
        val isSeek = !isInitial && (isBackwardSeek || isForwardJump)
        val isReset = forceScroll || isInitial || isSeek

        lastHighlightTime = currentTimeMs
        lastShouldFollow = shouldFollowPlayback
        lastWordByWord = isWordByWord

        if (isReset) {
            suggestedLineOffsetMs = DEFAULT_SUGGESTED_LINE_OFFSET_MS
            appleScrollDurationMs = DEFAULT_APPLE_SCROLL_DURATION_MS
        }

        val scrollLookAheadMs = -suggestedLineOffsetMs
        val predictiveTime = currentTimeMs + scrollLookAheadMs
        val activationStartDelayMs = if (isWordByWord) 150L else 250L
        val overlapLookAheadMs = max(250L, scrollLookAheadMs - activationStartDelayMs)
        val overlapTime = currentTimeMs + overlapLookAheadMs

        val hint = if (isReset) 0 else lastActiveItemIndex
        val searchIdx = getItemIndexAtTime(currentTimeMs, predictiveTime, hint)

        rawActiveIndices.clear()
        val itemsLen = items.size
        var scanStart = max(0, (if (searchIdx != -1) searchIdx else lastActiveItemIndex) - 2)
        while (scanStart > 0 && items[scanStart - 1].endTimeMs > currentTimeMs) {
            scanStart--
        }

        var maxActiveEndMs = Long.MIN_VALUE
        for (i in scanStart until itemsLen) {
            val item = items[i]
            val startCheckTime =
                if (item.isGap) {
                    currentTimeMs
                } else {
                    val isOverlappingNext = rawActiveIndices.isNotEmpty() && item.startTimeMs < maxActiveEndMs
                    if (isOverlappingNext && !activeItemIndicesSet.contains(i)) {
                        overlapTime
                    } else {
                        predictiveTime
                    }
                }
            if (item.startTimeMs > startCheckTime && !item.isGap && item.startTimeMs > predictiveTime) break
            val nextItem = if (i + 1 < itemsLen) items[i + 1] else null
            val overlapsNextLine =
                nextItem != null &&
                    !nextItem.isGap &&
                    !item.isGap &&
                    nextItem.startTimeMs < item.endTimeMs
            val endCheckTime =
                when {
                    item.isGap -> predictiveTime
                    overlapsNextLine -> overlapTime
                    nextItem != null && !nextItem.isGap && predictiveTime >= nextItem.startTimeMs -> predictiveTime
                    else -> currentTimeMs
                }
            if (startCheckTime >= item.startTimeMs && endCheckTime < item.endTimeMs) {
                rawActiveIndices.add(i)
                if (item.endTimeMs > maxActiveEndMs) {
                    maxActiveEndMs = item.endTimeMs
                }
            }
        }

        // 1. Early-lead retention when dynamic lookahead shrinks
        if (!isReset && rawActiveIndices.isEmpty() && currentActiveIndices.isNotEmpty()) {
            for (k in currentActiveIndices.indices) {
                val prevIdx = currentActiveIndices[k]
                val prevItem = items.getOrNull(prevIdx)
                if (prevItem != null &&
                    predictiveTime < prevItem.endTimeMs &&
                    currentTimeMs + SCROLL_LEAD_MAX_MS >= prevItem.startTimeMs
                ) {
                    rawActiveIndices.add(prevIdx)
                }
            }
        }

        // 2. Monotonicity guard
        if (!isReset && rawActiveIndices.isNotEmpty() && currentActiveIndices.isNotEmpty()) {
            val minCurrentActive = currentActiveIndices[0]
            var writeIdx = 0
            for (i in rawActiveIndices.indices) {
                val idx = rawActiveIndices[i]
                if (!(idx > 0 && idx < minCurrentActive)) {
                    rawActiveIndices[writeIdx++] = idx
                }
            }
            while (rawActiveIndices.size > writeIdx) {
                rawActiveIndices.removeAt(rawActiveIndices.lastIndex)
            }
            if (rawActiveIndices.isEmpty()) {
                rawActiveIndices.addAll(currentActiveIndices)
            }
        }

        // 3. Background vocal overlap filtering
        if (rawActiveIndices.size >= 2) {
            var anyHasBg = false
            for (i in rawActiveIndices.indices) {
                if (items[rawActiveIndices[i]].hasBg) {
                    anyHasBg = true
                    break
                }
            }
            if (anyHasBg) {
                val lastIdx = rawActiveIndices[rawActiveIndices.size - 1]
                val prevIdx = rawActiveIndices[rawActiveIndices.size - 2]
                val isConsecutive = (lastIdx - prevIdx == 1)
                val prevItem = items[prevIdx]
                val lastItem = items[lastIdx]
                val prevHasNoActiveMainWords = !prevItem.hasActiveMainVocals(currentTimeMs)
                val prevHasBg = prevItem.hasBg
                val lastHasBg = lastItem.hasBg

                rawActiveIndices.clear()
                if (isConsecutive && (prevHasNoActiveMainWords || !prevHasBg || !lastHasBg)) {
                    rawActiveIndices.add(prevIdx)
                }
                rawActiveIndices.add(lastIdx)
            }
        }

        // 4. Post-line hold across short gaps (up to 1000ms after line end)
        if (rawActiveIndices.isEmpty()) {
            val firstLineStartTime = items[0].startTimeMs
            if (predictiveTime >= firstLineStartTime && !isReset && currentActiveIndices.isNotEmpty()) {
                val lastPrevIdx = currentActiveIndices[currentActiveIndices.size - 1]
                val lastPrevItem = items.getOrNull(lastPrevIdx)
                val nextAfterPrev = if (lastPrevIdx >= 0 && lastPrevIdx + 1 < itemsLen) items[lastPrevIdx + 1] else null
                val hasNextLyricLine = nextAfterPrev != null
                val exitedGapLine = lastPrevItem != null && lastPrevItem.isGap && predictiveTime >= lastPrevItem.endTimeMs
                var maxPrevEndMs = lastPrevItem?.endTimeMs ?: Long.MIN_VALUE
                for (k in currentActiveIndices.indices) {
                    val l = items.getOrNull(currentActiveIndices[k])
                    if (l != null && l.endTimeMs > maxPrevEndMs) maxPrevEndMs = l.endTimeMs
                }
                val exitedLastLyricLine =
                    lastPrevItem != null &&
                        !hasNextLyricLine &&
                        (predictiveTime - maxPrevEndMs) >= LAST_LINE_HOLD_MS + (-suggestedLineOffsetMs)
                val inactiveAfter = (predictiveTime - maxPrevEndMs) >= POST_LINE_HOLD_MS + (-suggestedLineOffsetMs)

                if (!exitedGapLine && !exitedLastLyricLine && !inactiveAfter) {
                    for (k in currentActiveIndices.indices) {
                        val idx = currentActiveIndices[k]
                        val l = items.getOrNull(idx)
                        if (l != null && !l.isGap) {
                            rawActiveIndices.add(idx)
                        }
                    }
                }
            }
        }

        // 5. Dynamic lookahead, scroll duration, and spring gapT calculation
        if (rawActiveIndices.isNotEmpty()) {
            val lastActiveIdx = rawActiveIndices[rawActiveIndices.size - 1]
            val lastActiveItem = items[lastActiveIdx]
            if (isWordByWord && !lastActiveItem.isGap) {
                val nextItem = if (lastActiveIdx + 1 < itemsLen) items[lastActiveIdx + 1] else null
                var rawEnd = lastActiveItem.endTimeMs
                for (k in rawActiveIndices.indices) {
                    val endMs = items[rawActiveIndices[k]].endTimeMs
                    if (endMs > rawEnd) rawEnd = endMs
                }
                val gap =
                    if (nextItem != null && !nextItem.isGap) {
                        nextItem.startTimeMs - rawEnd
                    } else {
                        -1L
                    }
                val clampedGap = gap.coerceIn(SCROLL_LEAD_GAP_MIN_MS, SCROLL_LEAD_GAP_MAX_MS)
                val t =
                    (clampedGap - SCROLL_LEAD_GAP_MIN_MS).toFloat() /
                        (SCROLL_LEAD_GAP_MAX_MS - SCROLL_LEAD_GAP_MIN_MS).toFloat()
                val iRound = (SCROLL_LEAD_MIN_MS + t * (SCROLL_LEAD_MAX_MS - SCROLL_LEAD_MIN_MS)).roundToLong()
                suggestedLineOffsetMs = -iRound
                appleScrollDurationMs = iRound
                val noLineFollows = nextItem == null || nextItem.isGap
                val gapRange = (SPRING_GAP_MAX_MS - SPRING_GAP_MIN_MS).toFloat()
                scrollGapT =
                    if (noLineFollows) {
                        1f
                    } else {
                        ((gap - SPRING_GAP_MIN_MS).toFloat() / gapRange).coerceIn(0f, 1f)
                    }
            } else {
                suggestedLineOffsetMs = DEFAULT_SUGGESTED_LINE_OFFSET_MS
                appleScrollDurationMs = DEFAULT_APPLE_SCROLL_DURATION_MS
                scrollGapT = null
            }
        }

        val appleDurationMs = calculateAppleScrollDuration(appleScrollDurationMs)
        val effectiveScrollDurationMs = calculateScrollDuration(appleDurationMs)

        // 6. Subset suppression (keep overlapping active pairs active until pair ends or new line enters)
        var isNonEmptySubsetOfCurrent = false
        if (!isReset && rawActiveIndices.isNotEmpty() && rawActiveIndices.size <= currentActiveIndices.size) {
            isNonEmptySubsetOfCurrent = true
            for (i in rawActiveIndices.indices) {
                if (!currentActiveIndices.contains(rawActiveIndices[i])) {
                    isNonEmptySubsetOfCurrent = false
                    break
                }
            }
            if (isNonEmptySubsetOfCurrent) {
                val maxRawIdx = rawActiveIndices[rawActiveIndices.size - 1]
                for (i in currentActiveIndices.indices) {
                    val curIdx = currentActiveIndices[i]
                    if (!rawActiveIndices.contains(curIdx) && maxRawIdx >= curIdx + 2) {
                        isNonEmptySubsetOfCurrent = false
                        break
                    }
                }
            }
        }

        if (!isNonEmptySubsetOfCurrent) {
            prevActiveIndices.clear()
            prevActiveIndices.addAll(currentActiveIndices)
            currentActiveIndices.clear()
            currentActiveIndices.addAll(rawActiveIndices)
        }

        activeItemIndicesSet.clear()
        for (i in currentActiveIndices.indices) {
            activeItemIndicesSet.add(currentActiveIndices[i])
        }

        // 7. Primary item (lineToScroll) selection
        val primaryItemIndex: Int
        if (currentActiveIndices.isNotEmpty()) {
            var isContiguous = true
            for (i in 1 until currentActiveIndices.size) {
                if (currentActiveIndices[i] - currentActiveIndices[i - 1] != 1) {
                    isContiguous = false
                    break
                }
            }
            var hasIntersection = false
            for (i in currentActiveIndices.indices) {
                if (prevActiveIndices.contains(currentActiveIndices[i])) {
                    hasIntersection = true
                    break
                }
            }
            val rFirst = currentActiveIndices[0]
            val rLast = currentActiveIndices[currentActiveIndices.size - 1]
            val sLast = if (prevActiveIndices.isNotEmpty()) prevActiveIndices[prevActiveIndices.size - 1] else -1

            primaryItemIndex =
                if (hasIntersection && rLast > sLast && !isContiguous) {
                    rLast
                } else if (currentActiveIndices.size > 3) {
                    max(rFirst, rLast - 2)
                } else {
                    rFirst
                }

            lastActiveItemIndex = primaryItemIndex
            lastActiveGroupEndItemIndex = rLast
        } else {
            if (predictiveTime < items[0].startTimeMs) {
                lastActiveItemIndex = 0
                lastActiveGroupEndItemIndex = 0
                primaryItemIndex = 0
            } else if (isReset && searchIdx in 0 until itemsLen) {
                lastActiveItemIndex = searchIdx
                lastActiveGroupEndItemIndex = searchIdx
                primaryItemIndex = searchIdx
            } else {
                primaryItemIndex =
                    if (currentPrimaryItemIndex in 0 until itemsLen) {
                        currentPrimaryItemIndex
                    } else {
                        lastActiveItemIndex.coerceIn(0, itemsLen - 1)
                    }
            }
        }

        currentPrimaryItemIndex = primaryItemIndex

        val primaryItem = items[primaryItemIndex]
        val playbackListIndex =
            if (shouldFollowPlayback) {
                primaryItem.listIndex
            } else {
                firstLineListIndex
            }
        val primaryLineIndex =
            if (!primaryItem.isGap) {
                primaryItem.lineIndex
            } else {
                primaryItem.afterLineIndex.coerceAtLeast(0)
            }
        val groupEndItem = items[lastActiveGroupEndItemIndex.coerceIn(0, itemsLen - 1)]

        val activeLines = ArrayList<Int>(currentActiveIndices.size)
        var activeGaps: MutableSet<Int>? = null
        val gapHighlightTime = currentTimeMs + HIGHLIGHT_LOOK_AHEAD_MS
        for (i in currentActiveIndices.indices) {
            val item = items[currentActiveIndices[i]]
            if (item.isGap) {
                if (gapHighlightTime in item.startTimeMs..item.gapEndMs) {
                    if (activeGaps == null) activeGaps = HashSet(2)
                    activeGaps.add(item.listIndex)
                }
            } else if (item.lineIndex >= 0) {
                activeLines.add(item.lineIndex)
            }
        }

        val snapshot =
            LyricsSyncSnapshot(
                playbackListIndex = playbackListIndex,
                primaryLineIndex = primaryLineIndex,
                lastActiveGroupEndListIndex = groupEndItem.listIndex,
                activeLineIndices = activeLines,
                activeGapListIndices = activeGaps ?: emptySet(),
                scrollLookAheadMs = -suggestedLineOffsetMs,
                scrollDurationMs = effectiveScrollDurationMs,
                scrollGapT = scrollGapT,
                isSeek = isSeek,
            )
        cachedSnapshot = snapshot
        return snapshot
    }

    private fun getItemIndexAtTime(
        currentTimeMs: Long,
        predictiveTimeMs: Long,
        startHintIndex: Int = 0,
    ): Int {
        val len = items.size
        if (len == 0) return -1

        fun timeFor(item: LyricsTimelineItem): Long = if (item.isGap) currentTimeMs else predictiveTimeMs

        if (startHintIndex in 0 until len) {
            val hintItem = items[startHintIndex]
            val tHint = timeFor(hintItem)
            if (tHint >= hintItem.startTimeMs && tHint < hintItem.endTimeMs) {
                return startHintIndex
            }
            if (startHintIndex + 1 < len) {
                val nextItem = items[startHintIndex + 1]
                val tNext = timeFor(nextItem)
                if (tNext >= nextItem.startTimeMs && tNext < nextItem.endTimeMs) {
                    return startHintIndex + 1
                }
            }
            if (startHintIndex - 1 >= 0) {
                val prevItem = items[startHintIndex - 1]
                val tPrev = timeFor(prevItem)
                if (tPrev >= prevItem.startTimeMs && tPrev < prevItem.endTimeMs) {
                    return startHintIndex - 1
                }
            }
        }

        var low = 0
        var high = len - 1
        var result = -1

        while (low <= high) {
            val mid = (low + high) ushr 1
            val item = items[mid]
            val t = timeFor(item)
            if (t >= item.startTimeMs && t < item.endTimeMs) {
                return mid
            } else if (t < item.startTimeMs) {
                high = mid - 1
            } else {
                low = mid + 1
                result = mid
            }
        }

        return result
    }
}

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
