package com.metrolist.shared.ui.components.lyrics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.utils.fadingEdge
import kotlinx.coroutines.delay
import kotlin.math.abs

internal const val STAGGER_BASE_DURATION_MS = 400
internal const val STAGGER_DELAY_INCREMENT_MS = 40L
internal val LyricsScrollEasing = CubicBezierEasing(0.41f, 0f, 0.12f, 0.99f)
internal const val LOOK_AHEAD_WINDOW = 25
internal const val ANCHOR_RATIO = 0.35f

internal data class HyphenGroupWord(
    val pos: Int,
    val size: Int,
    val isLast: Boolean,
    val groupStartMs: Long,
    val groupEndMs: Long,
)

internal sealed class ProcessedItem {
    data class Line(
        val index: Int,
        val entry: LyricsEntry,
    ) : ProcessedItem()

    data class Gap(
        val startMs: Long,
        val endMs: Long,
    ) : ProcessedItem()

    data class Provider(
        val name: String,
    ) : ProcessedItem()
}

@Composable
fun LyricsView(
    lyrics: List<LyricsEntry>,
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
) {
    val isLrcSynced = remember(lyrics) { lyrics.any { it.time > 0 } }
    val lazyListState = rememberLazyListState()
    val colorScheme = MaterialTheme.colorScheme

    val processedItems =
        remember(lyrics, provider) {
            val items = mutableListOf<ProcessedItem>()
            lyrics.firstOrNull()?.let { first ->
                if (first.time > 5000L) {
                    items.add(ProcessedItem.Gap(0L, first.time))
                }
            }
            for (i in lyrics.indices) {
                val current = lyrics[i]
                items.add(ProcessedItem.Line(i, current))

                if (i < lyrics.lastIndex) {
                    val next = lyrics[i + 1]
                    val words = current.words
                    val currentEnd =
                        if (!words.isNullOrEmpty()) {
                            (words.last().endTime * 1000).toLong()
                        } else if (current.endTime != null) {
                            current.endTime
                        } else if (current.text.isBlank()) {
                            current.time
                        } else {
                            null
                        }

                    if (currentEnd != null && currentEnd < next.time) {
                        val gapDuration = next.time - currentEnd
                        if (gapDuration > 5000L) {
                            items.add(ProcessedItem.Gap(currentEnd, next.time))
                        }
                    }
                }
            }
            if (!provider.isNullOrEmpty()) {
                items.add(ProcessedItem.Provider(provider))
            }
            items
        }

    val lineAlignments =
        remember(lyrics, Settings.shared.respectAgentPositioning, Settings.shared.lyricsTextPosition) {
            LyricsUtils.assignLineAlignments(
                lyrics,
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

    val lyricsHAlign =
        when (Settings.shared.lyricsTextPosition.uppercase()) {
            "LEFT" -> Alignment.Start
            "RIGHT" -> Alignment.End
            else -> Alignment.CenterHorizontally
        }

    val activeLineIndices =
        remember(currentPosition, lyrics, isLrcSynced) {
            if (!isLrcSynced || lyrics.isEmpty()) {
                emptySet()
            } else {
                LyricsUtils.findActiveLineIndices(lyrics, currentPosition)
            }
        }

    val currentLineIndex =
        remember(activeLineIndices) {
            if (activeLineIndices.isEmpty()) {
                -1
            } else {
                activeLineIndices
                    .filter { lyrics.getOrNull(it)?.isBackground == false }
                    .maxOrNull() ?: activeLineIndices.maxOrNull() ?: -1
            }
        }

    var lastActiveLineIndex by remember { mutableIntStateOf(0) }

    val predictiveLineIndex =
        remember(currentPosition, lyrics, isLrcSynced) {
            if (!isLrcSynced || lyrics.isEmpty()) {
                -1
            } else {
                LyricsUtils.findPredictiveLineIndex(lyrics, currentPosition, lastActiveLineIndex)
            }
        }

    LaunchedEffect(currentLineIndex) {
        if (currentLineIndex >= 0) {
            lastActiveLineIndex = currentLineIndex
        }
    }

    val activeListIndex by remember(predictiveLineIndex, processedItems, currentPosition) {
        derivedStateOf {
            val gapIndex =
                processedItems.indexOfFirst {
                    it is ProcessedItem.Gap && currentPosition >= it.startMs && currentPosition < it.endMs
                }
            if (gapIndex != -1) return@derivedStateOf gapIndex

            processedItems.indexOfFirst { it is ProcessedItem.Line && it.index == predictiveLineIndex }
        }
    }

    var lastActiveListIndex by remember { mutableIntStateOf(0) }
    var scrollDirection by remember { mutableIntStateOf(1) }
    var jumpTrigger by remember { mutableIntStateOf(0) }
    var globalScrollDeltaPx by remember { mutableFloatStateOf(0f) }

    var isAutoScrollEnabled by rememberSaveable { mutableStateOf(true) }
    var isAutoScrolling by remember { mutableStateOf(false) }
    val isDragged by lazyListState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(isDragged, lazyListState.isScrollInProgress) {
        if (Settings.shared.lyricsAutoScroll && isLrcSynced && (isDragged || (lazyListState.isScrollInProgress && !isAutoScrolling))) {
            isAutoScrollEnabled = false
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val viewportHeightPx = constraints.maxHeight
        val anchorOffsetPx =
            remember(viewportHeightPx) {
                viewportHeightPx * ANCHOR_RATIO
            }

        val layoutInfo by remember { derivedStateOf { lazyListState.layoutInfo } }

        LaunchedEffect(activeListIndex, isAutoScrollEnabled, Settings.shared.lyricsAutoScroll) {
            if (!Settings.shared.lyricsAutoScroll) return@LaunchedEffect
            if (activeListIndex >= 0) {
                if (lastActiveListIndex >= 0 && activeListIndex != lastActiveListIndex) {
                    scrollDirection = if (activeListIndex > lastActiveListIndex) 1 else -1
                }

                if (isLrcSynced && isAutoScrollEnabled && !isSelectionMode) {
                    val targetIndex = activeListIndex
                    val absoluteTargetIndex = targetIndex + 1

                    var currentY = 0f
                    var found = false
                    lazyListState.layoutInfo.visibleItemsInfo.find { it.index == absoluteTargetIndex }?.let {
                        currentY = it.offset.toFloat()
                        found = true
                    }

                    val deltaPx =
                        if (found) {
                            currentY - anchorOffsetPx
                        } else {
                            val diff = absoluteTargetIndex - lazyListState.firstVisibleItemIndex
                            val avgHeightPx = with(density) { 72.dp.toPx() }
                            (diff * avgHeightPx)
                        }

                    if (abs(deltaPx) > 5f) {
                        globalScrollDeltaPx = deltaPx.coerceIn(-1500f, 1500f)
                        jumpTrigger++
                    }

                    val scrollOffset = (-anchorOffsetPx).toInt()

                    isAutoScrolling = true
                    lazyListState.scrollToItem(absoluteTargetIndex, scrollOffset)
                    isAutoScrolling = false
                }

                lastActiveListIndex = activeListIndex
            }
        }

        LaunchedEffect(layoutInfo, isAutoScrollEnabled, Settings.shared.lyricsAutoScroll) {
            if (!Settings.shared.lyricsAutoScroll) return@LaunchedEffect
            val target = if (activeListIndex >= 0) activeListIndex else lastActiveListIndex
            if (target < 0 || !isLrcSynced || !isAutoScrollEnabled || isAutoScrolling || isSelectionMode) return@LaunchedEffect
            val absoluteTargetIndex = target + 1
            val itemInfo =
                lazyListState.layoutInfo.visibleItemsInfo.find { it.index == absoluteTargetIndex }
                    ?: return@LaunchedEffect
            val drift = itemInfo.offset.toFloat() - anchorOffsetPx
            if (abs(drift) > 1f) {
                isAutoScrolling = true
                lazyListState.scrollToItem(absoluteTargetIndex, (-anchorOffsetPx).toInt())
                isAutoScrolling = false
            }
        }

        LaunchedEffect(lyrics) {
            if (Settings.shared.lyricsAutoScroll) {
                isAutoScrollEnabled = true
            }
            lastActiveListIndex = 0
            lastActiveLineIndex = 0
            jumpTrigger = 0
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
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = lazyListState,
                            contentPadding = PaddingValues(top = 0.dp, bottom = 0.dp),
                            horizontalAlignment = lyricsHAlign,
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .fadingEdge(top = 130.dp, bottom = 160.dp)
                                    .padding(horizontal = 12.dp),
                        ) {
                            item(key = "top_spacer") {
                                Spacer(modifier = Modifier.height(with(density) { anchorOffsetPx.toDp() }))
                            }

                            itemsIndexed(
                                items = processedItems,
                                key = { _, item ->
                                    when (item) {
                                        is ProcessedItem.Line -> "line_${item.index}_${item.entry.time}"
                                        is ProcessedItem.Gap -> "gap_${item.startMs}"
                                        is ProcessedItem.Provider -> "provider"
                                    }
                                },
                            ) { listIndex, item ->
                                val effectiveActiveListIndex = if (activeListIndex >= 0) activeListIndex else lastActiveListIndex
                                val staggerOffsetPx = remember { Animatable(0f) }
                                val jumpOffsetState =
                                    remember(
                                        jumpTrigger,
                                    ) { mutableFloatStateOf(if (jumpTrigger > 0) globalScrollDeltaPx else 0f) }

                                LaunchedEffect(jumpTrigger) {
                                    if (jumpTrigger == 0 || isSelectionMode) return@LaunchedEffect

                                    val targetIndex = effectiveActiveListIndex
                                    if (targetIndex < 0) return@LaunchedEffect

                                    val listDistance = abs(listIndex - targetIndex)

                                    if (listDistance > LOOK_AHEAD_WINDOW) {
                                        if (staggerOffsetPx.value != 0f) staggerOffsetPx.snapTo(0f)
                                        jumpOffsetState.floatValue = 0f
                                        return@LaunchedEffect
                                    }

                                    staggerOffsetPx.snapTo(jumpOffsetState.floatValue)
                                    jumpOffsetState.floatValue = 0f

                                    val delayCounter =
                                        if (scrollDirection > 0) {
                                            if (listIndex >= targetIndex) {
                                                processedItems
                                                    .subList(
                                                        targetIndex,
                                                        listIndex,
                                                    ).count { it is ProcessedItem.Line }
                                            } else {
                                                0
                                            }
                                        } else {
                                            if (listIndex <= targetIndex) {
                                                processedItems
                                                    .subList(
                                                        listIndex + 1,
                                                        targetIndex + 1,
                                                    ).count { it is ProcessedItem.Line }
                                            } else {
                                                0
                                            }
                                        }

                                    val delayMs = delayCounter * STAGGER_DELAY_INCREMENT_MS

                                    if (delayMs > 0L) delay(delayMs)

                                    staggerOffsetPx.animateTo(
                                        targetValue = 0f,
                                        animationSpec =
                                            tween(
                                                durationMillis = STAGGER_BASE_DURATION_MS,
                                                easing = LyricsScrollEasing,
                                            ),
                                    )
                                }

                                val staggerModifier =
                                    Modifier.graphicsLayer {
                                        translationY =
                                            if (Settings.shared.lyricsAutoScroll && isAutoScrollEnabled) {
                                                staggerOffsetPx.value + jumpOffsetState.floatValue
                                            } else {
                                                0f
                                            }
                                    }

                                Box(modifier = Modifier.fillMaxWidth().then(staggerModifier)) {
                                    when (item) {
                                        is ProcessedItem.Gap -> {
                                            val visible =
                                                Settings.shared.lyricsAutoScroll &&
                                                    isAutoScrollEnabled &&
                                                    currentPosition >= item.startMs &&
                                                    currentPosition <= item.endMs - 650L

                                            IntervalIndicator(
                                                gapStartMs = item.startMs,
                                                gapEndMs = item.endMs - 650L,
                                                currentPositionMs = currentPosition,
                                                visible = visible,
                                                color = Color.White,
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .wrapContentWidth(Alignment.CenterHorizontally),
                                            )
                                        }

                                        is ProcessedItem.Line -> {
                                            val entry = item.entry
                                            val idx = item.index
                                            val isActive = if (!isLrcSynced) true else activeLineIndices.contains(idx)
                                            val lineDistance =
                                                if (predictiveLineIndex >= 0) {
                                                    abs(idx - predictiveLineIndex)
                                                } else {
                                                    abs(idx - lastActiveLineIndex)
                                                }

                                     InlineLyricsLine(
                                                 entry = entry,
                                                 isActive = isActive,
                                                 distance = lineDistance,
                                                 currentPosition = currentPosition,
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
                                             )
                                        }

                                        is ProcessedItem.Provider -> {
                                            Text(
                                                text = "Lyrics provided by ${item.name}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colorScheme.onSurface.copy(alpha = 0.4f),
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp)
                                                        .padding(top = 8.dp, bottom = 32.dp),
                                                textAlign = providerTextAlign,
                                            )
                                        }
                                    }
                                }
                            }

                            item(key = "bottom_spacer") {
                                Spacer(modifier = Modifier.height(with(density) { viewportHeightPx.toDp() }))
                            }
                        }

                        AnimatedVisibility(
                            visible = Settings.shared.lyricsAutoScroll && !isAutoScrollEnabled && isLrcSynced,
                            enter = slideInVertically { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut(),
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 32.dp),
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    isAutoScrolling = true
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
}
