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
            val gapText = mainText.substring(prevSyl.endOffset.coerceIn(0, mainText.length), syl.startOffset.coerceIn(0, mainText.length))
            if (gapText.contains('\n')) {
                currentLineSlotSum = 0f
                syllablesOnCurrentLine = 0
                currentLineStartOffset = syl.startOffset.coerceIn(0, mainText.length)
            } else {
                val gapStart = unconstrainedResult.getHorizontalPosition(prevSyl.endOffset.coerceIn(0, mainText.length), true)
                val gapEnd = unconstrainedResult.getHorizontalPosition(syl.startOffset.coerceIn(0, mainText.length), true)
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

private fun alignSyllablesForFormatting(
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

internal fun DrawScope.drawRomanizedWordClusters(
    romanClusters: List<RomanizedWordCluster>,
    charXMap: FloatArray,
    romanStartShift: FloatArray,
    lineBaselines: FloatArray,
    lineBottoms: FloatArray,
    lineRights: FloatArray,
    lineLefts: FloatArray,
    lineStarts: FloatArray,
    lineWidths: FloatArray,
    lineCount: Int,
    fontSizePx: Float,
    lineExtraHeight: Float,
    currentPosition: Long,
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
    totalWidth: Float,
    extraPaddingPx: Float = 0f,
) {
    if (romanClusters.isEmpty()) return

    fun getX(offset: Int): Float {
        if (offset < 0) return 0f
        if (offset >= charXMap.size) return totalWidth
        return charXMap[offset]
    }

    fun getShift(wordIndex: Int): Float = romanStartShift.getOrElse(wordIndex) { 0f }

    val halfGradientWidth = gradientWidth / 2f
    val clearShadow = Shadow(color = Color.Transparent, offset = Offset.Zero, blurRadius = 0f)

    for (li in 0 until lineCount) {
        val lineClusters = romanClusters.filter { it.lineIdx == li }.sortedBy { it.wordIndex }
        if (lineClusters.isEmpty()) continue

        val lineLeft = lineLefts.getOrElse(li) { 0f }
        val lineStart = lineStarts.getOrElse(li) { 0f }

        if (!isActiveLine) {
            val c = lerp(lineColor, expressiveAccent, curSimpleState.coerceIn(0f, 1f))
            val lineBrush = SolidColor(c)
            for (cluster in lineClusters) {
                val baseRomX = getX(cluster.startIndex) - lineStart + lineLeft
                val gapShift = getShift(cluster.wordIndex)
                val drawRomX = baseRomX + gapShift
                val baseLineBottom = lineBottoms.getOrNull(li) ?: (lineBaselines[li] + fontSizePx * 0.25f)
                val romY = baseLineBottom + li * lineExtraHeight + fontSizePx * 0.08f
                val topLeft = Offset(drawRomX + extraPaddingPx, romY + extraPaddingPx)
                drawText(textLayoutResult = cluster.subLayout, topLeft = topLeft, brush = lineBrush, shadow = clearShadow)
            }
            continue
        }

        val firstRomX =
            lineClusters.first().let {
                getX(it.startIndex) - lineStart + lineLeft + getShift(it.wordIndex)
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

                else -> {
                    val firstCluster = lineClusters.first()
                    val firstMainStart = charXMap.getOrElse(firstCluster.startIndex.coerceIn(0, maxOf(0, charXMap.size - 1))) { 0f }
                    val lastCluster = lineClusters.last()
                    val lastMainEnd = charXMap.getOrElse(lastCluster.endIndex.coerceIn(0, maxOf(0, charXMap.size - 1))) { 0f }
                    val lastDrawRomX = getX(lastCluster.startIndex) - lineStart + lineLeft + getShift(lastCluster.wordIndex)
                    val lastRomEnd = (lastDrawRomX - firstRomX) + lastCluster.romanWidth

                    when {
                        curGX <= firstMainStart -> {
                            curGX - firstMainStart
                        }

                        curGX >= lastMainEnd -> {
                            lastRomEnd + (curGX - lastMainEnd)
                        }

                        else -> {
                            var computedX = 0f
                            var found = false
                            for (i in 0 until lineClusters.size) {
                                val cluster = lineClusters[i]
                                val sStart = charXMap.getOrElse(cluster.startIndex.coerceIn(0, maxOf(0, charXMap.size - 1))) { 0f }
                                val sEnd = charXMap.getOrElse(cluster.endIndex.coerceIn(0, maxOf(0, charXMap.size - 1))) { 0f }
                                val drawX = getX(cluster.startIndex) - lineStart + lineLeft + getShift(cluster.wordIndex)
                                val romStart = drawX - firstRomX
                                val romWidth = cluster.romanWidth
                                val romEnd = romStart + romWidth

                                if (curGX in sStart..sEnd) {
                                    val dur = maxOf(1f, sEnd - sStart)
                                    val prog = (curGX - sStart) / dur
                                    computedX = romStart + prog * romWidth
                                    found = true
                                    break
                                }

                                if (i < lineClusters.size - 1) {
                                    val nextCluster = lineClusters[i + 1]
                                    val nextStart =
                                        charXMap.getOrElse(
                                            nextCluster.startIndex.coerceIn(0, maxOf(0, charXMap.size - 1)),
                                        ) { 0f }
                                    if (curGX in sEnd..nextStart) {
                                        val gapDur = maxOf(1f, nextStart - sEnd)
                                        val gapProg = (curGX - sEnd) / gapDur
                                        val nextDrawX =
                                            getX(nextCluster.startIndex) - lineStart + lineLeft + getShift(nextCluster.wordIndex)
                                        val nextRomStart = nextDrawX - firstRomX
                                        computedX = romEnd + gapProg * (nextRomStart - romEnd)
                                        found = true
                                        break
                                    }
                                }
                            }
                            if (found) computedX else (curGX - firstMainStart)
                        }
                    }
                }
            }

        val brushShift =
            if ((li == activeLineIdx || lineClusters.any { it.wordIndex == activeSylIdx }) &&
                isActiveSylLastOfLine
            ) {
                activeSylProgress * halfGradientWidth
            } else {
                0f
            }
        val localX = curRomGX + brushShift

        for (cluster in lineClusters) {
            val baseRomX = getX(cluster.startIndex) - lineStart + lineLeft
            val gapShift = getShift(cluster.wordIndex)
            val drawRomX = baseRomX + gapShift
            val romWidth = cluster.romanWidth
            val baseLineBottom = lineBottoms.getOrNull(li) ?: (lineBaselines[li] + fontSizePx * 0.25f)
            val romY = baseLineBottom + li * lineExtraHeight + fontSizePx * 0.08f
            val topLeft = Offset(drawRomX + extraPaddingPx, romY + extraPaddingPx)

            val localStart = drawRomX - firstRomX
            val localEnd = localStart + romWidth

            if (localX >= localEnd + halfGradientWidth) {
                drawText(textLayoutResult = cluster.subLayout, topLeft = topLeft, brush = pastBrush, shadow = clearShadow)
            } else if (localX <= localStart - halfGradientWidth) {
                drawText(textLayoutResult = cluster.subLayout, topLeft = topLeft, brush = unlitBrush, shadow = clearShadow)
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
                drawText(textLayoutResult = cluster.subLayout, topLeft = topLeft, brush = brush, shadow = clearShadow)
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
    cdDrawX: Float,
    isRtlLine: Boolean,
    lineLeft: Float,
    lineRight: Float,
    lineStart: Float,
    lineWidth: Float,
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
    shadow: Shadow = LyricsClearShadow,
    gapShift: Float = 0f,
) {
    val halfGradientWidth = gradientWidth / 2f
    val localStart = if (isRtlLine) lineRight - (vc.x + vc.width) else vc.x - lineLeft
    val localEnd = localStart + vc.width

    val isPartOfActiveSyl = vc.syllableIndex != -1 && vc.syllableIndex == activeSylIdx
    val effectiveLineIdx = if (isPartOfActiveSyl) vc.lineIdx else activeLineIdx

    val rawLocalX = curGX - lineStart
    val brushShift =
        if (vc.lineIdx == effectiveLineIdx && isActiveSylLastOfLine) {
            activeSylProgress * halfGradientWidth
        } else {
            0f
        }

    val localX =
        when {
            activeSylIdx == -1 -> -gradientWidth * 2f
            isPartOfActiveSyl -> rawLocalX + brushShift
            vc.lineIdx < activeLineIdx -> lineWidth + gradientWidth * 2f
            vc.lineIdx > activeLineIdx -> -gradientWidth * 2f
            else -> rawLocalX + brushShift
        }

    if (localX >= localEnd + halfGradientWidth) {
        drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, brush = pastBrush, shadow = shadow)
    } else if (localX <= localStart - halfGradientWidth) {
        drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, brush = unlitBrush, shadow = shadow)
    } else {
        val relWiperX = localX - localStart
        val bandStartRel: Float
        val bandEndRel: Float
        if (localX < halfGradientWidth) {
            val growProgress = (localX / halfGradientWidth).coerceIn(0f, 1f)
            val growWidth = maxOf(0.1f, gradientWidth * growProgress)
            if (isRtlLine) {
                bandStartRel = vc.width + localStart
                bandEndRel = vc.width + localStart - growWidth
            } else {
                bandStartRel = -localStart
                bandEndRel = growWidth - localStart
            }
        } else {
            if (isRtlLine) {
                bandStartRel = vc.width - (relWiperX - halfGradientWidth)
                bandEndRel = vc.width - (relWiperX + halfGradientWidth)
            } else {
                bandStartRel = relWiperX - halfGradientWidth
                bandEndRel = relWiperX + halfGradientWidth
            }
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
        drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, brush = brush, shadow = shadow)
    }
}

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

internal data class AlignedSyllable(
    val syllable: WordTimestamp,
    val startOffset: Int,
    val endOffset: Int,
)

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
): List<WordTimestamp> =
    ranges.map { range ->
        val group = words.slice(range)
        group.first().copy(
            text = group.joinToString("") { it.text },
            endTime = group.maxOf { it.endTime },
            hasTrailingSpace = group.last().hasTrailingSpace,
        )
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
