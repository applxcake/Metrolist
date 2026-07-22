package com.metrolist.shared.ui.components.lyrics.words

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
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
import com.metrolist.shared.model.WordTimestamp

@Composable
internal fun SimpleWordAnimation(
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
) {
    val density = LocalDensity.current
    val fontSizePx = remember(lyricStyle) { with(density) { lyricStyle.fontSize.toPx() } }
    val gradientWidth = fontSizePx * 1.25f
    val extraPaddingPx = fontSizePx * 0.3f

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val widthPx = constraints.maxWidth
        if (widthPx <= 0) return@BoxWithConstraints

        val textLayoutResult =
            remember(mainText, lyricStyle, widthPx) {
                textMeasurer.measure(
                    text = AnnotatedString(mainText),
                    style = lyricStyle,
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

        val charXMap =
            remember(textLayoutResult, lineStarts) {
                FloatArray(mainText.length + 1) { i ->
                    val idx = minOf(i, mainText.length - 1)
                    val li = textLayoutResult.getLineForOffset(idx)
                    val h = textLayoutResult.getHorizontalPosition(minOf(i, mainText.length), true)
                    val local = if (lineIsRtl[li]) textLayoutResult.getLineRight(li) - h else h - textLayoutResult.getLineLeft(li)
                    lineStarts[li] + local
                }
            }

        fun globalX(offset: Int): Float {
            if (offset < 0) return 0f
            if (offset >= charXMap.size) return totalWidth
            return charXMap[offset]
        }

        val alignedSyllables =
            remember(words, mainText) {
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
            remember(mainText, textLayoutResult, alignedSyllables, lyricStyle) {
                val metaList = mutableListOf<ClusterMeta>()
                var i = 0
                while (i < mainText.length) {
                    val start = i
                    val end =
                        if (i + 1 < mainText.length && mainText[i].isHighSurrogate() &&
                            mainText[i + 1].isLowSurrogate()
                        ) {
                            i + 2
                        } else {
                            i + 1
                        }
                    i = end

                    val li = textLayoutResult.getLineForOffset(start)
                    val eli = textLayoutResult.getLineForOffset(minOf(end, mainText.length - 1))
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
                    val subLayout = measureRun(mainText.substring(m.start, last.end))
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
                if (activeS !=
                    null
                ) {
                    textLayoutResult.getLineForOffset(activeS.startOffset.coerceIn(0, maxOf(0, mainText.length - 1)))
                } else {
                    -1
                }
            }
        val isActiveSylLastOfLine =
            remember(activeSylIdx, alignedSyllables, activeLineIdx, textLayoutResult) {
                if (activeSylIdx != -1 && activeSylIdx < alignedSyllables.size && activeLineIdx != -1) {
                    activeSylIdx == alignedSyllables.lastIndex || (
                        activeSylIdx < alignedSyllables.lastIndex &&
                            textLayoutResult.getLineForOffset(
                                alignedSyllables[activeSylIdx + 1].startOffset.coerceIn(0, maxOf(0, mainText.length - 1)),
                            ) > activeLineIdx
                    )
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

        LaunchedEffect(activeSylIdx, alignedSyllables, totalWidth) {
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

                val remainingMs = (dur - elapsed).toInt()
                if (remainingMs > 0) {
                    animState.globalX.animateTo(sgEnd, tween(durationMillis = remainingMs, easing = LinearEasing))
                }
            }
        }

        LaunchedEffect(Unit) { animState.isFirstRun = false }

        val curGX by animState.globalX.asState()

        Canvas(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { text = AnnotatedString(mainText) }
                    .layout { measurable, constraints ->
                        val extraPx = extraPaddingPx.toInt()
                        val originalHeight = textLayoutResult.size.height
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
                        compositingStrategy = if (isActiveLine) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                    },
        ) {
            val litAlpha = 1f
            val litColor = expressiveAccent.copy(alpha = litAlpha)
            val unlitColor = expressiveAccent.copy(alpha = focusedAlpha)
            val clearShadow = Shadow(color = Color.Transparent, offset = Offset.Zero, blurRadius = 0f)

            val pastBrush = SolidColor(litColor)
            val unlitBrush = SolidColor(unlitColor)
            val n = clusters.size

            for (idx in 0 until n) {
                val vc = clusters[idx]
                val cdDrawX = vc.x
                val cdDrawY = vc.y
                val isRtlLine = lineIsRtl[vc.lineIdx]
                val ll = lineLefts[vc.lineIdx]
                val lr = lineRights[vc.lineIdx]
                val lgs = lineStarts[vc.lineIdx]
                val lw = lineWidths[vc.lineIdx]
                val topLeft = Offset(cdDrawX + extraPaddingPx, cdDrawY + extraPaddingPx)

                if (!isActiveLine) {
                    drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, color = lineColor, shadow = clearShadow)
                } else {
                    val halfGradientWidth = gradientWidth / 2f
                    val localStart = if (isRtlLine) lr - (vc.x + vc.width) else vc.x - ll
                    val localEnd = localStart + vc.width

                    val isPartOfActiveSyl = vc.syllableIndex != -1 && vc.syllableIndex == activeSylIdx
                    val effectiveLineIdx = if (isPartOfActiveSyl) vc.lineIdx else activeLineIdx

                    val rawLocalX = curGX - lgs
                    val brushShift =
                        if (vc.lineIdx == effectiveLineIdx && isActiveSylLastOfLine) {
                            activeSylProgress * halfGradientWidth
                        } else {
                            0f
                        }

                    val localX =
                        when {
                            isPartOfActiveSyl -> rawLocalX + brushShift
                            vc.lineIdx < activeLineIdx -> lw + gradientWidth * 2f
                            vc.lineIdx > activeLineIdx -> -gradientWidth * 2f
                            else -> rawLocalX + brushShift
                        }

                    if (localX >= localEnd + halfGradientWidth) {
                        drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, brush = pastBrush, shadow = clearShadow)
                    } else if (localX <= localStart - halfGradientWidth) {
                        drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, brush = unlitBrush, shadow = clearShadow)
                    } else {
                        val translate = if (isRtlLine) lr - localX else ll + localX
                        val bandStart: Float
                        val bandEnd: Float
                        if (localX < halfGradientWidth) {
                            val growProgress = (localX / halfGradientWidth).coerceIn(0f, 1f)
                            if (isRtlLine) {
                                bandStart = lr - gradientWidth * growProgress
                                bandEnd = lr
                            } else {
                                bandStart = ll
                                bandEnd = ll + gradientWidth * growProgress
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
                        drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, brush = brush, shadow = clearShadow)
                    }
                }
            }
        }
    }
}
