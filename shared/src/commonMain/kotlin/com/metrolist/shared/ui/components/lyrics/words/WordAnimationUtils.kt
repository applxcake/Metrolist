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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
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

internal fun buildFormattedMainText(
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
        val romWidth =
            cluster
                ?.subLayout
                ?.size
                ?.width
                ?.toFloat() ?: 0f
        sylSlotWidths[sylIdx] = maxOf(mainWidth, romWidth + fontSizePx * 0.15f)
    }

    val breakIndices = mutableListOf<Int>()
    val spaceReplaced = mutableSetOf<Int>()

    var currentLineSlotSum = 0f
    var syllablesOnCurrentLine = 0

    for ((sylIdx, syl) in alignedSyllables.withIndex()) {
        val slotW = sylSlotWidths[sylIdx]

        if (syllablesOnCurrentLine > 0 && currentLineSlotSum + slotW > widthPx) {
            val breakAt = syl.startOffset.coerceIn(0, mainText.length)
            if (breakAt > 0) {
                breakIndices.add(breakAt)
                if (mainText.getOrNull(breakAt - 1) == ' ') {
                    spaceReplaced.add(breakAt - 1)
                }
            }
            currentLineSlotSum = slotW
            syllablesOnCurrentLine = 1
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
): List<RomanizedWordCluster> {
    val romStyle =
        remember(lyricStyle) {
            lyricStyle.copy(
                fontSize = (lyricStyle.fontSize.value * 0.7f).sp,
                fontWeight = lyricStyle.fontWeight ?: FontWeight.SemiBold,
                letterSpacing = 0.sp,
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
): FloatArray =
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
        buildCharXMap(
            mainText = mainText,
            textLayoutResult = textLayoutResult,
            lineCount = lineCount,
            lineIsRtl = lineIsRtl,
            lineStarts = lineStarts,
            alignedSyllables = alignedSyllables,
            romanClusters = romanClusters,
            alignment = alignment,
            fontSizePx = fontSizePx,
        )
    }

internal fun buildCharXMap(
    mainText: String,
    textLayoutResult: TextLayoutResult,
    lineCount: Int,
    lineIsRtl: BooleanArray,
    lineStarts: FloatArray,
    alignedSyllables: List<AlignedSyllable>,
    romanClusters: List<RomanizedWordCluster>,
    alignment: TextAlign,
    fontSizePx: Float,
): FloatArray {
    val map =
        FloatArray(mainText.length + 1) { i ->
            val idx = minOf(i, mainText.length - 1)
            val li = textLayoutResult.getLineForOffset(idx)
            val h = textLayoutResult.getHorizontalPosition(minOf(i, mainText.length), true)
            val local = if (lineIsRtl[li]) textLayoutResult.getLineRight(li) - h else h - textLayoutResult.getLineLeft(li)
            lineStarts[li] + local
        }

    if (romanClusters.isNotEmpty()) {
        val shiftPerOffset = FloatArray(mainText.length + 1)
        val clusterMap = romanClusters.associateBy { it.wordIndex }
        val lineTotalExtra = FloatArray(lineCount)

        for ((sylIdx, syl) in alignedSyllables.withIndex()) {
            val cluster = clusterMap[sylIdx] ?: continue
            val sylStartLine = textLayoutResult.getLineForOffset(syl.startOffset)
            val sylEndLine = textLayoutResult.getLineForOffset(minOf(syl.endOffset, mainText.length - 1))
            val lineEndOff = textLayoutResult.getLineEnd(sylStartLine, visibleEnd = true)

            val startX = map[syl.startOffset]
            val endX = if (sylStartLine == sylEndLine) map[minOf(syl.endOffset, mainText.length)] else map[lineEndOff]
            val mainWidth = maxOf(1f, endX - startX)
            val romWidth =
                cluster.subLayout.size.width
                    .toFloat()

            if (romWidth > mainWidth) {
                val extra = romWidth - mainWidth + fontSizePx * 0.15f
                lineTotalExtra[cluster.lineIdx] += extra
                val shiftStart = minOf(syl.endOffset, lineEndOff)
                for (o in shiftStart..lineEndOff) {
                    shiftPerOffset[o] += extra
                }
            }
        }

        for (i in 0..mainText.length) {
            val idx = minOf(i, maxOf(0, mainText.length - 1))
            val li = textLayoutResult.getLineForOffset(idx)
            val centerAdj = if (alignment == TextAlign.Center) -lineTotalExtra[li] / 2f else 0f
            map[i] += shiftPerOffset[i] + centerAdj
        }
    }
    return map
}

internal fun calculateGapShift(
    vcStart: Int,
    lineIdx: Int,
    vcX: Float,
    charXMap: FloatArray,
    romanClusters: List<RomanizedWordCluster>,
    lineStarts: FloatArray,
    lineLefts: FloatArray,
): Float {
    if (romanClusters.isEmpty() || vcStart >= charXMap.size) return 0f
    val lineOff = lineStarts.getOrElse(lineIdx) { 0f }
    val lineLeft = lineLefts.getOrElse(lineIdx) { 0f }
    return charXMap[vcStart] - lineOff + lineLeft - vcX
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
    if (alignedSyllables.isEmpty()) return emptyList()

    val cleanMainText = mainText.stripBidiControls().trim()
    val cleanRomanText = romanizedText?.stripBidiControls()?.trim()

    if (cleanRomanText != null && cleanRomanText.equals(cleanMainText, ignoreCase = true)) return emptyList()

    val hasRomanWords = !romanizedWords.isNullOrEmpty()
    val hasRomanText = !cleanRomanText.isNullOrBlank()

    if (!hasRomanWords && !hasRomanText) return emptyList()

    val sylRomanData: List<Triple<String, Long, Long>> =
        if (hasRomanWords && romanizedWords != null) {
            val rWords = romanizedWords.filter { !it.isBackground }
            alignedSyllables.mapIndexed { i, syl ->
                val rw = rWords.getOrNull(i)
                if (rw != null) {
                    val sMs = kotlin.math.round(rw.startTime * 1000).toLong()
                    val eMs = kotlin.math.round(rw.endTime * 1000).toLong()
                    Triple(rw.text.stripBidiControls().trim(), sMs, eMs)
                } else {
                    val sMs = kotlin.math.round(syl.syllable.startTime * 1000).toLong()
                    val eMs = kotlin.math.round(syl.syllable.endTime * 1000).toLong()
                    Triple("", sMs, eMs)
                }
            }
        } else {
            val romanTokens = cleanRomanText!!.split(Regex("\\s+")).filter { it.isNotBlank() }
            alignedSyllables.mapIndexed { i, syl ->
                val propIdx = if (romanTokens.size > 1) (i * romanTokens.size) / alignedSyllables.size else 0
                val sMs = kotlin.math.round(syl.syllable.startTime * 1000).toLong()
                val eMs = kotlin.math.round(syl.syllable.endTime * 1000).toLong()
                Triple(romanTokens.getOrNull(propIdx).orEmpty(), sMs, eMs)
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

internal fun DrawScope.drawRomanizedWordClusters(
    romanClusters: List<RomanizedWordCluster>,
    charXMap: FloatArray,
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
    totalWidth: Float,
    extraPaddingPx: Float = 0f,
) {
    if (romanClusters.isEmpty()) return

    fun getX(offset: Int): Float {
        if (offset < 0) return 0f
        if (offset >= charXMap.size) return totalWidth
        return charXMap[offset]
    }

    for (li in 0 until lineCount) {
        val lineClusters = romanClusters.filter { it.lineIdx == li }.sortedBy { it.wordIndex }
        if (lineClusters.isEmpty()) continue

        val lineLeft = lineLefts.getOrElse(li) { 0f }
        val lineStart = lineStarts.getOrElse(li) { 0f }

        val romXs = FloatArray(lineClusters.size)
        for (i in lineClusters.indices) {
            val cl = lineClusters[i]
            val lineOff = lineStarts.getOrElse(cl.lineIdx) { 0f }
            val ll = lineLefts.getOrElse(cl.lineIdx) { 0f }
            romXs[i] = getX(cl.startIndex) - lineOff + ll
        }

        for (i in lineClusters.indices) {
            val cluster = lineClusters[i]
            val romX = romXs[i]
            val romWidth =
                cluster.subLayout.size.width
                    .toFloat()
            val baseLineBottom = lineBottoms.getOrNull(li) ?: (lineBaselines[li] + fontSizePx * 0.25f)
            val romY = baseLineBottom + li * lineExtraHeight + fontSizePx * 0.08f
            val topLeft = Offset(romX + extraPaddingPx, romY + extraPaddingPx)

            val romVc =
                VisualCluster(
                    start = cluster.startIndex,
                    end = cluster.endIndex,
                    lineIdx = cluster.lineIdx,
                    x = romX,
                    y = romY,
                    width = romWidth,
                    isHeavy = false,
                    isRtl = false,
                    subLayout = cluster.subLayout,
                    syllableIndex = cluster.wordIndex,
                )

            drawWipeText(
                vc = romVc,
                topLeft = topLeft,
                cdDrawX = romX,
                isRtlLine = false,
                lineLeft = lineLeft,
                lineRight = lineRights.getOrElse(li) { totalWidth },
                lineStart = lineStart,
                lineWidth = lineWidths.getOrElse(li) { totalWidth },
                activeSylIdx = if (isActiveLine) activeSylIdx else -1,
                activeLineIdx = activeLineIdx,
                curGX = curGX,
                isActiveSylLastOfLine = isActiveSylLastOfLine,
                activeSylProgress = activeSylProgress,
                gradientWidth = gradientWidth,
                pastBrush = pastBrush,
                unlitBrush = unlitBrush,
                litColor = litColor,
                unlitColor = unlitColor,
            )
        }
    }
}

internal object FixedMotionDurationScale : MotionDurationScale {
    override val scaleFactor: Float get() = 1f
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
        i += if (Character.isSupplementaryCodePoint(cp)) 2 else 1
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
        i += if (Character.isSupplementaryCodePoint(cp)) 2 else 1
    }
    return false
}

internal fun isJoiningScript(text: String): Boolean = isArabic(text)

internal fun containsJoiningScript(text: String): Boolean = isJoiningScript(text)

internal fun Char.isBidiOrInvisible(): Boolean =
    when (this) {
        '\u200E', '\u200F', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E',
        '\u2066', '\u2067', '\u2068', '\u2069', '\uFEFF',
        -> true

        else -> false
    }

internal fun String.stripBidiControls(): String = filterNot { it.isBidiOrInvisible() }

internal fun isRtlText(text: String): Boolean {
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        if (cp in 0x0590..0x08FF || cp in 0xFB1D..0xFDFF || cp in 0xFE70..0xFEFF) {
            return true
        }
        i += if (Character.isSupplementaryCodePoint(cp)) 2 else 1
    }
    return false
}

internal fun accelerateDecelerateInterpolation(input: Float): Float = (kotlin.math.cos((input + 1f) * kotlin.math.PI) / 2f + 0.5f).toFloat()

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
    isActiveSylLastOfLine: Boolean,
    activeSylProgress: Float,
    gradientWidth: Float,
    pastBrush: Brush,
    unlitBrush: Brush,
    litColor: Color,
    unlitColor: Color,
    shadow: Shadow = Shadow(color = Color.Transparent, offset = Offset.Zero, blurRadius = 0f),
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
            isPartOfActiveSyl -> rawLocalX + brushShift
            vc.lineIdx < activeLineIdx -> lineWidth + gradientWidth * 2f
            vc.lineIdx > activeLineIdx -> -gradientWidth * 2f
            else -> rawLocalX + brushShift
        }

    if (localX >= localEnd + halfGradientWidth) {
        drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, brush = pastBrush, shadow = shadow)
    } else if (localX <= 0f || localX <= localStart - halfGradientWidth) {
        drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, brush = unlitBrush, shadow = shadow)
    } else {
        val translate = if (isRtlLine) lineRight - localX else lineLeft + localX
        val bandStart: Float
        val bandEnd: Float
        if (localX < halfGradientWidth) {
            val growProgress = (localX / halfGradientWidth).coerceIn(0f, 1f)
            val growWidth = maxOf(0.1f, gradientWidth * growProgress)
            if (isRtlLine) {
                bandStart = lineRight - growWidth
                bandEnd = lineRight
            } else {
                bandStart = lineLeft
                bandEnd = lineLeft + growWidth
            }
        } else {
            bandStart = translate - halfGradientWidth
            bandEnd = translate + halfGradientWidth
        }

        val brush =
            if (isRtlLine) {
                Brush.linearGradient(
                    0.0f to litColor,
                    0.1f to litColor,
                    0.9f to unlitColor,
                    1.0f to unlitColor,
                    start = Offset(bandEnd - cdDrawX, 0f),
                    end = Offset(bandStart - cdDrawX, 0f),
                )
            } else {
                Brush.linearGradient(
                    0.0f to litColor,
                    0.1f to litColor,
                    0.9f to unlitColor,
                    1.0f to unlitColor,
                    start = Offset(bandStart - cdDrawX, 0f),
                    end = Offset(bandEnd - cdDrawX, 0f),
                )
            }
        drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, brush = brush, shadow = shadow)
    }
}
