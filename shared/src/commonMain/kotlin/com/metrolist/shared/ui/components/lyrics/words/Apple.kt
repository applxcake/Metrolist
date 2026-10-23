/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Some UI stuff inside of this file are using YouLyPlus code under MIT code
 */

package com.metrolist.shared.ui.components.lyrics.words

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import com.metrolist.shared.model.WordTimestamp
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp

private val TransparentWhite = Color.White.copy(alpha = 0f)
private val TransparentWhiteBrush = SolidColor(TransparentWhite)

private val ZeroGrowState: State<Float> =
    object : State<Float> {
        override val value: Float get() = 0f
    }

@Composable
internal fun AppleWordAnimation(
    mainText: String,
    words: List<WordTimestamp>,
    isActiveLine: Boolean,
    positionProvider: () -> Long,
    adjustedEndTimeMs: Long?,
    lyricStyle: TextStyle,
    lineColor: () -> Color,
    expressiveAccent: Color,
    isBackground: Boolean,
    focusedAlpha: () -> Float,
    alignment: TextAlign,
    textMeasurer: TextMeasurer,
    isPlaying: Boolean = true,
    romanizedWords: List<WordTimestamp>? = null,
    romanizedText: String? = null,
    showSyllableRomanization: Boolean = false,
    prewarmMasks: Boolean = isActiveLine,
) {
    val currentPositionProvider by rememberUpdatedState(positionProvider)
    val density = LocalDensity.current
    val fontSizePx = remember(lyricStyle) { with(density) { lyricStyle.fontSize.toPx() } }
    val gradientWidth = fontSizePx * 1f
    val elevationAmount = fontSizePx * 0.05f
    val extraPaddingPx = fontSizePx * 0.4f

    val emphasisLiftEm = 0.05f
    val emphasisRiseEm = 0.035f
    val emphasisShiftEm = 0.05f
    val emphasisScaleGain = 0.1f

    fun emphasisSpring(
        tSec: Float,
        responseSec: Float,
    ): Float {
        if (tSec <= 0f) return 0f
        val i = 2f * PI.toFloat() * tSec / maxOf(0.001f, responseSec)
        return 1f - (1f + i) * exp(-i)
    }

    fun VisualCluster.emphasisResponseSec(): Float = minOf(3f, maxOf(0.001f, (wordEndMs - wordStartMs) / 1000f))

    fun VisualCluster.emphasisSpanMs(): Float = maxOf(1f, charTranslateYPeak + emphasisResponseSec() * 2000f)

    class EmphasisSample {
        var lift = 0f
        var pulse = 0f
        var glow = 0f
    }

    fun emphasisGlowOpacity(fraction: Float): Float =
        when {
            fraction <= 0f || fraction >= 1f -> 0f
            fraction < 0.15f -> 0.8f * fraction / 0.15f
            fraction < 0.30f -> 0.8f + 0.2f * (fraction - 0.15f) / 0.15f
            fraction < 0.60f -> 1f - 0.7f * (fraction - 0.30f) / 0.30f
            else -> 0.3f * (1f - fraction) / 0.40f
        }

    fun VisualCluster.emphasisFrame(
        frame: Int,
        out: EmphasisSample,
    ) {
        if (frame >= 60) {
            out.lift = 1f
            out.pulse = 0f
            return
        }
        val response = emphasisResponseSec()
        val hold = charTranslateYPeak / 1000f
        val t = emphasisSpanMs() / 1000f * frame / 60f
        val sp = emphasisSpring(t, response)
        out.lift = sp
        out.pulse = sp * (1f - emphasisSpring(t - hold, response))
    }

    /** Number of precomputed emphasis frames per heavy cluster (frame 60 is the settled state). */
    val emphasisTableFrames = 61

    fun buildEmphasisTable(vc: VisualCluster): FloatArray {
        val tmp = EmphasisSample()
        val table = FloatArray(emphasisTableFrames * 2)
        for (f in 0 until emphasisTableFrames) {
            vc.emphasisFrame(f, tmp)
            table[f * 2] = tmp.lift
            table[f * 2 + 1] = tmp.pulse
        }
        return table
    }

    fun sampleEmphasisCached(
        table: FloatArray,
        fraction: Float,
        out: EmphasisSample,
    ) {
        out.glow = emphasisGlowOpacity(fraction)
        if (fraction <= 0f) {
            out.lift = 0f
            out.pulse = 0f
            return
        }
        if (fraction >= 1f) {
            out.lift = 1f
            out.pulse = 0f
            return
        }
        val pos = fraction * 60f
        val i0 = pos.toInt().coerceIn(0, 59)
        val f = pos - i0
        val a = i0 * 2
        val b = a + 2
        out.lift = table[a] + (table[b] - table[a]) * f
        out.pulse = table[a + 1] + (table[b + 1] - table[a + 1]) * f
    }

    val emphasisTrailingPunct = "!?.,;:~…‥。、！？"

    fun isGraphemeAttached(ch: Char): Boolean =
        ch.category == CharCategory.NON_SPACING_MARK ||
            ch.category == CharCategory.COMBINING_SPACING_MARK ||
            ch.category == CharCategory.ENCLOSING_MARK ||
            ch.code in 0x0300..0x036F || ch.code in 0x3099..0x309A ||
            ch.code == 0x200D || ch.code == 0xFE0F || ch.code == 0xFE0E

    fun isEmphasisAttached(ch: Char): Boolean =
        emphasisTrailingPunct.indexOf(ch) >= 0 || isGraphemeAttached(ch)

    fun isNeedSplitChar(cp: Int): Boolean =
        cp in 0x4E00..0x9FFF ||
            cp in 0x3400..0x4DBF ||
            cp in 0x20000..0x2A6DF ||
            cp in 0x2A700..0x2EBEF ||
            cp in 0x30000..0x323AF ||
            cp in 0xF900..0xFAFF ||
            cp in 0x2F800..0x2FA1F ||
            cp in 0x3005..0x3007 ||
            cp in 0x3021..0x3029 ||
            cp in 0x3038..0x303B ||
            cp in 0x3041..0x3096 ||
            cp in 0x309D..0x309F ||
            cp in 0x30A1..0x30FA ||
            cp in 0x30FD..0x30FF ||
            cp in 0x31F0..0x31FF ||
            cp in 0x32D0..0x32FE ||
            cp in 0x3300..0x3357 ||
            cp in 0xFF66..0xFF9F ||
            cp in 0x1B000..0x1B122 ||
            cp == 0x1B132 ||
            cp in 0x1B150..0x1B152 ||
            cp in 0x1B164..0x1B167 ||
            cp == 0x1F200

    fun isPunctOrSymbol(ch: Char): Boolean =
        when (ch.category) {
            CharCategory.CONNECTOR_PUNCTUATION,
            CharCategory.DASH_PUNCTUATION,
            CharCategory.START_PUNCTUATION,
            CharCategory.END_PUNCTUATION,
            CharCategory.INITIAL_QUOTE_PUNCTUATION,
            CharCategory.FINAL_QUOTE_PUNCTUATION,
            CharCategory.OTHER_PUNCTUATION,
            CharCategory.MATH_SYMBOL,
            CharCategory.CURRENCY_SYMBOL,
            CharCategory.MODIFIER_SYMBOL,
            CharCategory.OTHER_SYMBOL,
            -> true

            else -> false
        }

    fun isNeedSplitOnly(text: String): Boolean {
        if (text.isEmpty()) return false
        var hasNeedSplit = false
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val ch = text[i]
            if (isNeedSplitChar(cp)) {
                hasNeedSplit = true
            } else if (cp != 0x30FC && !ch.isWhitespace() && !isPunctOrSymbol(ch) && !isGraphemeAttached(ch)) {
                return false
            }
            i += if (cp > 0xFFFF) 2 else 1
        }
        return hasNeedSplit
    }

    fun countGraphemes(text: String): Int {
        if (text.isEmpty()) return 0
        var count = 0
        var prevZwj = false
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val ch = text[i]
            val attached = count > 0 && (prevZwj || isGraphemeAttached(ch))
            if (!attached) count++
            prevZwj = cp == 0x200D
            i += if (cp > 0xFFFF) 2 else 1
        }
        return count
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val widthPx = constraints.maxWidth
        if (widthPx <= 0) return@BoxWithConstraints

        val formattedMainText =
            rememberFormattedMainText(
                mainText = mainText,
                words = words,
                romanizedWords = romanizedWords,
                romanizedText = romanizedText,
                showSyllableRomanization = showSyllableRomanization,
                lyricStyle = lyricStyle,
                textMeasurer = textMeasurer,
                widthPx = widthPx,
            )

        val textLayoutResult =
            remember(formattedMainText, lyricStyle, widthPx) {
                textMeasurer.measure(
                    text = AnnotatedString(formattedMainText),
                    style = lyricStyle,
                    softWrap = true,
                    constraints = Constraints(minWidth = widthPx, maxWidth = widthPx),
                )
            }

        val lineCount = textLayoutResult.lineCount
        val lineLefts = remember(textLayoutResult) { FloatArray(lineCount) { i -> textLayoutResult.getLineLeft(i) } }
        val lineRights = remember(textLayoutResult) { FloatArray(lineCount) { i -> textLayoutResult.getLineRight(i) } }

        val lineStarts =
            remember(textLayoutResult, lineLefts, lineRights) {
                val starts = FloatArray(lineCount)
                var cum = 0f
                for (i in 0 until lineCount) {
                    starts[i] = cum
                    cum += maxOf(1f, lineRights[i] - lineLefts[i])
                }
                starts
            }

        val lineWidths =
            remember(lineLefts, lineRights) {
                FloatArray(lineCount) { i -> maxOf(1f, lineRights[i] - lineLefts[i]) }
            }

        val totalWidth = remember(lineWidths) { lineWidths.sum() }

        val lineIsRtl =
            remember(textLayoutResult) {
                BooleanArray(lineCount) { i ->
                    textLayoutResult.getParagraphDirection(i) ==
                        androidx.compose.ui.text.style.ResolvedTextDirection.Rtl
                }
            }

        val lineBaselines =
            remember(textLayoutResult) {
                FloatArray(lineCount) { i -> textLayoutResult.getLineBaseline(i) }
            }

        val lineBottoms =
            remember(textLayoutResult) {
                FloatArray(lineCount) { i -> textLayoutResult.getLineBottom(i) }
            }

        val alignedSyllables =
            remember(words, formattedMainText) { alignSyllablesForFormatting(words, formattedMainText) }

        val romanClusters =
            rememberRomanClusters(
                showSyllableRomanization = showSyllableRomanization,
                alignedSyllables = alignedSyllables,
                romanizedWords = romanizedWords,
                romanizedText = romanizedText,
                mainText = formattedMainText,
                textLayoutResult = textLayoutResult,
                textMeasurer = textMeasurer,
                lyricStyle = lyricStyle,
                expressiveAccent = expressiveAccent,
            )

        val hasSyllableRomanization =
            showSyllableRomanization && romanClusters.isNotEmpty() && !isRtlText(formattedMainText)

        val lineExtraHeight =
            remember(hasSyllableRomanization, fontSizePx) {
                if (hasSyllableRomanization) (fontSizePx * 1.05f) else 0f
            }

        val reconstructedWords =
            remember(alignedSyllables, formattedMainText) {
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
                        val hasSpaceBetween =
                            prev.syllable.hasTrailingSpace ||
                                prev.syllable.text.lastOrNull()?.isWhitespace() == true ||
                                next.syllable.text.firstOrNull()?.isWhitespace() == true ||
                                (gapEnd > gapStart && formattedMainText.substring(gapStart, gapEnd).any { it.isWhitespace() })
                        if (hasSpaceBetween) break
                        group.add(next)
                        idx++
                    }
                    if (group.isNotEmpty()) {
                        val wordLen = group.sumOf { it.syllable.text.length }
                        result.add(
                            ReconstructedWord(
                                startIndex = group.first().startOffset,
                                endIndex = group.last().endOffset,
                                wordStartTimeMs = kotlin.math.round(group.first().syllable.startTime * 1000).toLong(),
                                wordEndTimeMs = kotlin.math.round(group.last().syllable.endTime * 1000).toLong(),
                                wordLen = wordLen,
                                syllables = group,
                            ),
                        )
                    }
                }
                result
            }

        val charPositionMaps =
            rememberCharXMap(
                mainText = formattedMainText,
                textLayoutResult = textLayoutResult,
                lineCount = lineCount,
                lineIsRtl = lineIsRtl,
                lineStarts = lineStarts,
                alignedSyllables = alignedSyllables,
                romanClusters = romanClusters,
                alignment = alignment,
                fontSizePx = fontSizePx,
            )
        val charXMap = charPositionMaps.charXMap
        val romanStartShift = charPositionMaps.romanStartShift

        fun globalX(offset: Int): Float {
            if (offset < 0) return 0f
            val safeOff = offset.coerceIn(0, charXMap.size - 1)
            return charXMap[safeOff]
        }

        val sylBounds =
            remember(alignedSyllables, charXMap, textLayoutResult, formattedMainText) {
                buildSyllableBounds(alignedSyllables, charXMap, textLayoutResult, formattedMainText)
            }

        fun measureRun(text: String): TextLayoutResult {
            val annotated =
                androidx.compose.ui.text.buildAnnotatedString {
                    append(text)
                    addStyle(
                        style =
                            androidx.compose.ui.text
                                .SpanStyle(letterSpacing = lyricStyle.letterSpacing),
                        start = 0,
                        end = text.length,
                    )
                }
            return textMeasurer.measure(
                text = annotated,
                style = lyricStyle.copy(textAlign = TextAlign.Start, color = expressiveAccent),
                constraints = Constraints(),
                skipCache = false,
            )
        }

        val clusters =
            remember(
                formattedMainText,
                textLayoutResult,
                reconstructedWords,
                alignedSyllables,
                lyricStyle,
                isBackground,
            ) {
                val metaList = mutableListOf<ClusterMeta>()
                var i = 0
                while (i < formattedMainText.length) {
                    val start = i
                    val end =
                        if (i + 1 < formattedMainText.length && formattedMainText[i].isHighSurrogate() &&
                            formattedMainText[i + 1].isLowSurrogate()
                        ) {
                            i + 2
                        } else {
                            i + 1
                        }
                    i = end

                    if (formattedMainText[start] == '\n') continue

                    val li = textLayoutResult.getLineForOffset(start)
                    val eli = textLayoutResult.getLineForOffset(minOf(end, formattedMainText.length - 1))
                    val hStart = textLayoutResult.getHorizontalPosition(start, true)
                    val hEnd =
                        if (li == eli) {
                            textLayoutResult.getHorizontalPosition(
                                end,
                                true,
                            )
                        } else {
                            textLayoutResult.getLineRight(li)
                        }
                    val x = minOf(hStart, hEnd)
                    val w = kotlin.math.abs(hEnd - hStart)
                    val y = textLayoutResult.getLineTop(li)

                    metaList.add(
                        ClusterMeta(start = start, end = end, lineIdx = li, x = x, y = y, width = w).apply {
                            isRtl = lineIsRtl[li]
                        },
                    )
                }

                fun metaLowerBound(pos: Int): Int {
                    var lo = 0
                    var hi = metaList.size
                    while (lo < hi) {
                        val mid = (lo + hi) / 2
                        if (metaList[mid].end <= pos) lo = mid + 1 else hi = mid
                    }
                    return lo
                }

                fun metasInRange(
                    startIdx: Int,
                    endIdx: Int,
                ): List<ClusterMeta> = metaList.subList(metaLowerBound(startIdx), metaLowerBound(endIdx))

                fun assignSharedElev(syls: List<AlignedSyllable>) {
                    for (s in syls) {
                        val sx = globalX(s.startOffset)
                        val ex = globalX(s.endOffset)
                        val center = sx + (ex - sx) / 2f
                        for (m in metasInRange(s.startOffset, s.endOffset)) {
                            m.sharedElevationCenter = center
                        }
                    }
                }

                for ((wordIdx, word) in reconstructedWords.withIndex()) {
                    val wordLen = word.wordLen
                    if (wordLen <= 0) continue

                    val wordText = word.syllables.joinToString("") { it.syllable.text }
                    val isJoining = isJoiningScript(wordText)
                    val trimmedWordText = wordText.trim()
                    val wordDurationMs = (word.wordEndTimeMs - word.wordStartTimeMs).toFloat()
                    val gateDurationMs =
                        word.syllables.sumOf { ((it.syllable.endTime - it.syllable.startTime) * 1000).toLong() }
                    val isGroupGrowable =
                        !isBackground &&
                            !isRtlText(wordText) &&
                            !isNeedSplitOnly(wordText) &&
                            trimmedWordText.isNotEmpty() &&
                            countGraphemes(trimmedWordText) <= 7 &&
                            gateDurationMs >= 1000L

                    val charGroups = mutableListOf<MutableList<ClusterMeta>>()
                    if (isGroupGrowable) {
                        for (m in metasInRange(word.startIndex, word.endIndex)) {
                            val ch = formattedMainText[m.start]
                            if (ch.isWhitespace()) continue
                            if (charGroups.isNotEmpty() && isEmphasisAttached(ch)) {
                                charGroups.last().add(m)
                            } else {
                                charGroups.add(mutableListOf(m))
                            }
                        }
                    }
                    val numChars = charGroups.size

                    if (isGroupGrowable && numChars > 0) {
                        val e = maxOf(0.001f, wordDurationMs / 1000f)
                        val delaySec = minOf(e / numChars * 0.4f, 0.4f)
                        val holdMs = 2f * e / numChars * 1000f
                        val amplitude = (e - 1f).coerceIn(0f, 1f)
                        val glowMax = 0.45f * ((e - 1f) / 0.5f).coerceIn(0f, 1f)
                        val half = maxOf(1f, (numChars - 1) / 2f)

                        charGroups.forEachIndexed { charIdx, group ->
                            for (m in group) {
                                m.isHeavy = true
                                m.isJoiningScript = isJoining
                                m.wordIndex = wordIdx
                                m.wordStartMs = word.wordStartTimeMs
                                m.wordEndMs = word.wordEndTimeMs
                                m.intensity = amplitude
                                m.charShadowIntensity = glowMax
                                m.charDelayMs = ((charIdx + 1) * delaySec * 1000f).toLong()
                                m.charTranslateYPeak = holdMs
                                m.normX = (charIdx - (numChars - 1) / 2f) / half
                            }
                        }
                    } else {
                        assignSharedElev(word.syllables)
                        if (isJoining) {
                            for (m in metasInRange(word.startIndex, word.endIndex)) {
                                if (!formattedMainText[m.start].isWhitespace()) {
                                    m.isJoiningScript = true
                                    m.wordIndex = wordIdx
                                    m.wordStartMs = word.wordStartTimeMs
                                    m.wordEndMs = word.wordEndTimeMs
                                }
                            }
                        }
                    }
                }

                var sylPointer = 0

                fun sylIndexFor(m: ClusterMeta): Int {
                    while (sylPointer < alignedSyllables.size && alignedSyllables[sylPointer].endOffset <= m.start) {
                        sylPointer++
                    }
                    val s = alignedSyllables.getOrNull(sylPointer) ?: return -1
                    return if (m.start >= s.startOffset && m.end <= s.endOffset) sylPointer else -1
                }

                val list = mutableListOf<VisualCluster>()
                var idx = 0
                while (idx < metaList.size) {
                    val m = metaList[idx]
                    if (m.isHeavy && !m.isJoiningScript) {
                        val subLayout =
                            measureRun(
                                formattedMainText.substring(
                                    m.start.coerceIn(0, formattedMainText.length),
                                    m.end.coerceIn(0, formattedMainText.length),
                                ),
                            )
                        val clusterY = lineBaselines[m.lineIdx] - subLayout.getLineBaseline(0)
                        list.add(
                            VisualCluster(
                                start = m.start,
                                end = m.end,
                                lineIdx = m.lineIdx,
                                x = m.x,
                                y = clusterY,
                                width = m.width,
                                isHeavy = true,
                                disableScale = m.disableScale,
                                isRtl = m.isRtl,
                                wordStartMs = m.wordStartMs,
                                wordEndMs = m.wordEndMs,
                                intensity = m.intensity,
                                normX = m.normX,
                                sharedElevationCenter = m.sharedElevationCenter,
                                subLayout = subLayout,
                                charMaxScale = m.charMaxScale,
                                charShadowIntensity = m.charShadowIntensity,
                                charTranslateYPeak = m.charTranslateYPeak,
                                charDelayMs = m.charDelayMs,
                                syllableIndex = sylIndexFor(m),
                            ),
                        )
                        idx++
                    } else if (m.isHeavy && m.isJoiningScript) {
                        val firstSylIdx = sylIndexFor(m)
                        var j = idx
                        while (
                            j + 1 < metaList.size && metaList[j + 1].isHeavy && metaList[j + 1].isJoiningScript &&
                            metaList[j + 1].lineIdx == m.lineIdx &&
                            if (m.wordIndex != -1) {
                                metaList[j + 1].wordIndex == m.wordIndex
                            } else {
                                metaList[j + 1].wordStartMs == m.wordStartMs &&
                                    metaList[j + 1].wordEndMs == m.wordEndMs
                            }
                        ) {
                            j++
                        }
                        val runMetas = metaList.subList(idx, j + 1)
                        val runLeft = runMetas.minOf { it.x }
                        val runRight = runMetas.maxOf { it.x + it.width }
                        val last = metaList[j]
                        val lastSylIdxForRun = if (j > idx) sylIndexFor(last).let { if (it != -1) it else firstSylIdx } else firstSylIdx
                        val subLayout =
                            measureRun(
                                formattedMainText.substring(
                                    m.start.coerceIn(0, formattedMainText.length),
                                    last.end.coerceIn(0, formattedMainText.length),
                                ),
                            )
                        val clusterY = lineBaselines[m.lineIdx] - subLayout.getLineBaseline(0)
                        list.add(
                            VisualCluster(
                                start = m.start,
                                end = last.end,
                                lineIdx = m.lineIdx,
                                x = runLeft,
                                y = clusterY,
                                width = runRight - runLeft,
                                isHeavy = true,
                                disableScale = m.disableScale,
                                isRtl = m.isRtl,
                                isJoiningScript = true,
                                wordStartMs = m.wordStartMs,
                                wordEndMs = m.wordEndMs,
                                intensity = m.intensity,
                                normX = 0f,
                                sharedElevationCenter = m.sharedElevationCenter,
                                subLayout = subLayout,
                                charMaxScale = m.charMaxScale,
                                charShadowIntensity = m.charShadowIntensity,
                                charTranslateYPeak = m.charTranslateYPeak,
                                charDelayMs = 0L,
                                syllableIndex = firstSylIdx,
                                lastSyllableIndex = lastSylIdxForRun,
                            ),
                        )
                        idx = j + 1
                    } else {
                        val runSylIdx = sylIndexFor(m)
                        var j = idx
                        val isJoiningWordRun = m.isJoiningScript && m.wordIndex != -1
                        if (isJoiningWordRun) {
                            while (
                                j + 1 < metaList.size && !metaList[j + 1].isHeavy &&
                                metaList[j + 1].lineIdx == m.lineIdx &&
                                metaList[j + 1].isJoiningScript &&
                                metaList[j + 1].wordIndex == m.wordIndex
                            ) {
                                j++
                            }
                        } else {
                            while (
                                j + 1 < metaList.size && !metaList[j + 1].isHeavy &&
                                metaList[j + 1].lineIdx == m.lineIdx &&
                                !metaList[j + 1].isJoiningScript &&
                                sylIndexFor(metaList[j + 1]) == runSylIdx
                            ) {
                                j++
                            }
                        }
                        val runMetas = metaList.subList(idx, j + 1)
                        val runLeft = runMetas.minOf { it.x }
                        val runRight = runMetas.maxOf { it.x + it.width }
                        val last = metaList[j]
                        val lastSylIdxForRun =
                            if (isJoiningWordRun && j > idx) {
                                sylIndexFor(last).let { if (it != -1) it else runSylIdx }
                            } else {
                                runSylIdx
                            }
                        val subLayout =
                            measureRun(
                                formattedMainText.substring(
                                    m.start.coerceIn(0, formattedMainText.length),
                                    last.end.coerceIn(0, formattedMainText.length),
                                ),
                            )
                        val clusterY = lineBaselines[m.lineIdx] - subLayout.getLineBaseline(0)
                        list.add(
                            VisualCluster(
                                start = m.start,
                                end = last.end,
                                lineIdx = m.lineIdx,
                                x = runLeft,
                                y = clusterY,
                                width = runRight - runLeft,
                                isHeavy = false,
                                isRtl = m.isRtl,
                                isJoiningScript = m.isJoiningScript,
                                sharedElevationCenter = m.sharedElevationCenter,
                                subLayout = subLayout,
                                syllableIndex = runSylIdx,
                                lastSyllableIndex = lastSylIdxForRun,
                            ),
                        )
                        idx = j + 1
                    }
                }
                list
            }

        val lineStartTime = remember(words) { words.firstOrNull()?.let { (it.startTime * 1000).toLong() } ?: 0L }
        val lineEndTime = remember(words) { words.lastOrNull()?.let { (it.endTime * 1000).toLong() } ?: 0L }
        val effectiveEndTimeMs = adjustedEndTimeMs ?: lineEndTime

        val animState = remember(mainText) { LyricAnimationState() }

        val activeSylIdxState =
            remember(alignedSyllables) {
                derivedStateOf(structuralEqualityPolicy()) {
                    val pos = currentPositionProvider()
                    var lo = 0
                    var hi = alignedSyllables.size - 1
                    var ans = -1
                    while (lo <= hi) {
                        val mid = (lo + hi) / 2
                        val ss = (alignedSyllables[mid].syllable.startTime * 1000).toLong()
                        if (ss <= pos) {
                            ans = mid
                            lo = mid + 1
                        } else {
                            hi = mid - 1
                        }
                    }
                    ans
                }
            }
        val activeInfoState =
            remember(activeSylIdxState, alignedSyllables, textLayoutResult, formattedMainText) {
                derivedStateOf(structuralEqualityPolicy()) {
                    val idx = activeSylIdxState.value
                    val s = alignedSyllables.getOrNull(idx)
                    val lineIdx =
                        if (s != null) {
                            textLayoutResult.getLineForOffset(
                                s.startOffset.coerceIn(
                                    0,
                                    maxOf(0, formattedMainText.length - 1),
                                ),
                            )
                        } else {
                            -1
                        }
                    val lastOfLine =
                        if (idx != -1 && idx < alignedSyllables.size && lineIdx != -1) {
                            if (idx == alignedSyllables.lastIndex) {
                                true
                            } else {
                                val currentSyl = alignedSyllables[idx]
                                val nextSyl = alignedSyllables[idx + 1]
                                val nextLineIdx =
                                    textLayoutResult.getLineForOffset(
                                        nextSyl.startOffset.coerceIn(0, maxOf(0, formattedMainText.length - 1)),
                                    )
                                val sOffset =
                                    minOf(currentSyl.startOffset, nextSyl.startOffset).coerceIn(
                                        0,
                                        formattedMainText.length,
                                    )
                                val eOffset =
                                    maxOf(currentSyl.endOffset, nextSyl.startOffset).coerceIn(
                                        0,
                                        formattedMainText.length,
                                    )
                                nextLineIdx > lineIdx || formattedMainText.substring(sOffset, eOffset).contains('\n')
                            }
                        } else {
                            false
                        }
                    ActiveSylInfo(idx, lineIdx, lastOfLine)
                }
            }
        val activeSylProgressState =
            remember(alignedSyllables) {
                derivedStateOf(structuralEqualityPolicy()) {
                    val currentPosition = currentPositionProvider()
                    val activeS = alignedSyllables.getOrNull(activeSylIdxState.value)
                    if (activeS != null) {
                        val ssMs = (activeS.syllable.startTime * 1000).toLong()
                        val seMs = (activeS.syllable.endTime * 1000).toLong()
                        val dur = maxOf(1L, seMs - ssMs)
                        ((currentPosition - ssMs).coerceIn(0L, dur)).toFloat() / dur.toFloat()
                    } else {
                        0f
                    }
                }
            }

        val playbackSpeed = Settings.shared.playbackSpeed.coerceAtLeast(0.1f)
        LaunchedEffect(isActiveLine, alignedSyllables, sylBounds, totalWidth, isPlaying, playbackSpeed) {
            if (!isActiveLine) return@LaunchedEffect
            var firstEmission = animState.isFirstRun
            snapshotFlow { activeSylIdxState.value to currentPositionProvider() }
                .collectLatest { (activeSylIdx, currentPosition) ->
                    val isFirstRun = firstEmission
                    firstEmission = false
                    if (activeSylIdx == -1) {
                        if (isFirstRun || !isPlaying) {
                            animState.globalX.snapTo(0f)
                        } else {
                            animState.globalX.animateTo(
                                0f,
                                spring(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy),
                            )
                        }
                    } else {
                        val s = alignedSyllables[activeSylIdx]
                        val ssMs = (s.syllable.startTime * 1000).toLong()
                        val seMs = (s.syllable.endTime * 1000).toLong()
                        val sgStart = sylBounds.startX[activeSylIdx]
                        val sgEnd = sylBounds.endX[activeSylIdx]
                        val dur = maxOf(1L, seMs - ssMs)
                        val elapsed = (currentPosition - ssMs).coerceIn(0L, dur)
                        val progress = elapsed.toFloat() / dur.toFloat()
                        val startValue = sgStart + (sgEnd - sgStart) * progress

                        animState.globalX.snapTo(startValue)

                        val remainingMs = ((dur - elapsed) / playbackSpeed).toInt()
                        if (isPlaying && remainingMs > 0) {
                            withContext(FixedMotionDurationScale) {
                                animState.globalX.animateTo(
                                    sgEnd,
                                    tween(durationMillis = remainingMs, easing = LinearEasing),
                                )
                            }
                        }
                    }
                }
        }

        val targetCS by remember(isActiveLine, effectiveEndTimeMs) {
            derivedStateOf(structuralEqualityPolicy()) {
                if (!isActiveLine && currentPositionProvider() > effectiveEndTimeMs) 1f else 0f
            }
        }
        val targetSS by remember(isActiveLine, lineStartTime, effectiveEndTimeMs) {
            derivedStateOf(structuralEqualityPolicy()) {
                if (isActiveLine && currentPositionProvider() in lineStartTime..effectiveEndTimeMs) 1f else 0f
            }
        }

        LaunchedEffect(targetCS) {
            if (animState.isFirstRun) {
                animState.colorState.snapTo(targetCS)
            } else {
                animState.colorState.animateTo(
                    targetCS,
                    spring(stiffness = 400f, dampingRatio = Spring.DampingRatioNoBouncy),
                )
            }
        }

        LaunchedEffect(targetSS) {
            if (animState.isFirstRun) {
                animState.simpleState.snapTo(targetSS)
            } else {
                animState.simpleState.animateTo(
                    targetSS,
                    spring(stiffness = 200f, dampingRatio = Spring.DampingRatioNoBouncy),
                )
            }
        }

        LaunchedEffect(Unit) { animState.isFirstRun = false }

        val heavyElevationIndices = remember(clusters) { clusters.indices.filter { clusters[it].isHeavy } }
        val syllableElevationIndices = remember(alignedSyllables) { alignedSyllables.indices.toList() }

        heavyElevationIndices.forEach { clusterIdx ->
            val releaseAnim =
                remember(clusterIdx) { animState.elevationFor(packElevationKey(true, clusterIdx.toLong())) }
            LaunchedEffect(isActiveLine) {
                val hc = clusters[clusterIdx]
                if (isActiveLine) {
                    releaseAnim.snapTo(0f)
                } else {
                    val pos = currentPositionProvider()
                    var wordRemaining = 0f
                    for (c in clusters) {
                        if (c.isHeavy && c.wordStartMs == hc.wordStartMs) {
                            wordRemaining =
                                maxOf(wordRemaining, c.emphasisSpanMs() - (pos - c.wordStartMs - c.charDelayMs))
                        }
                    }
                    val ownRemaining = hc.emphasisSpanMs() - (pos - hc.wordStartMs - hc.charDelayMs)
                    if (pos >= hc.wordStartMs) {
                        if (wordRemaining > 0f && ownRemaining > 0f) {
                            releaseAnim.animateTo(
                                1f,
                                tween(
                                    durationMillis =
                                        (minOf(500f, ownRemaining) / playbackSpeed)
                                            .toInt()
                                            .coerceAtLeast(1),
                                    easing = Easing { t -> t * t * (3f - 2f * t) },
                                ),
                            )
                        } else {
                            releaseAnim.animateTo(
                                1f,
                                tween(
                                    durationMillis = 1000,
                                    delayMillis = (wordRemaining.coerceAtLeast(0f) / playbackSpeed).toInt(),
                                    easing = FastOutSlowInEasing,
                                ),
                            )
                        }
                    } else {
                        releaseAnim.snapTo(1f)
                    }
                }
            }
        }

        syllableElevationIndices.forEach { sIdx ->
            val startMs =
                (
                    alignedSyllables
                        .getOrNull(sIdx)
                        ?.syllable
                        ?.startTime
                        ?.times(1000)
                )?.toLong() ?: 0L
            val targetElev by remember(sIdx, isActiveLine, startMs, elevationAmount) {
                derivedStateOf(structuralEqualityPolicy()) {
                    if (isActiveLine &&
                        currentPositionProvider() >= startMs
                    ) {
                        -elevationAmount
                    } else {
                        0f
                    }
                }
            }
            val elevAnim = remember(sIdx) { animState.elevationFor(packElevationKey(false, sIdx.toLong())) }
            LaunchedEffect(targetElev) {
                if (elevAnim.targetValue != targetElev || elevAnim.isRunning) {
                    elevAnim.animateTo(targetElev, tween(durationMillis = 1000, easing = FastOutSlowInEasing))
                }
            }
        }

        val seekGeneration = remember { mutableStateOf(0) }
        val hasHeavyClusters = remember(clusters) { clusters.any { it.isHeavy } }
        LaunchedEffect(isActiveLine, hasHeavyClusters) {
            if (!isActiveLine || !hasHeavyClusters) return@LaunchedEffect
            var last = -1L
            snapshotFlow { currentPositionProvider() }.collect { pos ->
                if (last >= 0L && kotlin.math.abs(pos - last) > 250L) seekGeneration.value += 1
                last = pos
            }
        }

        val clusterGrowStates: List<State<Float>> =
            clusters.mapIndexed { idx, vc ->
                if (!vc.isHeavy) return@mapIndexed ZeroGrowState
                val spanMs = vc.emphasisSpanMs()
                val charDelayMs = vc.charDelayMs
                val latched = remember(vc) { BooleanArray(1) }
                val wordShouldRun by remember(vc, isActiveLine, lineEndTime) {
                    derivedStateOf(structuralEqualityPolicy()) {
                        val pos = currentPositionProvider()
                        val next =
                            if (pos < vc.wordStartMs) {
                                false
                            } else if (isActiveLine || (pos <= lineEndTime && animState.globalX.value > 0f)) {
                                true
                            } else {
                                latched[0]
                            }
                        latched[0] = next
                        next
                    }
                }
                val growAnim = animState.growAnimFor(idx)

                LaunchedEffect(wordShouldRun, seekGeneration.value, isPlaying, playbackSpeed) {
                    if (!wordShouldRun) {
                        growAnim.snapTo(0f)
                        return@LaunchedEffect
                    }
                    val currentPosition = currentPositionProvider()
                    if (!isPlaying) {
                        growAnim.stop()
                        return@LaunchedEffect
                    }
                    withContext(FixedMotionDurationScale) {
                        val elapsedSinceOwnStart = currentPosition - vc.wordStartMs - charDelayMs
                        if (elapsedSinceOwnStart < 0L) {
                            growAnim.snapTo(0f)
                            growAnim.animateTo(
                                1f,
                                tween(
                                    durationMillis = (spanMs / playbackSpeed).toInt(),
                                    delayMillis = ((-elapsedSinceOwnStart) / playbackSpeed).toInt(),
                                    easing = LinearEasing,
                                ),
                            )
                        } else {
                            val progress = (elapsedSinceOwnStart / spanMs).coerceIn(0f, 1f)
                            growAnim.snapTo(progress)
                            val remainingMs = (((1f - progress) * spanMs) / playbackSpeed).toInt()
                            if (isPlaying && remainingMs > 0) {
                                growAnim.animateTo(1f, tween(durationMillis = remainingMs, easing = LinearEasing))
                            }
                        }
                    }
                }
                growAnim.asState()
            }

        val lineEndX = if (alignedSyllables.isEmpty()) 0f else globalX(alignedSyllables.last().endOffset)
        val lastSylIdx = alignedSyllables.lastIndex
        val lineStartMs =
            alignedSyllables.firstOrNull()?.let { (it.syllable.startTime * 1000).toLong() } ?: Long.MAX_VALUE
        val reachedLineEnd by remember(lineStartMs) {
            derivedStateOf(structuralEqualityPolicy()) {
                val currentPosition = currentPositionProvider()
                currentPosition > 0L && currentPosition >= lineStartMs
            }
        }

        LaunchedEffect(isActiveLine, reachedLineEnd, lineEndX) {
            if (isActiveLine || animState.isFirstRun) return@LaunchedEffect
            val gx = animState.globalX.value
            if (reachedLineEnd && gx in 1f..(lineEndX - 0.5f)) {
                withContext(FixedMotionDurationScale) {
                    animState.globalX.animateTo(lineEndX, tween(durationMillis = 180, easing = LinearOutSlowInEasing))
                }
            } else if (!reachedLineEnd && gx != 0f) {
                animState.globalX.snapTo(0f)
            }
        }

        val curGX by animState.globalX.asState()
        val finishing = { !isActiveLine && reachedLineEnd && lastSylIdx >= 0 && curGX in 1f..(lineEndX - 0.5f) }
        val curColorState by animState.colorState.asState()
        val curSimpleState by animState.simpleState.asState()

        val clusterScales = remember(clusters) { FloatArray(clusters.size) { 1f } }
        val clusterGlowAlphas = remember(clusters) { FloatArray(clusters.size) }
        val clusterIsGlowing = remember(clusters) { BooleanArray(clusters.size) }
        val clusterDrawX = remember(clusters) { FloatArray(clusters.size) }
        val clusterDrawY = remember(clusters) { FloatArray(clusters.size) }
        val clusterLastDrawY = remember(clusters) { FloatArray(clusters.size) { Float.NaN } }
        val clusterIsYMoving = remember(clusters) { BooleanArray(clusters.size) }
        val glowPossible = remember(clusters) { clusters.any { it.isHeavy } }
        val heavyClusterIdx = remember(clusters) { clusters.indices.filter { clusters[it].isHeavy }.toIntArray() }
        val anyHeavyGrowing = {
            var growing = false
            for (i in heavyClusterIdx) {
                val g = clusterGrowStates[i].value
                if (g > 0f && g < 1f) {
                    growing = true
                    break
                }
            }
            growing
        }
        val isArabicOrRtl = remember(mainText) { isRtlText(mainText) || containsJoiningScript(mainText) }

        val clusterElevAnims =
            remember(clusters) {
                Array(clusters.size) { idx ->
                    val vc = clusters[idx]
                    val key =
                        packElevationKey(
                            vc.isHeavy,
                            if (vc.isHeavy) idx.toLong() else vc.syllableIndex.coerceAtLeast(0).toLong(),
                        )
                    animState.elevationFor(key)
                }
            }

        val maskCacheStore =
            remember(clusters, extraPaddingPx) {
                ClusterMaskCache(clusters.size, extraPaddingPx)
            }
        LaunchedEffect(maskCacheStore, prewarmMasks) {
            if (!prewarmMasks) return@LaunchedEffect
            maskCacheStore.prewarmSliced(
                count = clusters.size,
                density = density,
                layoutOf = { clusters[it].subLayout },
                glowBlurOf = {
                    val vc = clusters[it]
                    if (vc.isHeavy && !(isArabicOrRtl || vc.isRtl || vc.isJoiningScript)) fontSizePx * 0.1f else 0f
                },
            )
        }
        val wipeScratch = remember { WipeResult() }
        val romanLines = remember(romanClusters, lineCount) { groupRomanClustersByLine(romanClusters, lineCount) }
        val romanStatics =
            remember(
                romanLines,
                charXMap,
                romanStartShift,
                lineBaselines,
                lineBottoms,
                lineLefts,
                lineStarts,
                lineCount,
                fontSizePx,
                lineExtraHeight,
                totalWidth,
                extraPaddingPx,
            ) {
                buildRomanStatics(
                    romanLines = romanLines,
                    charXMap = charXMap,
                    romanStartShift = romanStartShift,
                    lineBaselines = lineBaselines,
                    lineBottoms = lineBottoms,
                    lineLefts = lineLefts,
                    lineStarts = lineStarts,
                    lineCount = lineCount,
                    fontSizePx = fontSizePx,
                    lineExtraHeight = lineExtraHeight,
                    totalWidth = totalWidth,
                    extraPaddingPx = extraPaddingPx,
                )
            }
        val sample = remember { EmphasisSample() }
        val litColorCache = remember { ColorAlphaCache() }
        val unlitColorCache = remember { ColorAlphaCache() }
        val pastBrushCache = remember { SolidColorCache() }
        val unlitBrushCache = remember { SolidColorCache() }
        val glowShadowTable = remember(fontSizePx) { GlowShadowTable(fontSizePx * 0.1f) }
        val statics =
            remember(
                clusters,
                romanStartShift,
                lineExtraHeight,
                lineIsRtl,
                lineLefts,
                lineRights,
                lineStarts,
                lineWidths,
                fontSizePx,
            ) {
                buildClusterStatics(
                    clusters = clusters,
                    romanStartShift = romanStartShift,
                    lineExtraHeight = lineExtraHeight,
                    lineIsRtl = lineIsRtl,
                    lineLefts = lineLefts,
                    lineRights = lineRights,
                    lineStarts = lineStarts,
                    lineWidths = lineWidths,
                    computePivotY = { it.subLayout.size.height * 0.8f + fontSizePx * 0.3f },
                )
            }
        val clusterMotionOff =
            remember(clusters, isArabicOrRtl) {
                BooleanArray(clusters.size) { isArabicOrRtl || clusters[it].isRtl || clusters[it].isJoiningScript }
            }
        val emphasisTables =
            remember(clusters) {
                Array(clusters.size) { idx -> if (clusters[idx].isHeavy) buildEmphasisTable(clusters[idx]) else null }
            }

        Canvas(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { text = AnnotatedString(mainText) }
                    .layout { measurable, constraints ->
                        val extraPx = extraPaddingPx.toInt()
                        val totalExtraPx = (lineCount * lineExtraHeight).toInt()
                        val bottomMargin = if (hasSyllableRomanization) (fontSizePx * 0.25f).toInt() else 0
                        val originalHeight = textLayoutResult.size.height + totalExtraPx + bottomMargin
                        val newConstraints =
                            if (constraints.hasBoundedWidth) {
                                constraints.copy(
                                    minWidth = (constraints.minWidth + extraPx * 2).coerceAtLeast(0),
                                    maxWidth = constraints.maxWidth + extraPx * 2,
                                    minHeight = originalHeight + extraPx * 2,
                                    maxHeight = originalHeight + extraPx * 2,
                                )
                            } else {
                                constraints.copy(
                                    minHeight = originalHeight + extraPx * 2,
                                    maxHeight = originalHeight + extraPx * 2,
                                )
                            }
                        val placeable = measurable.measure(newConstraints)
                        val originalWidth =
                            if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width - extraPx * 2
                        layout(originalWidth, originalHeight) {
                            placeable.placeRelative(-extraPx, -extraPx)
                        }
                    }.graphicsLayer {
                        clip = false
                        val isFinishing = finishing()
                        val heavyGrowing = anyHeavyGrowing()
                        compositingStrategy =
                            if ((isActiveLine || isFinishing || heavyGrowing) &&
                                glowPossible &&
                                heavyGrowing
                            ) {
                                CompositingStrategy.Offscreen
                            } else {
                                CompositingStrategy.Auto
                            }
                    },
        ) {
            val currentPosition = currentPositionProvider()
            val isFinishing = finishing()
            val heavyGrowing = anyHeavyGrowing()
            val activeInfo = activeInfoState.value
            val wipeSylIdx = if (isFinishing) lastSylIdx else activeInfo.index
            val wipeLineIdx = if (isFinishing) lineCount - 1 else activeInfo.lineIdx
            val isActiveSylLastOfLine = activeInfo.isLastOfLine
            val maskCache = if (isActiveLine || isFinishing || heavyGrowing) maskCacheStore else null
            val activeSylProgress = activeSylProgressState.value
            val litAlpha = 1f
            val litColor = litColorCache.get(expressiveAccent, litAlpha)
            val unlitColor = unlitColorCache.get(expressiveAccent, focusedAlpha())
            val pastColor = if (curColorState <= 0f) litColor else lerp(litColor, unlitColor, curColorState)
            val lineColorValue = if (isActiveLine || isFinishing) Color.Unspecified else lineColor()
            val inactiveBrush =
                if (!isActiveLine && !isFinishing) {
                    SolidColor(lerp(lineColorValue, expressiveAccent, curSimpleState.coerceIn(0f, 1f)))
                } else {
                    null
                }

            val n = clusters.size
            var anyGlow = false

            for (idx in 0 until n) {
                val vc = clusters[idx]
                val elevValue = clusterElevAnims[idx].value

                var scale = 1.0f
                var shift = 0f
                var glowAlpha = 0f
                var lift = 0f
                var rise = 0f

                val disableGlowAndGrow = clusterMotionOff[idx]
                val growFraction = if (currentPosition >= vc.wordStartMs) clusterGrowStates[idx].value else 0f
                var isEmphasised = false

                if (vc.isHeavy) {
                    sampleEmphasisCached(emphasisTables[idx]!!, growFraction, sample)
                    isEmphasised = growFraction > 0f && growFraction < 1f

                    lift = -emphasisLiftEm * fontSizePx * sample.lift * (1f - elevValue)

                    if (!disableGlowAndGrow) {
                        val pulse = sample.pulse * vc.intensity
                        rise = -emphasisRiseEm * fontSizePx * pulse
                        if (!vc.disableScale) {
                            scale = 1f + emphasisScaleGain * pulse
                            shift = vc.normX * emphasisShiftEm * fontSizePx * pulse
                        }
                        glowAlpha = (vc.charShadowIntensity * sample.glow).coerceIn(0f, 1f)
                    }
                }

                val drawX = statics.baseX[idx] + shift
                val drawY = statics.baseY[idx] + (if (vc.isHeavy) lift + rise else elevValue)
                val isGlowing = !disableGlowAndGrow && vc.isHeavy && isEmphasised

                clusterScales[idx] = scale
                clusterGlowAlphas[idx] = glowAlpha
                clusterIsGlowing[idx] = isGlowing
                clusterDrawX[idx] = drawX
                clusterDrawY[idx] = drawY
                val lastY = clusterLastDrawY[idx]
                val isYMoving =
                    (!lastY.isNaN() && kotlin.math.abs(drawY - lastY) > 0.001f) || clusterElevAnims[idx].isRunning
                clusterIsYMoving[idx] = isYMoving
                clusterLastDrawY[idx] = drawY
                if (isGlowing) anyGlow = true
            }

            val glowBlurRadius = fontSizePx * 0.1f

            if (anyGlow) {
                for (idx in 0 until n) {
                    if (clusterIsGlowing[idx]) {
                        val glowAlpha = clusterGlowAlphas[idx]
                        if (glowAlpha <= 0f) continue
                        val vc = clusters[idx]
                        val scale = clusterScales[idx]
                        val drawX = clusterDrawX[idx]
                        val drawY = clusterDrawY[idx]
                        if (maskCache != null) {
                            val glowMask = maskCache.peekGlow(idx) ?: continue
                            withTransform({
                                translate(drawX + extraPaddingPx, drawY + extraPaddingPx)
                                if (scale != 1.0f) {
                                    scale(
                                        scale,
                                        scale,
                                        pivot = Offset(statics.pivotX[idx], statics.pivotY[idx]),
                                    )
                                }
                            }) {
                                drawMaskTinted(
                                    mask = glowMask,
                                    maskScale = maskCache.glowScaleOf(idx),
                                    padPx = maskCache.padPx,
                                    filter = maskCache.glowFilter,
                                    alpha = glowAlpha,
                                    blendMode = BlendMode.Lighten,
                                )
                            }
                        } else {
                            val shadow = glowShadowTable.get(glowAlpha)
                            val tLeft = Offset(drawX + extraPaddingPx, drawY + extraPaddingPx)
                            withTransform({
                                if (scale != 1.0f) {
                                    scale(
                                        scale,
                                        scale,
                                        pivot = Offset(tLeft.x + statics.pivotX[idx], tLeft.y + statics.pivotY[idx]),
                                    )
                                }
                            }) {
                                drawText(
                                    textLayoutResult = vc.subLayout,
                                    topLeft = tLeft,
                                    brush = TransparentWhiteBrush,
                                    shadow = shadow,
                                    blendMode = BlendMode.Lighten,
                                )
                            }
                        }
                    }
                }
            }

            val pastBrush = pastBrushCache.get(pastColor)
            val unlitBrush = unlitBrushCache.get(unlitColor)
            val pastFilter = maskCache?.pastTint?.get(pastColor)
            val unlitFilter = maskCache?.unlitTint?.get(unlitColor)
            val inactiveFilter =
                if (maskCache != null && inactiveBrush != null) maskCache.inactiveTint.get(inactiveBrush.value) else null

            for (idx in 0 until n) {
                val vc = clusters[idx]
                val cdScale = clusterScales[idx]
                val cdDrawX = clusterDrawX[idx]
                val cdDrawY = clusterDrawY[idx]
                val isRtlLine = statics.isRtlLine[idx]
                val ll = statics.lineLeft[idx]
                val lr = statics.lineRight[idx]
                val lgs = statics.lineStart[idx]
                val lw = statics.lineWidth[idx]
                val topLeft = Offset(cdDrawX + extraPaddingPx, cdDrawY + extraPaddingPx)

                val isScaling = cdScale != 1.0f
                val isElevating = clusterIsYMoving[idx]
                val isAnimating = (isActiveLine || isFinishing || heavyGrowing) && (isScaling || isElevating)
                val mask = if (isAnimating) maskCache?.peek(idx) else null
                if (mask == null || maskCache == null) {
                    if (isScaling) {
                        withTransform({
                            translate(topLeft.x, topLeft.y)
                            scale(
                                cdScale,
                                cdScale,
                                pivot = Offset(statics.pivotX[idx], statics.pivotY[idx]),
                            )
                        }) {
                            if (inactiveBrush != null) {
                                drawText(
                                    textLayoutResult = vc.subLayout,
                                    topLeft = Offset.Zero,
                                    brush = inactiveBrush,
                                    shadow = LyricsClearShadow,
                                )
                            } else {
                                drawWipeText(
                                    vc = vc,
                                    topLeft = Offset.Zero,
                                    isRtlLine = isRtlLine,
                                    lineStart = lgs,
                                    lineWidth = lw,
                                    localStart = statics.localStart[idx],
                                    localEnd = statics.localEnd[idx],
                                    activeSylIdx = wipeSylIdx,
                                    activeLineIdx = wipeLineIdx,
                                    curGX = curGX,
                                    charXMap = charXMap,
                                    isActiveSylLastOfLine = isActiveSylLastOfLine || isFinishing,
                                    activeSylProgress = if (isFinishing) 1f else activeSylProgress,
                                    gradientWidth = gradientWidth,
                                    pastBrush = pastBrush,
                                    unlitBrush = unlitBrush,
                                    litColor = litColor,
                                    unlitColor = unlitColor,
                                    wipe = wipeScratch,
                                    shadow = LyricsClearShadow,
                                )
                            }
                        }
                    } else {
                        if (inactiveBrush != null) {
                            drawText(
                                textLayoutResult = vc.subLayout,
                                topLeft = topLeft,
                                brush = inactiveBrush,
                                shadow = LyricsClearShadow,
                            )
                        } else {
                            drawWipeText(
                                vc = vc,
                                topLeft = topLeft,
                                isRtlLine = isRtlLine,
                                lineStart = lgs,
                                lineWidth = lw,
                                localStart = statics.localStart[idx],
                                localEnd = statics.localEnd[idx],
                                activeSylIdx = wipeSylIdx,
                                activeLineIdx = wipeLineIdx,
                                curGX = curGX,
                                charXMap = charXMap,
                                isActiveSylLastOfLine = isActiveSylLastOfLine || isFinishing,
                                activeSylProgress = if (isFinishing) 1f else activeSylProgress,
                                gradientWidth = gradientWidth,
                                pastBrush = pastBrush,
                                unlitBrush = unlitBrush,
                                litColor = litColor,
                                unlitColor = unlitColor,
                                wipe = wipeScratch,
                                shadow = LyricsClearShadow,
                            )
                        }
                    }
                } else {
                    val maskScale = maskCache.scaleOf(idx)
                    withTransform({
                        translate(topLeft.x, topLeft.y)
                        if (isScaling) {
                            scale(
                                cdScale,
                                cdScale,
                                pivot = Offset(statics.pivotX[idx], statics.pivotY[idx]),
                            )
                        }
                    }) {
                        if (inactiveBrush != null) {
                            drawMaskTinted(mask, maskScale, maskCache.padPx, inactiveFilter!!)
                        } else {
                            computeWipe(
                                vc = vc,
                                isRtlLine = isRtlLine,
                                lineStart = lgs,
                                lineWidth = lw,
                                localStart = statics.localStart[idx],
                                localEnd = statics.localEnd[idx],
                                activeSylIdx = wipeSylIdx,
                                activeLineIdx = wipeLineIdx,
                                curGX = curGX,
                                isActiveSylLastOfLine = isActiveSylLastOfLine || isFinishing,
                                activeSylProgress = if (isFinishing) 1f else activeSylProgress,
                                gradientWidth = gradientWidth,
                                out = wipeScratch,
                            )
                            when (wipeScratch.mode) {
                                WIPE_PAST -> {
                                    drawMaskTinted(mask, maskScale, maskCache.padPx, pastFilter!!)
                                }

                                WIPE_UNLIT -> {
                                    drawMaskTinted(mask, maskScale, maskCache.padPx, unlitFilter!!)
                                }

                                else -> {
                                    drawMaskBand(
                                        mask,
                                        maskScale,
                                        maskCache.padPx,
                                        wipeScratch,
                                        maskCache.bandBrush(
                                            litColor,
                                            unlitColor,
                                            (wipeScratch.bandEnd - wipeScratch.bandStart) * maskScale,
                                        ),
                                        maskCache.layerPaint,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (romanLines.isNotEmpty()) {
                drawRomanizedWordClusters(
                    romanStatics = romanStatics,
                    isActiveLine = isActiveLine || isFinishing,
                    activeSylIdx = wipeSylIdx,
                    activeLineIdx = wipeLineIdx,
                    curGX = curGX,
                    isActiveSylLastOfLine = isActiveSylLastOfLine || isFinishing,
                    activeSylProgress = if (isFinishing) 1f else activeSylProgress,
                    gradientWidth = gradientWidth,
                    pastBrush = pastBrush,
                    unlitBrush = unlitBrush,
                    litColor = litColor,
                    unlitColor = unlitColor,
                    lineColor = lineColorValue,
                    curSimpleState = curSimpleState,
                    expressiveAccent = expressiveAccent,
                )
            }
        }
    }
}
