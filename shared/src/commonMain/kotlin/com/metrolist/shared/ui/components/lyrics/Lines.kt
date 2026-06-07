package com.metrolist.shared.ui.components.lyrics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.FastOutSlowInEasing
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.WordTimestamp
import com.metrolist.shared.settings.Settings
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI

@Composable
internal fun InlineLyricsLine(
    entry: LyricsEntry,
    isActive: Boolean,
    distance: Int,
    currentPosition: Long,
    adjustedEndTimeMs: Long?,
    isAutoScrollEnabled: Boolean,
    isLrcSynced: Boolean,
    onSeek: () -> Unit,
    alignment: TextAlign,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    textSizeMultiplier: Float = 1.0f,
    textColor: Color = Color.White,
) {
    val allWords  = entry.words
    val mainWords = remember(allWords) { allWords?.filter { !it.isBackground }.takeIf { !it.isNullOrEmpty() } }
    val bgWords   = remember(allWords) { allWords?.filter {  it.isBackground }.takeIf { !it.isNullOrEmpty() } }
    val hasBg     = bgWords != null

    val colorScheme       = MaterialTheme.colorScheme
    val lyricsTextSize    = Settings.shared.lyricsTextSize * textSizeMultiplier
    val lyricsLineSpacing = Settings.shared.lyricsLineSpacing

    val activeAlpha  = 1f
    val focusedAlpha = 0.3f
    val targetAlpha  = if (isActive || isSelectionMode) {
        activeAlpha
    } else if (isAutoScrollEnabled) {
        when (distance) {
            0    -> focusedAlpha
            1, 2 -> 0.2f
            3    -> 0.15f
            4    -> 0.1f
            else -> 0.08f
        }
    } else {
        0.2f
    }

    val animatedAlpha    by animateFloatAsState(targetAlpha, tween(250), label = "lyricsLineAlpha")
    val visibilityFactor by animateFloatAsState(
        if (isActive || isSelectionMode) 1f else 0f,
        tween(250), label = "lyricsLineVisibility",
    )

    val lineColor        = textColor.copy(alpha = animatedAlpha)
    val expressiveAccent = textColor

    val fontFamily = MaterialTheme.typography.bodyLarge.fontFamily
    val mainStyle = remember(fontFamily, lyricsTextSize, lyricsLineSpacing, alignment) {
        TextStyle(
            fontFamily    = fontFamily,
            fontSize      = lyricsTextSize.sp,
            fontWeight    = FontWeight.Bold,
            lineHeight    = (lyricsTextSize * lyricsLineSpacing).sp,
            letterSpacing = (-0.5).sp,
            textAlign     = alignment,
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim      = LineHeightStyle.Trim.Both,
            ),
        )
    }

    val bgStyle = remember(mainStyle, lyricsTextSize, lyricsLineSpacing) {
        mainStyle.copy(
            fontSize   = (lyricsTextSize * 0.7f).sp,
            lineHeight = (lyricsTextSize * 0.7f * lyricsLineSpacing).sp,
            fontStyle  = FontStyle.Italic,
        )
    }

    val mainText = entry.text
    val bgText   = remember(bgWords) { bgWords?.joinToString("") { it.text.trimEnd() + if (it.hasTrailingSpace) " " else "" }?.trim()?.replace("(", "")?.replace(")", "") ?: "" }

    val hAlign = when (alignment) {
        TextAlign.Center -> Alignment.CenterHorizontally
        TextAlign.End    -> Alignment.End
        else             -> Alignment.Start
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = if (isSelected) colorScheme.primary.copy(alpha = 0.15f) else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .clip(RoundedCornerShape(12.dp))
            .clickable { onSeek() }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = when (alignment) {
            TextAlign.Center -> Alignment.Center
            TextAlign.End    -> Alignment.CenterEnd
            else             -> Alignment.CenterStart
        },
    ) {
        Column(horizontalAlignment = hAlign) {
            // Main vocal 
            if (isLrcSynced && !mainWords.isNullOrEmpty() && (isActive || distance <= 3) && !isSelectionMode) {
                WordLevelLyrics(
                    mainText        = mainText,
                    words           = mainWords,
                    isActiveLine    = isActive,
                    currentPosition = currentPosition,
                    adjustedEndTimeMs = adjustedEndTimeMs,
                    lyricStyle      = mainStyle,
                    lineColor       = lineColor,
                    expressiveAccent = expressiveAccent,
                    isBackground    = false,
                    focusedAlpha    = focusedAlpha,
                    alignment       = alignment,
                )
            } else {
                Text(
                    text     = mainText,
                    style    = mainStyle.copy(color = lineColor),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            //  Background/harmony vocal
            if (hasBg && bgText.isNotBlank()) {
                val bgColor = textColor.copy(
                    alpha = (0.5f * visibilityFactor).coerceAtLeast(if (isAutoScrollEnabled) 0.08f else 0.2f)
                )
                Box(
                    modifier = Modifier
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val h = (placeable.height * visibilityFactor).toInt()
                            layout(placeable.width, h) { placeable.placeRelative(0, 0) }
                        }
                        .graphicsLayer { alpha = visibilityFactor; clip = true }
                        .padding(top = 4.dp),
                ) {
                    if (isLrcSynced && !bgWords.isNullOrEmpty() && (isActive || distance <= 3) && !isSelectionMode) {
                        WordLevelLyrics(
                            mainText        = bgText,
                            words           = bgWords,
                            isActiveLine    = isActive,
                            currentPosition = currentPosition,
                            adjustedEndTimeMs = adjustedEndTimeMs,
                            lyricStyle      = bgStyle,
                            lineColor       = bgColor,
                            expressiveAccent = expressiveAccent,
                            isBackground    = true,
                            focusedAlpha    = 0.5f,
                            alignment       = alignment,
                        )
                    } else if (bgText.isNotBlank()) {
                        Text(
                            text     = bgText,
                            style    = bgStyle.copy(color = bgColor),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WordLevelLyrics(
    mainText: String,
    words: List<WordTimestamp>,
    isActiveLine: Boolean,
    currentPosition: Long,
    adjustedEndTimeMs: Long?,
    lyricStyle: TextStyle,
    lineColor: Color,
    expressiveAccent: Color,
    isBackground: Boolean,
    focusedAlpha: Float,
    alignment: TextAlign,
) {
    WordLevelLyricsImpl(
        mainText = mainText,
        words = words,
        isActiveLine = isActiveLine,
        currentPosition = currentPosition,
        adjustedEndTimeMs = adjustedEndTimeMs,
        lyricStyle = lyricStyle,
        lineColor = lineColor,
        expressiveAccent = expressiveAccent,
        isBackground = isBackground,
        focusedAlpha = focusedAlpha,
        alignment = alignment,
    )
}

internal class ClusterDraw(
    var vc: VisualCluster,
    var scale: Float,
    var shift: Float,
    var glowAlpha: Float,
    var drawX: Float,
    var drawY: Float
)

internal class LyricAnimationState {
    val globalX = Animatable(0f)
    val colorState = Animatable(0f)
    val simpleState = Animatable(0f)
    val elevations = ArrayList<Animatable<Float, AnimationVector1D>>()
    val growAnimations = ArrayList<Animatable<Float, AnimationVector1D>>()
    var isFirstRun = true

    fun elevationFor(index: Int): Animatable<Float, AnimationVector1D> {
        while (elevations.size <= index) elevations.add(Animatable(0f))
        return elevations[index]
    }

    fun growAnimFor(index: Int): Animatable<Float, AnimationVector1D> {
        while (growAnimations.size <= index) growAnimations.add(Animatable(0f))
        return growAnimations[index]
    }
}

internal class VisualCluster(
    val start: Int,
    val end: Int,
    var lineIdx: Int = 0,
    var x: Float = 0f,
    var y: Float = 0f,
    var width: Float = 0f,
    var lineLeft: Float = 0f,
    var isHeavy: Boolean = false,
    var disableScale: Boolean = false,
    var wordStartMs: Long = 0L,
    var wordEndMs: Long = 0L,
    var intensity: Float = 0f,
    var normX: Float = 0f,
    var sharedElevationCenter: Float = -1f,
    val subLayout: TextLayoutResult,
    var charMaxScale: Float = 1.0f,
    var charShadowIntensity: Float = 0f,
    var charTranslateYPeak: Float = 0f, 
    var charDelayMs: Long = 0L,
)

internal class AlignedSyllable(
    val syllable: WordTimestamp,
    val startOffset: Int,
    val endOffset: Int
)

internal class ReconstructedWord(
    val startIndex: Int,
    val endIndex: Int,
    val wordStartTimeMs: Long,
    val wordEndTimeMs: Long,
    val wordLen: Int,
    val syllables: List<AlignedSyllable>
)

internal fun Char.Companion.toCodePoint(high: Char, low: Char): Int {
    return ((high.code - 0xD800) shl 10) + (low.code - 0xDC00) + 0x10000
}

internal fun String.codePointAt(index: Int): Int {
    if (index >= length) return 0
    val high = this[index]
    if (high.isHighSurrogate() && index + 1 < length) {
        val low = this[index + 1]
        if (low.isLowSurrogate()) {
            return Char.toCodePoint(high, low)
        }
    }
    return high.code
}

internal fun isCJK(text: String): Boolean {
    if (text.isEmpty()) return false
    val codePoint = text.codePointAt(0)
    return codePoint in 0x4E00..0x9FFF ||
           codePoint in 0x3040..0x309F ||
           codePoint in 0x30A0..0x30FF ||
           codePoint in 0xAC00..0xD7AF ||
           codePoint in 0x2E80..0x2EFF
}

internal fun isArabic(text: String): Boolean {
    if (text.isEmpty()) return false
    val codePoint = text.codePointAt(0)
    return codePoint in 0x0600..0x06FF
}

internal fun accelerateDecelerateInterpolation(input: Float): Float {
    return (cos((input + 1f) * PI.toFloat()) / 2f) + 0.5f
}

@Composable
internal fun WordLevelLyricsImpl(
    mainText: String,
    words: List<WordTimestamp>,
    isActiveLine: Boolean,
    currentPosition: Long,
    adjustedEndTimeMs: Long?,
    lyricStyle: TextStyle,
    lineColor: Color,
    expressiveAccent: Color,
    isBackground: Boolean,
    focusedAlpha: Float,
    alignment: TextAlign,
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val fontSizePx = remember(lyricStyle) { with(density) { lyricStyle.fontSize.toPx() } }
    val gradientWidth    = remember(fontSizePx) { fontSizePx * 1.25f }
    val elevationAmount  = remember(fontSizePx) { fontSizePx * 0.05f }
    val shadowBlurRadius = remember(fontSizePx) { fontSizePx * 0.15f }
    val extraPaddingPx   = remember(fontSizePx) { fontSizePx * 0.4f }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val widthPx = constraints.maxWidth
        if (widthPx <= 0) return@BoxWithConstraints

        val textLayoutResult = remember(mainText, lyricStyle, widthPx) {
            textMeasurer.measure(
                text = AnnotatedString(mainText),
                style = lyricStyle,
                constraints = Constraints(minWidth = widthPx, maxWidth = widthPx)
            )
        }

        val lineCount = textLayoutResult.lineCount

        val lineStarts: FloatArray
        val lineWidths: FloatArray
        remember(textLayoutResult) {
            val starts = FloatArray(lineCount)
            val widths = FloatArray(lineCount)
            var cum = 0f
            for (i in 0 until lineCount) {
                val w = maxOf(1f, textLayoutResult.getLineRight(i) - textLayoutResult.getLineLeft(i))
                starts[i] = cum
                widths[i] = w
                cum += w
            }
            starts to widths
        }.also { (s, w) ->
            lineStarts = s; lineWidths = w
        }

        val totalWidth = remember(lineWidths) { lineWidths.sum() }

        val charXMap = remember(textLayoutResult, lineStarts) {
            FloatArray(mainText.length + 1) { i ->
                val idx = minOf(i, mainText.length - 1)
                val li = textLayoutResult.getLineForOffset(idx)
                val lineLeft = textLayoutResult.getLineLeft(li)
                val h = textLayoutResult.getHorizontalPosition(minOf(i, mainText.length), true)
                lineStarts[li] + (h - lineLeft)
            }
        }

        fun globalX(offset: Int): Float {
            if (offset < 0) return 0f
            if (offset >= charXMap.size) return totalWidth
            return charXMap[offset]
        }

        val alignedSyllables = remember(words, mainText) {
            var searchIdx = 0
            words.mapIndexed { _, syl ->
                val sylText = syl.text
                val found   = mainText.indexOf(sylText, searchIdx, ignoreCase = true)
                val si      = if (found != -1) found else searchIdx
                val ei      = si + sylText.length
                searchIdx   = ei
                AlignedSyllable(syl, si, ei)
            }
        }

        val reconstructedWords = remember(alignedSyllables, mainText) {
            val result = mutableListOf<ReconstructedWord>()
            var idx = 0
            while (idx < alignedSyllables.size) {
                val group = mutableListOf<AlignedSyllable>()
                group.add(alignedSyllables[idx])
                idx++
                while (idx < alignedSyllables.size) {
                    val prev = group.last()
                    val next = alignedSyllables[idx]
                    val gapStart = prev.endOffset
                    val gapEnd = next.startOffset
                    val hasSpaceBetween = gapEnd > gapStart &&
                        mainText.substring(gapStart, gapEnd).contains(' ')
                    if (hasSpaceBetween) break
                    group.add(next)
                    idx++
                }
                if (group.isNotEmpty()) {
                    val wordLen = group.sumOf { it.syllable.text.length }
                    result.add(ReconstructedWord(
                        startIndex = group.first().startOffset,
                        endIndex = group.last().endOffset,
                        wordStartTimeMs = (group.first().syllable.startTime * 1000).toLong(),
                        wordEndTimeMs = (group.last().syllable.endTime * 1000).toLong(),
                        wordLen = wordLen,
                        syllables = group
                    ))
                }
            }
            result
        }

        val clusters = remember(mainText, textLayoutResult, reconstructedWords, alignedSyllables, lyricStyle) {
            val list = mutableListOf<VisualCluster>()
            var i = 0
            while (i < mainText.length) {
                val start = i
                val end = if (i + 1 < mainText.length && mainText[i].isHighSurrogate() && mainText[i + 1].isLowSurrogate()) i + 2 else i + 1
                i = end

                val li = textLayoutResult.getLineForOffset(start)
                val eli = textLayoutResult.getLineForOffset(minOf(end, mainText.length - 1))
                val x = textLayoutResult.getHorizontalPosition(start, true)
                val w = if (li == eli) {
                    textLayoutResult.getHorizontalPosition(end, true) - x
                } else {
                    textLayoutResult.getLineRight(li) - x
                }
                val y = textLayoutResult.getLineTop(li)

                val sub = mainText.substring(start, end)
                val subAnnotated = androidx.compose.ui.text.buildAnnotatedString {
                    append(sub)
                    addStyle(
                        style = androidx.compose.ui.text.SpanStyle(
                            letterSpacing = lyricStyle.letterSpacing
                        ),
                        start = 0,
                        end = sub.length
                    )
                    addStringAnnotation(
                        tag = "pos",
                        annotation = start.toString(),
                        start = 0,
                        end = sub.length
                    )
                }
                val subLayout = textMeasurer.measure(
                    text = subAnnotated,
                    style = lyricStyle.copy(
                        textAlign = TextAlign.Start,
                        textMotion = TextMotion.Animated,
                        color = expressiveAccent,
                    ),
                    constraints = Constraints()
                )

                list.add(VisualCluster(
                    start = start,
                    end = end,
                    lineIdx = li,
                    x = x,
                    y = y,
                    width = w,
                    lineLeft = textLayoutResult.getLineLeft(li),
                    subLayout = subLayout
                ))
            }

            val startOffsetToClusterIndex = HashMap<Int, Int>(list.size * 2)
            list.forEachIndexed { idx, vc -> startOffsetToClusterIndex[vc.start] = idx }

            fun assignSharedElev(syls: List<AlignedSyllable>) {
                for (s in syls) {
                    val sx = globalX(s.startOffset)
                    val ex = globalX(s.endOffset)
                    val center = sx + (ex - sx) / 2f
                    var pos = s.startOffset
                    while (pos < s.endOffset) {
                        val idx = startOffsetToClusterIndex[pos] ?: break
                        val vc = list[idx]
                        if (vc.end > s.endOffset) break
                        vc.sharedElevationCenter = center
                        pos = vc.end
                    }
                }
            }

            for (word in reconstructedWords) {
                val wordLen = word.wordLen
                if (wordLen <= 0) continue

                val firstSylText = word.syllables.first().syllable.text
                val isArab = isArabic(firstSylText)
                val isCjk = isCJK(firstSylText)

                var eligible = wordLen <= 7
                var minMs = 200f
                val wordMinMs = 1000f
                var msRange = 300f
                var shouldDisableScale = false

                if (isCjk) {
                    minMs = 400f; msRange = 400f
                } else if (isArab) {
                    shouldDisableScale = true
                }

                if (eligible) {
                    val msPerLetter = (word.wordEndTimeMs - word.wordStartTimeMs).toFloat()

                    if (msPerLetter > wordMinMs) {
                        val wsx = globalX(word.startIndex)
                        val wex = globalX(word.endIndex)
                        val ww = wex - wsx
                        val raw = (msPerLetter - minMs) / msRange
                        val intensity = 0.3f + 0.7f * raw.coerceIn(0f, 1f)

                        val easedProgress = intensity
                        val penaltyFactor = 1.0f

                        val isLongWord = wordLen > 5
                        val isShortDuration = msPerLetter < 1500f
                        var maxDecayRate = 0f
                        if (isLongWord || isShortDuration) {
                            var decayStrength = 0f
                            if (isLongWord) decayStrength += ((wordLen - 5).toFloat() / 3f).coerceIn(0f, 1f) * 0.4f
                            if (isShortDuration) decayStrength += (1f - ((msPerLetter - 1000f) / 500f)).coerceAtLeast(0f) * 0.4f
                            maxDecayRate = decayStrength.coerceIn(0f, 0.85f)
                        }

                        val wordClusters = buildList {
                            var pos = word.startIndex
                            while (pos < word.endIndex) {
                                val idx = startOffsetToClusterIndex[pos] ?: break
                                val vc = list[idx]
                                if (vc.end > word.endIndex) break
                                add(vc)
                                pos = vc.end
                            }
                        }
                        val numChars = wordClusters.size

                        val baseDelayPerChar = (word.wordEndTimeMs - word.wordStartTimeMs) * 0.09f

                        wordClusters.forEachIndexed { charIdx, vc ->
                            vc.isHeavy = true
                            vc.wordStartMs = word.wordStartTimeMs
                            vc.wordEndMs = word.wordEndTimeMs
                            vc.intensity = intensity
                            vc.disableScale = shouldDisableScale
                            val vcStartX = globalX(vc.start); val vcEndX = globalX(vc.end)
                            val cc = vcStartX + (vcEndX - vcStartX) / 2f
                            vc.normX = if (ww > 0f) ((cc - wsx) / ww) * 2f - 1f else 0f
                            vc.charDelayMs = (baseDelayPerChar * charIdx).toLong()

                            val positionInWord = if (numChars > 1) charIdx.toFloat() / (numChars - 1).toFloat() else 0f
                            val decayFactor = 1.0f - positionInWord * maxDecayRate
                            val charProgress = easedProgress * penaltyFactor * decayFactor

                            val baseGrowth = if (numChars <= 3) 0.04f else 0.03f
                            vc.charMaxScale = 1.0f + baseGrowth + charProgress * 0.04f
                            vc.charShadowIntensity = 0.15f + charProgress * 0.2f

                            val normalizedGrowth = (vc.charMaxScale - 1.0f) / 0.13f
                            vc.charTranslateYPeak = -normalizedGrowth * 6f
                        }
                    } else {
                        assignSharedElev(word.syllables)
                    }
                } else {
                    assignSharedElev(word.syllables)
                }
            }
            list
        }

        val clusterSylIndexMap = remember(clusters, alignedSyllables) {
            val sylStarts = IntArray(alignedSyllables.size) { alignedSyllables[it].startOffset }
            val sylEnds   = IntArray(alignedSyllables.size) { alignedSyllables[it].endOffset }
            IntArray(clusters.size) { i ->
                val vc = clusters[i]
                var lo = 0; var hi = alignedSyllables.size - 1; var result = 0
                while (lo <= hi) {
                    val mid = (lo + hi) ushr 1
                    if (sylStarts[mid] <= vc.start) { result = mid; lo = mid + 1 } else hi = mid - 1
                }
                if (vc.start >= sylStarts[result] && vc.end <= sylEnds[result]) result else 0
            }
        }

        val lineStartTime = remember(words) { words.firstOrNull()?.let { (it.startTime * 1000).toLong() } ?: 0L }
        val lineEndTime   = remember(words) { words.lastOrNull()?.let { (it.endTime   * 1000).toLong() } ?: 0L }
        val effectiveEndTimeMs = adjustedEndTimeMs ?: lineEndTime

        val progressMs = currentPosition
        val animState = remember { LyricAnimationState() }

        val targetGX: Float = run {
            var gx = 0f; var found = false; var lastEnd = 0f; var lastEndTime = lineStartTime
            if (progressMs < lastEndTime) { gx = 0f; found = true }
            if (!found) {
                for (s in alignedSyllables) {
                    val ssMs = (s.syllable.startTime * 1000).toLong()
                    val seMs = (s.syllable.endTime * 1000).toLong()
                    val sgStart = globalX(s.startOffset)
                    val sgEnd = globalX(s.endOffset)
                    if (progressMs < ssMs) {
                        val gap = ssMs - lastEndTime
                        gx = if (gap > 0) {
                            val r = ((progressMs - lastEndTime).toFloat() / gap).coerceIn(0f, 1f)
                            lastEnd + (sgStart - lastEnd) * r
                        } else lastEnd
                        found = true; break
                    } else if (progressMs in ssMs..seMs) {
                        val r = ((progressMs - ssMs).toFloat() / maxOf(1, seMs - ssMs)).coerceIn(0f, 1f)
                        gx = sgStart + (sgEnd - sgStart) * r
                        found = true; break
                    }
                    lastEndTime = seMs; lastEnd = sgEnd
                }
            }
            if (!found) gx = totalWidth + gradientWidth * 2.5f
            gx
        }

        val targetCS = if (progressMs > effectiveEndTimeMs) 1f else 0f
        val targetSS = if (progressMs in lineStartTime..effectiveEndTimeMs) 1f else 0f

        LaunchedEffect(targetGX) {
            if (animState.isFirstRun) {
                animState.globalX.snapTo(targetGX)
            } else if (kotlin.math.abs(animState.globalX.value - targetGX) > totalWidth * 0.3f) {
                animState.globalX.snapTo(targetGX)
            } else {
                animState.globalX.animateTo(
                    targetGX,
                    spring(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy)
                )
            }
        }

        LaunchedEffect(targetCS) {
            if (animState.isFirstRun) {
                animState.colorState.snapTo(targetCS)
            } else {
                animState.colorState.animateTo(
                    targetCS,
                    spring(stiffness = 400f, dampingRatio = Spring.DampingRatioNoBouncy)
                )
            }
        }

        LaunchedEffect(targetSS) {
            if (animState.isFirstRun) {
                animState.simpleState.snapTo(targetSS)
            } else {
                animState.simpleState.animateTo(
                    targetSS,
                    spring(stiffness = 200f, dampingRatio = Spring.DampingRatioNoBouncy)
                )
            }
        }

        LaunchedEffect(Unit) { animState.isFirstRun = false }

        val sylOffsetToWord = remember(reconstructedWords, alignedSyllables) {
            buildMap {
                for (word in reconstructedWords) {
                    for (s in word.syllables) put(s.startOffset, word)
                }
            }
        }

         val growableSylOffsets = remember(clusters, alignedSyllables) {
            buildSet {
                for (vc in clusters) {
                    if (!vc.isHeavy) continue
                    for (s in alignedSyllables) {
                        if (s.startOffset > vc.start) break
                        if (vc.start >= s.startOffset && vc.end <= s.endOffset) {
                            add(s.startOffset); break
                        }
                    }
                }
            }
        }

        alignedSyllables.forEachIndexed { sylIdx, as_ ->
            val sylStartMs = (as_.syllable.startTime * 1000).toLong()
            val sylEndMs   = (as_.syllable.endTime   * 1000).toLong()
            val word = sylOffsetToWord[as_.startOffset]
            val isGrowableSyl = word != null && as_.startOffset in growableSylOffsets
            val liftStart = if (isGrowableSyl) word!!.wordStartTimeMs else sylStartMs
            val liftEnd   = if (isGrowableSyl) word!!.wordEndTimeMs   else sylEndMs
            val targetElev = if (isActiveLine && progressMs >= liftStart) -elevationAmount else 0f
            val elevAnim = remember(sylIdx) { animState.elevationFor(sylIdx) }
            LaunchedEffect(targetElev) {
                elevAnim.animateTo(
                    targetElev,
                    tween(durationMillis = 1000, easing = FastOutSlowInEasing)
                )
            }
        }

        val clusterGrowStates: List<State<Float>> = remember(clusters) {
            clusters.indices.map { idx -> animState.growAnimFor(idx).asState() }
        }

        val heavyWordKeys = remember(clusters) {
            clusters.filter { it.isHeavy }.map { it.wordStartMs }.distinct()
        }

        heavyWordKeys.forEach { wordStartMs ->
            val wordClusterIndices = remember(clusters, wordStartMs) {
                clusters.indices.filter { clusters[it].isHeavy && clusters[it].wordStartMs == wordStartMs }
            }
            val wordTriggered = isActiveLine && progressMs >= wordStartMs

            LaunchedEffect(isActiveLine, wordTriggered) {
                if (!wordTriggered) {
                    wordClusterIndices.forEach { idx -> animState.growAnimFor(idx).snapTo(0f) }
                } else {
                    coroutineScope {
                        wordClusterIndices.forEach { idx ->
                            val vc = clusters[idx]
                            val growDuration = maxOf(1L, ((vc.wordEndMs - vc.wordStartMs) * 1.2f).toLong())
                            launch {
                                delay(vc.charDelayMs)
                                animState.growAnimFor(idx).animateTo(
                                    1f,
                                    tween(durationMillis = growDuration.toInt(), easing = LinearEasing)
                                )
                            }
                        }
                    }
                }
            }
        }

        val drawsBuffer = remember(clusters) { Array(clusters.size) { ClusterDraw(clusters[it], 1f, 0f, 0f, 0f, 0f) } }

        val curGX by animState.globalX.asState()
        val curColorState by animState.colorState.asState()
        val curSimpleState by animState.simpleState.asState()

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val extraPx = extraPaddingPx.toInt()
                    val originalHeight = textLayoutResult.size.height
                    val newConstraints = if (constraints.hasBoundedWidth) {
                        constraints.copy(
                            minWidth = (constraints.minWidth + extraPx * 2).coerceAtLeast(0),
                            maxWidth = constraints.maxWidth + extraPx * 2,
                            minHeight = originalHeight + extraPx * 2,
                            maxHeight = originalHeight + extraPx * 2
                        )
                    } else {
                        constraints.copy(
                            minHeight = originalHeight + extraPx * 2,
                            maxHeight = originalHeight + extraPx * 2
                        )
                    }
                    val placeable = measurable.measure(newConstraints)
                    val originalWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width - extraPx * 2
                    layout(originalWidth, originalHeight) {
                        placeable.placeRelative(-extraPx, -extraPx)
                    }
                }
                .graphicsLayer {
                    clip = false
                    compositingStrategy = CompositingStrategy.Offscreen
                }
        ) {
            val pastColor = lerp(expressiveAccent, expressiveAccent.copy(alpha = 0.5f), curColorState)
            val unlitColor = expressiveAccent.copy(alpha = 0.15f)

            clusters.forEachIndexed { idx, vc ->
                val cd = drawsBuffer[idx]
                cd.vc = vc
                val growFraction = clusterGrowStates[idx].value
                val sylIdx = clusterSylIndexMap[idx]
                val elevValue = animState.elevationFor(sylIdx).value

                var scale = 1.0f; var shift = 0f; var glowAlpha = 0f; var translateY = 0f

                if (vc.isHeavy && growFraction > 0f && !vc.disableScale) {
                    val p = growFraction

                    val peakP = 0.27f
                    val scalePeak: Float
                    val yPeak: Float

                    if (p <= peakP) {
                        val t = p / peakP
                        val eased = (1f - cos(PI * t).toFloat()) / 2f
                        scalePeak = 1.0f + (vc.charMaxScale - 1.0f) * eased
                        yPeak = vc.charTranslateYPeak / 100f * fontSizePx * eased
                    } else {
                        val t = (p - peakP) / (1f - peakP)
                        val eased = 1f - (1f - t) * (1f - t)
                        scalePeak = vc.charMaxScale + (1.0f - vc.charMaxScale) * eased
                        val yPeakPx = vc.charTranslateYPeak / 100f * fontSizePx
                        yPeak = yPeakPx * (1f - eased)
                    }

                    scale = scalePeak
                    translateY = yPeak

                    val spreadT = if (p <= peakP) p / peakP else 1f - ((p - peakP) / (1f - peakP))
                    shift = vc.normX * (fontSizePx * 0.125f * vc.intensity) * spreadT
                    glowAlpha = (vc.charShadowIntensity * spreadT).coerceIn(0f, 1f)
                } else if (vc.isHeavy && growFraction > 0f && vc.disableScale) {
                    val p = growFraction
                    val glowT = if (p <= 0.27f) p / 0.27f else 1f - ((p - 0.27f) / 0.73f)
                    glowAlpha = (vc.charShadowIntensity * glowT).coerceIn(0f, 1f)
                }

                cd.scale = scale
                cd.shift = shift
                cd.glowAlpha = glowAlpha
                cd.drawX = vc.x + shift
                cd.drawY = vc.y + elevValue + translateY
            }

            for (cd in drawsBuffer) {
                if (cd.glowAlpha > 0.01f) {
                    val shadow = Shadow(
                        color = expressiveAccent.copy(alpha = cd.glowAlpha),
                        offset = Offset.Zero,
                        blurRadius = shadowBlurRadius * cd.glowAlpha * 2f
                    )
                    withTransform({
                        if (cd.scale != 1.0f) scale(cd.scale, cd.scale, pivot = Offset(cd.drawX + extraPaddingPx + cd.vc.width / 2f, cd.drawY + extraPaddingPx))
                    }) {
                        drawText(
                            textLayoutResult = cd.vc.subLayout,
                            topLeft = Offset(cd.drawX + extraPaddingPx, cd.drawY + extraPaddingPx),
                            color = expressiveAccent.copy(alpha = 0f),
                            shadow = shadow
                        )
                    }
                }
            }

            for (cd in drawsBuffer) {
                val vc = cd.vc
                val ll = vc.lineLeft
                val lgs = lineStarts[vc.lineIdx]
                val lw = lineWidths[vc.lineIdx]
                val lge = lgs + lw

                withTransform({
                    if (cd.scale != 1.0f) scale(cd.scale, cd.scale, pivot = Offset(cd.drawX + extraPaddingPx + vc.width / 2f, cd.drawY + extraPaddingPx))
                }) {
                    if (!isActiveLine) {
                        val c = lerp(lineColor, expressiveAccent, curSimpleState.coerceIn(0f, 1f))
                        drawText(textLayoutResult = vc.subLayout, topLeft = Offset(cd.drawX + extraPaddingPx, cd.drawY + extraPaddingPx), color = c)
                    } else {
                        if (curGX >= lge + gradientWidth) {
                            drawText(textLayoutResult = vc.subLayout, topLeft = Offset(cd.drawX + extraPaddingPx, cd.drawY + extraPaddingPx), brush = SolidColor(pastColor))
                        } else if (curGX <= lgs - gradientWidth) {
                            drawText(textLayoutResult = vc.subLayout, topLeft = Offset(cd.drawX + extraPaddingPx, cd.drawY + extraPaddingPx), brush = SolidColor(unlitColor))
                        } else {
                            val localX = curGX - lgs
                            val progress = (localX / lw).coerceIn(0f, 1f)
                            val translate = (ll - gradientWidth) + (lw + gradientWidth) * progress
                            val startX = translate - cd.drawX
                            val brush = Brush.linearGradient(
                                0.0f to expressiveAccent, 0.1f to expressiveAccent,
                                0.9f to unlitColor, 1.0f to unlitColor,
                                start = Offset(startX, 0f), end = Offset(startX + gradientWidth, 0f)
                            )
                            drawText(textLayoutResult = vc.subLayout, topLeft = Offset(cd.drawX + extraPaddingPx, cd.drawY + extraPaddingPx), brush = brush)
                        }
                    }
                }
            }
        }
    }
}