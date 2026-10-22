/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics.words

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import com.metrolist.shared.model.WordTimestamp

internal data class RomanizedWordCluster(
    val wordIndex: Int,
    val startIndex: Int,
    val endIndex: Int,
    val romanText: String,
    val lineIdx: Int,
    val wordStartMs: Long,
    val wordEndMs: Long,
    val originalCanvasX: Float,
    val subLayout: TextLayoutResult,
    val romanWidth: Float =
        maxOf(
            subLayout.size.width.toFloat(),
            if (subLayout.layoutInput.text.isNotEmpty()) {
                subLayout.getHorizontalPosition(subLayout.layoutInput.text.length, true)
            } else {
                0f
            },
        ),
)

@Composable
internal fun rememberFormattedMainText(
    mainText: String,
    words: List<WordTimestamp>,
    romanizedWords: List<WordTimestamp>?,
    romanizedText: String?,
    showSyllableRomanization: Boolean,
    lyricStyle: TextStyle,
    textMeasurer: TextMeasurer,
    widthPx: Int,
): String {
    val density = LocalDensity.current
    val fontSizePx = remember(lyricStyle) { with(density) { lyricStyle.fontSize.toPx() } }

    return remember(
        mainText,
        words,
        romanizedWords,
        romanizedText,
        showSyllableRomanization,
        lyricStyle,
        textMeasurer,
        widthPx,
        fontSizePx,
    ) {
        if (!showSyllableRomanization || widthPx <= 0 || isRtlText(mainText) || mainText.isBlank()) {
            return@remember mainText
        }

        buildFormattedMainText(
            mainText = mainText,
            words = words,
            romanizedWords = romanizedWords,
            romanizedText = romanizedText,
            lyricStyle = lyricStyle,
            textMeasurer = textMeasurer,
            widthPx = widthPx,
            fontSizePx = fontSizePx,
        )
    }
}

fun buildFormattedMainText(
    mainText: String,
    words: List<WordTimestamp>,
    romanizedWords: List<WordTimestamp>?,
    romanizedText: String?,
    lyricStyle: TextStyle,
    textMeasurer: TextMeasurer,
    widthPx: Int,
    fontSizePx: Float,
): String {
    if (mainText.isEmpty() || widthPx <= 0) return mainText

    val alignedSyllables = alignSyllablesForFormatting(words, mainText)
    if (alignedSyllables.isEmpty()) return mainText

    val romStyle =
        lyricStyle.copy(
            fontSize = (lyricStyle.fontSize.value * 0.7f).sp,
            fontWeight = lyricStyle.fontWeight ?: FontWeight.SemiBold,
            letterSpacing = 0.sp,
            textAlign = TextAlign.Start,
        )

    val unconstrainedResult =
        textMeasurer.measure(
            text = AnnotatedString(mainText),
            style = lyricStyle,
            constraints = Constraints(),
        )

    val romanClusters =
        buildRomanizedWordClusters(
            alignedSyllables = alignedSyllables,
            romanizedWords = romanizedWords,
            romanizedText = romanizedText,
            mainText = mainText,
            textLayoutResult = unconstrainedResult,
            textMeasurer = textMeasurer,
            romStyle = romStyle,
        )

    if (romanClusters.isEmpty()) return mainText

    val clusterMap = romanClusters.associateBy { it.wordIndex }

    val sylSlotWidths = FloatArray(alignedSyllables.size)
    for ((sylIdx, syl) in alignedSyllables.withIndex()) {
        val cluster = clusterMap[sylIdx]
        val startX = unconstrainedResult.getHorizontalPosition(syl.startOffset.coerceIn(0, mainText.length), true)
        val endX = unconstrainedResult.getHorizontalPosition(syl.endOffset.coerceIn(0, mainText.length), true)
        val mainWidth = maxOf(1f, endX - startX)
        val romWidth = cluster?.romanWidth ?: 0f
        sylSlotWidths[sylIdx] = maxOf(mainWidth, romWidth)
    }

    val breakIndices = mutableListOf<Int>()
    val spaceReplaced = mutableSetOf<Int>()

    var currentLineSlotSum = 0f
    var syllablesOnCurrentLine = 0
    var currentLineStartOffset = 0

    for ((sylIdx, syl) in alignedSyllables.withIndex()) {
        val slotW = sylSlotWidths[sylIdx]
        val prevSyl = alignedSyllables.getOrNull(sylIdx - 1)

        if (prevSyl != null) {
            val gapText =
                mainText.substring(
                    prevSyl.endOffset.coerceIn(0, mainText.length),
                    syl.startOffset.coerceIn(0, mainText.length),
                )
            if (gapText.contains('\n')) {
                currentLineSlotSum = 0f
                syllablesOnCurrentLine = 0
                currentLineStartOffset = syl.startOffset.coerceIn(0, mainText.length)
            } else {
                val gapStart =
                    unconstrainedResult.getHorizontalPosition(prevSyl.endOffset.coerceIn(0, mainText.length), true)
                val gapEnd =
                    unconstrainedResult.getHorizontalPosition(syl.startOffset.coerceIn(0, mainText.length), true)
                val gapW = maxOf(0f, gapEnd - gapStart)
                currentLineSlotSum += gapW
            }
        }

        val breakThreshold = widthPx - fontSizePx * 0.1f
        if (syllablesOnCurrentLine > 0 && currentLineSlotSum + slotW > breakThreshold) {
            val rawBreakAt = syl.startOffset.coerceIn(0, mainText.length)
            val breakAt = findSafeBreakOffset(mainText, rawBreakAt, currentLineStartOffset)
            if (breakAt != null && breakAt > 0) {
                breakIndices.add(breakAt)
                if (mainText.getOrNull(breakAt - 1) == ' ') {
                    spaceReplaced.add(breakAt - 1)
                }
                currentLineStartOffset = breakAt
                currentLineSlotSum = slotW
                syllablesOnCurrentLine = 1
            } else {
                currentLineSlotSum += slotW
                syllablesOnCurrentLine++
            }
        } else {
            currentLineSlotSum += slotW
            syllablesOnCurrentLine++
        }
    }

    if (breakIndices.isEmpty()) return mainText

    val sb = StringBuilder()
    var prev = 0
    for (bIdx in breakIndices) {
        val safeBIdx = bIdx.coerceIn(0, mainText.length)
        val safePrev = prev.coerceIn(0, mainText.length)
        if (safeBIdx > safePrev) {
            val spaceIdx = safeBIdx - 1
            if (spaceReplaced.contains(spaceIdx) && spaceIdx in 0 until mainText.length && mainText[spaceIdx] == ' ') {
                sb.append(mainText.substring(safePrev, spaceIdx))
                sb.append('\n')
                prev = safeBIdx
            } else {
                sb.append(mainText.substring(safePrev, safeBIdx))
                sb.append('\n')
                prev = safeBIdx
            }
        }
    }
    val finalPrev = prev.coerceIn(0, mainText.length)
    if (finalPrev < mainText.length) {
        sb.append(mainText.substring(finalPrev))
    }

    return sb.toString()
}

internal fun alignSyllablesForFormatting(
    words: List<WordTimestamp>,
    mainText: String,
): List<AlignedSyllable> {
    val strippedToOriginal = ArrayList<Int>(mainText.length + 1)
    val strippedBuilder = StringBuilder(mainText.length)
    for (i in mainText.indices) {
        val c = mainText[i]
        if (!c.isBidiOrInvisible()) {
            strippedBuilder.append(c)
            strippedToOriginal.add(i)
        }
    }
    strippedToOriginal.add(mainText.length)
    val strippedMain = strippedBuilder.toString()

    var searchIdx = 0
    val totalSylLen = words.sumOf { it.text.stripBidiControls().length }.coerceAtLeast(1)
    return words.mapIndexed { _, syl ->
        val sylText = syl.text.stripBidiControls()
        val found = if (sylText.isEmpty()) -1 else strippedMain.indexOf(sylText, searchIdx, ignoreCase = true)
        val si: Int
        val ei: Int
        if (found != -1) {
            si = strippedToOriginal[found]
            ei = strippedToOriginal[(found + sylText.length).coerceAtMost(strippedToOriginal.size - 1)]
            searchIdx = found + sylText.length
        } else {
            val fallbackStripped = searchIdx.coerceAtMost(strippedMain.length)
            val propLen = kotlin.math.max(1, ((sylText.length.toDouble() / totalSylLen) * strippedMain.length).toInt())
            val endStripped = (fallbackStripped + propLen).coerceAtMost(strippedMain.length)
            si = strippedToOriginal[fallbackStripped.coerceAtMost(strippedToOriginal.size - 1)]
            ei = strippedToOriginal[endStripped.coerceAtMost(strippedToOriginal.size - 1)]
            searchIdx = endStripped
        }
        AlignedSyllable(syl, si, ei)
    }
}

private fun isCJKChar(c: Char): Boolean {
    val cp = c.code
    return cp in 0x4E00..0x9FFF || cp in 0x3400..0x4DBF || cp in 0x3040..0x309F || cp in 0x30A0..0x30FF || cp in 0xAC00..0xD7AF
}

private fun isProhibitedLineStart(c: Char): Boolean =
    when (c) {
        '、', '。', '！', '？', ')', ']', '}', '”', '’', '…', '—',
        ' ', ' ', '』', '」', '≫', ' ', ' ', '＞', '›', '〕', '〛',
        ',', '.', '!', '?', ':', ';',
        -> true

        else -> false
    }

private fun findSafeBreakOffset(
    mainText: String,
    rawBreakAt: Int,
    lineStartOffset: Int,
): Int? {
    if (rawBreakAt <= lineStartOffset || rawBreakAt > mainText.length) return null

    val before = mainText.getOrNull(rawBreakAt - 1)
    val at = mainText.getOrNull(rawBreakAt)

    val atCjkBoundary =
        (before == null || before == ' ' || isCJKChar(before)) &&
            (at == null || at == ' ' || isCJKChar(at) || before?.let { isCJKChar(it) } == true)

    var candidate = rawBreakAt
    if (!atCjkBoundary) {
        var i = rawBreakAt
        while (i > lineStartOffset) {
            val c = mainText[i - 1]
            val next = mainText.getOrNull(i)
            if (c == ' ' || isCJKChar(c) || (next != null && isCJKChar(next))) {
                candidate = i
                break
            }
            i--
        }
        if (i <= lineStartOffset) return null
    }

    while (candidate > lineStartOffset && mainText.getOrNull(candidate)?.let { isProhibitedLineStart(it) } == true) {
        candidate--
        while (candidate > lineStartOffset &&
            !(mainText[candidate - 1] == ' ' || isCJKChar(mainText[candidate - 1]))
        ) {
            candidate--
        }
    }

    return if (candidate > lineStartOffset) candidate else null
}

@Composable
internal fun rememberRomanClusters(
    showSyllableRomanization: Boolean,
    alignedSyllables: List<AlignedSyllable>,
    romanizedWords: List<WordTimestamp>?,
    romanizedText: String?,
    mainText: String,
    textLayoutResult: TextLayoutResult,
    textMeasurer: TextMeasurer,
    lyricStyle: TextStyle,
    expressiveAccent: Color = Color.Unspecified,
): List<RomanizedWordCluster> {
    val romStyle =
        remember(lyricStyle, expressiveAccent) {
            lyricStyle.copy(
                fontSize = (lyricStyle.fontSize.value * 0.7f).sp,
                fontWeight = lyricStyle.fontWeight ?: FontWeight.SemiBold,
                letterSpacing = 0.sp,
                textAlign = TextAlign.Start,
                color = if (expressiveAccent != Color.Unspecified) expressiveAccent else lyricStyle.color,
            )
        }
    return remember(
        alignedSyllables,
        romanizedWords,
        romanizedText,
        mainText,
        textLayoutResult,
        textMeasurer,
        romStyle,
        showSyllableRomanization,
    ) {
        if (showSyllableRomanization && !isRtlText(mainText)) {
            buildRomanizedWordClusters(
                alignedSyllables = alignedSyllables,
                romanizedWords = romanizedWords,
                romanizedText = romanizedText,
                mainText = mainText,
                textLayoutResult = textLayoutResult,
                textMeasurer = textMeasurer,
                romStyle = romStyle,
            )
        } else {
            emptyList()
        }
    }
}

internal class CharPositionMaps(
    val charXMap: FloatArray,
    val romanStartShift: FloatArray,
    val lineTotalExtra: FloatArray,
)

@Composable
internal fun rememberCharXMap(
    mainText: String,
    textLayoutResult: TextLayoutResult,
    lineCount: Int,
    lineIsRtl: BooleanArray,
    lineStarts: FloatArray,
    alignedSyllables: List<AlignedSyllable>,
    romanClusters: List<RomanizedWordCluster>,
    alignment: TextAlign,
    fontSizePx: Float,
): CharPositionMaps =
    remember(
        mainText,
        textLayoutResult,
        lineCount,
        lineIsRtl.contentHashCode(),
        lineStarts.contentHashCode(),
        alignedSyllables,
        romanClusters,
        alignment,
        fontSizePx,
    ) {
        val charXMap =
            buildCharXMap(
                mainText = mainText,
                textLayoutResult = textLayoutResult,
                lineCount = lineCount,
                lineIsRtl = lineIsRtl,
                lineStarts = lineStarts,
            )
        val (romanStartShift, lineTotalExtra) =
            buildRomanStartShift(
                mainText = mainText,
                charXMap = charXMap,
                textLayoutResult = textLayoutResult,
                lineCount = lineCount,
                alignedSyllables = alignedSyllables,
                romanClusters = romanClusters,
                alignment = alignment,
                fontSizePx = fontSizePx,
            )
        CharPositionMaps(charXMap, romanStartShift, lineTotalExtra)
    }

internal fun buildCharXMap(
    mainText: String,
    textLayoutResult: TextLayoutResult,
    lineCount: Int,
    lineIsRtl: BooleanArray,
    lineStarts: FloatArray,
): FloatArray =
    FloatArray(mainText.length + 1) { i ->
        val idx = minOf(i, maxOf(0, mainText.length - 1))
        val li = textLayoutResult.getLineForOffset(idx)
        val h = textLayoutResult.getHorizontalPosition(minOf(i, mainText.length), true)
        val local = if (lineIsRtl[li]) textLayoutResult.getLineRight(li) - h else h - textLayoutResult.getLineLeft(li)
        lineStarts[li] + local
    }

internal fun buildRomanStartShift(
    mainText: String,
    charXMap: FloatArray,
    textLayoutResult: TextLayoutResult,
    lineCount: Int,
    alignedSyllables: List<AlignedSyllable>,
    romanClusters: List<RomanizedWordCluster>,
    alignment: TextAlign,
    fontSizePx: Float,
): Pair<FloatArray, FloatArray> {
    val shiftByWordIndex = FloatArray(romanClusters.size + alignedSyllables.size)
    val lineTotalExtra = FloatArray(lineCount)
    if (romanClusters.isEmpty()) return shiftByWordIndex to lineTotalExtra

    val clusterMap = romanClusters.associateBy { it.wordIndex }
    var runningShift = 0f
    var currentLine = -1

    for ((sylIdx, syl) in alignedSyllables.withIndex()) {
        val li = textLayoutResult.getLineForOffset(syl.startOffset.coerceIn(0, maxOf(0, mainText.length - 1)))
        if (li != currentLine) {
            currentLine = li
            runningShift = 0f
        }

        if (sylIdx < shiftByWordIndex.size) {
            shiftByWordIndex[sylIdx] = runningShift
        }

        val cluster = clusterMap[sylIdx] ?: continue
        val sylEndLine = textLayoutResult.getLineForOffset(minOf(syl.endOffset, maxOf(0, mainText.length - 1)))
        val lineEndOff = textLayoutResult.getLineEnd(li, visibleEnd = true)

        val startX = charXMap[syl.startOffset.coerceIn(0, charXMap.size - 1)]
        val endX =
            if (li == sylEndLine) {
                charXMap[syl.endOffset.coerceIn(0, charXMap.size - 1)]
            } else {
                charXMap[lineEndOff.coerceIn(0, charXMap.size - 1)]
            }
        val mainWidth = maxOf(1f, endX - startX)
        val romWidth = cluster.romanWidth

        if (romWidth > mainWidth) {
            val extra = romWidth - mainWidth
            runningShift += extra
            lineTotalExtra[li] += extra
        }
    }

    if (alignment == TextAlign.Center || alignment == TextAlign.End || alignment == TextAlign.Right) {
        for (idx in shiftByWordIndex.indices) {
            val syl = alignedSyllables.getOrNull(idx) ?: continue
            val li = textLayoutResult.getLineForOffset(syl.startOffset.coerceIn(0, maxOf(0, mainText.length - 1)))
            val totalExtra = lineTotalExtra.getOrElse(li) { 0f }
            val correction = if (alignment == TextAlign.Center) totalExtra / 2f else totalExtra
            shiftByWordIndex[idx] -= correction
        }
    }

    return shiftByWordIndex to lineTotalExtra
}

internal fun calculateGapShift(
    syllableIndex: Int,
    romanStartShift: FloatArray,
): Float {
    if (syllableIndex < 0 || syllableIndex >= romanStartShift.size) return 0f
    return romanStartShift[syllableIndex]
}

internal fun buildRomanizedWordClusters(
    alignedSyllables: List<AlignedSyllable>,
    romanizedWords: List<WordTimestamp>?,
    romanizedText: String?,
    mainText: String,
    textLayoutResult: TextLayoutResult,
    textMeasurer: TextMeasurer,
    romStyle: TextStyle,
): List<RomanizedWordCluster> {
    if (alignedSyllables.isEmpty() || romanizedWords.isNullOrEmpty()) return emptyList()

    val cleanMainText = mainText.stripBidiControls().trim()
    val cleanRomanText = romanizedText?.stripBidiControls()?.trim()

    if (cleanRomanText != null && cleanRomanText.equals(cleanMainText, ignoreCase = true)) return emptyList()

    val rWords = romanizedWords.filter { !it.isBackground }
    val sylRomanData: List<Triple<String, Long, Long>> =
        alignedSyllables.mapIndexed { i, syl ->
            val rw = rWords.getOrNull(i)
            if (rw != null) {
                val sMs = kotlin.math.round(rw.startTime * 1000).toLong()
                val eMs = kotlin.math.round(rw.endTime * 1000).toLong()
                val text = romanizedSyllableText(rw, syl.syllable.hasTrailingSpace)
                Triple(text, sMs, eMs)
            } else {
                val sMs = kotlin.math.round(syl.syllable.startTime * 1000).toLong()
                val eMs = kotlin.math.round(syl.syllable.endTime * 1000).toLong()
                Triple("", sMs, eMs)
            }
        }

    val assembledRoman = sylRomanData.joinToString("") { it.first }.stripBidiControls().trim()
    if (assembledRoman.isBlank() || assembledRoman.equals(cleanMainText, ignoreCase = true)) {
        return emptyList()
    }

    val result = mutableListOf<RomanizedWordCluster>()
    alignedSyllables.forEachIndexed { idx, syl ->
        val item = sylRomanData.getOrNull(idx) ?: return@forEachIndexed
        val text = item.first
        if (text.isNotBlank()) {
            val li = textLayoutResult.getLineForOffset(syl.startOffset.coerceIn(0, maxOf(0, mainText.length - 1)))
            val subLayout =
                textMeasurer.measure(
                    text = AnnotatedString(text),
                    style = romStyle,
                    constraints = Constraints(),
                    skipCache = false,
                )
            result.add(
                RomanizedWordCluster(
                    wordIndex = idx,
                    startIndex = syl.startOffset,
                    endIndex = syl.endOffset,
                    romanText = text,
                    lineIdx = li,
                    wordStartMs = item.second,
                    wordEndMs = item.third,
                    originalCanvasX = textLayoutResult.getHorizontalPosition(syl.startOffset, true),
                    subLayout = subLayout,
                ),
            )
        }
    }
    return result
}

internal fun romanizedSyllableText(
    word: WordTimestamp,
    hasMainTrailingSpace: Boolean,
): String =
    word.text.stripBidiControls() +
        if (word.hasTrailingSpace || hasMainTrailingSpace) " " else ""

internal fun groupRomanClustersByLine(
    romanClusters: List<RomanizedWordCluster>,
    lineCount: Int,
): Array<List<RomanizedWordCluster>> {
    if (romanClusters.isEmpty()) return emptyArray()
    val sorted = romanClusters.sortedBy { it.wordIndex }
    return Array(lineCount) { li -> sorted.filter { it.lineIdx == li } }
}

/**
 * Everything about one line of romanized clusters that does not depend on playback position:
 * draw positions, main-text spans, local wipe ranges and the baseline Y.
 */
internal class RomanLineStatics(
    val clusters: List<RomanizedWordCluster>,
    val drawX: FloatArray,
    val mainStart: FloatArray,
    val mainEnd: FloatArray,
    val localStart: FloatArray,
    val localEnd: FloatArray,
    val romWidth: FloatArray,
    val firstMainStart: Float,
    val lastMainEnd: Float,
    val lastRomEnd: Float,
    val y: Float,
    val hasWordIndex: BooleanArray,
)

internal class RomanStatics(
    val lines: Array<RomanLineStatics?>,
    val extraPaddingPx: Float,
) {
    val isEmpty: Boolean get() = lines.none { it != null }
}

internal fun buildRomanStatics(
    romanLines: Array<List<RomanizedWordCluster>>,
    charXMap: FloatArray,
    romanStartShift: FloatArray,
    lineBaselines: FloatArray,
    lineBottoms: FloatArray,
    lineLefts: FloatArray,
    lineStarts: FloatArray,
    lineCount: Int,
    fontSizePx: Float,
    lineExtraHeight: Float,
    totalWidth: Float,
    extraPaddingPx: Float,
): RomanStatics {
    fun getX(offset: Int): Float {
        if (offset < 0) return 0f
        if (offset >= charXMap.size) return totalWidth
        return charXMap[offset]
    }

    fun mainX(index: Int): Float = charXMap.getOrElse(index.coerceIn(0, maxOf(0, charXMap.size - 1))) { 0f }

    fun getShift(wordIndex: Int): Float = romanStartShift.getOrElse(wordIndex) { 0f }

    val count = minOf(lineCount, romanLines.size)
    val lines =
        Array<RomanLineStatics?>(count) { li ->
            val cs = romanLines[li]
            if (cs.isEmpty()) return@Array null
            val lineLeft = lineLefts.getOrElse(li) { 0f }
            val lineStart = lineStarts.getOrElse(li) { 0f }
            val n = cs.size
            val drawX = FloatArray(n)
            val mainStart = FloatArray(n)
            val mainEnd = FloatArray(n)
            val romWidth = FloatArray(n)
            var maxWordIdx = 0
            for (i in 0 until n) {
                val c = cs[i]
                drawX[i] = getX(c.startIndex) - lineStart + lineLeft + getShift(c.wordIndex)
                mainStart[i] = mainX(c.startIndex)
                mainEnd[i] = mainX(c.endIndex)
                romWidth[i] = c.romanWidth
                if (c.wordIndex > maxWordIdx) maxWordIdx = c.wordIndex
            }
            val firstRomX = drawX[0]
            val localStart = FloatArray(n) { drawX[it] - firstRomX }
            val localEnd = FloatArray(n) { localStart[it] + romWidth[it] }
            val hasWordIndex = BooleanArray(maxWordIdx + 1)
            for (c in cs) if (c.wordIndex >= 0) hasWordIndex[c.wordIndex] = true
            val baseLineBottom = lineBottoms.getOrNull(li) ?: (lineBaselines[li] + fontSizePx * 0.25f)
            RomanLineStatics(
                clusters = cs,
                drawX = drawX,
                mainStart = mainStart,
                mainEnd = mainEnd,
                localStart = localStart,
                localEnd = localEnd,
                romWidth = romWidth,
                firstMainStart = mainStart[0],
                lastMainEnd = mainEnd[n - 1],
                lastRomEnd = localEnd[n - 1],
                y = baseLineBottom + li * lineExtraHeight + fontSizePx * 0.08f,
                hasWordIndex = hasWordIndex,
            )
        }
    return RomanStatics(lines, extraPaddingPx)
}

internal fun DrawScope.drawRomanizedWordClusters(
    romanStatics: RomanStatics,
    isActiveLine: Boolean,
    activeSylIdx: Int,
    activeLineIdx: Int,
    curGX: Float,
    isActiveSylLastOfLine: Boolean,
    activeSylProgress: Float,
    gradientWidth: Float,
    pastBrush: Brush,
    unlitBrush: Brush,
    litColor: Color,
    unlitColor: Color,
    lineColor: Color = Color.Unspecified,
    curSimpleState: Float = 0f,
    expressiveAccent: Color = litColor,
) {
    val lines = romanStatics.lines
    if (lines.isEmpty()) return

    val pad = romanStatics.extraPaddingPx
    val halfGradientWidth = gradientWidth / 2f
    val clearShadow = LyricsClearShadow
    val inactiveBrush =
        if (!isActiveLine) SolidColor(lerp(lineColor, expressiveAccent, curSimpleState.coerceIn(0f, 1f))) else null

    for (li in lines.indices) {
        val line = lines[li] ?: continue
        val cs = line.clusters
        val n = cs.size
        val topY = line.y + pad

        if (inactiveBrush != null) {
            for (i in 0 until n) {
                drawText(
                    textLayoutResult = cs[i].subLayout,
                    topLeft = Offset(line.drawX[i] + pad, topY),
                    brush = inactiveBrush,
                    shadow = clearShadow,
                )
            }
            continue
        }

        val isLineInPast = activeLineIdx != -1 && li < activeLineIdx
        val isLineInFuture = activeLineIdx != -1 && li > activeLineIdx

        val curRomGX: Float =
            when {
                isLineInPast -> {
                    Float.MAX_VALUE
                }

                isLineInFuture || activeSylIdx == -1 -> {
                    -gradientWidth * 2f
                }

                curGX <= line.firstMainStart -> {
                    curGX - line.firstMainStart
                }

                curGX >= line.lastMainEnd -> {
                    line.lastRomEnd + (curGX - line.lastMainEnd)
                }

                else -> {
                    var computedX = 0f
                    var found = false
                    for (i in 0 until n) {
                        val sStart = line.mainStart[i]
                        val sEnd = line.mainEnd[i]
                        if (curGX in sStart..sEnd) {
                            val prog = (curGX - sStart) / maxOf(1f, sEnd - sStart)
                            computedX = line.localStart[i] + prog * line.romWidth[i]
                            found = true
                            break
                        }
                        if (i < n - 1) {
                            val nextStart = line.mainStart[i + 1]
                            if (curGX in sEnd..nextStart) {
                                val gapProg = (curGX - sEnd) / maxOf(1f, nextStart - sEnd)
                                val romEnd = line.localEnd[i]
                                computedX = romEnd + gapProg * (line.localStart[i + 1] - romEnd)
                                found = true
                                break
                            }
                        }
                    }
                    if (found) computedX else (curGX - line.firstMainStart)
                }
            }

        val activeWordInLine =
            activeSylIdx >= 0 && activeSylIdx < line.hasWordIndex.size && line.hasWordIndex[activeSylIdx]
        val brushShift =
            if ((li == activeLineIdx || activeWordInLine) && isActiveSylLastOfLine) {
                activeSylProgress * halfGradientWidth
            } else {
                0f
            }
        val localX = curRomGX + brushShift

        for (i in 0 until n) {
            val topLeft = Offset(line.drawX[i] + pad, topY)
            val localStart = line.localStart[i]
            val localEnd = line.localEnd[i]

            if (localX >= localEnd + halfGradientWidth) {
                drawText(textLayoutResult = cs[i].subLayout, topLeft = topLeft, brush = pastBrush, shadow = clearShadow)
            } else if (localX <= localStart - halfGradientWidth) {
                drawText(
                    textLayoutResult = cs[i].subLayout,
                    topLeft = topLeft,
                    brush = unlitBrush,
                    shadow = clearShadow,
                )
            } else {
                val relWiperX = localX - localStart
                val bandStartRel: Float
                val bandEndRel: Float
                if (localX < halfGradientWidth) {
                    val growProgress = (localX / halfGradientWidth).coerceIn(0f, 1f)
                    val growWidth = maxOf(0.1f, gradientWidth * growProgress)
                    bandStartRel = -localStart
                    bandEndRel = growWidth - localStart
                } else {
                    bandStartRel = relWiperX - halfGradientWidth
                    bandEndRel = relWiperX + halfGradientWidth
                }
                val brush =
                    Brush.linearGradient(
                        0.0f to litColor,
                        0.1f to litColor,
                        0.9f to unlitColor,
                        1.0f to unlitColor,
                        start = Offset(bandStartRel, 0f),
                        end = Offset(bandEndRel, 0f),
                    )
                drawText(textLayoutResult = cs[i].subLayout, topLeft = topLeft, brush = brush, shadow = clearShadow)
            }
        }
    }
}

internal object FixedMotionDurationScale : MotionDurationScale {
    override val scaleFactor: Float get() = 1f
}

internal val LyricsClearShadow = Shadow(color = Color.Transparent, offset = Offset.Zero, blurRadius = 0f)

internal fun DrawScope.drawWipeText(
    vc: VisualCluster,
    topLeft: Offset,
    isRtlLine: Boolean,
    lineStart: Float,
    lineWidth: Float,
    localStart: Float,
    localEnd: Float,
    activeSylIdx: Int,
    activeLineIdx: Int,
    curGX: Float,
    charXMap: FloatArray,
    isActiveSylLastOfLine: Boolean,
    activeSylProgress: Float,
    gradientWidth: Float,
    pastBrush: Brush,
    unlitBrush: Brush,
    litColor: Color,
    unlitColor: Color,
    wipe: WipeResult,
    shadow: Shadow = LyricsClearShadow,
) {
    computeWipe(
        vc = vc,
        isRtlLine = isRtlLine,
        lineStart = lineStart,
        lineWidth = lineWidth,
        localStart = localStart,
        localEnd = localEnd,
        activeSylIdx = activeSylIdx,
        activeLineIdx = activeLineIdx,
        curGX = curGX,
        isActiveSylLastOfLine = isActiveSylLastOfLine,
        activeSylProgress = activeSylProgress,
        gradientWidth = gradientWidth,
        out = wipe,
    )
    when (wipe.mode) {
        WIPE_PAST -> {
            drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, brush = pastBrush, shadow = shadow)
        }

        WIPE_UNLIT -> {
            drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, brush = unlitBrush, shadow = shadow)
        }

        else -> {
            val brush =
                Brush.linearGradient(
                    0.0f to litColor,
                    0.1f to litColor,
                    0.9f to unlitColor,
                    1.0f to unlitColor,
                    start = Offset(wipe.bandStart, 0f),
                    end = Offset(wipe.bandEnd, 0f),
                )
            drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, brush = brush, shadow = shadow)
        }
    }
}

internal fun wordEmphasisFraction(
    isActiveLine: Boolean,
    positionMs: Long,
    wordStartMs: Long,
    animatedFraction: Float,
): Float = if (isActiveLine && positionMs >= wordStartMs) animatedFraction else 0f

internal class LyricAnimationState {
    val globalX = Animatable(0f)
    val colorState = Animatable(0f)
    val simpleState = Animatable(0f)
    val elevations = mutableMapOf<Long, Animatable<Float, AnimationVector1D>>()
    val growAnimations = mutableMapOf<Int, Animatable<Float, AnimationVector1D>>()
    var isFirstRun = true

    fun elevationFor(key: Long): Animatable<Float, AnimationVector1D> = elevations.getOrPut(key) { Animatable(0f) }

    fun growAnimFor(index: Int): Animatable<Float, AnimationVector1D> = growAnimations.getOrPut(index) { Animatable(0f) }
}

internal fun packElevationKey(
    isHeavy: Boolean,
    value: Long,
): Long = (value shl 1) or (if (isHeavy) 1L else 0L)

internal class VisualCluster(
    val start: Int,
    val end: Int,
    var lineIdx: Int = 0,
    var x: Float = 0f,
    var y: Float = 0f,
    var width: Float = 0f,
    var isHeavy: Boolean = false,
    var disableScale: Boolean = false,
    var isRtl: Boolean = false,
    var isJoiningScript: Boolean = false,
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
    var syllableIndex: Int = -1,
)

internal class ClusterMeta(
    val start: Int,
    val end: Int,
    val lineIdx: Int,
    val x: Float,
    val y: Float,
    val width: Float,
) {
    var isHeavy: Boolean = false
    var disableScale: Boolean = false
    var isRtl: Boolean = false
    var isJoiningScript: Boolean = false
    var wordStartMs: Long = 0L
    var wordEndMs: Long = 0L
    var intensity: Float = 0f
    var normX: Float = 0f
    var charDelayMs: Long = 0L
    var charMaxScale: Float = 1.0f
    var charShadowIntensity: Float = 0f
    var charTranslateYPeak: Float = 0f
    var sharedElevationCenter: Float = -1f
}

internal data class ActiveSylInfo(
    val index: Int,
    val lineIdx: Int,
    val isLastOfLine: Boolean,
)

internal data class AlignedSyllable(
    val syllable: WordTimestamp,
    val startOffset: Int,
    val endOffset: Int,
)

internal class SyllableBounds(
    val startX: FloatArray,
    val endX: FloatArray,
)

internal fun buildSyllableBounds(
    alignedSyllables: List<AlignedSyllable>,
    charXMap: FloatArray,
    textLayoutResult: TextLayoutResult,
    formattedMainText: String,
): SyllableBounds {
    val n = alignedSyllables.size
    val startX = FloatArray(n)
    val endX = FloatArray(n)
    val maxLen = maxOf(0, formattedMainText.length - 1)

    fun gx(offset: Int): Float {
        if (offset < 0) return 0f
        return charXMap[offset.coerceIn(0, charXMap.size - 1)]
    }
    for (i in 0 until n) {
        val current = alignedSyllables[i]
        val currentLine = textLayoutResult.getLineForOffset(current.startOffset.coerceIn(0, maxLen))
        val startOff =
            if (i > 0) {
                val prev = alignedSyllables[i - 1]
                val prevLine = textLayoutResult.getLineForOffset(prev.endOffset.coerceIn(0, maxLen))
                if (prevLine == currentLine) prev.endOffset else current.startOffset
            } else {
                current.startOffset
            }
        startX[i] = gx(startOff)
        endX[i] = gx(current.endOffset)
    }
    return SyllableBounds(startX, endX)
}

internal class ReconstructedWord(
    val startIndex: Int,
    val endIndex: Int,
    val wordStartTimeMs: Long,
    val wordEndTimeMs: Long,
    val wordLen: Int,
    val syllables: List<AlignedSyllable>,
)

internal fun Char.Companion.toCodePoint(
    high: Char,
    low: Char,
): Int = ((high.code - 0xD800) shl 10) + (low.code - 0xDC00) + 0x10000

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
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        if (cp in 0x4E00..0x9FFF || cp in 0x3400..0x4DBF || cp in 0x20000..0x2A6DF ||
            cp in 0x3040..0x309F || cp in 0x30A0..0x30FF || cp in 0xAC00..0xD7AF
        ) {
            return true
        }
        i += if (cp > 0xFFFF) 2 else 1
    }
    return false
}

internal fun isArabic(text: String): Boolean {
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        if (cp in 0x0600..0x06FF || cp in 0x0750..0x077F || cp in 0x08A0..0x08FF || cp in 0xFB50..0xFDFF || cp in 0xFE70..0xFEFF) {
            return true
        }
        i += if (cp > 0xFFFF) 2 else 1
    }
    return false
}

internal fun isJoiningScript(text: String): Boolean =
    isArabic(text) ||
        text.any {
            it.category == CharCategory.NON_SPACING_MARK ||
                it.category == CharCategory.COMBINING_SPACING_MARK ||
                it.category == CharCategory.ENCLOSING_MARK ||
                it == '\u200D' || it == '\u200C'
        }

// Timed syllables may end inside a conjunct. Shape the entire word as one run.
internal fun shapingWordRanges(words: List<WordTimestamp>): List<IntRange> =
    buildList {
        var start = 0
        while (start < words.size) {
            var end = start
            while (end < words.lastIndex && !words[end].hasTrailingSpace &&
                !words[end].text.lastOrNull().let { it?.isWhitespace() == true } &&
                !words[end + 1].text.firstOrNull().let { it?.isWhitespace() == true } &&
                words[end].isBackground == words[end + 1].isBackground
            ) {
                end++
            }
            if (isJoiningScript(words.subList(start, end + 1).joinToString("") { it.text })) {
                add(start..end)
            } else {
                for (index in start..end) add(index..index)
            }
            start = end + 1
        }
    }

internal fun mergeShapingWords(
    words: List<WordTimestamp>,
    ranges: List<IntRange>,
): List<WordTimestamp> {
    if (ranges.size == words.size && ranges.all { it.first == it.last }) return words
    return ranges.map { range ->
        val group = words.slice(range)
        group.first().copy(
            text = group.joinToString("") { it.text },
            endTime = group.maxOf { it.endTime },
            hasTrailingSpace = group.last().hasTrailingSpace,
        )
    }
}

internal fun containsJoiningScript(text: String): Boolean = isJoiningScript(text)

internal fun Char.isBidiOrInvisible(): Boolean =
    when (this) {
        '\u200E', '\u200F', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E',
        '\u2066', '\u2067', '\u2068', '\u2069', '\uFEFF',
        -> true

        else -> false
    }

internal fun String.stripBidiControls(): String = filterNot { it.isBidiOrInvisible() }

fun isRtlText(text: String): Boolean {
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        if (cp in 0x0590..0x08FF || cp in 0xFB1D..0xFDFF || cp in 0xFE70..0xFEFF) {
            return true
        }
        i += if (cp > 0xFFFF) 2 else 1
    }
    return false
}

internal fun Char.isDash(): Boolean =
    when (this) {
        '-', '—', '–', '−', '―', '‐', '‑', '~', '〜', '〰', '\uFF0D' -> true
        else -> false
    }

/**
 * Per-cluster values that never change between frames. Built once per cluster list so the draw loops
 * only index into flat arrays instead of re-deriving shifts and line geometry for every word every frame.
 */
internal class ClusterStatics(
    /** vc.x plus the romanization gap shift. */
    val baseX: FloatArray,
    /** vc.y plus the per-line romanization offset. */
    val baseY: FloatArray,
    val isRtlLine: BooleanArray,
    val lineLeft: FloatArray,
    val lineRight: FloatArray,
    val lineStart: FloatArray,
    val lineWidth: FloatArray,
    val localStart: FloatArray,
    val localEnd: FloatArray,
    val pivotX: FloatArray,
    val pivotY: FloatArray,
)

internal fun buildClusterStatics(
    clusters: List<VisualCluster>,
    romanStartShift: FloatArray,
    lineExtraHeight: Float,
    lineIsRtl: BooleanArray,
    lineLefts: FloatArray,
    lineRights: FloatArray,
    lineStarts: FloatArray,
    lineWidths: FloatArray,
    computePivotY: ((vc: VisualCluster) -> Float)? = null,
): ClusterStatics {
    val n = clusters.size
    val baseX = FloatArray(n)
    val baseY = FloatArray(n)
    val rtl = BooleanArray(n)
    val ll = FloatArray(n)
    val lr = FloatArray(n)
    val ls = FloatArray(n)
    val lw = FloatArray(n)
    val localStart = FloatArray(n)
    val localEnd = FloatArray(n)
    val pivotX = FloatArray(n)
    val pivotY = FloatArray(n)
    for (i in 0 until n) {
        val vc = clusters[i]
        baseX[i] = vc.x + calculateGapShift(vc.syllableIndex, romanStartShift)
        baseY[i] = vc.y + vc.lineIdx * lineExtraHeight
        val isRtl = lineIsRtl[vc.lineIdx]
        rtl[i] = isRtl
        val lineL = lineLefts[vc.lineIdx]
        val lineR = lineRights[vc.lineIdx]
        ll[i] = lineL
        lr[i] = lineR
        ls[i] = lineStarts[vc.lineIdx]
        lw[i] = lineWidths[vc.lineIdx]
        val lStart = if (isRtl) lineR - (vc.x + vc.width) else vc.x - lineL
        localStart[i] = lStart
        localEnd[i] = lStart + vc.width
        pivotX[i] = vc.width / 2f
        val subHeight =
            vc.subLayout.size.height
                .toFloat()
        pivotY[i] = computePivotY?.invoke(vc) ?: subHeight
    }
    return ClusterStatics(baseX, baseY, rtl, ll, lr, ls, lw, localStart, localEnd, pivotX, pivotY)
}
