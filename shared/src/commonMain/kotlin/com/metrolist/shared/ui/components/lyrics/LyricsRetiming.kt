/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Some UI stuff inside of this file are using YouLyPlus code under MIT code
 */

package com.metrolist.shared.ui.components.lyrics

import com.metrolist.shared.model.LyricsEntry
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
internal const val SCROLL_LEAD_MIN_MS = 200L
internal const val SCROLL_LEAD_MAX_MS = 600L
internal const val SPRING_GAP_MIN_MS = 0L
internal const val SPRING_GAP_MAX_MS = 2500L
internal const val SPRING_ZETA_TIGHT_GAP = 0.85f
internal const val SPRING_ZETA_WIDE_GAP = 0.73f
internal const val SPRING_ZETA_DEFAULT = 0.78f
internal const val DEFAULT_SUGGESTED_LINE_OFFSET_MS = -200L
internal const val DEFAULT_APPLE_SCROLL_DURATION_MS = 600L
private const val POST_LINE_HOLD_MS = 1000L
private const val LAST_LINE_HOLD_MS = 800L
private const val BACKWARD_SEEK_THRESHOLD_MS = 80L
private const val FORWARD_SEEK_THRESHOLD_MS = 1000L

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
    val isGap: Boolean,
    val hasBg: Boolean,
    val sourceEndTimeMs: Long = endTimeMs,
    private val mainEndTimeMs: Long = endTimeMs,
    private val backgroundRangesMs: List<LongRange> = emptyList(),
) {
    fun isActiveAt(timeMs: Long): Boolean = (timeMs >= startTimeMs && timeMs < mainEndTimeMs) || backgroundRangesMs.any { timeMs in it }
}

internal data class LyricsSyncSnapshot(
    val playbackListIndex: Int,
    val primaryLineIndex: Int,
    val lastActiveGroupEndListIndex: Int,
    val activeLineIndices: List<Int>,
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
    val nextVocalStarts = LongArray(lyrics.size) { Long.MAX_VALUE }
    val nextStartByAgent = mutableMapOf<String?, Long>()
    for (index in lyrics.indices.reversed()) {
        val entry = lyrics[index]
        if (!entry.isBackground) {
            nextVocalStarts[index] = nextStartByAgent.put(entry.agent, entry.time) ?: Long.MAX_VALUE
        }
    }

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
                        isGap = true,
                        hasBg = false,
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
                    !entry.backgroundText.isNullOrBlank() ||
                        words?.any {
                            it.isBackground &&
                                it.text
                                    .replace("(", "")
                                    .replace(")", "")
                                    .isNotBlank()
                        } == true ||
                        romanWords?.any {
                            it.isBackground &&
                                it.text
                                    .replace("(", "")
                                    .replace(")", "")
                                    .isNotBlank()
                        } == true

                val backgroundRanges =
                    if (entry.isBackground) {
                        emptyList()
                    } else {
                        (words.orEmpty() + romanWords.orEmpty())
                            .filter { it.isBackground && it.endTime > it.startTime }
                            .map { (it.startTime * 1000.0).roundToLong() until (it.endTime * 1000.0).roundToLong() }
                            .ifEmpty { if (hasBg) listOf(startMs until endMs) else emptyList() }
                    }
                // Distinct singers and background vocals can overlap, but a singer's next line replaces its previous one.
                val mainEndMs = min(endMs, nextVocalStarts[lineIdx])
                val activeEndMs = max(mainEndMs, backgroundRanges.maxOfOrNull { it.last + 1L } ?: Long.MIN_VALUE)

                out.add(
                    LyricsTimelineItem(
                        listIndex = listIdx,
                        lineIndex = lineIdx,
                        afterLineIndex = lineIdx,
                        startTimeMs = startMs,
                        endTimeMs = max(startMs, activeEndMs),
                        sourceEndTimeMs = max(startMs, endMs),
                        mainEndTimeMs = max(startMs, mainEndMs),
                        backgroundRangesMs = backgroundRanges,
                        isGap = false,
                        hasBg = hasBg,
                    ),
                )
            }

            is LyricsListItem.Provider -> {}
        }
    }

    return out
}

internal fun buildLineLyricsDeadlines(
    items: List<LyricsTimelineItem>,
    lyrics: List<LyricsEntry>,
): List<Long> =
    buildSet {
        val lookAhead = -DEFAULT_SUGGESTED_LINE_OFFSET_MS
        for (item in items) {
            add(item.startTimeMs)
            add(item.startTimeMs - if (item.isGap) 0L else lookAhead)
            add(item.endTimeMs - lookAhead)
            if (item.isGap) {
                add(item.startTimeMs - HIGHLIGHT_LOOK_AHEAD_MS)
                add(item.endTimeMs - LYRICS_GAP_END_LEAD_MS)
                add(item.endTimeMs - LYRICS_GAP_END_LEAD_MS - HIGHLIGHT_LOOK_AHEAD_MS + 1L)
                add(item.endTimeMs - lookAhead + 251L)
            } else {
                add(item.endTimeMs)
                // The final overlapping group's latest end can belong to an earlier line.
                add(item.endTimeMs + LAST_LINE_HOLD_MS)
                add(item.endTimeMs + POST_LINE_HOLD_MS)
            }
        }
        // Inline background vocals keep their own boundaries when word animations are disabled.
        if (items.any { it.hasBg }) {
            for (line in lyrics) {
                for (word in line.words.orEmpty() + line.romanizedWords.orEmpty()) {
                    add((word.startTime * 1000.0).roundToLong())
                    add((word.endTime * 1000.0).roundToLong())
                }
            }
        }
    }.sorted()

internal class LyricsSyncEngine(
    private val items: List<LyricsTimelineItem>,
    private val firstLineListIndex: Int,
) {
    private var suggestedLineOffsetMs: Long = DEFAULT_SUGGESTED_LINE_OFFSET_MS
    private var appleScrollDurationMs: Long = DEFAULT_APPLE_SCROLL_DURATION_MS
    private var scrollGapT: Float? = null
    private var lastHighlightTime: Long = Long.MIN_VALUE
    private var lastSeekGeneration: Int? = null
    private var lastShouldFollow: Boolean = true
    private var lastWordByWord: Boolean = false
    private var lastActiveItemIndex: Int = 0
    private var lastActiveGroupEndItemIndex: Int = 0
    private var currentPrimaryItemIndex: Int = -1

    private val currentActiveIndices = ArrayList<Int>(4)
    private val rawActiveIndices = ArrayList<Int>(4)

    private val latestEndThroughItem =
        LongArray(items.size).also { ends ->
            for (index in items.indices) {
                ends[index] = maxOf(items[index].endTimeMs, ends.getOrElse(index - 1) { Long.MIN_VALUE })
            }
        }

    private var cachedSnapshot: LyricsSyncSnapshot? = null

    fun peekInitialTarget(
        currentTimeMs: Long,
        shouldFollowPlayback: Boolean,
        isWordByWord: Boolean,
    ): LyricsSyncSnapshot =
        LyricsSyncEngine(items, firstLineListIndex).update(
            currentTimeMs = currentTimeMs,
            shouldFollowPlayback = shouldFollowPlayback,
            isWordByWord = isWordByWord,
            forceScroll = true,
        )

    fun update(
        currentTimeMs: Long,
        shouldFollowPlayback: Boolean,
        isWordByWord: Boolean,
        forceScroll: Boolean = false,
        seekGeneration: Int? = null,
    ): LyricsSyncSnapshot {
        if (items.isEmpty()) {
            return LyricsSyncSnapshot(
                playbackListIndex = -1,
                primaryLineIndex = -1,
                lastActiveGroupEndListIndex = 0,
                activeLineIndices = emptyList(),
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
            seekGeneration == lastSeekGeneration &&
            shouldFollowPlayback == lastShouldFollow &&
            isWordByWord == lastWordByWord
        ) {
            return existing
        }

        val isInitial = lastHighlightTime == Long.MIN_VALUE
        val timeDelta = if (isInitial) 0L else currentTimeMs - lastHighlightTime
        val isBackwardSeek = !isInitial && (-timeDelta) > BACKWARD_SEEK_THRESHOLD_MS
        val isForwardJump = !isInitial && timeDelta > FORWARD_SEEK_THRESHOLD_MS
        // Sparse deadline evaluations can be seconds apart without a playback discontinuity.
        val isSeek =
            !isInitial &&
                if (seekGeneration != null) {
                    lastSeekGeneration != seekGeneration
                } else {
                    isBackwardSeek || isForwardJump
                }
        lastSeekGeneration = seekGeneration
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
        val searchIdx = getItemIndexAtTime(currentTimeMs, predictiveTime)

        if (isReset) {
            lastActiveItemIndex = if (searchIdx != -1) searchIdx else 0
            lastActiveGroupEndItemIndex = lastActiveItemIndex
            currentPrimaryItemIndex = lastActiveItemIndex
        }

        rawActiveIndices.clear()
        val itemsLen = items.size
        var scanStart = max(0, (if (searchIdx != -1) searchIdx else lastActiveItemIndex) - 2)
        while (scanStart > 0 && latestEndThroughItem[scanStart - 1] > currentTimeMs) {
            scanStart--
        }
        var maxActiveEndMs = Long.MIN_VALUE
        for (i in scanStart until itemsLen) {
            val item = items[i]
            if (item.startTimeMs > predictiveTime && !item.isGap) break

            val nextItem = if (i + 1 < itemsLen) items[i + 1] else null
            val overlapsNext =
                nextItem != null &&
                    !nextItem.isGap &&
                    !item.isGap &&
                    nextItem.startTimeMs < item.endTimeMs

            val isOverlappingPrev = rawActiveIndices.isNotEmpty() && item.startTimeMs < maxActiveEndMs

            val startCheckTime =
                if (item.isGap || isOverlappingPrev) {
                    currentTimeMs
                } else {
                    predictiveTime
                }

            val endCheckTime =
                when {
                    item.isGap || overlapsNext -> currentTimeMs
                    nextItem != null && !nextItem.isGap && predictiveTime >= nextItem.startTimeMs -> predictiveTime
                    else -> currentTimeMs
                }

            if (startCheckTime >= item.startTimeMs && endCheckTime < item.endTimeMs) {
                rawActiveIndices.add(i)
                if (!item.isGap && item.endTimeMs > maxActiveEndMs) {
                    maxActiveEndMs = item.endTimeMs
                }
            }
        }

        // Retain only the newest row's animation tail, never expired members of an overlap.
        if (rawActiveIndices.isEmpty()) {
            val candidateIndex = if (!isReset) currentActiveIndices.lastOrNull() ?: searchIdx else searchIdx
            val nextApproaching = searchIdx in 0 until itemsLen && searchIdx > candidateIndex
            if (!nextApproaching) {
                val candidate = items.getOrNull(candidateIndex)
                val holdWindowMs = if (candidateIndex == items.lastIndex) LAST_LINE_HOLD_MS else POST_LINE_HOLD_MS
                if (candidate != null && !candidate.isGap &&
                    currentTimeMs >= candidate.startTimeMs &&
                    currentTimeMs - candidate.endTimeMs in 0L until holdWindowMs
                ) {
                    rawActiveIndices.add(candidateIndex)
                }
            }
        }

        // Adapt scroll duration to the gap after the active vocals.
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

        currentActiveIndices.clear()
        currentActiveIndices.addAll(rawActiveIndices)

        val primaryItemIndex: Int
        if (currentActiveIndices.isNotEmpty()) {
            primaryItemIndex = currentActiveIndices.last()
            lastActiveItemIndex = primaryItemIndex
            lastActiveGroupEndItemIndex = primaryItemIndex
        } else {
            if (predictiveTime < items[0].startTimeMs) {
                lastActiveItemIndex = 0
                lastActiveGroupEndItemIndex = 0
                primaryItemIndex = 0
            } else if (searchIdx in 0 until itemsLen) {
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
        for (i in currentActiveIndices.indices) {
            val item = items[currentActiveIndices[i]]
            if (!item.isGap && item.lineIndex >= 0) {
                activeLines.add(item.lineIndex)
            }
        }

        val snapshot =
            LyricsSyncSnapshot(
                playbackListIndex = playbackListIndex,
                primaryLineIndex = primaryLineIndex,
                lastActiveGroupEndListIndex = groupEndItem.listIndex,
                activeLineIndices = activeLines,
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
    ): Int {
        val len = items.size
        if (len == 0) return -1

        fun timeFor(item: LyricsTimelineItem): Long = if (item.isGap) currentTimeMs else predictiveTimeMs

        var low = 0
        var high = len - 1
        var result = -1

        while (low <= high) {
            val mid = (low + high) ushr 1
            val item = items[mid]
            val t = timeFor(item)
            if (t < item.startTimeMs) {
                high = mid - 1
            } else {
                low = mid + 1
                result = mid
            }
        }

        return result
    }
}
