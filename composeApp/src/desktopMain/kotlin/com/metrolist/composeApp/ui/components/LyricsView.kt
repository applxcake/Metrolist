/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.WordTimestamp
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.WavyCircularProgressIndicator
import com.metrolist.shared.ui.utils.fadingEdge
import kotlinx.coroutines.delay
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.Font
import org.jetbrains.skia.MaskFilter
import org.jetbrains.skia.Paint
import java.text.BreakIterator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import androidx.compose.ui.text.font.FontStyle as ComposeFontStyle

private const val STAGGER_BASE_DURATION_MS = 400
private const val STAGGER_DELAY_INCREMENT_MS = 40L
private val LyricsScrollEasing = CubicBezierEasing(0.41f, 0f, 0.12f, 0.99f)
private const val LOOK_AHEAD_WINDOW = 25
private const val ANCHOR_RATIO = 0.35f

private data class HyphenGroupWord(
    val pos: Int,
    val size: Int,
    val isLast: Boolean,
    val groupStartMs: Long,
    val groupEndMs: Long,
)

private fun String.containsRtl(): Boolean {
    for (c in this) {
        val directionality = Character.getDirectionality(c).toInt()
        if (directionality == Character.DIRECTIONALITY_RIGHT_TO_LEFT.toInt() ||
            directionality == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC.toInt()
        ) {
            return true
        }
    }
    return false
}

private sealed class ProcessedItem {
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
    textSize: Float = 36f,
    isSelectionMode: Boolean = false,
    selectedIndices: Set<Int> = emptySet(),
    onToggleSelection: (Int) -> Unit = {},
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
        val topPaddingPx = anchorOffsetPx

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
                        text = "No lyrics for this track",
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
                                                textSize = textSize,
                                                isSelected = selectedIndices.contains(idx),
                                                isSelectionMode = isSelectionMode,
                                                alignment = lineAlignments[idx] ?: TextAlign.Start,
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
                                    text = "Auto scroll",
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

@Composable
private fun InlineLyricsLine(
    entry: LyricsEntry,
    isActive: Boolean,
    distance: Int,
    currentPosition: Long,
    isAutoScrollEnabled: Boolean,
    isLrcSynced: Boolean,
    onSeek: () -> Unit,
    textSize: Float,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    alignment: TextAlign,
) {
    val words = entry.words
    val isBackground = entry.isBackground
    val colorScheme = MaterialTheme.colorScheme

    val lyricsTextSize = textSize
    val lyricsLineSpacing = 1.3f

    val fontSizeSp = if (isBackground) (lyricsTextSize * 0.7f).sp else lyricsTextSize.sp
    val lineHeightSp = if (isBackground) (lyricsTextSize * 0.7f * lyricsLineSpacing).sp else (lyricsTextSize * lyricsLineSpacing).sp

    val textAlign = alignment

    val inactiveAlpha = if (isBackground) 0.08f else 0.2f
    val activeAlpha = 1f
    val focusedAlpha = if (isBackground) 0.5f else 0.3f
    val targetAlpha =
        if (isBackground || isActive || isSelectionMode) {
            activeAlpha
        } else if (isAutoScrollEnabled) {
            when (distance) {
                0 -> focusedAlpha
                1 -> 0.2f
                2 -> 0.2f
                3 -> 0.15f
                4 -> 0.1f
                else -> 0.08f
            }
        } else {
            inactiveAlpha
        }

    val animatedAlpha by animateFloatAsState(targetAlpha, tween(250), label = "lyricsLineAlpha")
    val visibilityFactor by animateFloatAsState(
        if (isActive || isSelectionMode) 1f else 0f,
        tween(250),
        label = "lyricsLineVisibility",
    )
    val lineColor = Color.White.copy(alpha = if (isBackground) focusedAlpha else animatedAlpha)
    val expressiveAccent = Color.White

    val lyricStyle =
        TextStyle(
            fontSize = fontSizeSp,
            fontWeight = FontWeight.Bold,
            fontStyle = if (isBackground) ComposeFontStyle.Italic else ComposeFontStyle.Normal,
            lineHeight = lineHeightSp,
            letterSpacing = (-0.5).sp,
            textAlign = textAlign,
            lineHeightStyle =
                LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.Both,
                ),
        )

    val mainText = if (isBackground) entry.text.removePrefix("(").removeSuffix(")") else entry.text

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(
                    if (isBackground) {
                        Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val h = (placeable.height * visibilityFactor).toInt()
                            layout(placeable.width, h) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                    } else {
                        Modifier
                    },
                ).graphicsLayer {
                    alpha = if (isBackground) visibilityFactor else 1f
                    if (isBackground) clip = true
                }.background(
                    color = if (isSelected) colorScheme.primary.copy(alpha = 0.15f) else Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                ).clip(RoundedCornerShape(12.dp))
                .clickable { onSeek() }
                .padding(
                    top = if (isBackground) 0.dp else 12.dp,
                    bottom = if (isBackground) (2.dp.value * visibilityFactor).dp else 12.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
        contentAlignment =
            when (textAlign) {
                TextAlign.Center -> Alignment.Center
                TextAlign.End -> Alignment.CenterEnd
                else -> Alignment.CenterStart
            },
    ) {
        if (isLrcSynced && !words.isNullOrEmpty() && (isActive || distance <= 3) && !isSelectionMode) {
            WordLevelLyrics(
                mainText = mainText,
                words = words,
                isActiveLine = isActive,
                currentPosition = currentPosition,
                lyricStyle = lyricStyle,
                lineColor = lineColor,
                expressiveAccent = expressiveAccent,
                isBackground = isBackground,
                focusedAlpha = focusedAlpha,
                alignment = textAlign,
            )
        } else {
            Text(
                text = mainText,
                style = lyricStyle.copy(color = lineColor),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun WordLevelLyrics(
    mainText: String,
    words: List<WordTimestamp>,
    isActiveLine: Boolean,
    currentPosition: Long,
    lyricStyle: TextStyle,
    lineColor: Color,
    expressiveAccent: Color,
    isBackground: Boolean,
    focusedAlpha: Float,
    alignment: TextAlign,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    val wordSungFactors = remember(words) { words.map { Animatable(0f) } }

    words.forEachIndexed { idx, word ->
        val wStartMs = (word.startTime * 1000).toLong()
        val wEndMs = (word.endTime * 1000).toLong()
        val isActive = currentPosition in wStartMs..wEndMs
        val isSung = currentPosition > wEndMs

        LaunchedEffect(isActive, isSung) {
            val anim = wordSungFactors[idx]
            when {
                isSung -> {
                    anim.snapTo(1f)
                }

                isActive -> {
                    val startProgress =
                        ((currentPosition - wStartMs).toFloat() / (wEndMs - wStartMs).coerceAtLeast(1)).coerceIn(
                            0f,
                            1f,
                        )
                    anim.snapTo(startProgress)
                    val remainingMs = (wEndMs - currentPosition).coerceAtLeast(16L)
                    anim.animateTo(1f, tween(remainingMs.toInt(), easing = LinearEasing))
                }

                else -> {
                    anim.snapTo(0f)
                }
            }
        }
    }

    val (effectiveWords, effectiveToOriginalIdx) =
        remember(words, isBackground) {
            words
                .flatMapIndexed { originalIdx, word ->
                    val shouldSplit =
                        word.text.contains('-') && word.text.length > 1 &&
                            (!word.hasTrailingSpace || words.size == 1)
                    if (shouldSplit) {
                        val segments = mutableListOf<String>()
                        var start = 0
                        for (i in 0 until word.text.length) {
                            if (word.text[i] == '-') {
                                segments.add(word.text.substring(start, i + 1))
                                start = i + 1
                            }
                        }
                        if (start < word.text.length) {
                            segments.add(word.text.substring(start))
                        }

                        if (segments.size > 1) {
                            val totalDuration = word.endTime - word.startTime
                            val segmentDuration = totalDuration / segments.size
                            segments.mapIndexed { index, segmentText ->
                                WordTimestamp(
                                    text = segmentText,
                                    startTime = word.startTime + index * segmentDuration,
                                    endTime = word.startTime + (index + 1) * segmentDuration,
                                    hasTrailingSpace = if (index == segments.size - 1) word.hasTrailingSpace else false,
                                ) to originalIdx
                            }
                        } else {
                            listOf(word to originalIdx)
                        }
                    } else {
                        listOf(word to originalIdx)
                    }
                }.let { data -> data.map { it.first } to data.map { it.second } }
        }

    val charToWordData =
        remember(mainText, effectiveWords, isBackground) {
            val wordIdxMap = IntArray(mainText.length) { -1 }
            val charInWordMap = IntArray(mainText.length) { 0 }
            val wordLenMap = IntArray(mainText.length) { 1 }
            var currentPos = 0
            effectiveWords.forEachIndexed { wordIdx, word ->
                val rawWordText =
                    word.text.let {
                        if (isBackground) {
                            var t = it
                            if (wordIdx == 0) t = t.removePrefix("(")
                            if (wordIdx == effectiveWords.size - 1) t = t.removeSuffix(")")
                            t
                        } else {
                            it
                        }
                    }
                val indexInMain = mainText.indexOf(rawWordText, currentPos)
                if (indexInMain != -1) {
                    for (i in 0 until rawWordText.length) {
                        val pos = indexInMain + i
                        wordIdxMap[pos] = wordIdx
                        charInWordMap[pos] = i
                        wordLenMap[pos] = rawWordText.length
                    }
                    if (indexInMain + rawWordText.length < mainText.length && mainText[indexInMain + rawWordText.length] == ' ') {
                        val pos = indexInMain + rawWordText.length
                        wordIdxMap[pos] = wordIdx
                        charInWordMap[pos] = rawWordText.length
                        wordLenMap[pos] = rawWordText.length + 1
                    }
                    currentPos = indexInMain + rawWordText.length
                }
            }
            Triple(wordIdxMap, charInWordMap, wordLenMap)
        }

    val hyphenGroupData =
        remember(effectiveWords) {
            val map = mutableMapOf<Int, HyphenGroupWord>()
            var currentGroup = mutableListOf<Int>()
            effectiveWords.forEachIndexed { wordIdx, word ->
                currentGroup.add(wordIdx)
                if (!word.text.endsWith("-")) {
                    if (currentGroup.size > 1) {
                        val groupSize = currentGroup.size
                        val groupStartMs = (effectiveWords[currentGroup.first()].startTime * 1000).toLong()
                        val groupEndMs = (word.endTime * 1000).toLong()
                        currentGroup.forEachIndexed { pos, idx ->
                            map[idx] = HyphenGroupWord(pos, groupSize, pos == groupSize - 1, groupStartMs, groupEndMs)
                        }
                    }
                    currentGroup = mutableListOf()
                }
            }
            map
        }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val maxWidthPx = constraints.maxWidth
        val layoutResult =
            remember(mainText, maxWidthPx, lyricStyle) {
                textMeasurer.measure(
                    text = mainText,
                    style = lyricStyle,
                    constraints = Constraints(minWidth = maxWidthPx, maxWidth = maxWidthPx),
                    softWrap = true,
                )
            }

        val clusters =
            remember(mainText) {
                val list = mutableListOf<Pair<IntRange, String>>()
                val it = BreakIterator.getCharacterInstance()
                it.setText(mainText)
                var s = it.first()
                var e = it.next()
                while (e != BreakIterator.DONE) {
                    list.add(s until e to mainText.substring(s, e))
                    s = e
                    e = it.next()
                }
                list
            }

        val clusterLayouts =
            remember(clusters, lyricStyle) {
                clusters.map { (_, text) -> textMeasurer.measure(text, lyricStyle) }
            }

        val isRtlText = remember(mainText) { mainText.containsRtl() }

        Canvas(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(with(density) { layoutResult.size.height.toDp() }),
        ) {
            if (mainText.isEmpty()) return@Canvas
            if (!isActiveLine) {
                drawText(layoutResult, color = lineColor)
            } else {
                val effectiveWordFactors =
                    effectiveWords.mapIndexed { eIdx, word ->
                        val origIdx = effectiveToOriginalIdx[eIdx]
                        val animFactor = if (origIdx < wordSungFactors.size) wordSungFactors[origIdx].value else 0f
                        val wEndMs = (word.endTime * 1000).toLong()
                        val isWordSung = currentPosition > wEndMs
                        Triple(animFactor, word, isWordSung)
                    }

                if (isRtlText) {
                    val (wordIdxMap, _, _) = charToWordData
                    drawText(layoutResult, color = lineColor.copy(alpha = focusedAlpha))

                    effectiveWords.indices.forEach { wIdx ->
                        val (sungFactor, _, isWordSung) = effectiveWordFactors[wIdx]
                        val isWordActive = !isWordSung && sungFactor > 0f

                        var left = Float.MAX_VALUE
                        var right = Float.MIN_VALUE
                        var top = Float.MAX_VALUE
                        var bottom = Float.MIN_VALUE
                        var found = false

                        clusters.forEach { (range, _) ->
                            val i = range.first
                            if (wordIdxMap[i] == wIdx) {
                                for (idx in range) {
                                    val bounds = layoutResult.getBoundingBox(idx)
                                    left = minOf(left, bounds.left)
                                    right = maxOf(right, bounds.right)
                                    top = minOf(top, bounds.top)
                                    bottom = maxOf(bottom, bounds.bottom)
                                }
                                found = true
                            }
                        }

                        if (found) {
                            if (isWordSung) {
                                clipRect(left = left, top = top, right = right, bottom = bottom) {
                                    drawText(layoutResult, color = expressiveAccent)
                                }
                            } else if (isWordActive) {
                                clipRect(left = left, top = top, right = right, bottom = bottom) {
                                    drawText(
                                        layoutResult,
                                        color =
                                            expressiveAccent.copy(
                                                alpha = focusedAlpha + (1f - focusedAlpha) * sungFactor,
                                            ),
                                    )
                                }
                            }
                        }
                    }
                    return@Canvas
                }

                val (wordIdxMap, charInWordMap, wordLenMap) = charToWordData
                val wordFactors = effectiveWordFactors

                val wordWobbles = FloatArray(words.size)
                words.forEachIndexed { wordIdx, word ->
                    val startMs = (word.startTime * 1000).toLong()
                    val timeSinceStart = (currentPosition - startMs).toFloat()
                    val wobble =
                        if (timeSinceStart in 0f..750f) {
                            if (timeSinceStart < 125f) {
                                timeSinceStart / 125f
                            } else {
                                (1f - (timeSinceStart - 125f) / 625f).coerceAtLeast(0f)
                            }
                        } else {
                            0f
                        }
                    wordWobbles[wordIdx] = wobble
                }

                val lineCurrentPushes = FloatArray(layoutResult.lineCount)
                val lineTotalPushes = FloatArray(layoutResult.lineCount)

                clusters.forEachIndexed { _, (range, _) ->
                    val i = range.first
                    val lineIdx = layoutResult.getLineForOffset(i)
                    val wordIdx = wordIdxMap[i]
                    val originalWordIdx = if (wordIdx != -1) effectiveToOriginalIdx[wordIdx] else -1

                    val (sungFactor, wordItem, _) = if (wordIdx != -1) wordFactors[wordIdx] else Triple(0f, null, false)
                    val wobble = if (originalWordIdx != -1) wordWobbles[originalWordIdx] else 0f

                    var crescendoDeltaX = 0f
                    val groupWord = if (wordIdx != -1) hyphenGroupData[wordIdx] else null
                    if (groupWord != null) {
                        val p = sungFactor
                        val timeSinceEnd = (currentPosition - groupWord.groupEndMs).toFloat()
                        val exitDuration = 600f
                        val pOut = (timeSinceEnd / exitDuration).coerceIn(0f, 1f)
                        val peakScale = 0.06f
                        val decay = 2.5f
                        val freq = 10.0f
                        val baseScalePerSegment = 0.012f
                        if (pOut > 0f) {
                            val baseAtEnd = groupWord.pos * baseScalePerSegment
                            val totalAtEnd = baseAtEnd + peakScale
                            crescendoDeltaX = totalAtEnd * exp(-decay * pOut) * cos(freq * pOut * PI.toFloat()) * (1f - pOut)
                        } else if (groupWord.isLast) {
                            val base = groupWord.pos * baseScalePerSegment
                            val springPart = peakScale * (1f - exp(-decay * p) * cos(freq * p * PI.toFloat()) * (1f - p))
                            crescendoDeltaX = base + springPart
                        } else {
                            val boost = if (p > 0f) 0.02f * (1f - p) else 0f
                            crescendoDeltaX = (groupWord.pos * baseScalePerSegment) + boost
                        }
                    }

                    val charLp =
                        if (wordItem != null) {
                            val sMs = wordItem.startTime * 1000
                            val dur = (wordItem.endTime * 1000 - wordItem.startTime * 1000).coerceAtLeast(100.0)
                            val wProg = (currentPosition.toDouble() - sMs) / dur
                            val cInW = charInWordMap[i].toDouble()
                            val wLen = wordLenMap[i].toDouble()
                            ((wProg - cInW / wLen) * wLen).coerceIn(0.0, 1.0).toFloat()
                        } else {
                            0f
                        }

                    val nudgeScale =
                        if (wordItem != null && !wordFactors[wordIdx].third && sungFactor > 0f) {
                            0.038f * sin(charLp * PI.toFloat()) * exp(-3f * charLp)
                        } else {
                            0f
                        }

                    val charScaleX = 1f + (wobble * 0.025f) + crescendoDeltaX + (nudgeScale * 0.3f)

                    var clusterLeft = Float.MAX_VALUE
                    var clusterRight = Float.MIN_VALUE
                    for (idx in range) {
                        val bounds = layoutResult.getBoundingBox(idx)
                        clusterLeft = minOf(clusterLeft, bounds.left)
                        clusterRight = maxOf(clusterRight, bounds.right)
                    }
                    val clusterWidth = clusterRight - clusterLeft
                    lineTotalPushes[lineIdx] += clusterWidth * (charScaleX - 1f)
                }

                clusters.forEachIndexed { clusterIdx, (range, _) ->
                    val i = range.first
                    val lineIdx = layoutResult.getLineForOffset(i)

                    var clusterLeft = Float.MAX_VALUE
                    var clusterRight = Float.MIN_VALUE
                    var clusterTop = Float.MAX_VALUE
                    var clusterBottom = Float.MIN_VALUE
                    for (idx in range) {
                        val bounds = layoutResult.getBoundingBox(idx)
                        clusterLeft = minOf(clusterLeft, bounds.left)
                        clusterRight = maxOf(clusterRight, bounds.right)
                        clusterTop = minOf(clusterTop, bounds.top)
                        clusterBottom = maxOf(clusterBottom, bounds.bottom)
                    }
                    val clusterWidth = clusterRight - clusterLeft
                    val clusterHeight = clusterBottom - clusterTop

                    val wordIdx = wordIdxMap[i]
                    val originalWordIdx = if (wordIdx != -1) effectiveToOriginalIdx[wordIdx] else -1

                    val alignShift =
                        when (alignment) {
                            TextAlign.Center -> -lineTotalPushes[lineIdx] / 2f
                            TextAlign.End, TextAlign.Right -> -lineTotalPushes[lineIdx]
                            else -> 0f
                        }

                    val (sungFactor, wordItem, isWordSung) =
                        if (wordIdx != -1) {
                            wordFactors[wordIdx]
                        } else {
                            Triple(
                                0f,
                                null,
                                false,
                            )
                        }
                    val wobble = if (originalWordIdx != -1) wordWobbles[originalWordIdx] else 0f
                    val wobbleX = wobble * 0.025f
                    val wobbleY = wobble * 0.015f

                    val charLp =
                        if (wordItem != null) {
                            val sMs = wordItem.startTime * 1000
                            val dur = (wordItem.endTime * 1000 - wordItem.startTime * 1000).coerceAtLeast(100.0)
                            val wProg = (currentPosition.toDouble() - sMs) / dur
                            val cInW = charInWordMap[i].toDouble()
                            val wLen = wordLenMap[i].toDouble()
                            ((wProg - cInW / wLen) * wLen).coerceIn(0.0, 1.0).toFloat()
                        } else {
                            0f
                        }

                    val shouldGlow = wordItem != null && !isWordSung && sungFactor > 0.001f

                    var crescendoDeltaX = 0f
                    var crescendoDeltaY = 0f
                    val groupWord = if (wordIdx != -1) hyphenGroupData[wordIdx] else null
                    if (groupWord != null) {
                        val p = sungFactor
                        val timeSinceEnd = (currentPosition - groupWord.groupEndMs).toFloat()
                        val exitDuration = 600f
                        val pOut = (timeSinceEnd / exitDuration).coerceIn(0f, 1f)
                        val peakScale = 0.06f
                        val decay = 3.5f
                        val freq = 5.0f
                        val baseScalePerSegment = 0.012f
                        if (pOut > 0f) {
                            val baseAtEnd = groupWord.pos * baseScalePerSegment
                            val totalAtEnd = baseAtEnd + peakScale
                            val springOut = totalAtEnd * exp(-decay * pOut) * cos(freq * pOut * PI.toFloat()) * (1f - pOut)
                            crescendoDeltaX = springOut
                            crescendoDeltaY = springOut
                        } else if (groupWord.isLast) {
                            val base = groupWord.pos * baseScalePerSegment
                            val springPart = peakScale * (1f - exp(-decay * p) * cos(freq * p * PI.toFloat()) * (1f - p))
                            crescendoDeltaX = base + springPart
                            crescendoDeltaY = base + springPart
                        } else {
                            val boost = if (p > 0f) 0.02f * (1f - p) else 0f
                            val base = (groupWord.pos * baseScalePerSegment) + boost
                            crescendoDeltaX = base
                            crescendoDeltaY = base
                        }
                    }

                    val nudgeStrength = 0.038f
                    val nudgeScale =
                        if (wordItem != null && !isWordSung && sungFactor > 0f) {
                            nudgeStrength * sin(charLp * PI.toFloat()) * exp(-3f * charLp)
                        } else {
                            0f
                        }

                    val charScaleX = 1f + wobbleX + crescendoDeltaX + nudgeScale * 0.3f
                    val charScaleY = 1f + wobbleY + crescendoDeltaY + nudgeScale

                    withTransform({
                        translate(left = alignShift + lineCurrentPushes[lineIdx] + clusterLeft, top = clusterTop)
                        if (wordIdx != -1) {
                            scale(
                                charScaleX,
                                charScaleY,
                                pivot = Offset(clusterWidth / 2f, clusterHeight),
                            )
                        }
                    }) {
                        if (shouldGlow) {
                            val sMs = wordItem.startTime * 1000
                            val eMs = wordItem.endTime * 1000
                            val dur = eMs - sMs
                            val wordLenText = wordItem.text.length.coerceAtLeast(1)
                            val impactRatio = dur.toFloat() / wordLenText
                            val fadeFactor = (sungFactor * 5f).coerceIn(0f, 1f) * ((1f - sungFactor) * 8f).coerceIn(0f, 1f)
                            val impactFactor =
                                (
                                    ((impactRatio - 100f) / 250f).coerceIn(0f, 1f) * 0.6f +
                                        ((dur.toFloat() - 300f) / 1500f).coerceIn(0f, 1f) * 0.4f
                                ).coerceIn(0f, 1f) *
                                    fadeFactor
                            if (impactFactor > 0.01f) {
                                val glowAlpha = (0.35f * impactFactor).coerceIn(0f, 0.4f)
                                val baseGlowRadius = with(density) { 12.dp.toPx() } * impactFactor

                                drawIntoCanvas { canvas ->
                                    val skiaCanvas = canvas.skiaCanvas
                                    val skiaPaint =
                                        Paint().apply {
                                            maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, baseGlowRadius)
                                            color = expressiveAccent.copy(alpha = glowAlpha).toArgb()
                                        }
                                    val font = Font(null, lyricStyle.fontSize.toPx())
                                    skiaCanvas.drawString(
                                        mainText.substring(clusters[clusterIdx].first),
                                        0f,
                                        clusterLayouts[clusterIdx].firstBaseline,
                                        font,
                                        skiaPaint,
                                    )
                                }
                            }
                        }

                        val baseAlpha = if (isWordSung || charLp > 0.99f) 1f else (focusedAlpha + (1f - focusedAlpha) * sungFactor)
                        drawText(
                            clusterLayouts[clusterIdx],
                            color = expressiveAccent.copy(alpha = if (wordIdx == -1) focusedAlpha else baseAlpha),
                        )

                        if (!isWordSung && charLp > 0f && charLp < 1f) {
                            val fXL = clusterWidth * charLp
                            val eW = (clusterWidth * 0.45f).coerceAtLeast(1f)
                            val sWL = (fXL - eW).coerceAtLeast(0f)
                            if (sWL > 0f) {
                                clipRect(left = 0f, top = 0f, right = sWL, bottom = clusterHeight) {
                                    drawText(clusterLayouts[clusterIdx], color = expressiveAccent)
                                }
                            }
                            for (j in 0 until 12) {
                                val start = sWL + (j * eW / 12f)
                                val end = (sWL + ((j + 1) * eW / 12f) + 0.5f).coerceAtMost(fXL)
                                if (end > start) {
                                    clipRect(left = start, top = 0f, right = end, bottom = clusterHeight) {
                                        drawText(
                                            clusterLayouts[clusterIdx],
                                            color = expressiveAccent.copy(alpha = 1f - (j + 0.5f) / 12f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    lineCurrentPushes[lineIdx] += clusterWidth * (charScaleX - 1f)
                }
            }
        }
    }
}

@Composable
private fun IntervalIndicator(
    gapStartMs: Long,
    gapEndMs: Long,
    currentPositionMs: Long,
    visible: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val animAlpha = remember { Animatable(0f) }
    val rowHeightPx = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (visible) {
            rowHeightPx.animateTo(1f, tween(200))
            animAlpha.animateTo(1f, tween(200))
        } else {
            animAlpha.animateTo(0f, tween(200))
            rowHeightPx.animateTo(0f, tween(200))
        }
    }

    val targetHeightDp = 72.dp

    val progress =
        if (gapEndMs > gapStartMs) {
            ((currentPositionMs - gapStartMs).toFloat() / (gapEndMs - gapStartMs).toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 100, easing = LinearEasing),
        label = "intervalProgress",
    )

    Box(
        modifier =
            modifier
                .height(targetHeightDp * rowHeightPx.value)
                .padding(top = 16.dp * rowHeightPx.value)
                .graphicsLayer {
                    this.alpha = animAlpha.value
                    this.clip = true
                },
        contentAlignment = Alignment.Center,
    ) {
        WavyCircularProgressIndicator(
            progress = { animatedProgress },
            modifier =
                Modifier
                    .size(36.dp)
                    .graphicsLayer { this.alpha = animAlpha.value },
            color = color,
            trackColor = color.copy(alpha = 0.2f),
        )
    }
}
