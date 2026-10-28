/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics.words

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import com.metrolist.shared.model.WordTimestamp
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.lyrics.LYRICS_LINE_HORIZONTAL_PADDING
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

private const val EXPRESSIVE_GLOW_BLUR_FACTOR = 0.6f

@Composable
internal fun ExpressiveWordAnimation(
    mainText: String,
    words: List<WordTimestamp>,
    isActiveLine: Boolean,
    positionProvider: () -> Long,
    adjustedEndTimeMs: Long?,
    lyricStyle: TextStyle,
    lineColor: () -> Color,
    expressiveAccent: Color,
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
    val gradientWidth = fontSizePx * 0.4f
    val shadowBlurRadius = fontSizePx * 0.15f
    val extraPaddingPx = minOf(fontSizePx * 0.4f, with(density) { LYRICS_LINE_HORIZONTAL_PADDING.toPx() })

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

        val metrics = remember(textLayoutResult) { WordLineMetrics(textLayoutResult) }
        val lineCount = metrics.lineCount
        val lineLefts = metrics.lineLefts
        val lineRights = metrics.lineRights
        val lineStarts = metrics.lineStarts
        val lineWidths = metrics.lineWidths
        val totalWidth = metrics.totalWidth
        val lineIsRtl = metrics.lineIsRtl
        val lineBaselines = metrics.lineBaselines
        val lineBottoms = metrics.lineBottoms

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
            showSyllableRomanization && romanClusters.isNotEmpty()

        val lineExtraHeight =
            remember(hasSyllableRomanization, fontSizePx) {
                if (hasSyllableRomanization) (fontSizePx * 1.05f) else 0f
            }

        val reconstructedWords =
            remember(alignedSyllables, formattedMainText) {
                reconstructWords(alignedSyllables, formattedMainText)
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
            )
        val charXMap = charPositionMaps.charXMap
        val romanStartShift = charPositionMaps.romanStartShift

        fun globalX(offset: Int): Float {
            if (offset < 0) return 0f
            return charXMap[offset.coerceIn(0, charXMap.size - 1)]
        }

        val sylBounds =
            remember(alignedSyllables, charXMap, textLayoutResult, formattedMainText) {
                buildSyllableBounds(alignedSyllables, charXMap, textLayoutResult, formattedMainText)
            }

        val (sylGroupPos, sylGroupSize) =
            remember(alignedSyllables, reconstructedWords) {
                val posArr = IntArray(alignedSyllables.size)
                val sizeArr = IntArray(alignedSyllables.size) { 1 }
                var sylBase = 0
                for (word in reconstructedWords) {
                    val size = word.syllables.size
                    if (size > 1) {
                        for (pos in 0 until size) {
                            val gi = sylBase + pos
                            posArr[gi] = pos
                            sizeArr[gi] = size
                        }
                    }
                    sylBase += size
                }
                posArr to sizeArr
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

        val clusters =
            remember(
                formattedMainText,
                textLayoutResult,
                reconstructedWords,
                alignedSyllables,
                lyricStyle,
            ) {
                val metaList = buildInitialClusterMetas(formattedMainText, textLayoutResult, lineIsRtl)

                for ((wordIdx, word) in reconstructedWords.withIndex()) {
                    val wordText = word.syllables.joinToString("") { it.syllable.text }
                    val isWordJoining = isJoiningScript(wordText)
                    for (syl in word.syllables) {
                        val sylText = syl.syllable.text
                        if (sylText.isEmpty()) continue

                        val isJoining = isWordJoining || isJoiningScript(sylText)
                        val sylStartMs = (syl.syllable.startTime * 1000).toLong()
                        val sylEndMs = (syl.syllable.endTime * 1000).toLong()

                        for (m in metasInRange(metaList, syl.startOffset, syl.endOffset)) {
                            val isWhitespace = formattedMainText[m.start].isWhitespace()
                            val joiningMeta = !isWhitespace && isJoining
                            m.isHeavy = true
                            m.isJoiningScript = joiningMeta
                            m.wordIndex = if (!isWhitespace) wordIdx else -1
                            m.wordStartMs = if (joiningMeta) word.wordStartTimeMs else sylStartMs
                            m.wordEndMs = if (joiningMeta) word.wordEndTimeMs else sylEndMs
                        }
                    }
                }

                buildVisualClusters(
                    metaList = metaList,
                    alignedSyllables = alignedSyllables,
                    formattedMainText = formattedMainText,
                    lineBaselines = lineBaselines,
                    lyricStyle = lyricStyle,
                    expressiveAccent = expressiveAccent,
                    textMeasurer = textMeasurer,
                )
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
                val isActive by remember(
                    ssMs,
                    seMs,
                ) { derivedStateOf(structuralEqualityPolicy()) { currentPositionProvider() in ssMs..seMs } }
                val isSung by remember(seMs) { derivedStateOf(structuralEqualityPolicy()) { currentPositionProvider() > seMs } }
                LaunchedEffect(isActive, isSung, isPlaying, playbackSpeed) {
                    val currentPosition = currentPositionProvider()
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
                                val startProgress =
                                    ((currentPosition - ssMs).toFloat() / (seMs - ssMs).coerceAtLeast(1)).coerceIn(
                                        0f,
                                        1f,
                                    )
                                anim.snapTo(startProgress)
                                val remainingMs =
                                    (((seMs - currentPosition) / playbackSpeed).coerceAtLeast(16f)).toInt()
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

        val activeSylIdxState = rememberActiveSyllableIdxState(alignedSyllables) { currentPositionProvider() }
        val activeInfoState =
            rememberActiveSylInfoState(activeSylIdxState, alignedSyllables, textLayoutResult, formattedMainText)
        val activeSylProgressState =
            rememberActiveSylProgressState(activeSylIdxState, alignedSyllables) { currentPositionProvider() }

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

        LaunchWiperAnimation(
            animState = animState,
            isActiveLine = isActiveLine,
            alignedSyllables = alignedSyllables,
            sylBounds = sylBounds,
            totalWidth = totalWidth,
            isPlaying = isPlaying,
            playbackSpeed = playbackSpeed,
            activeSylIdxState = activeSylIdxState,
            currentPositionProvider = { currentPositionProvider() },
            lineEndX = lineEndX,
            reachedLineEnd = reachedLineEnd,
        )

        LaunchLineColorAnimations(
            animState = animState,
            isActiveLine = isActiveLine,
            lineStartTime = lineStartTime,
            effectiveEndTimeMs = effectiveEndTimeMs,
            currentPositionProvider = { currentPositionProvider() },
        )

        LaunchedEffect(Unit) { animState.isFirstRun = false }

        val curGX by animState.globalX.asState()
        val finishing = { !isActiveLine && reachedLineEnd && lastSylIdx >= 0 && curGX in 1f..(lineEndX - 0.5f) }
        val curColorState by animState.colorState.asState()
        val curSimpleState by animState.simpleState.asState()
        val sylSungFactorValues = remember(sylSungFactors) { FloatArray(sylSungFactors.size) }
        val isArabicOrRtl = remember(mainText) { isRtlText(mainText) || isJoiningScript(mainText) }

        val (clusterGroupPos, clusterGroupSize) =
            remember(clusters) {
                val posArr = IntArray(clusters.size)
                val sizeArr = IntArray(clusters.size) { 1 }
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
                        posArr[k] = k - i
                        sizeArr[k] = groupSize
                    }
                    i = j + 1
                }
                posArr to sizeArr
            }

        val litColorCache = remember { ColorAlphaCache() }
        val unlitColorCache = remember { ColorAlphaCache() }
        val pastBrushCache = remember { SolidColorCache() }
        val unlitBrushCache = remember { SolidColorCache() }
        val activeUnlitBrushCache = remember { SolidColorCache() }
        val activeUnlitFilterCache = remember { TintFilterCache() }
        val activeUnlitColorCache = remember { ColorAlphaCache() }
        val transparentAccentBrushCache = remember { SolidColorCache() }
        val transparentAccentColorCache = remember { ColorAlphaCache() }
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
                    computePivotY = {
                        it.subLayout.size.height
                            .toFloat()
                    },
                )
            }
        val clusterMotionOff =
            remember(clusters, isArabicOrRtl) {
                BooleanArray(clusters.size) { isArabicOrRtl || clusters[it].isRtl || clusters[it].isJoiningScript }
            }
        val clusterGroupSizeF =
            remember(clusters) { FloatArray(clusters.size) { clusterGroupSize[it].coerceAtLeast(1).toFloat() } }
        val clusterGroupFrac =
            remember(clusters) { FloatArray(clusters.size) { clusterGroupPos[it].toFloat() / clusterGroupSizeF[it] } }
        val clusterWordDurMs =
            remember(clusters) {
                FloatArray(clusters.size) {
                    (clusters[it].wordEndMs - clusters[it].wordStartMs).coerceAtLeast(100L).toFloat()
                }
            }
        val clusterInWordGroup =
            remember(clusters, alignedSyllables) {
                BooleanArray(clusters.size) {
                    val si = clusters[it].syllableIndex
                    si != -1 && sylGroupSize[si] > 1
                }
            }
        val clusterIsNextOfDash =
            remember(clusters, alignedSyllables) {
                BooleanArray(clusters.size) {
                    val si = clusters[it].syllableIndex
                    si != -1 && sylIsNextOfDash[si]
                }
            }
        val clusterSylGroupPos =
            remember(clusters, alignedSyllables) {
                IntArray(clusters.size) {
                    val si = clusters[it].syllableIndex
                    if (si != -1) sylGroupPos[si] else 0
                }
            }
        val clusterBaseImpact =
            remember(clusters, alignedSyllables) {
                FloatArray(clusters.size) { idx ->
                    val vc = clusters[idx]
                    val wDurMs = (vc.wordEndMs - vc.wordStartMs).toFloat()
                    val len =
                        if (vc.syllableIndex != -1) {
                            sylTextLen[vc.syllableIndex]
                        } else {
                            (vc.end - vc.start).coerceAtLeast(
                                1,
                            )
                        }
                    val impactRatio = wDurMs / len
                    (
                        ((impactRatio - 100f) / 250f).coerceIn(0f, 1f) * 0.6f +
                            ((wDurMs - 300f) / 1500f).coerceIn(0f, 1f) * 0.4f
                    ).coerceIn(0f, 1f)
                }
            }

        val clusterScaleX = remember(clusters) { FloatArray(clusters.size) { 1f } }
        val clusterScaleY = remember(clusters) { FloatArray(clusters.size) { 1f } }
        val clusterGlowAlphas = remember(clusters) { FloatArray(clusters.size) }
        val clusterIsGlowing = remember(clusters) { BooleanArray(clusters.size) }
        val clusterDrawX = remember(clusters) { FloatArray(clusters.size) }
        val clusterDrawY = remember(clusters) { FloatArray(clusters.size) }
        val glowPossible = remember(clusters) { clusters.any { it.isHeavy } }

        val lineTotalPushScratch = remember(lineCount) { FloatArray(lineCount) }
        val lineCurrentPushScratch = remember(lineCount) { FloatArray(lineCount) }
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
                glowBlurOf = { if (clusters[it].isHeavy) shadowBlurRadius * EXPRESSIVE_GLOW_BLUR_FACTOR else 0f },
            )
        }
        val wipeScratch = remember { WipeResult() }
        val romanLines = remember(romanClusters, lineCount) { groupRomanClustersByLine(romanClusters, lineCount) }
        val romanStatics =
            remember(
                romanLines,
                charXMap,
                sylBounds,
                romanStartShift,
                lineBaselines,
                lineBottoms,
                lineLefts,
                lineRights,
                lineStarts,
                lineIsRtl,
                alignment,
                widthPx,
                lineCount,
                fontSizePx,
                lineExtraHeight,
                totalWidth,
                extraPaddingPx,
            ) {
                buildRomanStatics(
                    romanLines = romanLines,
                    charXMap = charXMap,
                    sylBounds = sylBounds,
                    romanStartShift = romanStartShift,
                    lineBaselines = lineBaselines,
                    lineBottoms = lineBottoms,
                    lineLefts = lineLefts,
                    lineRights = lineRights,
                    lineStarts = lineStarts,
                    lineIsRtl = lineIsRtl,
                    alignment = alignment,
                    canvasWidthPx = widthPx.toFloat(),
                    lineCount = lineCount,
                    fontSizePx = fontSizePx,
                    lineExtraHeight = lineExtraHeight,
                    totalWidth = totalWidth,
                    extraPaddingPx = extraPaddingPx,
                )
            }

        Canvas(
            modifier =
                Modifier
                    .lyricsWordCanvasLayout(
                        mainText = mainText,
                        textLayoutResult = textLayoutResult,
                        lineCount = lineCount,
                        lineExtraHeight = lineExtraHeight,
                        hasSyllableRomanization = hasSyllableRomanization,
                        fontSizePx = fontSizePx,
                        extraPaddingPx = extraPaddingPx,
                    ).graphicsLayer {
                        clip = false
                        val isFinishing = finishing()
                        compositingStrategy =
                            if ((isActiveLine || isFinishing) && glowPossible) {
                                CompositingStrategy.Offscreen
                            } else {
                                CompositingStrategy.Auto
                            }
                    },
        ) {
            val currentPosition = if (isActiveLine) currentPositionProvider() else 0L
            val isFinishing = finishing()
            val activeInfo = activeInfoState.value
            val wipeSylIdx = if (isFinishing) lastSylIdx else activeInfo.index
            val wipeLineIdx = if (isFinishing) lineCount - 1 else activeInfo.lineIdx
            val isActiveSylLastOfLine = activeInfo.isLastOfLine
            val maskCache = if (isActiveLine || isFinishing) maskCacheStore else null
            val activeSylProgress = activeSylProgressState.value
            if (isActiveLine) {
                for (i in sylSungFactorValues.indices) sylSungFactorValues[i] = sylSungFactors[i].value
            }
            val litColor = litColorCache.get(expressiveAccent, 1f)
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

            lineTotalPushScratch.fill(0f)
            lineCurrentPushScratch.fill(0f)

            for (idx in 0 until n) {
                val vc = clusters[idx]
                val disableMotion = clusterMotionOff[idx]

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

                    val groupSizeF = clusterGroupSizeF[idx]
                    val charLp =
                        if (isWordActive || isWordSung) {
                            val wProg = (currentPosition - wStartMs).toFloat() / clusterWordDurMs[idx]
                            ((wProg - clusterGroupFrac[idx]) * groupSizeF).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                    val nudgeScale =
                        if (!isWordSung && sungFactor > 0f) {
                            0.038f * sin(charLp * PI.toFloat()) * exp(-3f * charLp)
                        } else {
                            0f
                        }

                    var crescendoDeltaX = 0f
                    var crescendoDeltaY = 0f
                    val inWordGroup = clusterInWordGroup[idx]
                    val isNextOfDash = clusterIsNextOfDash[idx]
                    if (isActiveLine && (inWordGroup || isNextOfDash)) {
                        val groupPos = clusterSylGroupPos[idx]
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
                                val springOut =
                                    totalAtEnd * exp(-decay * pOut) * cos(freq * pOut * PI.toFloat()) * (1f - pOut)
                                crescendoDeltaX = springOut
                                crescendoDeltaY = springOut
                            } else {
                                val base = groupPos * baseScalePerSegment
                                val springPart =
                                    peakScale *
                                        (
                                            1f -
                                                exp(-decay * sungFactor) * cos(freq * sungFactor * PI.toFloat()) *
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
                        val fadeFactor = (sungFactor * 5f).coerceIn(0f, 1f) * ((1f - sungFactor) * 8f).coerceIn(0f, 1f)
                        val impactFactor = clusterBaseImpact[idx] * fadeFactor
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

            for (idx in 0 until n) {
                val vc = clusters[idx]
                val lineIdx = vc.lineIdx
                val alignShift =
                    when (alignment) {
                        TextAlign.Center -> -lineTotalPushScratch[lineIdx] / 2f
                        TextAlign.Right, TextAlign.End -> -lineTotalPushScratch[lineIdx]
                        else -> 0f
                    }
                val drawX = statics.baseX[idx] + alignShift + lineCurrentPushScratch[lineIdx]
                val drawY = statics.baseY[idx]
                clusterDrawX[idx] = drawX
                clusterDrawY[idx] = drawY
                lineCurrentPushScratch[lineIdx] += vc.width * (clusterScaleX[idx] - 1f)
            }

            val minVisibleGlowAlpha = 0.02f

            if (anyGlow) {
                val transparentAccentColor = transparentAccentColorCache.get(expressiveAccent, 0f)
                val transparentAccentBrush = transparentAccentBrushCache.get(transparentAccentColor)
                for (idx in 0 until n) {
                    if (clusterIsGlowing[idx]) {
                        val glowAlpha = clusterGlowAlphas[idx]
                        if (glowAlpha < minVisibleGlowAlpha) continue
                        val vc = clusters[idx]
                        val sx = clusterScaleX[idx]
                        val sy = clusterScaleY[idx]
                        val drawX = clusterDrawX[idx]
                        val drawY = clusterDrawY[idx]
                        val tLeft = Offset(drawX + extraPaddingPx, drawY + extraPaddingPx)
                        if (maskCache != null) {
                            val glowMask = maskCache.peekGlow(idx) ?: continue
                            withTransform({
                                translate(tLeft.x, tLeft.y)
                                if (sx != 1.0f || sy != 1.0f) {
                                    scale(sx, sy, pivot = Offset(statics.pivotX[idx], statics.pivotY[idx]))
                                }
                            }) {
                                drawMaskTinted(
                                    mask = glowMask,
                                    maskScale = maskCache.glowScaleOf(idx),
                                    padPx = maskCache.padPx,
                                    filter = maskCache.glowTint.get(expressiveAccent),
                                    alpha = glowAlpha,
                                    blendMode = BlendMode.Lighten,
                                )
                            }
                        } else {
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
                                        pivot = Offset(tLeft.x + statics.pivotX[idx], tLeft.y + statics.pivotY[idx]),
                                    )
                                }
                            }) {
                                drawText(
                                    textLayoutResult = vc.subLayout,
                                    topLeft = tLeft,
                                    brush = transparentAccentBrush,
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

            val fadeProgress =
                if (isFinishing) {
                    1f
                } else if (isActiveLine && wipeSylIdx in sylSungFactorValues.indices) {
                    sylSungFactorValues[wipeSylIdx].coerceIn(0f, 1f)
                } else {
                    activeSylProgress.coerceIn(0f, 1f)
                }
            val startAlpha = focusedAlpha()
            val fadeAlpha = (startAlpha + (1f - startAlpha) * fadeProgress).coerceIn(startAlpha, 1f)
            val activeUnlitColor =
                if (isActiveLine && wipeSylIdx != -1) {
                    activeUnlitColorCache.get(expressiveAccent, fadeAlpha)
                } else {
                    unlitColor
                }
            val activeUnlitBrush = activeUnlitBrushCache.get(activeUnlitColor)
            val activeUnlitFilter = activeUnlitFilterCache.get(activeUnlitColor)

            for (idx in 0 until n) {
                val vc = clusters[idx]
                val cdScaleX = clusterScaleX[idx]
                val cdScaleY = clusterScaleY[idx]
                val cdDrawX = clusterDrawX[idx]
                val cdDrawY = clusterDrawY[idx]
                val isRtlLine = statics.isRtlLine[idx]
                val lgs = statics.lineStart[idx]
                val lw = statics.lineWidth[idx]
                val topLeft = Offset(cdDrawX + extraPaddingPx, cdDrawY + extraPaddingPx)

                val lastSylIdxOfCluster = if (vc.lastSyllableIndex != -1) vc.lastSyllableIndex else vc.syllableIndex
                val isPastSylCluster =
                    (wipeLineIdx != -1 && vc.lineIdx < wipeLineIdx) ||
                        (isActiveLine && wipeSylIdx != -1 && lastSylIdxOfCluster != -1 && lastSylIdxOfCluster < wipeSylIdx)
                val isActiveSylCluster = isActiveLine && wipeSylIdx != -1 && lastSylIdxOfCluster == wipeSylIdx
                val clusterUnlitBrush =
                    when {
                        isPastSylCluster -> pastBrush
                        isActiveSylCluster -> activeUnlitBrush
                        else -> unlitBrush
                    }
                val clusterUnlitColor =
                    when {
                        isPastSylCluster -> pastColor
                        isActiveSylCluster -> activeUnlitColor
                        else -> unlitColor
                    }

                val isScaling = cdScaleX != 1.0f || cdScaleY != 1.0f
                val isAnimating = isActiveLine && isScaling
                val mask = if (isAnimating) maskCache?.peek(idx) else null
                if (mask == null || maskCache == null) {
                    if (isScaling) {
                        withTransform({
                            translate(topLeft.x, topLeft.y)
                            scale(
                                cdScaleX,
                                cdScaleY,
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
                                    isActiveSylLastOfLine = isActiveSylLastOfLine || isFinishing,
                                    activeSylProgress = if (isFinishing) 1f else activeSylProgress,
                                    gradientWidth = gradientWidth,
                                    pastBrush = pastBrush,
                                    unlitBrush = clusterUnlitBrush,
                                    litColor = litColor,
                                    unlitColor = clusterUnlitColor,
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
                                isActiveSylLastOfLine = isActiveSylLastOfLine || isFinishing,
                                activeSylProgress = if (isFinishing) 1f else activeSylProgress,
                                gradientWidth = gradientWidth,
                                pastBrush = pastBrush,
                                unlitBrush = clusterUnlitBrush,
                                litColor = litColor,
                                unlitColor = clusterUnlitColor,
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
                                cdScaleX,
                                cdScaleY,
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
                                    val filter =
                                        when {
                                            isPastSylCluster -> pastFilter!!
                                            isActiveSylCluster -> activeUnlitFilter
                                            else -> unlitFilter!!
                                        }
                                    drawMaskTinted(mask, maskScale, maskCache.padPx, filter)
                                }

                                else -> {
                                    drawMaskBand(
                                        mask,
                                        maskScale,
                                        maskCache.padPx,
                                        wipeScratch,
                                        maskCache.bandBrush(
                                            litColor,
                                            clusterUnlitColor,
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
