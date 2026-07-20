package com.metrolist.shared.ui.components.lyrics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.AgentInfo
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.utils.fadingEdge
import com.metrolist.shared.ui.utils.modifier.springPlacement
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.delay

internal const val STAGGER_BASE_DURATION_MS = 400
internal const val STAGGER_DELAY_INCREMENT_MS = 40L
internal const val LOOK_AHEAD_WINDOW = 25
internal const val SCROLL_LOOK_AHEAD_MIN_MS = 350L
internal const val SCROLL_LOOK_AHEAD_MAX_MS = 500L
internal const val HIGHLIGHT_LOOK_AHEAD_MS = 190L

internal fun lyricsPositionForOffset(
    playbackPositionMs: Long,
    offsetMs: Int,
): Long = playbackPositionMs - offsetMs

internal fun lyricsSeekPositionForOffset(
    lyricPositionMs: Long,
    offsetMs: Int,
): Long = (lyricPositionMs + offsetMs).coerceAtLeast(0L)

private const val LYRICS_ANCHOR_RATIO = 0.5f
private val LYRICS_ITEM_GAP_DP = 16.dp
private val LYRICS_FADE_TOP_DP = 130.dp
private val LYRICS_FADE_BOTTOM_DP = 160.dp
private val LYRICS_KEEP_ALIVE_ZONE_BASE_DP = 300.dp // flat for all lyrics, synced or syllable-timed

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
    data class Line(val index: Int, val entry: LyricsEntry) : LyricsListItem
    data class Indicator(val gapStartMs: Long, val gapEndMs: Long, val afterLineIndex: Int) : LyricsListItem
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
                gaps.add(LyricsGapIndex(listIndex, item.gapStartMs, item.gapEndMs, item.afterLineIndex))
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
    noLyricsText: String,
    autoScrollText: String,
    lyricsProvidedBy: (String) -> String,
    lyrics: List<LyricsEntry>,
    agents: Map<String, AgentInfo> = emptyMap(),
    provider: String? = null,
    currentPosition: Long,
    timingOffsetMs: Int = 0,
    isPlaying: Boolean = false,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    isSelectionMode: Boolean = false,
    selectedIndices: Set<Int> = emptySet(),
    onToggleSelection: (Int) -> Unit = {},
    textSizeMultiplier: Float = 1.0f,
    textColor: Color = Color.White,
    onLyricsClosed: () -> Unit = {},
) {
    val isLrcSynced = remember(lyrics) { lyrics.any { it.time > 0 } }
    val shouldFollowPlayback = Settings.shared.lyricsAutoScroll && isLrcSynced
    val colorScheme = MaterialTheme.colorScheme
    val textMeasurer = rememberTextMeasurer()
    
    var smoothPosition by remember { mutableStateOf(currentPosition) }
    val lyricsPosition = lyricsPositionForOffset(smoothPosition, timingOffsetMs)

    val currentPositionState = rememberUpdatedState(currentPosition)

    LaunchedEffect(currentPosition) {
        if (!isPlaying) {
            smoothPosition = currentPosition
        }
    }

    // Hint GC when lyrics view leaves composition to free Skia native text resources
    DisposableEffect(Unit) {
        onDispose {
            System.gc()
            onLyricsClosed()
        }
    }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) {
            smoothPosition = currentPositionState.value
            return@LaunchedEffect
        }
        var lastFrameTime = -1L
        var estimate = currentPositionState.value.toDouble()
        while (true) {
            withFrameMillis { frameTime ->
                if (lastFrameTime == -1L) lastFrameTime = frameTime
                val dtMs = (frameTime - lastFrameTime).coerceIn(0L, 100L)
                lastFrameTime = frameTime

                estimate += dtMs

                val real = currentPositionState.value.toDouble()
                val error = real - estimate
                val absError = kotlin.math.abs(error)
                estimate += when {
                    absError > 300.0 -> error
                    absError > 60.0 -> error * 0.25
                    else -> error * 0.08
                }

                smoothPosition = estimate.toLong()
            }
        }
    }
    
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

    val processedItems = remember(lyrics, provider) {
        val items = mutableListOf<LyricsListItem>()
        var lastEndTime: Long? = null

        if ((lyrics.firstOrNull()?.time ?: 0L) > 5000L) {
            items.add(LyricsListItem.Indicator(0L, lyrics.first().time, -1))
            lastEndTime = lyrics.first().time
        }

        for ((lineIndex, entry) in lyrics.withIndex()) {
            if (lastEndTime != null && entry.time > lastEndTime + 5000L) {
                items.add(LyricsListItem.Indicator(lastEndTime, entry.time, lineIndex - 1))
            }
            items.add(LyricsListItem.Line(lineIndex, entry))
            lastEndTime = entry.endTime ?: entry.words?.lastOrNull()?.endTime?.times(1000)?.toLong() ?: entry.time
        }

        if (!provider.isNullOrEmpty()) {
            items.add(LyricsListItem.Provider(provider))
        }
        items
    }

    val lyricsItemIndex = remember(processedItems, lyrics.size) {
        buildLyricsItemIndex(processedItems, lyrics.size)
    }

    val lineAlignments = remember(lyrics, agents, Settings.shared.respectAgentPositioning, Settings.shared.lyricsTextPosition) {
        LyricsUtils.assignLineAlignments(
            lyrics,
            agents = agents,
            respectAgentPositioning = Settings.shared.respectAgentPositioning,
            lyricsTextPosition = Settings.shared.lyricsTextPosition,
        )
    }

    val providerTextAlign = when (Settings.shared.lyricsTextPosition.uppercase()) {
        "LEFT" -> TextAlign.Start
        "RIGHT" -> TextAlign.End
        else -> TextAlign.Center
    }

    val activeLinePosition = if (autoScrollRequested) lyricsPosition else Long.MIN_VALUE
    val activeIndicesList = remember(activeLinePosition, retimedLyrics, adjustedEndMaxByIndex, isLrcSynced, autoScrollRequested) {
        if (!autoScrollRequested || !isLrcSynced || retimedLyrics.isEmpty()) emptyList()
        else findActiveRetimedLineIndices(
            retimedLyrics, adjustedEndMaxByIndex, activeLinePosition + HIGHLIGHT_LOOK_AHEAD_MS
        )
    }
    val activeLineIndices = remember(activeIndicesList) { activeIndicesList.toSet() }

    var lastActiveLineIndex by remember(lyrics) { mutableIntStateOf(0) }

    val activeBlockStart = activeIndicesList.firstOrNull() ?: lastActiveLineIndex
    val activeBlockEnd = activeIndicesList.lastOrNull() ?: lastActiveLineIndex

    val scrollLookAheadMs: Long = remember(lyricsPosition, retimedLyrics, adjustedEndMaxByIndex, isLrcSynced, lastActiveLineIndex) {
        if (!isLrcSynced || retimedLyrics.isEmpty()) return@remember SCROLL_LOOK_AHEAD_MIN_MS
        val currentActiveIndices = findActiveRetimedLineIndices(retimedLyrics, adjustedEndMaxByIndex, lyricsPosition)
        val currentIdx = calculatePrimaryRetimedLineIndex(retimedLyrics, currentActiveIndices, lyricsPosition, lastActiveLineIndex)
        if (currentIdx != -1 && currentIdx + 1 < retimedLyrics.size) {
            val rawEnd = retimedLyrics[currentIdx].adjustedEndTimeMs
            val gap = retimedLyrics[currentIdx + 1].entry.time - rawEnd
            maxOf(SCROLL_LOOK_AHEAD_MIN_MS, minOf(SCROLL_LOOK_AHEAD_MAX_MS, gap))
        } else {
            SCROLL_LOOK_AHEAD_MIN_MS
        }
    }

    val predictiveLineIndex: Int = remember(lyricsPosition, retimedLyrics, adjustedEndMaxByIndex, isLrcSynced, scrollLookAheadMs, lastActiveLineIndex) {
        if (!isLrcSynced || retimedLyrics.isEmpty()) return@remember -1
        val predictiveTime = lyricsPosition + scrollLookAheadMs
        val activeIndices = findActiveRetimedLineIndices(retimedLyrics, adjustedEndMaxByIndex, predictiveTime, 50L)
        calculatePrimaryRetimedLineIndex(retimedLyrics, activeIndices, predictiveTime, lastActiveLineIndex)
    }

    LaunchedEffect(predictiveLineIndex) {
        if (predictiveLineIndex >= 0) lastActiveLineIndex = predictiveLineIndex
    }

    val playbackListIndex = remember(predictiveLineIndex, lyricsItemIndex, lyricsPosition, shouldFollowPlayback) {
        calculateLyricsPlaybackListIndex(lyricsItemIndex, predictiveLineIndex, lyricsPosition, shouldFollowPlayback)
    }

    LaunchedEffect(lyrics) {
        if (Settings.shared.lyricsAutoScroll) isAutoScrollEnabled = true
    }

    val lazyListState = rememberLazyListState()

    val scrollInCode = remember { mutableStateOf(false) }
    val isHardJump = remember { mutableStateOf(false) }
    val hardJumpGeneration = remember { mutableIntStateOf(0) }
    val isManualScrolling by remember {
        derivedStateOf { (lazyListState.isScrollInProgress && !scrollInCode.value) || isHardJump.value }
    }
    LaunchedEffect(isManualScrolling) {
        if (lazyListState.isScrollInProgress && !scrollInCode.value) isAutoScrollEnabled = false
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val viewportHeightPx = constraints.maxHeight.toFloat()
        val anchorY = viewportHeightPx * LYRICS_ANCHOR_RATIO
        val density = LocalDensity.current
        val keepAliveZoneDp = LYRICS_KEEP_ALIVE_ZONE_BASE_DP *
            ((Settings.shared.lyricsTextSize * textSizeMultiplier) / 36f).coerceAtLeast(1f)
        val keepAliveZonePx = with(density) { keepAliveZoneDp.roundToPx() }

        val topPaddingDp = with(density) { anchorY.toDp() } + keepAliveZoneDp
        val bottomPaddingDp = with(density) { (viewportHeightPx - anchorY).toDp() } + keepAliveZoneDp
        val anchorPx = anchorY.toInt()

        val latestPlaybackListIndex = rememberUpdatedState(playbackListIndex)
        val latestIsAutoScrollEnabled = rememberUpdatedState(isAutoScrollEnabled)
        val latestActiveLineIndices = rememberUpdatedState(activeLineIndices)

        LaunchedEffect(lyricsItemIndex, anchorPx, keepAliveZonePx) {
            snapshotFlow {
                Triple(
                    latestPlaybackListIndex.value,
                    latestIsAutoScrollEnabled.value,
                    latestActiveLineIndices.value,
                )
            }.collect { (targetIndex, autoScrollEnabled, activeIndices) ->
                if (!autoScrollEnabled || targetIndex < 0) return@collect
                if (scrollInCode.value) return@collect
                val items = lazyListState.layoutInfo.visibleItemsInfo
                val blockListIndices = activeIndices
                    .mapNotNull { lyricsItemIndex.lineListIndices.getOrNull(it)?.takeIf { li -> li >= 0 } }
                    .ifEmpty { listOf(targetIndex) }
                val blockItems = items.filter { it.index in blockListIndices }
                val targetCenter = if (blockItems.isNotEmpty()) {
                    val top = blockItems.minOf { it.offset }
                    val bottom = blockItems.maxOf { it.offset + it.size }
                    (top + bottom) / 2
                } else null
                val targetItem = items.firstOrNull { it.index == targetIndex }
                val scrollOffset = (targetCenter ?: targetItem?.let { it.offset + it.size / 2 })?.minus(
                    lazyListState.layoutInfo.viewportStartOffset + anchorPx + keepAliveZonePx
                )
                try {
                    scrollInCode.value = true
                    if (scrollOffset != null) {
                        lazyListState.scrollBy(scrollOffset.toFloat())
                    } else {
                        isHardJump.value = true
                        hardJumpGeneration.intValue++
                        lazyListState.scrollToItem(targetIndex, -anchorPx - keepAliveZonePx)
                        val landed = lazyListState.layoutInfo.visibleItemsInfo
                        val landedBlock = landed.filter { it.index in blockListIndices }
                        val landedCenter = if (landedBlock.isNotEmpty()) {
                            val top = landedBlock.minOf { it.offset }
                            val bottom = landedBlock.maxOf { it.offset + it.size }
                            (top + bottom) / 2
                        } else {
                            landed.firstOrNull { it.index == targetIndex }?.let { it.offset + it.size / 2 }
                        }
                        if (landedCenter != null) {
                            val correction = landedCenter - (lazyListState.layoutInfo.viewportStartOffset + anchorPx + keepAliveZonePx)
                            lazyListState.scrollBy(correction.toFloat())
                        }
                        withFrameMillis {}
                        withFrameMillis {}
                    }
                } catch (_: Exception) {
                } finally {
                    scrollInCode.value = false
                    isHardJump.value = false
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .fadingEdge(top = LYRICS_FADE_TOP_DP, bottom = LYRICS_FADE_BOTTOM_DP)
                .clipToBounds(),
            contentAlignment = Alignment.Center,
        ) {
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
                else -> if (!isLrcSynced) {
                    val plainScrollState = rememberScrollState()
                    val lineStyle = TextStyle(
                        fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                        fontWeight = FontWeight.Normal,
                        fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
                        lineHeightStyle = LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Center,
                            trim = LineHeightStyle.Trim.Both,
                        ),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(plainScrollState)
                            .padding(top = LYRICS_FADE_TOP_DP, bottom = LYRICS_FADE_BOTTOM_DP),
                        verticalArrangement = Arrangement.spacedBy(LYRICS_ITEM_GAP_DP),
                    ) {
                        lyrics.forEachIndexed { idx, entry ->
                            val alignment = lineAlignments.getOrNull(idx) ?: providerTextAlign
                            Text(
                                text = entry.text,
                                modifier = Modifier.fillMaxWidth(),
                                style = lineStyle.copy(textAlign = alignment),
                                color = textColor,
                            )
                        }

                        if (!provider.isNullOrEmpty()) {
                            Text(
                                text = lyricsProvidedBy(provider),
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurface.copy(alpha = 0.4f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                textAlign = providerTextAlign,
                            )
                        }
                    }
                } else {
                  LookaheadScope {
                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .layout { measurable, constraints ->
                                val extraHeightPx = keepAliveZonePx * 2
                                val placeable = measurable.measure(
                                    constraints.copy(maxHeight = constraints.maxHeight + extraHeightPx)
                                )
                                layout(constraints.maxWidth, constraints.maxHeight) {
                                    placeable.place(0, -keepAliveZonePx)
                                }
                            },
                        contentPadding = PaddingValues(top = topPaddingDp, bottom = bottomPaddingDp),
                        verticalArrangement = Arrangement.spacedBy(LYRICS_ITEM_GAP_DP),
                    ) {
                        itemsIndexed(
                            items = processedItems,
                            key = { _, item ->
                                when (item) {
                                    is LyricsListItem.Line -> "line_${item.index}"
                                    is LyricsListItem.Indicator -> "ind_${item.gapStartMs}"
                                    is LyricsListItem.Provider -> "prov_${item.name}"
                                }
                            }
                        ) { index, listItem ->
                            val itemKey = when (listItem) {
                                is LyricsListItem.Line -> "line_${listItem.index}"
                                is LyricsListItem.Indicator -> "ind_${listItem.gapStartMs}"
                                is LyricsListItem.Provider -> "prov_${listItem.name}"
                            }
                            val itemStiffness = when (listItem) {
                                is LyricsListItem.Line -> {
                                    val distanceWeight = max(
                                        0,
                                        max(
                                            activeBlockStart - listItem.index,
                                            listItem.index - activeBlockEnd,
                                        ),
                                    )
                                    (120f - distanceWeight * 40f).coerceAtLeast(40f)
                                }
                                else -> 120f
                            }
                            val itemAlpha = remember(itemKey) { Animatable(if (isManualScrolling) 1f else 0f) }
                            LaunchedEffect(itemKey) {
                                if (itemAlpha.value < 1f) {
                                    delay(100L)
                                    itemAlpha.animateTo(1f, tween(200))
                                }
                            }
                            LaunchedEffect(hardJumpGeneration.intValue) {
                                if (hardJumpGeneration.intValue > 0) {
                                    itemAlpha.snapTo(0f)
                                    delay(100L)
                                    itemAlpha.animateTo(1f, tween(200))
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .springPlacement(
                                        lookaheadScope = this@LookaheadScope,
                                        itemKey = itemKey,
                                        isManualScrolling = isManualScrolling,
                                        stiffness = itemStiffness,
                                    )
                                    .graphicsLayer { alpha = itemAlpha.value },
                                contentAlignment = Alignment.Center,
                            ) {
                                when (listItem) {
                                    is LyricsListItem.Indicator -> {
                                        val visible = isAutoScrollEnabled && lyricsPosition >= listItem.gapStartMs && lyricsPosition <= listItem.gapEndMs - 650L
                                        IntervalIndicator(
                                            gapStartMs = listItem.gapStartMs,
                                            gapEndMs = listItem.gapEndMs,
                                            currentPositionMs = if (isAutoScrollEnabled) lyricsPosition else listItem.gapStartMs,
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
                                        val signedDistance = if (!renderSyncedHighlights) 0 else if (predictiveLineIndex >= 0) idx - predictiveLineIndex else idx - lastActiveLineIndex
                                        val lineDistance = abs(signedDistance)
                                        val staggerDelayMs = (lineDistance * STAGGER_DELAY_INCREMENT_MS).coerceAtMost(200L)
                                        val adjustedEndTimeMs = retimedLyrics.getOrNull(idx)?.adjustedEndTimeMs
                                        val lineCurrentPosition = if (renderSyncedHighlights && isActive && !entry.words.isNullOrEmpty() && !isSelectionMode) lyricsPosition else 0L
                                        
                                        val seekLine = remember(isSelectionMode, idx, entry.time, timingOffsetMs, onSeek, onToggleSelection) {
                                            {
                                                if (isSelectionMode) {
                                                    onToggleSelection(idx)
                                                } else if (Settings.shared.lyricsClickToSeek) {
                                                    onSeek(lyricsSeekPositionForOffset(entry.time, timingOffsetMs))
                                                    if (Settings.shared.lyricsAutoScroll) isAutoScrollEnabled = true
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
                                            textMeasurer = textMeasurer,
                                        )
                                    }
                                    is LyricsListItem.Provider -> {
                                        Text(
                                            text = lyricsProvidedBy(listItem.name),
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
                }
            }
        }

        AnimatedVisibility(
            visible = Settings.shared.lyricsAutoScroll && !isAutoScrollEnabled && isLrcSynced,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp),
        ) {
            FilledTonalButton(
                onClick = { isAutoScrollEnabled = true },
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
