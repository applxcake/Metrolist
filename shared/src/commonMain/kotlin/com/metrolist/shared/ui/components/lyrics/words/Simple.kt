package com.metrolist.shared.ui.components.lyrics.words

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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlinx.coroutines.withContext

@Composable
internal fun SimpleWordAnimation(
    mainText: String,
    words: List<WordTimestamp>,
    isActiveLine: Boolean,
    positionProvider: () -> Long,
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
    val currentPositionProvider by rememberUpdatedState(positionProvider)
    val density = LocalDensity.current
    val fontSizePx = remember(lyricStyle) { with(density) { lyricStyle.fontSize.toPx() } }
    val gradientWidth = fontSizePx * 1.25f
    val extraPaddingPx = fontSizePx * 0.3f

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
            if (offset >= charXMap.size) return totalWidth
            return charXMap[offset]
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
            remember(formattedMainText, textLayoutResult, alignedSyllables, lyricStyle) {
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

                    val safeStart = start.coerceIn(0, maxOf(0, formattedMainText.length - 1))
                    val safeEnd = minOf(end, maxOf(0, formattedMainText.length - 1))
                    val li = textLayoutResult.getLineForOffset(safeStart)
                    val eli = textLayoutResult.getLineForOffset(safeEnd)
                    val hStart = textLayoutResult.getHorizontalPosition(safeStart, true)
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
                    val runSylIdx = sylIndexFor(m)
                    var j = idx
                    while (
                        j + 1 < metaList.size &&
                        metaList[j + 1].lineIdx == m.lineIdx &&
                        sylIndexFor(metaList[j + 1]) == runSylIdx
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
                            subLayout = subLayout,
                            syllableIndex = runSylIdx,
                        ),
                    )
                    idx = j + 1
                }
                list
            }

        val animState = remember(mainText) { LyricAnimationState() }

        val activeSylIdxState =
            remember(alignedSyllables) {
                derivedStateOf {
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
        val activeSylIdx by activeSylIdxState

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

        val activeSylProgressState =
            remember(activeS) {
                derivedStateOf {
                val currentPosition = currentPositionProvider()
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
        LaunchedEffect(activeSylIdx, alignedSyllables, totalWidth, isPlaying, playbackSpeed) {
            val currentPosition = currentPositionProvider()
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

        val lineEndX = if (alignedSyllables.isEmpty()) 0f else globalX(alignedSyllables.last().endOffset)
        val lastSylIdx = alignedSyllables.lastIndex
        val lineStartMs = alignedSyllables.firstOrNull()?.let { (it.syllable.startTime * 1000).toLong() } ?: Long.MAX_VALUE
        val reachedLineEnd by remember(lineStartMs) {
            derivedStateOf {
                val currentPosition = currentPositionProvider()
                currentPosition > 0L && currentPosition >= lineStartMs
            }
        }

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
        val showWipe = isActiveLine || isFinishing
        val wipeSylIdx = if (isFinishing) lastSylIdx else activeSylIdx
        val wipeLineIdx = if (isFinishing) lineCount - 1 else activeLineIdx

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
                        compositingStrategy = if (showWipe) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                    },
        ) {
            val currentPosition = currentPositionProvider()
            val activeSylProgress = activeSylProgressState.value
            val litAlpha = 1f
            val litColor = expressiveAccent.copy(alpha = litAlpha)
            val unlitColor = expressiveAccent.copy(alpha = focusedAlpha)
            val clearShadow = Shadow(color = Color.Transparent, offset = Offset.Zero, blurRadius = 0f)

            val pastBrush = SolidColor(litColor)
            val unlitBrush = SolidColor(unlitColor)
            val n = clusters.size

            for (idx in 0 until n) {
                val vc = clusters[idx]
                val gapShift =
                    calculateGapShift(
                        syllableIndex = vc.syllableIndex,
                        romanStartShift = romanStartShift,
                    )
                val cdDrawX = vc.x + gapShift
                val cdDrawY = vc.y + vc.lineIdx * lineExtraHeight
                val isRtlLine = lineIsRtl[vc.lineIdx]
                val ll = lineLefts[vc.lineIdx]
                val lr = lineRights[vc.lineIdx]
                val lgs = lineStarts[vc.lineIdx]
                val lw = lineWidths[vc.lineIdx]
                val topLeft = Offset(cdDrawX + extraPaddingPx, cdDrawY + extraPaddingPx)

                fun DrawScope.drawClusterContent(targetTopLeft: Offset = Offset.Zero) {
                    if (!showWipe) {
                        drawText(
                            textLayoutResult = vc.subLayout,
                            topLeft = targetTopLeft,
                            brush = SolidColor(lineColor),
                            shadow = clearShadow,
                        )
                    } else {
                        drawWipeText(
                            vc = vc,
                            topLeft = targetTopLeft,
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
                            shadow = clearShadow,
                            gapShift = gapShift,
                        )
                    }
                }

                drawClusterContent(topLeft)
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
                    isActiveLine = showWipe,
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
                    curSimpleState = 0f,
                    expressiveAccent = expressiveAccent,
                    totalWidth = totalWidth,
                    extraPaddingPx = extraPaddingPx,
                )
            }
        }
    }
}
