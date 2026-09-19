package com.metrolist.shared.ui.components.lyrics.words

import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.metrolist.shared.model.WordTimestamp
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import androidx.compose.ui.graphics.Canvas as GraphicsCanvas

@Composable
internal fun ExpressiveWordAnimation(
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
    textMeasurer: TextMeasurer,
    isPlaying: Boolean = true,
    romanizedWords: List<WordTimestamp>? = null,
    romanizedText: String? = null,
    showSyllableRomanization: Boolean = false,
) {
    val density = LocalDensity.current
    val fontSizePx = remember(lyricStyle) { with(density) { lyricStyle.fontSize.toPx() } }
    val gradientWidth = fontSizePx * 1.25f
    val shadowBlurRadius = fontSizePx * 0.15f
    val extraPaddingPx = fontSizePx * 0.4f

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
            remember(words, formattedMainText) {
                val strippedToOriginal = ArrayList<Int>(formattedMainText.length + 1)
                val strippedBuilder = StringBuilder(formattedMainText.length)
                for (i in formattedMainText.indices) {
                    val c = formattedMainText[i]
                    if (!c.isBidiOrInvisible()) {
                        strippedBuilder.append(c)
                        strippedToOriginal.add(i)
                    }
                }
                strippedToOriginal.add(formattedMainText.length)
                val strippedMain = strippedBuilder.toString()

                var searchIdx = 0
                val totalSylLen = words.sumOf { it.text.stripBidiControls().length }.coerceAtLeast(1)
                words.mapIndexed { _, syl ->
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

        val hasSyllableRomanization = showSyllableRomanization && romanClusters.isNotEmpty() && !isRtlText(formattedMainText)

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
                        val hasSpaceBetween = gapEnd > gapStart && formattedMainText.substring(gapStart, gapEnd).contains(' ')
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

        val sylGroupPos = remember(alignedSyllables, reconstructedWords) { IntArray(alignedSyllables.size) }
        val sylGroupSize = remember(alignedSyllables, reconstructedWords) { IntArray(alignedSyllables.size) { 1 } }
        val sylGroupIsLast = remember(alignedSyllables, reconstructedWords) { BooleanArray(alignedSyllables.size) }
        val sylGroupEndMs = remember(alignedSyllables, reconstructedWords) { LongArray(alignedSyllables.size) }
        run {
            var sylBase = 0
            for (word in reconstructedWords) {
                val size = word.syllables.size
                if (size > 1) {
                    for (pos in 0 until size) {
                        val gi = sylBase + pos
                        sylGroupPos[gi] = pos
                        sylGroupSize[gi] = size
                        sylGroupIsLast[gi] = pos == size - 1
                        sylGroupEndMs[gi] = word.wordEndTimeMs
                    }
                }
                sylBase += size
            }
        }

        val sylIsNextOfDash =
            remember(alignedSyllables, formattedMainText) {
                BooleanArray(alignedSyllables.size) { i ->
                    if (i == 0) {
                        false
                    } else {
                        val prev = alignedSyllables[i - 1]
                        val current = alignedSyllables[i]
                        val prevHasDash = prev.syllable.text.any { it.isDash() }
                        val gapHasDash =
                            if (current.startOffset > prev.endOffset) {
                                formattedMainText
                                    .substring(
                                        prev.endOffset.coerceIn(0, formattedMainText.length),
                                        current.startOffset.coerceIn(0, formattedMainText.length),
                                    ).any { it.isDash() }
                            } else {
                                false
                            }
                        prevHasDash || gapHasDash
                    }
                }
            }
        val sylTextLen =
            remember(alignedSyllables) {
                IntArray(alignedSyllables.size) { i ->
                    alignedSyllables[i]
                        .syllable.text.length
                        .coerceAtLeast(1)
                }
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
            remember(formattedMainText, textLayoutResult, reconstructedWords, alignedSyllables, lyricStyle, isBackground) {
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
                    val hEnd = if (li == eli) textLayoutResult.getHorizontalPosition(end, true) else textLayoutResult.getLineRight(li)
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

                for (word in reconstructedWords) {
                    for (syl in word.syllables) {
                        val sylText = syl.syllable.text
                        val sylLen = sylText.length
                        if (sylLen <= 0) continue

                        val isCjk = isCJK(sylText)
                        val isJoining = isJoiningScript(sylText)

                        val sylStartMs = (syl.syllable.startTime * 1000).toLong()
                        val sylEndMs = (syl.syllable.endTime * 1000).toLong()

                        var minMs = 200f
                        var msRange = 300f

                        if (isCjk) {
                            minMs = 400f
                            msRange = 400f
                        }

                        if (!isBackground) {
                            val msPerLetter = (sylEndMs - sylStartMs).toFloat()
                            val ssx = globalX(syl.startOffset)
                            val sex = globalX(syl.endOffset)
                            val sw = sex - ssx
                            val raw = (msPerLetter - minMs) / msRange
                            val intensity = 0.3f + 0.7f * raw.coerceIn(0f, 1f)

                            val isLongSyl = sylLen > 5
                            val isShortDuration = msPerLetter < 1500f
                            var maxDecayRate = 0f
                            if (isLongSyl || isShortDuration) {
                                var decayStrength = 0f
                                if (isLongSyl) decayStrength += ((sylLen - 5).toFloat() / 3f).coerceIn(0f, 1f) * 0.4f
                                if (isShortDuration) decayStrength += (1f - ((msPerLetter - 1000f) / 500f)).coerceAtLeast(0f) * 0.4f
                                maxDecayRate = decayStrength.coerceIn(0f, 0.85f)
                            }

                            val sylMetas = metasInRange(syl.startOffset, syl.endOffset)
                            val numChars = sylMetas.size
                            val baseDelayPerChar = (sylEndMs - sylStartMs) * 0.09f

                            sylMetas.forEachIndexed { charIdx, m ->
                                m.isHeavy = true
                                m.isJoiningScript = isJoining
                                m.wordStartMs = sylStartMs
                                m.wordEndMs = sylEndMs
                                m.intensity = intensity
                                val cc = globalX(m.start) + (globalX(m.end) - globalX(m.start)) / 2f
                                m.normX = if (sw > 0f) ((cc - ssx) / sw) * 2f - 1f else 0f
                                m.charDelayMs = (baseDelayPerChar * charIdx).toLong()

                                val positionInWord = if (numChars > 1) charIdx.toFloat() / (numChars - 1).toFloat() else 0f
                                val decayFactor = 1.0f - positionInWord * maxDecayRate
                                val charProgress = intensity * decayFactor

                                val baseGrowth = if (numChars <= 3) 0.04f else 0.03f
                                m.charMaxScale = 1.0f + baseGrowth + charProgress * 0.04f
                                m.charShadowIntensity = 0.15f + charProgress * 0.2f

                                val normalizedGrowth = (m.charMaxScale - 1.0f) / 0.08f
                                m.charTranslateYPeak = -normalizedGrowth * 6f
                            }
                        } else {
                            assignSharedElev(listOf(syl))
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
                        var j = idx
                        while (
                            j + 1 < metaList.size && metaList[j + 1].isHeavy && metaList[j + 1].isJoiningScript &&
                            metaList[j + 1].lineIdx == m.lineIdx && metaList[j + 1].wordStartMs == m.wordStartMs &&
                            metaList[j + 1].wordEndMs == m.wordEndMs
                        ) {
                            j++
                        }
                        val runMetas = metaList.subList(idx, j + 1)
                        val runLeft = runMetas.minOf { it.x }
                        val runRight = runMetas.maxOf { it.x + it.width }
                        val last = metaList[j]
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
                                syllableIndex = sylIndexFor(m),
                            ),
                        )
                        idx = j + 1
                    } else {
                        val runSylIdx = sylIndexFor(m)
                        var j = idx
                        while (
                            j + 1 < metaList.size && !metaList[j + 1].isHeavy &&
                            metaList[j + 1].lineIdx == m.lineIdx && sylIndexFor(metaList[j + 1]) == runSylIdx
                        ) {
                            j++
                        }
                        val runMetas = metaList.subList(idx, j + 1)
                        val runLeft = runMetas.minOf { it.x }
                        val runRight = runMetas.maxOf { it.x + it.width }
                        val last = metaList[j]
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
                                sharedElevationCenter = m.sharedElevationCenter,
                                subLayout = subLayout,
                                syllableIndex = runSylIdx,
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

        val sylSungFactors = remember(alignedSyllables) { alignedSyllables.map { Animatable(0f) } }
        val playbackSpeed = Settings.shared.playbackSpeed.coerceAtLeast(0.1f)
        if (isActiveLine) {
            alignedSyllables.forEachIndexed { idx, s ->
                val ssMs = (s.syllable.startTime * 1000).toLong()
                val seMs = (s.syllable.endTime * 1000).toLong()
                val isActive = currentPosition in ssMs..seMs
                val isSung = currentPosition > seMs
                LaunchedEffect(isActive, isSung, isPlaying, playbackSpeed) {
                    if (!isPlaying) {
                        sylSungFactors[idx].stop()
                        return@LaunchedEffect
                    }
                    withContext(FixedMotionDurationScale) {
                        val anim = sylSungFactors[idx]
                        when {
                            isSung -> {
                                anim.snapTo(1f)
                            }

                            isActive -> {
                                val startProgress = ((currentPosition - ssMs).toFloat() / (seMs - ssMs).coerceAtLeast(1)).coerceIn(0f, 1f)
                                anim.snapTo(startProgress)
                                val remainingMs = (((seMs - currentPosition) / playbackSpeed).coerceAtLeast(16f)).toInt()
                                anim.animateTo(1f, tween(remainingMs, easing = LinearEasing))
                            }

                            else -> {
                                anim.snapTo(0f)
                            }
                        }
                    }
                }
            }
        }

        val activeSylIdx =
            remember(currentPosition, alignedSyllables) {
                var lo = 0
                var hi = alignedSyllables.size - 1
                var ans = -1
                while (lo <= hi) {
                    val mid = (lo + hi) / 2
                    val ss = (alignedSyllables[mid].syllable.startTime * 1000).toLong()
                    if (ss <= currentPosition) {
                        ans = mid
                        lo = mid + 1
                    } else {
                        hi = mid - 1
                    }
                }
                ans
            }

        val activeS = remember(activeSylIdx, alignedSyllables) { alignedSyllables.getOrNull(activeSylIdx) }
        val activeLineIdx =
            remember(activeS, textLayoutResult) {
                if (activeS != null) {
                    textLayoutResult.getLineForOffset(activeS.startOffset.coerceIn(0, maxOf(0, formattedMainText.length - 1)))
                } else {
                    -1
                }
            }
        val isActiveSylLastOfLine =
            remember(activeSylIdx, alignedSyllables, activeLineIdx, textLayoutResult, formattedMainText) {
                if (activeSylIdx != -1 && activeSylIdx < alignedSyllables.size && activeLineIdx != -1) {
                    if (activeSylIdx == alignedSyllables.lastIndex) {
                        true
                    } else {
                        val currentSyl = alignedSyllables[activeSylIdx]
                        val nextSyl = alignedSyllables[activeSylIdx + 1]
                        val nextLineIdx =
                            textLayoutResult.getLineForOffset(
                                nextSyl.startOffset.coerceIn(
                                    0,
                                    maxOf(
                                        0,
                                        formattedMainText.length - 1,
                                    ),
                                ),
                            )
                        val sOffset = minOf(currentSyl.startOffset, nextSyl.startOffset).coerceIn(0, formattedMainText.length)
                        val eOffset = maxOf(currentSyl.endOffset, nextSyl.startOffset).coerceIn(0, formattedMainText.length)
                        val hasNewlineBetween = formattedMainText.substring(sOffset, eOffset).contains('\n')
                        nextLineIdx > activeLineIdx || hasNewlineBetween
                    }
                } else {
                    false
                }
            }

        val activeSylProgress =
            remember(currentPosition, activeS) {
                if (activeS != null) {
                    val ssMs = (activeS.syllable.startTime * 1000).toLong()
                    val seMs = (activeS.syllable.endTime * 1000).toLong()
                    val dur = maxOf(1L, seMs - ssMs)
                    ((currentPosition - ssMs).coerceIn(0L, dur)).toFloat() / dur.toFloat()
                } else {
                    0f
                }
            }

        LaunchedEffect(activeSylIdx, alignedSyllables, totalWidth, isPlaying, playbackSpeed) {
            if (!isPlaying) {
                animState.globalX.stop()
                return@LaunchedEffect
            }
            if (activeSylIdx == -1) {
                if (animState.isFirstRun) {
                    animState.globalX.snapTo(0f)
                } else {
                    animState.globalX.animateTo(0f, spring(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy))
                }
            } else {
                val s = alignedSyllables[activeSylIdx]
                val ssMs = (s.syllable.startTime * 1000).toLong()
                val seMs = (s.syllable.endTime * 1000).toLong()
                val sgStart = globalX(s.startOffset)
                val sgEnd = globalX(s.endOffset)
                val dur = maxOf(1L, seMs - ssMs)
                val elapsed = (currentPosition - ssMs).coerceIn(0L, dur)
                val progress = elapsed.toFloat() / dur.toFloat()
                val startValue = sgStart + (sgEnd - sgStart) * progress

                val jumpedFar = kotlin.math.abs(animState.globalX.value - startValue) > totalWidth * 0.3f
                if (animState.isFirstRun || jumpedFar) {
                    animState.globalX.snapTo(startValue)
                }

                val remainingMs = ((dur - elapsed) / playbackSpeed).toInt()
                if (remainingMs > 0) {
                    withContext(FixedMotionDurationScale) {
                        animState.globalX.animateTo(sgEnd, tween(durationMillis = remainingMs, easing = LinearEasing))
                    }
                }
            }
        }

        val targetCS = if (currentPosition > effectiveEndTimeMs) 1f else 0f
        val targetSS = if (currentPosition in lineStartTime..effectiveEndTimeMs) 1f else 0f

        LaunchedEffect(targetCS) {
            if (animState.isFirstRun) {
                animState.colorState.snapTo(targetCS)
            } else {
                animState.colorState.animateTo(targetCS, spring(stiffness = 400f, dampingRatio = Spring.DampingRatioNoBouncy))
            }
        }

        LaunchedEffect(targetSS) {
            if (animState.isFirstRun) {
                animState.simpleState.snapTo(targetSS)
            } else {
                animState.simpleState.animateTo(targetSS, spring(stiffness = 200f, dampingRatio = Spring.DampingRatioNoBouncy))
            }
        }

        val lineEndX = if (alignedSyllables.isEmpty()) 0f else globalX(alignedSyllables.last().endOffset)
        val lastSylIdx = alignedSyllables.lastIndex
        val lineStartMs = alignedSyllables.firstOrNull()?.let { (it.syllable.startTime * 1000).toLong() } ?: Long.MAX_VALUE
        val reachedLineEnd = currentPosition > 0L && currentPosition >= lineStartMs

        LaunchedEffect(isActiveLine, lineEndX) {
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

        LaunchedEffect(Unit) { animState.isFirstRun = false }

        val curGX by animState.globalX.asState()
        val isFinishing = !isActiveLine && reachedLineEnd && lastSylIdx >= 0 && curGX in 1f..(lineEndX - 0.5f)
        val wipeSylIdx = if (isFinishing) lastSylIdx else activeSylIdx
        val wipeLineIdx = if (isFinishing) lineCount - 1 else activeLineIdx
        val curColorState by animState.colorState.asState()
        val curSimpleState by animState.simpleState.asState()
        val sylSungFactorValues = FloatArray(sylSungFactors.size) { i -> sylSungFactors[i].value }
        val isArabicOrRtl = remember(mainText) { isRtlText(mainText) || containsJoiningScript(mainText) }

        val clusterGroupPos = remember(clusters) { IntArray(clusters.size) }
        val clusterGroupSize = remember(clusters) { IntArray(clusters.size) { 1 } }
        run {
            var i = 0
            while (i < clusters.size) {
                val vc = clusters[i]
                if (!vc.isHeavy) {
                    i++
                    continue
                }
                var j = i
                while (
                    j + 1 < clusters.size &&
                    clusters[j + 1].isHeavy &&
                    clusters[j + 1].wordStartMs == vc.wordStartMs &&
                    clusters[j + 1].wordEndMs == vc.wordEndMs
                ) {
                    j++
                }
                val groupSize = j - i + 1
                for (k in i..j) {
                    clusterGroupPos[k] = k - i
                    clusterGroupSize[k] = groupSize
                }
                i = j + 1
            }
        }

        val clusterScaleX = remember(clusters) { FloatArray(clusters.size) { 1f } }
        val clusterScaleY = remember(clusters) { FloatArray(clusters.size) { 1f } }
        val clusterGlowAlphas = remember(clusters) { FloatArray(clusters.size) }
        val clusterIsGlowing = remember(clusters) { BooleanArray(clusters.size) }
        val clusterDrawX = remember(clusters) { FloatArray(clusters.size) }
        val clusterDrawY = remember(clusters) { FloatArray(clusters.size) }
        val clusterGapShifts = remember(clusters) { FloatArray(clusters.size) }
        var anyGlowPossible by remember(clusters) { mutableStateOf(true) }

        val lineTotalPushScratch = remember(lineCount) { FloatArray(lineCount) }
        val lineCurrentPushScratch = remember(lineCount) { FloatArray(lineCount) }
        val maxClusterW =
            remember(clusters) {
                (clusters.maxOfOrNull { it.subLayout.size.width } ?: 1).coerceIn(1, 2048)
            }
        val maxClusterH =
            remember(clusters) {
                (clusters.maxOfOrNull { it.subLayout.size.height } ?: 1).coerceIn(1, 2048)
            }
        val scratchBmp =
            remember(maxClusterW, maxClusterH, isActiveLine) {
                if (isActiveLine && isLyricsBitmapRenderingRequired) ImageBitmap(maxClusterW, maxClusterH) else null
            }
        val scratchCanvas = remember(scratchBmp) { scratchBmp?.let { GraphicsCanvas(it) } }
        val scratchScope = remember { CanvasDrawScope() }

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
                        val originalWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width - extraPx * 2
                        layout(originalWidth, originalHeight) {
                            placeable.placeRelative(-extraPx, -extraPx)
                        }
                    }.graphicsLayer {
                        clip = false
                        compositingStrategy =
                            if ((isActiveLine || isFinishing) &&
                                anyGlowPossible
                            ) {
                                CompositingStrategy.Offscreen
                            } else {
                                CompositingStrategy.Auto
                            }
                    },
        ) {
            val litAlpha = 1f
            val litColor = expressiveAccent.copy(alpha = litAlpha)
            val unlitColor = expressiveAccent.copy(alpha = focusedAlpha)
            val pastColor = if (curColorState <= 0f) litColor else lerp(litColor, unlitColor, curColorState)
            val inactiveBrush =
                if (!isActiveLine &&
                    !isFinishing
                ) {
                    SolidColor(lerp(lineColor, expressiveAccent, curSimpleState.coerceIn(0f, 1f)))
                } else {
                    null
                }

            val n = clusters.size
            var anyGlow = false

            lineTotalPushScratch.fill(0f)
            lineCurrentPushScratch.fill(0f)

            for (idx in 0 until n) {
                val vc = clusters[idx]
                val disableMotion = isArabicOrRtl || vc.isRtl || vc.isJoiningScript

                var scaleX = 1f
                var scaleY = 1f
                var glowAlpha = 0f

                if (!disableMotion && vc.isHeavy) {
                    val wStartMs = vc.wordStartMs
                    val wEndMs = vc.wordEndMs
                    val isWordSung = isActiveLine && currentPosition > wEndMs
                    val isWordActive = isActiveLine && currentPosition in wStartMs..wEndMs
                    val sylIdxForFactor = vc.syllableIndex
                    val sungFactor =
                        if (isActiveLine && sylIdxForFactor != -1 && sylIdxForFactor < sylSungFactorValues.size) {
                            sylSungFactorValues[sylIdxForFactor]
                        } else {
                            0f
                        }
                    val timeSinceStart = (currentPosition - wStartMs).toFloat()
                    val wobble =
                        if (isActiveLine && timeSinceStart in 0f..750f) {
                            if (timeSinceStart < 125f) {
                                timeSinceStart / 125f
                            } else {
                                (1f - (timeSinceStart - 125f) / 625f).coerceAtLeast(0f)
                            }
                        } else {
                            0f
                        }

                    val posInGroup = clusterGroupPos[idx]
                    val groupSize = clusterGroupSize[idx].coerceAtLeast(1)
                    val charLp =
                        if (isWordActive || isWordSung) {
                            val wDur = (wEndMs - wStartMs).coerceAtLeast(100).toFloat()
                            val wProg = (currentPosition - wStartMs).toFloat() / wDur
                            ((wProg - posInGroup.toFloat() / groupSize) * groupSize).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                    val nudgeScale =
                        if (!isWordSung && sungFactor > 0f) {
                            0.038f * kotlin.math.sin(charLp * PI.toFloat()) * kotlin.math.exp(-3f * charLp)
                        } else {
                            0f
                        }

                    var crescendoDeltaX = 0f
                    var crescendoDeltaY = 0f
                    val sylIdx = vc.syllableIndex
                    val inWordGroup = sylIdx != -1 && sylGroupSize[sylIdx] > 1
                    val isNextOfDash = sylIdx != -1 && sylIsNextOfDash[sylIdx]
                    if (isActiveLine && (inWordGroup || isNextOfDash)) {
                        val groupPos = if (sylIdx != -1) sylGroupPos[sylIdx] else 0
                        val timeSinceEnd = (currentPosition - wEndMs).toFloat()
                        val exitDuration = 600f
                        val pOut = (timeSinceEnd / exitDuration).coerceIn(0f, 1f)
                        val peakScale = 0.06f
                        val decay = 3.5f
                        val freq = 5.0f
                        val baseScalePerSegment = 0.012f
                        if (isNextOfDash) {
                            if (pOut > 0f) {
                                val baseAtEnd = groupPos * baseScalePerSegment
                                val totalAtEnd = baseAtEnd + peakScale
                                val springOut = totalAtEnd * kotlin.math.exp(-decay * pOut) * cos(freq * pOut * PI.toFloat()) * (1f - pOut)
                                crescendoDeltaX = springOut
                                crescendoDeltaY = springOut
                            } else {
                                val base = groupPos * baseScalePerSegment
                                val springPart =
                                    peakScale *
                                        (
                                            1f -
                                                kotlin.math.exp(-decay * sungFactor) * cos(freq * sungFactor * PI.toFloat()) *
                                                (1f - sungFactor)
                                        )
                                crescendoDeltaX = base + springPart
                                crescendoDeltaY = base + springPart
                            }
                        } else if (inWordGroup) {
                            val boost = if (sungFactor > 0f) 0.02f * (1f - sungFactor) else 0f
                            val base = (groupPos * baseScalePerSegment) + boost
                            crescendoDeltaX = base
                            crescendoDeltaY = base
                        }
                    }

                    scaleX = 1f + (wobble * 0.025f) + crescendoDeltaX + (nudgeScale * 0.3f)
                    scaleY = 1f + (wobble * 0.015f) + crescendoDeltaY + nudgeScale

                    if (!isWordSung && sungFactor > 0.001f) {
                        val wDurMs = (wEndMs - wStartMs)
                        val sylIdxForFactor = vc.syllableIndex
                        val wordLenChars = if (sylIdxForFactor != -1) sylTextLen[sylIdxForFactor] else (vc.end - vc.start).coerceAtLeast(1)
                        val impactRatio = wDurMs.toFloat() / wordLenChars
                        val fadeFactor = (sungFactor * 5f).coerceIn(0f, 1f) * ((1f - sungFactor) * 8f).coerceIn(0f, 1f)
                        val impactFactor =
                            (
                                ((impactRatio - 100f) / 250f).coerceIn(0f, 1f) * 0.6f +
                                    ((wDurMs.toFloat() - 300f) / 1500f).coerceIn(0f, 1f) * 0.4f
                            ).coerceIn(0f, 1f) * fadeFactor
                        glowAlpha = (0.35f * impactFactor).coerceIn(0f, 0.4f)
                    }
                }

                clusterScaleX[idx] = scaleX
                clusterScaleY[idx] = scaleY
                clusterGlowAlphas[idx] = glowAlpha
                val isGlowing = glowAlpha > 0.001f
                clusterIsGlowing[idx] = isGlowing
                if (isGlowing) anyGlow = true

                lineTotalPushScratch[vc.lineIdx] += vc.width * (scaleX - 1f)
            }
            anyGlowPossible = anyGlow

            for (idx in 0 until n) {
                val vc = clusters[idx]
                val lineIdx = vc.lineIdx
                val alignShift =
                    when (alignment) {
                        TextAlign.Center -> -lineTotalPushScratch[lineIdx] / 2f
                        TextAlign.Right, TextAlign.End -> -lineTotalPushScratch[lineIdx]
                        else -> 0f
                    }
                val gapShift =
                    calculateGapShift(
                        syllableIndex = vc.syllableIndex,
                        romanStartShift = romanStartShift,
                    )
                val drawX = vc.x + gapShift + alignShift + lineCurrentPushScratch[lineIdx]
                val drawY = vc.y + vc.lineIdx * lineExtraHeight
                clusterDrawX[idx] = drawX
                clusterDrawY[idx] = drawY
                clusterGapShifts[idx] = gapShift + alignShift + lineCurrentPushScratch[lineIdx]
                lineCurrentPushScratch[lineIdx] += vc.width * (clusterScaleX[idx] - 1f)
            }

            val minVisibleGlowAlpha = 0.02f

            if (anyGlow) {
                val transparentAccent = expressiveAccent.copy(alpha = 0f)
                for (idx in 0 until n) {
                    if (clusterIsGlowing[idx]) {
                        val glowAlpha = clusterGlowAlphas[idx]
                        if (glowAlpha < minVisibleGlowAlpha) continue
                        val vc = clusters[idx]
                        val sx = clusterScaleX[idx]
                        val sy = clusterScaleY[idx]
                        val drawX = clusterDrawX[idx]
                        val drawY = clusterDrawY[idx]
                        val shadow =
                            Shadow(
                                color = expressiveAccent.copy(alpha = glowAlpha),
                                offset = Offset.Zero,
                                blurRadius = maxOf(shadowBlurRadius * 0.35f, shadowBlurRadius * glowAlpha * 2f),
                            )
                        withTransform({
                            if (sx != 1.0f || sy != 1.0f) {
                                scale(
                                    sx,
                                    sy,
                                    pivot =
                                        Offset(
                                            drawX + extraPaddingPx + vc.width / 2f,
                                            drawY + extraPaddingPx + vc.subLayout.size.height,
                                        ),
                                )
                            }
                        }) {
                            drawText(
                                textLayoutResult = vc.subLayout,
                                topLeft = Offset(drawX + extraPaddingPx, drawY + extraPaddingPx),
                                brush = SolidColor(transparentAccent),
                                shadow = shadow,
                                blendMode = BlendMode.Lighten,
                            )
                        }
                    }
                }
            }

            val pastBrush = SolidColor(pastColor)
            val unlitBrush = SolidColor(unlitColor)

            for (idx in 0 until n) {
                val vc = clusters[idx]
                val cdScaleX = clusterScaleX[idx]
                val cdScaleY = clusterScaleY[idx]
                val cdDrawX = clusterDrawX[idx]
                val cdDrawY = clusterDrawY[idx]
                val isRtlLine = lineIsRtl[vc.lineIdx]
                val ll = lineLefts[vc.lineIdx]
                val lr = lineRights[vc.lineIdx]
                val lgs = lineStarts[vc.lineIdx]
                val lw = lineWidths[vc.lineIdx]
                val topLeft = Offset(cdDrawX + extraPaddingPx, cdDrawY + extraPaddingPx)

                val isScaling = cdScaleX != 1.0f || cdScaleY != 1.0f
                val isAnimating = isActiveLine && isScaling
                if (!isLyricsBitmapRenderingRequired || !isAnimating || scratchCanvas == null || scratchBmp == null) {
                    if (isScaling) {
                        withTransform({
                            translate(topLeft.x, topLeft.y)
                            scale(
                                cdScaleX,
                                cdScaleY,
                                pivot =
                                    Offset(
                                        vc.width / 2f,
                                        vc.subLayout.size.height
                                            .toFloat(),
                                    ),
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
                                    cdDrawX = cdDrawX,
                                    isRtlLine = isRtlLine,
                                    lineLeft = ll,
                                    lineRight = lr,
                                    lineStart = lgs,
                                    lineWidth = lw,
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
                                    shadow = LyricsClearShadow,
                                    gapShift = clusterGapShifts[idx],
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
                                cdDrawX = cdDrawX,
                                isRtlLine = isRtlLine,
                                lineLeft = ll,
                                lineRight = lr,
                                lineStart = lgs,
                                lineWidth = lw,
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
                                shadow = LyricsClearShadow,
                                gapShift = clusterGapShifts[idx],
                            )
                        }
                    }
                } else {
                    val w = minOf(scratchBmp.width, maxOf(1, vc.subLayout.size.width))
                    val h = minOf(scratchBmp.height, maxOf(1, vc.subLayout.size.height))
                    scratchScope.draw(
                        density = this,
                        layoutDirection = LayoutDirection.Ltr,
                        canvas = scratchCanvas,
                        size = Size(w.toFloat(), h.toFloat()),
                    ) {
                        drawRect(Color.Transparent, blendMode = BlendMode.Clear)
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
                                cdDrawX = cdDrawX,
                                isRtlLine = isRtlLine,
                                lineLeft = ll,
                                lineRight = lr,
                                lineStart = lgs,
                                lineWidth = lw,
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
                                shadow = LyricsClearShadow,
                                gapShift = clusterGapShifts[idx],
                            )
                        }
                    }
                    withTransform({
                        translate(topLeft.x, topLeft.y)
                        if (isScaling) {
                            scale(
                                cdScaleX,
                                cdScaleY,
                                pivot =
                                    Offset(
                                        vc.width / 2f,
                                        vc.subLayout.size.height
                                            .toFloat(),
                                    ),
                            )
                        }
                    }) {
                        drawImage(
                            image = scratchBmp,
                            srcOffset = IntOffset.Zero,
                            srcSize = IntSize(w, h),
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(w, h),
                            filterQuality = FilterQuality.Low,
                        )
                    }
                }
            }

            if (romanClusters.isNotEmpty()) {
                drawRomanizedWordClusters(
                    romanClusters = romanClusters,
                    charXMap = charXMap,
                    romanStartShift = romanStartShift,
                    lineBaselines = lineBaselines,
                    lineBottoms = lineBottoms,
                    lineRights = lineRights,
                    lineLefts = lineLefts,
                    lineStarts = lineStarts,
                    lineWidths = lineWidths,
                    lineCount = lineCount,
                    fontSizePx = fontSizePx,
                    lineExtraHeight = lineExtraHeight,
                    currentPosition = currentPosition,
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
                    lineColor = lineColor,
                    curSimpleState = curSimpleState,
                    expressiveAccent = expressiveAccent,
                    totalWidth = totalWidth,
                    extraPaddingPx = extraPaddingPx,
                )
            }
        }
    }
}
