package com.metrolist.shared.ui.components.lyrics

import com.metrolist.shared.ui.icons.MetrolistIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.AgentInfo
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.utils.fadingEdge
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal const val STAGGER_BASE_DURATION_MS = 400
internal const val STAGGER_DELAY_INCREMENT_MS = 40L
internal const val LOOK_AHEAD_WINDOW = 25
internal const val ANCHOR_RATIO = 0.35f
internal const val SCROLL_LOOK_AHEAD_MIN_MS = 350L
internal const val SCROLL_LOOK_AHEAD_MAX_MS = 500L
internal const val HIGHLIGHT_LOOK_AHEAD_MS = 190L

// Custom layout constants (port from ExperimentalLyrics)
private const val LYRICS_ANCHOR_RATIO = 0.5f
private val LYRICS_ITEM_FALLBACK_HEIGHT_DP = 68.dp
private val LYRICS_ITEM_GAP_DP = 16.dp
private val LYRICS_FADE_TOP_DP = 130.dp
private val LYRICS_FADE_BOTTOM_DP = 160.dp
private const val LYRICS_LINE_TRANSITION_MS = 280
private val LYRICS_LINE_EASING = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val LYRICS_RENDER_WINDOW_BEFORE = 12
private const val LYRICS_RENDER_WINDOW_AFTER = 18
private const val LYRICS_MANUAL_RENDER_WINDOW_BEFORE = 14
private const val LYRICS_MANUAL_RENDER_WINDOW_AFTER = 22

private const val RETIMING_OVERLAP_THRESHOLD_MS = 5L
private const val RETIMING_GAP_THRESHOLD_MS = 1L
private const val RETIMING_MAX_EXTENSION_MS = 1300L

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
        primaryIndex = if (candidateIndex < lastActiveIndex && lastPrimaryStillActive) {
            lastActiveIndex
        } else {
            candidateIndex
        }
    } else {
        val firstStart = retimedLyrics.first().entry.time
        primaryIndex = if (positionMs < firstStart) {
            0
        } else {
            lastActiveIndex.coerceIn(0, retimedLyrics.lastIndex)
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

internal fun calculateRenderedLyricsItemIndices(
    itemCount: Int,
    anchorIndex: Int,
    windowBefore: Int,
    windowAfter: Int,
): IntRange {
    if (itemCount <= 0) return 0 until 0
    val safeAnchorIndex = anchorIndex.coerceIn(0, itemCount - 1)
    val start = (safeAnchorIndex - windowBefore).coerceAtLeast(0)
    val end = (safeAnchorIndex + windowAfter).coerceAtMost(itemCount - 1)
    return start..end
}

internal fun calculateLyricsViewportAnchorIndex(
    itemCount: Int,
    itemTopOffsets: Map<Int, Float>,
    itemHeights: Map<Int, Int>,
    viewportCenterY: Float,
    fallbackHeightPx: Float,
): Int {
    if (itemCount <= 0) return 0

    var closestIndex = 0
    var closestDistance = Float.MAX_VALUE

    for (index in 0 until itemCount) {
        val top = itemTopOffsets[index] ?: (index * fallbackHeightPx)
        val height = itemHeights[index]?.toFloat() ?: fallbackHeightPx
        val center = top + height / 2f
        val distance = abs(center - viewportCenterY)
        if (distance < closestDistance) {
            closestIndex = index
            closestDistance = distance
        } else if (center > viewportCenterY) {
            break
        }
    }

    return closestIndex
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

    val lines = lyrics.map { e ->
        val endMs = when {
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
            } else break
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
            adjustedEndTimeMs = if (abs(w.newEndMs - w.originalEndMs) > RETIMING_GAP_THRESHOLD_MS)
                w.newEndMs else w.originalEndMs,
        )
    }
}

internal sealed interface LyricsListItem {
    data class Line(
        val index: Int,
        val entry: LyricsEntry,
    ) : LyricsListItem

    data class Indicator(
        val gapStartMs: Long,
        val gapEndMs: Long,
        val afterLineIndex: Int,
    ) : LyricsListItem

    data class Provider(val name: String) : LyricsListItem
}

internal data class LyricsGapIndex(
    val listIndex: Int,
    val gapStartMs: Long,
    val gapEndMs: Long,
    val afterLineIndex: Int,
)

internal class LyricsItemIndex(
    val firstLineListIndex: Int,
    val lineListIndices: IntArray,
    val gaps: List<LyricsGapIndex>,
)

internal fun buildLyricsItemIndex(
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
                gaps.add(
                    LyricsGapIndex(
                        listIndex = listIndex,
                        gapStartMs = item.gapStartMs,
                        gapEndMs = item.gapEndMs,
                        afterLineIndex = item.afterLineIndex,
                    ),
                )
            }

            is LyricsListItem.Provider -> Unit
        }
    }

    return LyricsItemIndex(
        firstLineListIndex = firstLineListIndex.coerceAtLeast(0),
        lineListIndices = lineListIndices,
        gaps = gaps,
    )
}

internal fun calculateLyricsTargetViewportOffset(
    processedItems: List<LyricsListItem>,
    itemTopOffsets: Map<Int, Float>,
    itemHeights: Map<Int, Int>,
    activeListIndex: Int,
    focusedLineIndices: Set<Int>,
    anchorY: Float,
    fallbackHeightPx: Float,
): Float {
    val targetCenter = calculateLyricsTargetBlockCenter(
        processedItems = processedItems,
        itemTopOffsets = itemTopOffsets,
        itemHeights = itemHeights,
        activeListIndex = activeListIndex,
        focusedLineIndices = focusedLineIndices,
        fallbackHeightPx = fallbackHeightPx,
    ) ?: return anchorY

    return anchorY - targetCenter
}

internal fun calculateLyricsTargetBlockCenter(
    processedItems: List<LyricsListItem>,
    itemTopOffsets: Map<Int, Float>,
    itemHeights: Map<Int, Int>,
    activeListIndex: Int,
    focusedLineIndices: Set<Int>,
    fallbackHeightPx: Float,
): Float? {
    if (processedItems.isEmpty() || activeListIndex == -1) return null

    val focusedListIndices = focusedLineIndices.mapNotNull { focusedLineIndex ->
        processedItems.indexOfFirst { it is LyricsListItem.Line && it.index == focusedLineIndex }
            .takeIf { it >= 0 }
    }
    val targetListIndices = focusedListIndices.takeIf { it.isNotEmpty() } ?: listOf(activeListIndex)
    val targetTop = targetListIndices.minOf { listIndex ->
        itemTopOffsets[listIndex] ?: (listIndex * fallbackHeightPx)
    }
    val targetBottom = targetListIndices.maxOf { listIndex ->
        val top = itemTopOffsets[listIndex] ?: (listIndex * fallbackHeightPx)
        top + (itemHeights[listIndex]?.toFloat() ?: fallbackHeightPx)
    }

    return (targetTop + targetBottom) / 2f
}

internal fun calculateLyricsPlaybackListIndex(
    processedItems: List<LyricsListItem>,
    predictiveLineIndex: Int,
    currentPosition: Long,
    shouldFollowPlayback: Boolean,
): Int {
    return calculateLyricsPlaybackListIndex(
        itemIndex = buildLyricsItemIndex(
            processedItems = processedItems,
            lineCount = processedItems.count { it is LyricsListItem.Line },
        ),
        predictiveLineIndex = predictiveLineIndex,
        currentPosition = currentPosition,
        shouldFollowPlayback = shouldFollowPlayback,
    )
}

internal fun calculateLyricsPlaybackListIndex(
    itemIndex: LyricsItemIndex,
    predictiveLineIndex: Int,
    currentPosition: Long,
    shouldFollowPlayback: Boolean,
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
    if (gap != null && currentPosition < gap.gapEndMs) {
        return if (gap.afterLineIndex < 0) firstLineIndex else gap.listIndex
    }

    return if (predictiveLineIndex in itemIndex.lineListIndices.indices) {
        itemIndex.lineListIndices[predictiveLineIndex].coerceAtLeast(firstLineIndex)
    } else {
        firstLineIndex
    }
}

@Composable
fun LyricsView(
    lyrics: List<LyricsEntry>,
    agents: Map<String, AgentInfo> = emptyMap(),
    provider: String? = null,
    currentPosition: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    isSelectionMode: Boolean = false,
    selectedIndices: Set<Int> = emptySet(),
    onToggleSelection: (Int) -> Unit = {},
    noLyricsText: String = "No lyrics for this track",
    autoScrollText: String = "Auto scroll",
    textSizeMultiplier: Float = 1.0f,
    textColor: Color = Color.White,
) {
    val lyricsLineTransitionSpec = tween<Float>(
        durationMillis = LYRICS_LINE_TRANSITION_MS,
        easing = LYRICS_LINE_EASING,
    )

    val isLrcSynced = remember(lyrics) { lyrics.any { it.time > 0 } }
    val shouldFollowPlayback = Settings.shared.lyricsAutoScroll && isLrcSynced
    val colorScheme = MaterialTheme.colorScheme
    var isAutoScrollEnabled by rememberSaveable { mutableStateOf(true) }
    val autoScrollRequested = shouldFollowPlayback && isAutoScrollEnabled

    val retimedLyrics = remember(lyrics) {
        if (lyrics.isEmpty()) return@remember emptyList()
        val gapAfterIndex = buildSet {
            for (i in 0 until lyrics.lastIndex) {
                val current = lyrics[i]
                val next = lyrics[i + 1]
                val words = current.words
                val currentEnd = when {
                    current.endTime != null -> current.endTime
                    !words.isNullOrEmpty() -> (words.last().endTime * 1000).toLong()
                    current.text.isBlank() -> current.time
                    else -> null
                }
                if (currentEnd != null && next.time - currentEnd > 5000L) {
                    add(i)
                }
            }
        }
        retimeLyrics(lyrics, gapAfterIndex)
    }
    val adjustedEndMaxByIndex = remember(retimedLyrics) {
        buildAdjustedEndMaxByIndex(retimedLyrics)
    }

    val processedItems =
        remember(lyrics, provider) {
            val items = mutableListOf<LyricsListItem>()
            var lastEndTime: Long? = null

            // Add initial gap if lyrics don't start at the beginning
            if ((lyrics.firstOrNull()?.time ?: 0L) > 5000L) {
                items.add(LyricsListItem.Indicator(0L, lyrics.first().time, -1))
                lastEndTime = lyrics.first().time
            }

            for ((lineIndex, entry) in lyrics.withIndex()) {
                // Add gap between lines if needed
                if (lastEndTime != null && entry.time > lastEndTime + 5000L) {
                    items.add(LyricsListItem.Indicator(lastEndTime, entry.time, lineIndex - 1))
                }

                items.add(LyricsListItem.Line(lineIndex, entry))
                lastEndTime = entry.endTime ?: entry.words?.lastOrNull()?.endTime?.times(1000)?.toLong() ?: entry.time
            }

            // Add provider info if available
            if (!provider.isNullOrEmpty()) {
                items.add(LyricsListItem.Provider(provider))
            }
            items
        }
    val lyricsItemIndex = remember(processedItems, lyrics.size) {
        buildLyricsItemIndex(
            processedItems = processedItems,
            lineCount = lyrics.size,
        )
    }

    val lineAlignments =
        remember(lyrics, agents, Settings.shared.respectAgentPositioning, Settings.shared.lyricsTextPosition) {
            LyricsUtils.assignLineAlignments(
                lyrics,
                agents = agents,
                respectAgentPositioning = Settings.shared.respectAgentPositioning,
                lyricsTextPosition = Settings.shared.lyricsTextPosition,
            )
        }

    val providerTextAlign =
        when (Settings.shared.lyricsTextPosition.uppercase()) {
            "LEFT" -> TextAlign.Start
            "RIGHT" -> TextAlign.End
            else -> TextAlign.Center
        }

    val activeLinePosition = if (autoScrollRequested) currentPosition else Long.MIN_VALUE
    val activeLineIndices =
        remember(activeLinePosition, retimedLyrics, adjustedEndMaxByIndex, isLrcSynced, autoScrollRequested) {
            if (!autoScrollRequested || !isLrcSynced || retimedLyrics.isEmpty()) emptySet()
            else {
                val indices = findActiveRetimedLineIndices(
                    retimedLyrics = retimedLyrics,
                    adjustedEndMaxByIndex = adjustedEndMaxByIndex,
                    positionMs = activeLinePosition + HIGHLIGHT_LOOK_AHEAD_MS,
                )
                when (indices.size) {
                    0 -> emptySet()
                    1 -> setOf(indices.first())
                    else -> indices.toSet()
                }
            }
        }

    var lastActiveLineIndex by remember(lyrics) { mutableIntStateOf(0) }

    val scrollLookAheadMs: Long = remember(
        currentPosition,
        retimedLyrics,
        adjustedEndMaxByIndex,
        isLrcSynced,
        lastActiveLineIndex,
    ) {
        if (!isLrcSynced || retimedLyrics.isEmpty()) return@remember SCROLL_LOOK_AHEAD_MIN_MS
        val currentActiveIndices = findActiveRetimedLineIndices(
            retimedLyrics = retimedLyrics,
            adjustedEndMaxByIndex = adjustedEndMaxByIndex,
            positionMs = currentPosition,
        )
        val currentIdx = calculatePrimaryRetimedLineIndex(
            retimedLyrics = retimedLyrics,
            activeIndices = currentActiveIndices,
            positionMs = currentPosition,
            lastActiveIndex = lastActiveLineIndex,
        )
        if (currentIdx != -1 && currentIdx + 1 < retimedLyrics.size) {
            val rawEnd = retimedLyrics[currentIdx].adjustedEndTimeMs
            val gap = retimedLyrics[currentIdx + 1].entry.time - rawEnd
            maxOf(SCROLL_LOOK_AHEAD_MIN_MS, minOf(SCROLL_LOOK_AHEAD_MAX_MS, gap))
        } else {
            SCROLL_LOOK_AHEAD_MIN_MS
        }
    }

    val predictiveLineIndex: Int = remember(
        currentPosition,
        retimedLyrics,
        adjustedEndMaxByIndex,
        isLrcSynced,
        scrollLookAheadMs,
        lastActiveLineIndex,
    ) {
        if (!isLrcSynced || retimedLyrics.isEmpty()) return@remember -1

        val predictiveTime = currentPosition + scrollLookAheadMs
        val activeIndices = findActiveRetimedLineIndices(
            retimedLyrics = retimedLyrics,
            adjustedEndMaxByIndex = adjustedEndMaxByIndex,
            positionMs = predictiveTime,
            endToleranceMs = 50L,
        )
        calculatePrimaryRetimedLineIndex(
            retimedLyrics = retimedLyrics,
            activeIndices = activeIndices,
            positionMs = predictiveTime,
            lastActiveIndex = lastActiveLineIndex,
        )
    }

    LaunchedEffect(predictiveLineIndex) {
        if (predictiveLineIndex >= 0) lastActiveLineIndex = predictiveLineIndex
    }

    val playbackListIndex by remember(predictiveLineIndex, lyricsItemIndex, currentPosition, shouldFollowPlayback) {
        derivedStateOf {
            calculateLyricsPlaybackListIndex(
                itemIndex = lyricsItemIndex,
                predictiveLineIndex = predictiveLineIndex,
                currentPosition = currentPosition,
                shouldFollowPlayback = shouldFollowPlayback,
            )
        }
    }

    var frozenListIndex by remember(lyrics, processedItems.size) { mutableIntStateOf(0) }

    LaunchedEffect(playbackListIndex, autoScrollRequested) {
        if (autoScrollRequested) {
            frozenListIndex = playbackListIndex
        }
    }

    LaunchedEffect(lyrics) {
        if (Settings.shared.lyricsAutoScroll) {
            isAutoScrollEnabled = true
        }
    }

    val scope = rememberCoroutineScope()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val viewportHeightPx = constraints.maxHeight.toFloat()
        val anchorY = viewportHeightPx * LYRICS_ANCHOR_RATIO
        val fallbackHeightPx = with(density) { 80.dp.toPx() }
        val gapPx = with(density) { LYRICS_ITEM_GAP_DP.toPx() }

        // --- Item heights tracking ---
        val itemHeights = remember(lyrics, processedItems.size) { mutableMapOf<Int, Int>() }
        var itemHeightsVersion by remember(lyrics, processedItems.size) { mutableIntStateOf(0) }
        var isInitialLayout by remember(lyrics, processedItems.size) { mutableStateOf(true) }

        // --- User scroll state ---
        var userManualOffset by remember(lyrics, processedItems.size) { mutableFloatStateOf(0f) }
        var flingJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
        LaunchedEffect(lyrics, processedItems.size) {
            flingJob?.cancel()
            flingJob = null
        }

        // --- Positions: stable cumulative offsets independent of the active item. ---
        val itemTopOffsets = remember(itemHeightsVersion, processedItems, fallbackHeightPx, gapPx) {
            val map = LinkedHashMap<Int, Float>(processedItems.size)
            var currentY = 0f
            processedItems.forEachIndexed { index, item ->
                map[index] = currentY
                if (index < processedItems.lastIndex) {
                    val nextItem = processedItems[index + 1]
                    val height = itemHeights[index]?.toFloat() ?: fallbackHeightPx
                    val nextNoGap = nextItem is LyricsListItem.Indicator
                    currentY += height + if (nextNoGap) 0f else gapPx
                } else {
                    currentY += itemHeights[index]?.toFloat() ?: fallbackHeightPx
                }
            }
            map
        }

        val contentHeightPx = remember(itemHeightsVersion, processedItems, fallbackHeightPx, gapPx) {
            if (processedItems.isEmpty()) {
                0f
            } else {
                val lastIndex = processedItems.lastIndex
                (itemTopOffsets[lastIndex] ?: (lastIndex * fallbackHeightPx)) +
                        (itemHeights[lastIndex]?.toFloat() ?: fallbackHeightPx)
            }
        }

        val followPlayback = autoScrollRequested
        val activeListIndex = if (autoScrollRequested) {
            playbackListIndex
        } else {
            frozenListIndex.coerceIn(0, (processedItems.size - 1).coerceAtLeast(0))
        }

        val targetViewportOffset = remember(
            itemHeightsVersion,
            gapPx,
            activeListIndex,
            activeLineIndices,
            processedItems,
            autoScrollRequested,
            followPlayback,
            anchorY,
            fallbackHeightPx,
        ) {
            calculateLyricsTargetViewportOffset(
                processedItems = processedItems,
                itemTopOffsets = itemTopOffsets,
                itemHeights = itemHeights,
                activeListIndex = activeListIndex,
                focusedLineIndices = if (followPlayback) activeLineIndices else emptySet(),
                anchorY = anchorY,
                fallbackHeightPx = fallbackHeightPx,
            )
        }

        // --- Scroll bounds ---
        val scrollClampMin = remember(processedItems, viewportHeightPx, targetViewportOffset, contentHeightPx) {
            if (processedItems.isEmpty() || activeListIndex == -1) return@remember 0f
            val bottomPaddingPx = with(density) { 50.dp.toPx() }
            viewportHeightPx - bottomPaddingPx - contentHeightPx - targetViewportOffset
        }

        val scrollClampMax = remember(processedItems, targetViewportOffset) {
            if (processedItems.isEmpty() || activeListIndex == -1) return@remember 0f
            val topPaddingPx = with(density) { 50.dp.toPx() }
            topPaddingPx - targetViewportOffset
        }

        val scrollLow = minOf(scrollClampMin, scrollClampMax)
        val scrollHigh = maxOf(scrollClampMin, scrollClampMax)

        val scrollLowState = rememberUpdatedState(scrollLow)
        val scrollHighState = rememberUpdatedState(scrollHigh)

        // Freeze the viewport while the user is manually scrolling; playback may keep advancing,
        // but the visible stack should not recenter until auto-scroll is explicitly restored.
        var frozenViewportOffset by remember(lyrics, processedItems.size) { mutableFloatStateOf(targetViewportOffset) }
        LaunchedEffect(shouldFollowPlayback, followPlayback, targetViewportOffset, isInitialLayout) {
            if (followPlayback || isInitialLayout || !shouldFollowPlayback) {
                frozenViewportOffset = targetViewportOffset
            }
        }

        var manualRenderAnchorIndex by remember(lyrics, processedItems.size) {
            mutableIntStateOf(activeListIndex.coerceAtLeast(0))
        }

        val updateManualRenderAnchor: (Float) -> Unit = { offset ->
            if (!autoScrollRequested && processedItems.isNotEmpty()) {
                val viewportCenterY = viewportHeightPx / 2f - frozenViewportOffset - offset
                val anchorIndex = calculateLyricsViewportAnchorIndex(
                    itemCount = processedItems.size,
                    itemTopOffsets = itemTopOffsets,
                    itemHeights = itemHeights,
                    viewportCenterY = viewportCenterY,
                    fallbackHeightPx = fallbackHeightPx,
                )
                if (manualRenderAnchorIndex != anchorIndex) {
                    manualRenderAnchorIndex = anchorIndex
                }
            }
        }
        val updateManualRenderAnchorState = rememberUpdatedState(updateManualRenderAnchor)

        // Clamp user offset to bounds
        LaunchedEffect(scrollLow, scrollHigh) {
            val clampedOffset = userManualOffset.coerceIn(scrollLow, scrollHigh)
            if (userManualOffset != clampedOffset) {
                userManualOffset = clampedOffset
                updateManualRenderAnchor(clampedOffset)
            }
        }

        LaunchedEffect(autoScrollRequested, activeListIndex, processedItems.size) {
            if (autoScrollRequested) {
                manualRenderAnchorIndex = activeListIndex.coerceIn(0, (processedItems.size - 1).coerceAtLeast(0))
            }
        }

        LaunchedEffect(itemHeightsVersion, autoScrollRequested, frozenViewportOffset, viewportHeightPx, processedItems.size) {
            if (!autoScrollRequested) {
                updateManualRenderAnchor(userManualOffset)
            }
        }

        val renderAnchorIndex = if (autoScrollRequested) {
            activeListIndex
        } else {
            manualRenderAnchorIndex.coerceIn(0, (processedItems.size - 1).coerceAtLeast(0))
        }

        val renderedItemIndices = remember(autoScrollRequested, renderAnchorIndex, processedItems.size) {
            calculateRenderedLyricsItemIndices(
                itemCount = processedItems.size,
                anchorIndex = renderAnchorIndex,
                windowBefore = if (autoScrollRequested) LYRICS_RENDER_WINDOW_BEFORE else LYRICS_MANUAL_RENDER_WINDOW_BEFORE,
                windowAfter = if (autoScrollRequested) LYRICS_RENDER_WINDOW_AFTER else LYRICS_MANUAL_RENDER_WINDOW_AFTER,
            )
        }

        val animatedViewportOffset by animateFloatAsState(
            targetValue = if (followPlayback) targetViewportOffset else frozenViewportOffset,
            animationSpec = if (isInitialLayout) {
                snap()
            } else {
                if (followPlayback) lyricsLineTransitionSpec else snap()
            },
            label = "lyricsViewportOffset",
        )

        // --- Smooth snap-back when auto-scroll re-enabled ---
        LaunchedEffect(isAutoScrollEnabled) {
            if (isAutoScrollEnabled) {
                val start = userManualOffset
                if (abs(start) < 1f) {
                    userManualOffset = 0f
                    return@LaunchedEffect
                }
                val anim = androidx.compose.animation.core.Animatable(start)
                var lastValue = start
                anim.animateTo(
                    targetValue = 0f,
                    animationSpec = if (start == 0f) snap() else lyricsLineTransitionSpec,
                ) {
                    userManualOffset += (value - lastValue)
                    lastValue = value
                }
                userManualOffset = 0f
            }
        }

        // --- Initial layout: wait for nearby items to be measured ---
        LaunchedEffect(lyrics, processedItems.size) {
            if (processedItems.isNotEmpty()) {
                isInitialLayout = true
                snapshotFlow { itemHeightsVersion }
                    .first {
                        val windowStart = (activeListIndex - 8).coerceAtLeast(0)
                        val windowEnd = (activeListIndex + 12).coerceAtMost(processedItems.size - 1)
                        (windowStart..windowEnd).all { itemHeights.containsKey(it) }
                    }
                isInitialLayout = false
            }
        }

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when {
                isLoading -> {
                    LoadingScreen()
                }

                lyrics.isEmpty() -> {
                    Text(
                        text = noLyricsText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    )
                }

                else -> {
                    // --- Main lyrics container with animated positioning ---
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .fadingEdge(top = LYRICS_FADE_TOP_DP, bottom = LYRICS_FADE_BOTTOM_DP)
                            .clipToBounds()
                            .pointerInput(processedItems.size) {
                                val touchSlop = viewConfiguration.touchSlop
                                awaitPointerEventScope {
                                    while (true) {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        flingJob?.cancel()
                                        val vt = VelocityTracker()
                                        vt.addPosition(down.uptimeMillis, down.position)
                                        var dragDetected = false
                                        var accumulatedDelta = 0f
                                        verticalDrag(down.id) { change ->
                                            vt.addPosition(change.uptimeMillis, change.position)
                                            val delta = change.position.y - change.previousPosition.y

                                            if (!dragDetected) {
                                                accumulatedDelta += delta
                                                if (abs(accumulatedDelta) > touchSlop) {
                                                    // Only disable auto-scroll once real drag past
                                                    // touch slop is detected - ignores micro-jitter
                                                    // from a thumb tap so seek isn't interrupted.
                                                    isAutoScrollEnabled = false
                                                    dragDetected = true
                                                    val nextOffset =
                                                        (userManualOffset + accumulatedDelta)
                                                            .coerceIn(scrollLowState.value, scrollHighState.value)
                                                    userManualOffset = nextOffset
                                                    updateManualRenderAnchorState.value(nextOffset)
                                                    change.consume()
                                                }
                                            } else {
                                                val nextOffset =
                                                    (userManualOffset + delta)
                                                        .coerceIn(scrollLowState.value, scrollHighState.value)
                                                userManualOffset = nextOffset
                                                updateManualRenderAnchorState.value(nextOffset)
                                                change.consume()
                                            }
                                        }
                                        // Only fling if there was actual drag movement
                                        if (dragDetected) {
                                            val velocity = vt.calculateVelocity().y
                                            flingJob = scope.launch {
                                                AnimationState(
                                                    initialValue = userManualOffset,
                                                    initialVelocity = velocity
                                                ).animateDecay(exponentialDecay(frictionMultiplier = 1.8f)) {
                                                    val clamped = value.coerceIn(scrollLowState.value, scrollHighState.value)
                                                    userManualOffset = clamped
                                                    updateManualRenderAnchorState.value(clamped)
                                                    if (value != clamped) cancelAnimation()
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            .pointerInput(processedItems.size) {
                                // Mouse scroll wheel support for desktop
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val scrollDelta = event.changes.firstOrNull()?.scrollDelta ?: continue
                                        val yDelta = scrollDelta.y
                                        if (yDelta != 0f) {
                                            if (isAutoScrollEnabled) {
                                                isAutoScrollEnabled = false
                                            }
                                            flingJob?.cancel()
                                            val nextOffset = (userManualOffset - yDelta * 48f)
                                                .coerceIn(scrollLowState.value, scrollHighState.value)
                                            userManualOffset = nextOffset
                                            updateManualRenderAnchorState.value(nextOffset)
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                }
                            }
                    ) {
                        for (listIndex in renderedItemIndices) {
                            val listItem = processedItems[listIndex]
                            key(listIndex) {
                                val itemTop = itemTopOffsets[listIndex] ?: (listIndex * fallbackHeightPx)

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .layout { measurable, constraints ->
                                            // Ensure children can be as tall as they need to be
                                            // This prevents items from being measured with 0 height
                                            // when they are far outside the initial viewport.
                                            val placeable = measurable.measure(
                                                constraints.copy(
                                                    minHeight = 0,
                                                    maxHeight = Constraints.Infinity
                                                )
                                            )
                                            layout(placeable.width, placeable.height) {
                                                placeable.place(0, 0)
                                            }
                                        }
                                        .onSizeChanged { size ->
                                            if (size.height > 0 && itemHeights[listIndex] != size.height) {
                                                itemHeights[listIndex] = size.height
                                                itemHeightsVersion++
                                            }
                                        }
                                        .graphicsLayer {
                                            translationY = itemTop + animatedViewportOffset + userManualOffset
                                        },
                                    contentAlignment = when (listItem) {
                                        is LyricsListItem.Line -> Alignment.Center
                                        is LyricsListItem.Indicator -> Alignment.Center
                                        is LyricsListItem.Provider -> Alignment.Center
                                    },
                                ) {
                                    when (listItem) {
                                        is LyricsListItem.Indicator -> {
                                            val visible =
                                                isAutoScrollEnabled &&
                                                        currentPosition >= listItem.gapStartMs &&
                                                        currentPosition <= listItem.gapEndMs - 650L

                                            IntervalIndicator(
                                                gapStartMs = listItem.gapStartMs,
                                                gapEndMs = listItem.gapEndMs - 650L,
                                                currentPositionMs = if (isAutoScrollEnabled) currentPosition else listItem.gapStartMs,
                                                visible = visible,
                                                color = textColor,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .wrapContentWidth(Alignment.CenterHorizontally),
                                            )
                                        }

                                        is LyricsListItem.Line -> {
                                            val entry = listItem.entry
                                            val idx = listItem.index
                                            val renderSyncedHighlights = shouldFollowPlayback && isAutoScrollEnabled
                                            val isActive = if (!renderSyncedHighlights) true else activeLineIndices.contains(idx)
                                            val signedDistance =
                                                if (!renderSyncedHighlights) {
                                                    0
                                                } else if (predictiveLineIndex >= 0) {
                                                    idx - predictiveLineIndex
                                                } else {
                                                    idx - lastActiveLineIndex
                                                }
                                            val lineDistance = abs(signedDistance)
                                            val staggerDelayMs = (lineDistance * STAGGER_DELAY_INCREMENT_MS)
                                                .coerceAtMost(200L)
                                            val adjustedEndTimeMs = retimedLyrics.getOrNull(idx)?.adjustedEndTimeMs
                                            val lineCurrentPosition =
                                                if (renderSyncedHighlights && isActive && !entry.words.isNullOrEmpty() && !isSelectionMode) {
                                                    currentPosition
                                                } else {
                                                    0L
                                                }
                                            val seekLine = remember(isSelectionMode, idx, entry.time, onSeek, onToggleSelection) {
                                                {
                                                    if (isSelectionMode) {
                                                        onToggleSelection(idx)
                                                    } else if (Settings.shared.lyricsClickToSeek) {
                                                        onSeek(entry.time)
                                                        if (Settings.shared.lyricsAutoScroll) {
                                                            isAutoScrollEnabled = true
                                                        }
                                                    }
                                                }
                                            }

                                            InlineLyricsLine(
                                                entry = entry,
                                                isActive = isActive,
                                                signedDistance = signedDistance,
                                                distance = lineDistance,
                                                staggerDelayMs = staggerDelayMs,
                                                currentPosition = lineCurrentPosition,
                                                adjustedEndTimeMs = adjustedEndTimeMs,
                                                isAutoScrollEnabled = renderSyncedHighlights,
                                                isLrcSynced = renderSyncedHighlights,
                                                onSeek = seekLine,
                                                isSelected = selectedIndices.contains(idx),
                                                isSelectionMode = isSelectionMode,
                                                alignment = lineAlignments[idx] ?: TextAlign.Start,
                                                textSizeMultiplier = textSizeMultiplier,
                                                textColor = textColor,
                                            )
                                        }

                                        is LyricsListItem.Provider -> {
                                            Text(
                                                text = "Lyrics provided by ${listItem.name}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colorScheme.onSurface.copy(alpha = 0.4f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp)
                                                    .padding(top = 8.dp, bottom = 32.dp),
                                                textAlign = providerTextAlign,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // --- Auto-scroll button ---
                    AnimatedVisibility(
                        visible = Settings.shared.lyricsAutoScroll && !isAutoScrollEnabled && isLrcSynced,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 32.dp),
                    ) {
                        FilledTonalButton(
                            onClick = {
                                flingJob?.cancel()
                                frozenListIndex = playbackListIndex
                                isAutoScrollEnabled = true
                            },
                            shape = RoundedCornerShape(24.dp),
                        ) {
                            Icon(
                                imageVector = MetrolistIcons.Default.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = autoScrollText,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}
