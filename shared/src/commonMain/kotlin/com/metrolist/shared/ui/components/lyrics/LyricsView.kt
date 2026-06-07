package com.metrolist.shared.ui.components.lyrics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sync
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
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
import kotlin.math.roundToInt

internal const val STAGGER_BASE_DURATION_MS = 400
internal const val STAGGER_DELAY_INCREMENT_MS = 40L
internal const val LOOK_AHEAD_WINDOW = 25
internal const val ANCHOR_RATIO = 0.35f
internal const val SCROLL_LOOK_AHEAD_MIN_MS = 350L
internal const val SCROLL_LOOK_AHEAD_MAX_MS = 500L
internal const val HIGHLIGHT_LOOK_AHEAD_MS = 190L

// Custom layout constants (port from ExperimentalLyrics)
private const val LYRICS_ANCHOR_RATIO = 0.35f
private val LYRICS_ITEM_FALLBACK_HEIGHT_DP = 68.dp
private val LYRICS_ITEM_GAP_DP = 16.dp
private val LYRICS_FADE_TOP_DP = 130.dp
private val LYRICS_FADE_BOTTOM_DP = 160.dp
private const val LYRICS_STAGGER_DELAY_PER_DISTANCE = 20
private const val LYRICS_STAGGER_DELAY_MAX_MS = 200
private const val ITEM_ANIM_DURATION_MS = 750

private const val RETIMING_OVERLAP_THRESHOLD_MS = 5L
private const val RETIMING_GAP_THRESHOLD_MS = 1L
private const val RETIMING_MAX_EXTENSION_MS = 1300L

internal data class RetimedEntry(
    val entry: LyricsEntry,
    val actualEndTimeMs: Long,
    val adjustedEndTimeMs: Long,
)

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
    val isLrcSynced = remember(lyrics) { lyrics.any { it.time > 0 } }
    val colorScheme = MaterialTheme.colorScheme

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

    val processedItems =
        remember(lyrics, provider) {
            val items = mutableListOf<LyricsListItem>()
            var lastEndTime: Long? = null
            var lineIndex = 0

            // Add initial gap if lyrics don't start at the beginning
            if (lyrics.firstOrNull()?.time ?: 0L > 5000L) {
                items.add(LyricsListItem.Indicator(0L, lyrics.first().time, -1))
                lastEndTime = lyrics.first().time
            }

            for (entry in lyrics) {
                // Add gap between lines if needed
                if (lastEndTime != null && entry.time > lastEndTime + 5000L) {
                    items.add(LyricsListItem.Indicator(lastEndTime, entry.time, lineIndex - 1))
                }

                items.add(LyricsListItem.Line(lineIndex, entry))
                lastEndTime = entry.endTime ?: entry.words?.lastOrNull()?.endTime?.times(1000)?.toLong() ?: entry.time
                lineIndex++
            }

            // Add provider info if available
            if (!provider.isNullOrEmpty()) {
                items.add(LyricsListItem.Provider(provider))
            }
            items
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

    val activeLineIndices =
        remember(currentPosition, retimedLyrics, isLrcSynced) {
            if (!isLrcSynced || retimedLyrics.isEmpty()) emptySet()
            else {
                val baseIndices = retimedLyrics
                    .mapIndexedNotNull { idx, r ->
                        if (currentPosition >= r.entry.time - HIGHLIGHT_LOOK_AHEAD_MS &&
                            currentPosition <= r.adjustedEndTimeMs - HIGHLIGHT_LOOK_AHEAD_MS) idx else null
                    }
                    .toMutableSet()

                val result = mutableSetOf<Int>()
                result.addAll(baseIndices)
                for (i in baseIndices) {
                    if (retimedLyrics.getOrNull(i)?.entry?.isBackground == true) {
                        for (j in i - 1 downTo 0) {
                            if (retimedLyrics.getOrNull(j)?.entry?.isBackground == false) {
                                result.add(j)
                                break
                            }
                        }
                    }
                }
                result
            }
        }

    var lastActiveLineIndex by remember { mutableIntStateOf(0) }

    val scrollLookAheadMs: Long = remember(currentPosition, retimedLyrics, isLrcSynced) {
        if (!isLrcSynced || retimedLyrics.isEmpty()) return@remember SCROLL_LOOK_AHEAD_MIN_MS
        val currentIdx = LyricsUtils.findPredictiveLineIndex(lyrics, currentPosition, lastActiveLineIndex)
        if (currentIdx != -1 && currentIdx + 1 < retimedLyrics.size) {
            val rawEnd = retimedLyrics[currentIdx].adjustedEndTimeMs
            val gap = retimedLyrics[currentIdx + 1].entry.time - rawEnd
            maxOf(SCROLL_LOOK_AHEAD_MIN_MS, minOf(SCROLL_LOOK_AHEAD_MAX_MS, gap))
        } else {
            SCROLL_LOOK_AHEAD_MIN_MS
        }
    }

    val predictiveLineIndex: Int = remember(
        currentPosition, retimedLyrics, isLrcSynced, scrollLookAheadMs, lastActiveLineIndex
    ) {
        if (!isLrcSynced || retimedLyrics.isEmpty()) return@remember -1

        val predictiveTime = currentPosition + scrollLookAheadMs

        var primaryIdx = LyricsUtils.findPredictiveLineIndex(lyrics, predictiveTime, lastActiveLineIndex)

        if (primaryIdx != -1 && predictiveTime > retimedLyrics[primaryIdx].adjustedEndTimeMs + 10) {
            primaryIdx = -1
        }

        val windowBase = max(0, (if (primaryIdx != -1) primaryIdx else lastActiveLineIndex) - 2)
        var scanStart = windowBase
        while (scanStart > 0 && retimedLyrics[scanStart - 1].adjustedEndTimeMs + 50 >= predictiveTime) {
            scanStart--
        }

        val activeIndices = mutableListOf<Int>()
        val rLen = retimedLyrics.size
        var s = scanStart
        while (s < rLen) {
            val r = retimedLyrics[s]
            if (r.entry.time > predictiveTime + 50) break
            if (predictiveTime >= r.entry.time && predictiveTime <= r.adjustedEndTimeMs + 50) {
                activeIndices.add(s)
            }
            s++
        }

        if (primaryIdx != -1 && activeIndices.isNotEmpty()) {
            val groupEnd = activeIndices.size - 1
            var groupStart = groupEnd
            while (groupStart > 0 && activeIndices[groupStart] - activeIndices[groupStart - 1] == 1) {
                groupStart--
            }

            val candidateIdx = max(activeIndices[groupStart], activeIndices[groupEnd] - 2)
            val lastPrimaryStillActive = activeIndices.contains(lastActiveLineIndex)

            primaryIdx = if (candidateIdx < lastActiveLineIndex && lastPrimaryStillActive)
                lastActiveLineIndex else candidateIdx

        } else if (primaryIdx == -1) {
            val firstStart = retimedLyrics.firstOrNull()?.entry?.time ?: 0L
            primaryIdx = if (predictiveTime < firstStart) 0
            else lastActiveLineIndex.coerceIn(0, rLen - 1)
        }

        val currentPrimaryRetimed = retimedLyrics.getOrNull(lastActiveLineIndex)
        val candidateRetimed = retimedLyrics.getOrNull(primaryIdx)

        if (primaryIdx > lastActiveLineIndex &&
            candidateRetimed != null && currentPrimaryRetimed != null &&
            candidateRetimed.adjustedEndTimeMs == currentPrimaryRetimed.adjustedEndTimeMs &&
            activeIndices.size <= 3
        ) {
            lastActiveLineIndex
        } else {
            primaryIdx
        }
    }

    LaunchedEffect(predictiveLineIndex) {
        if (predictiveLineIndex >= 0) lastActiveLineIndex = predictiveLineIndex
    }

    val activeListIndex by remember(predictiveLineIndex, processedItems, currentPosition) {
        derivedStateOf {
            val gapIndex = processedItems.indexOfFirst {
                it is LyricsListItem.Indicator && currentPosition >= it.gapStartMs && currentPosition < it.gapEndMs
            }
            if (gapIndex != -1) return@derivedStateOf gapIndex
            val backgroundEntryIndex = processedItems.indexOfFirst {
                it is LyricsListItem.Line &&
                    it.entry.isBackground &&
                    activeLineIndices.contains(it.index)
            }
            if (backgroundEntryIndex != -1) {
                processedItems.indexOfLast { item ->
                    item is LyricsListItem.Line &&
                        !item.entry.isBackground &&
                        item.index < (processedItems[backgroundEntryIndex] as LyricsListItem.Line).index
                }
            } else {
                processedItems.indexOfFirst {
                    it is LyricsListItem.Line && it.index == predictiveLineIndex
                }
            }.coerceAtLeast(0)
        }
    }

    var isAutoScrollEnabled by rememberSaveable { mutableStateOf(true) }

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
        val fallbackHeightPx = with(density) { LYRICS_ITEM_FALLBACK_HEIGHT_DP.toPx() }
        val gapPx = with(density) { LYRICS_ITEM_GAP_DP.toPx() }

        // --- Item heights tracking ---
        val itemHeights = remember(lyrics, processedItems.size) { mutableStateMapOf<Int, Int>() }
        var isInitialLayout by remember(lyrics, processedItems.size) { mutableStateOf(true) }

        // --- User scroll state ---
        var userManualOffset by remember { mutableFloatStateOf(0f) }
        var flingJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

        // --- Positions: relative Y offsets from the active item ---
        val positions = remember(itemHeights.toMap(), activeListIndex, processedItems) {
            val map = mutableMapOf<Int, Float>()
            if (activeListIndex == -1 || processedItems.isEmpty()) return@remember map

            map[activeListIndex] = 0f
            var currentY = 0f
            // Walk backward from activeListIndex - 1 down to 0
            for (i in activeListIndex - 1 downTo 0) {
                val item = processedItems[i]
                val height = itemHeights[i]?.toFloat() ?: fallbackHeightPx
                val noGap = (item as? LyricsListItem.Line)?.entry?.isBackground == true || item is LyricsListItem.Indicator
                currentY -= (height + if (noGap) 0f else gapPx)
                map[i] = currentY
            }
            currentY = 0f
            // Walk forward from activeListIndex to end
            for (i in activeListIndex until processedItems.size - 1) {
                val currentItem = processedItems[i]
                val nextItem = processedItems[i + 1]
                val height = itemHeights[i]?.toFloat() ?: fallbackHeightPx
                val nextNoGap = (nextItem as? LyricsListItem.Line)?.entry?.isBackground == true || nextItem is LyricsListItem.Indicator
                currentY += (height + if (nextNoGap) 0f else gapPx)
                map[i + 1] = currentY
            }
            map
        }

        // --- Scroll bounds ---
        val constraintFallbackPx = with(density) { 120.dp.toPx() }

        val scrollClampMin = remember(itemHeights.toMap(), processedItems, activeListIndex, anchorY) {
            if (processedItems.isEmpty() || activeListIndex == -1) return@remember 0f
            val totalBelow = (activeListIndex until processedItems.size - 1).sumOf { i ->
                val currentItem = processedItems[i]
                val nextItem = processedItems[i + 1]
                val height = itemHeights[i]?.toFloat() ?: constraintFallbackPx
                val nextNoGap = (nextItem as? LyricsListItem.Line)?.entry?.isBackground == true || nextItem is LyricsListItem.Indicator
                (height + if (nextNoGap) 0f else gapPx).toDouble()
            }.toFloat()
            val lastItem = processedItems.last()
            val lastHeight = itemHeights[processedItems.size - 1]?.toFloat() ?: constraintFallbackPx
            with(density) { 100.dp.toPx() } - anchorY - totalBelow - lastHeight
        }

        val scrollClampMax = remember(itemHeights.toMap(), processedItems, activeListIndex, viewportHeightPx, anchorY) {
            if (processedItems.isEmpty() || activeListIndex == -1) return@remember 0f
            val totalAbove = (0 until activeListIndex).sumOf { i ->
                val item = processedItems[i]
                val height = itemHeights[i]?.toFloat() ?: constraintFallbackPx
                val noGap = (item as? LyricsListItem.Line)?.entry?.isBackground == true || item is LyricsListItem.Indicator
                (height + if (noGap) 0f else gapPx).toDouble()
            }.toFloat()
            viewportHeightPx - with(density) { 150.dp.toPx() } - anchorY + totalAbove
        }

        val scrollLow = minOf(scrollClampMin, scrollClampMax)
        val scrollHigh = maxOf(scrollClampMin, scrollClampMax)

        // Clamp user offset to bounds
        LaunchedEffect(scrollLow, scrollHigh) {
            if (userManualOffset < scrollLow || userManualOffset > scrollHigh) {
                userManualOffset = userManualOffset.coerceIn(scrollLow, scrollHigh)
            }
        }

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
                anim.animateTo(0f, tween((abs(start) / 4f).toInt().coerceIn(200, 600), easing = FastOutSlowInEasing)) {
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
                snapshotFlow {
                    val h = itemHeights.toMap()
                    val windowStart = (activeListIndex - 8).coerceAtLeast(0)
                    val windowEnd = (activeListIndex + 12).coerceAtMost(processedItems.size - 1)
                    (windowStart..windowEnd).all { h.containsKey(it) }
                }.first { it }
                isInitialLayout = false
            }
        }

        // Re-trigger initial layout on large jumps
        LaunchedEffect(activeListIndex) {
            if (processedItems.isNotEmpty()) {
                val h = itemHeights.toMap()
                val windowStart = (activeListIndex - 3).coerceAtLeast(0)
                val windowEnd = (activeListIndex + 3).coerceAtMost(processedItems.size - 1)
                val needsMeasurement = (windowStart..windowEnd).any { !h.containsKey(it) }
                if (needsMeasurement) {
                    isInitialLayout = true
                    snapshotFlow {
                        val hh = itemHeights.toMap()
                        (windowStart..windowEnd).all { hh.containsKey(it) }
                    }.first { it }
                    isInitialLayout = false
                }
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
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        if (isInitialLayout) continue
                                        flingJob?.cancel()
                                        val vt = VelocityTracker()
                                        vt.addPosition(down.uptimeMillis, down.position)
                                        var dragDetected = false
                                        verticalDrag(down.id) { change ->
                                            // Only disable auto-scroll when the user actually drags,
                                            // not on a simple tap - this prevents race conditions
                                            // where tapping a line to seek gets interrupted.
                                            if (!dragDetected) {
                                                isAutoScrollEnabled = false
                                                dragDetected = true
                                            }
                                            userManualOffset = (userManualOffset + (change.position.y - change.previousPosition.y))
                                                    .coerceIn(scrollLow, scrollHigh)
                                            vt.addPosition(change.uptimeMillis, change.position)
                                            change.consume()
                                        }
                                        // Only fling if there was actual drag movement
                                        if (dragDetected) {
                                            val velocity = vt.calculateVelocity().y
                                            flingJob = scope.launch {
                                                AnimationState(
                                                    initialValue = userManualOffset,
                                                    initialVelocity = velocity
                                                ).animateDecay(exponentialDecay(frictionMultiplier = 1.8f)) {
                                                    val clamped = value.coerceIn(scrollLow, scrollHigh)
                                                    userManualOffset = clamped
                                                    if (value != clamped) cancelAnimation()
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            .pointerInput(Unit) {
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
                                            userManualOffset = (userManualOffset - yDelta * 48f)
                                                .coerceIn(scrollLow, scrollHigh)
                                        }
                                    }
                                }
                            }
                    ) {
                        processedItems.forEachIndexed { listIndex, listItem ->
                            key(listItem) {
                                val distance = abs(listIndex - activeListIndex)
                                val targetOffset = anchorY + (positions[listIndex] ?: (listIndex - activeListIndex) * fallbackHeightPx)

                                // Frozen offset: when user scrolls manually, freeze the last auto-scroll position
                                // so items don't jump back to their auto-scroll targets.
                                val frozenOffset = remember { mutableFloatStateOf(targetOffset) }
                                LaunchedEffect(isAutoScrollEnabled, targetOffset, isInitialLayout) {
                                    if (isAutoScrollEnabled || isInitialLayout) {
                                        frozenOffset.floatValue = targetOffset
                                    }
                                }

                                // Animated Y offset with stagger delay
                                val animatedOffset by animateFloatAsState(
                                    targetValue = if (isAutoScrollEnabled) targetOffset else frozenOffset.floatValue,
                                    animationSpec = if (isInitialLayout || !isAutoScrollEnabled) {
                                        snap()
                                    } else {
                                        tween(
                                            durationMillis = ITEM_ANIM_DURATION_MS,
                                            delayMillis = (distance * LYRICS_STAGGER_DELAY_PER_DISTANCE)
                                                .coerceAtMost(LYRICS_STAGGER_DELAY_MAX_MS),
                                            easing = FastOutSlowInEasing,
                                        )
                                    },
                                    label = "lyricStaggeredOffset_$listIndex",
                                )

                                val finalY = (animatedOffset + userManualOffset).roundToInt()

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        // Report actual content height so itemHeights has correct values.
                                        // Y positioning is handled by offset below.
                                        .layout { measurable, constraints ->
                                            val placeable = measurable.measure(
                                                constraints.copy(maxHeight = Constraints.Infinity)
                                            )
                                            // Report the actual content height (not 0) so parent
                                            // layout and onSizeChanged get correct measurements.
                                            layout(placeable.width, placeable.height) {
                                                placeable.place(0, 0)
                                            }
                                        }
                                        .offset { IntOffset(0, finalY) }
                                        .onSizeChanged { itemHeights[listIndex] = it.height },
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
                                                currentPositionMs = currentPosition,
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
                                            val isBackgroundLine = entry.isBackground
                                            val isActive = if (!isLrcSynced) true else activeLineIndices.contains(idx)
                                            val signedDistance =
                                                if (predictiveLineIndex >= 0) {
                                                    idx - predictiveLineIndex
                                                } else {
                                                    idx - lastActiveLineIndex
                                                }
                                            val lineDistance = abs(signedDistance)
                                            val staggerDelayMs = (lineDistance * STAGGER_DELAY_INCREMENT_MS)
                                                .coerceAtMost(200L)
                                            val adjustedEndTimeMs = retimedLyrics.getOrNull(idx)?.adjustedEndTimeMs

                                            InlineLyricsLine(
                                                entry = entry,
                                                isActive = isActive,
                                                signedDistance = signedDistance,
                                                distance = lineDistance,
                                                staggerDelayMs = staggerDelayMs,
                                                currentPosition = currentPosition,
                                                adjustedEndTimeMs = adjustedEndTimeMs,
                                                isAutoScrollEnabled = Settings.shared.lyricsAutoScroll && isAutoScrollEnabled,
                                                isLrcSynced = isLrcSynced,
                                                onSeek = {
                                                    if (isSelectionMode) {
                                                        onToggleSelection(idx)
                                                    } else if (Settings.shared.lyricsClickToSeek) {
                                                        onSeek(entry.time)
                                                        if (Settings.shared.lyricsAutoScroll) {
                                                            isAutoScrollEnabled = true
                                                        }
                                                    }
                                                },
                                                isSelected = selectedIndices.contains(idx),
                                                isSelectionMode = isSelectionMode,
                                                alignment = lineAlignments[idx] ?: TextAlign.Start,
                                                textSizeMultiplier = textSizeMultiplier,
                                                textColor = textColor,
                                                isBackgroundLine = isBackgroundLine,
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
                                val targetLineIdx =
                                    if (predictiveLineIndex >= 0) predictiveLineIndex
                                    else lastActiveLineIndex
                                if (targetLineIdx >= 0) {
                                    val targetListIdx = processedItems.indexOfFirst {
                                        it is LyricsListItem.Line && it.index == targetLineIdx
                                    }.coerceAtLeast(0)
                                    userManualOffset += positions[targetListIdx] ?: 0f
                                }
                                isAutoScrollEnabled = true
                            },
                            shape = RoundedCornerShape(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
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
