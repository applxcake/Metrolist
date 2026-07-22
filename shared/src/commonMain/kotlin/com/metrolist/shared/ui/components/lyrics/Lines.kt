package com.metrolist.shared.ui.components.lyrics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.WordTimestamp
import com.metrolist.shared.settings.Settings
import kotlin.math.PI
import kotlin.math.cos

@Composable
internal fun InlineLyricsLine(
    entry: LyricsEntry,
    isActive: Boolean,
    signedDistance: Int = 0,
    distance: Int,
    staggerDelayMs: Long = 0L,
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
    textMeasurer: TextMeasurer,
    isInteractive: Boolean = true,
) {
    val allWords  = entry.words
    val mainWords = remember(allWords) { allWords?.filter { !it.isBackground }.takeIf { !it.isNullOrEmpty() } }
    val bgWords   = remember(allWords) {
        allWords
            ?.filter { it.isBackground }
            ?.map { it.copy(text = it.text.replace("(", "").replace(")", "")) }
            .takeIf { !it.isNullOrEmpty() }
    }
    val hasBg     = bgWords != null

    val colorScheme       = MaterialTheme.colorScheme
    val lyricsTextSize    = Settings.shared.lyricsTextSize * textSizeMultiplier
    val lyricsLineSpacing = Settings.shared.lyricsLineSpacing

    val activeAlpha  = 1f
    val focusedAlpha = 0.15f
    val targetAlpha = if (isActive || isSelectionMode) {
        activeAlpha
    } else if (isAutoScrollEnabled) {
        when (distance) {
            0    -> focusedAlpha
            1, 2 -> 0.12f
            3    -> 0.09f
            else -> 0.06f
        }
    } else {
        0.6f
    }

    val staggerDurationMs = (750 + staggerDelayMs).toInt()
    val scaleStaggerDurationMs = (800 + staggerDelayMs * 2).toInt()
    val animatedAlpha    by animateFloatAsState(
        targetAlpha,
        tween(staggerDurationMs, easing = FastOutSlowInEasing),
        label = "lyricsLineAlpha"
    )
    val visibilityFactor by animateFloatAsState(
        if (isActive || isSelectionMode) 1f else 0f,
        tween(250, easing = FastOutSlowInEasing),
        label = "lyricsLineVisibility",
    )

    val targetScale = if (isActive || isSelectionMode) {
        1.0f
    } else if (isAutoScrollEnabled) {
        when (distance) {
            0, 1 -> 0.97f
            2, 3 -> 0.93f
            4    -> 0.90f
            else -> 0.85f
        }
    } else {
        0.92f
    }
    val animatedScaleState = animateFloatAsState(
        targetScale,
        tween(scaleStaggerDurationMs, easing = FastOutSlowInEasing),
        label = "lyricsLineScale"
    )
    val lineColor = textColor.copy(alpha = animatedAlpha)

    val isRtlContent = remember(entry.text) { isRtlText(entry.text) }
    val hasJoiningScript = remember(entry.text) { containsJoiningScript(entry.text) }

    val bodyFontFamily = MaterialTheme.typography.bodyLarge.fontFamily
    val mainStyle = remember(lyricsTextSize, lyricsLineSpacing, hasJoiningScript, alignment, isRtlContent, bodyFontFamily) {
        TextStyle(
            fontSize      = lyricsTextSize.sp,
            fontWeight    = FontWeight.Bold,
            lineHeight    = (lyricsTextSize * lyricsLineSpacing).sp,
            letterSpacing = if (hasJoiningScript) 0.sp else (-0.5).sp,
            textAlign     = alignment,
            textDirection = if (isRtlContent) TextDirection.ContentOrRtl else TextDirection.ContentOrLtr,
            fontFamily    = bodyFontFamily,
            textMotion    = TextMotion.Animated,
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

    val romanizeAsMain = Settings.shared.lyricsRomanizeAsMain && !entry.romanizedText.isNullOrBlank()
    val mainText = if (romanizeAsMain) entry.romanizedText else entry.text
    val bgText   = remember(bgWords) {
        bgWords?.joinToString("") { it.text.trimEnd() + if (it.hasTrailingSpace) " " else "" }?.trim() ?: ""
    }

    val hAlign = when (alignment) {
        TextAlign.Center -> Alignment.CenterHorizontally
        TextAlign.End    -> Alignment.End
        else             -> Alignment.Start
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val s = animatedScaleState.value
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin.Center
            }
            .background(
                color = if (isSelected) colorScheme.primary.copy(alpha = 0.15f) else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (isInteractive) {
                    Modifier
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button) { onSeek() }
                        .semantics {
                            if (isSelectionMode) selected = isSelected
                        }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = when (alignment) {
            TextAlign.Center -> Alignment.Center
            TextAlign.End    -> Alignment.CenterEnd
            else             -> Alignment.CenterStart
        },
    ) {
        Column(horizontalAlignment = hAlign) {
            val bgMargin = 10.dp
            val bgBeforeMain = remember(mainWords, bgWords) {
                val mainStart = mainWords?.firstOrNull()?.startTime
                val bgStart = bgWords?.firstOrNull()?.startTime
                mainStart != null && bgStart != null && bgStart < mainStart
            }

            val mainContent: @Composable () -> Unit = {
                // Main vocal
                if (isLrcSynced && isActive && !mainWords.isNullOrEmpty() && !isSelectionMode && !romanizeAsMain) {
                    WordLevelLyrics(
                        mainText        = mainText,
                        words           = mainWords,
                        isActiveLine    = isActive,
                        currentPosition = currentPosition,
                        adjustedEndTimeMs = adjustedEndTimeMs,
                        lyricStyle      = mainStyle,
                        lineColor       = lineColor,
                        expressiveAccent = textColor,
                        isBackground    = false,
                        focusedAlpha    = focusedAlpha,
                        alignment       = alignment,
                        textMeasurer    = textMeasurer,
                    )
                } else {
                    Text(
                        text     = mainText,
                        style    = mainStyle.copy(color = lineColor),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            val bgContent: @Composable () -> Unit = {
                //  Background/harmony vocal
                if (hasBg && bgText.isNotBlank()) {
                    val targetBgAlpha = (0.72f * visibilityFactor).coerceAtLeast(0.6f)
                    AnimatedVisibility(
                        visible = isActive || isSelectionMode,
                        enter = fadeIn(tween(350, easing = FastOutSlowInEasing)) +
                            expandVertically(
                                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                            ),
                        exit = fadeOut(tween(300, easing = FastOutSlowInEasing)) +
                            shrinkVertically(
                                spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                            ),
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(
                                    top    = if (bgBeforeMain) 0.dp else bgMargin,
                                    bottom = if (bgBeforeMain) bgMargin else 0.dp,
                                )
                                .graphicsLayer { alpha = targetBgAlpha },
                        ) {
                            if (isLrcSynced && isActive && bgWords.isNotEmpty() && !isSelectionMode) {
                                WordLevelLyrics(
                                    mainText        = bgText,
                                    words           = bgWords,
                                    isActiveLine    = isActive,
                                    currentPosition = currentPosition,
                                    adjustedEndTimeMs = adjustedEndTimeMs,
                                    lyricStyle      = bgStyle,
                                    lineColor       = textColor,
                                    expressiveAccent = textColor,
                                    isBackground    = true,
                                    focusedAlpha    = focusedAlpha,
                                    alignment       = alignment,
                                    textMeasurer    = textMeasurer,
                                )
                            } else if (bgText.isNotBlank()) {
                                Text(
                                    text     = bgText,
                                    style    = bgStyle.copy(color = textColor),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            if (bgBeforeMain) {
                bgContent()
                mainContent()
            } else {
                mainContent()
                bgContent()
            }

            val roman = remember(entry.romanizedText, entry.text) {
                entry.romanizedText?.takeIf { it.isNotBlank() && it != entry.text }
            }
            val translated = remember(entry.translatedText, entry.text, roman) {
                entry.translatedText?.takeIf { it.isNotBlank() && it != entry.text && it != roman }
            }
            val translatedWords = remember(translated, allWords, entry.time, entry.endTime) {
                translated?.let { buildFakeTranslatedWords(it, entry) }
            }
            val romanizeAsMainSetting = Settings.shared.lyricsRomanizeAsMain
            val secondaryLines = remember(romanizeAsMainSetting, roman, translated, translatedWords, entry.text) {
                buildList {
                    if (romanizeAsMainSetting && roman != null) {
                        add(entry.text)
                    } else {
                        if (roman != null) add(roman)
                    }
                    if (translated != null && translatedWords == null) add(translated)
                }
            }
            secondaryLines.forEach { secondary ->
                Text(
                    text = secondary,
                    style = bgStyle.copy(
                        color = textColor.copy(alpha = (0.72f * visibilityFactor).coerceAtLeast(0.6f)),
                        fontStyle = FontStyle.Normal,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                )
            }
            if (translated != null && translatedWords != null && !romanizeAsMainSetting) {
                if (isActive && isLrcSynced && !isSelectionMode) {
                    WordLevelLyrics(
                        mainText          = translated,
                        words             = translatedWords,
                        isActiveLine      = true,
                        currentPosition   = currentPosition,
                        adjustedEndTimeMs = adjustedEndTimeMs,
                        lyricStyle        = bgStyle.copy(fontStyle = FontStyle.Normal),
                        lineColor         = textColor.copy(alpha = (0.72f * visibilityFactor).coerceAtLeast(0.6f)),
                        expressiveAccent  = textColor,
                        isBackground      = false,
                        focusedAlpha      = 0.72f,
                        alignment         = alignment,
                        textMeasurer      = textMeasurer,
                    )
                } else {
                    Text(
                        text = translated,
                        style = bgStyle.copy(
                            color = textColor.copy(alpha = (0.72f * visibilityFactor).coerceAtLeast(0.6f)),
                            fontStyle = FontStyle.Normal,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    )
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
    textMeasurer: TextMeasurer,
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
        textMeasurer = textMeasurer,
    )
}

private fun buildFakeTranslatedWords(
    translatedText: String,
    entry: LyricsEntry,
): List<WordTimestamp>? {
    val chunks = splitTranslatedLyricChunks(translatedText)
    if (chunks.isEmpty()) return null

    val sourceWords = entry.words?.filter { !it.isBackground }.orEmpty()
    val startTime = sourceWords.firstOrNull()?.startTime ?: (entry.time / 1000.0)
    val endTime = sourceWords.lastOrNull()?.endTime
        ?: entry.endTime?.let { it / 1000.0 }
        ?: (startTime + (chunks.size * 0.24).coerceAtLeast(1.2))
    val duration = (endTime - startTime).coerceAtLeast(0.4)
    val totalWeight = chunks.sumOf { (_, clean) -> clean.length.coerceAtLeast(1) }.toDouble().coerceAtLeast(1.0)

    var elapsedWeight = 0.0
    return chunks.map { (raw, clean) ->
        val weight = clean.length.coerceAtLeast(1).toDouble()
        val chunkStart = startTime + duration * (elapsedWeight / totalWeight)
        elapsedWeight += weight
        val chunkEnd = startTime + duration * (elapsedWeight / totalWeight)
        WordTimestamp(
            text = clean,
            startTime = chunkStart,
            endTime = chunkEnd.coerceAtLeast(chunkStart + 0.04),
            hasTrailingSpace = raw.lastOrNull()?.isWhitespace() == true,
        )
    }
}

private fun splitTranslatedLyricChunks(text: String): List<Pair<String, String>> {
    val matches = Regex("\\S+\\s*").findAll(text).mapNotNull { match ->
        val raw = match.value
        val clean = raw.trimEnd()
        clean.takeIf { it.isNotBlank() }?.let { raw to it }
    }.toList()
    if (matches.size > 1) return matches

    return text.mapIndexedNotNull { index, char ->
        if (char.isWhitespace()) {
            null
        } else {
            val trailingSpace = index + 1 < text.length && text[index + 1].isWhitespace()
            (char.toString() + if (trailingSpace) " " else "") to char.toString()
        }
    }
}

internal class LyricAnimationState {
    val globalX = Animatable(0f)
    val colorState = Animatable(0f)
    val simpleState = Animatable(0f)
    val elevations = mutableMapOf<Long, Animatable<Float, AnimationVector1D>>()
    val growAnimations = mutableMapOf<Int, Animatable<Float, AnimationVector1D>>()
    var isFirstRun = true

    fun elevationFor(key: Long): Animatable<Float, AnimationVector1D> =
        elevations.getOrPut(key) { Animatable(0f) }

    fun growAnimFor(index: Int): Animatable<Float, AnimationVector1D> =
        growAnimations.getOrPut(index) { Animatable(0f) }
}

internal fun packElevationKey(isHeavy: Boolean, value: Long): Long =
    (value shl 1) or (if (isHeavy) 1L else 0L)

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

internal fun isJoiningScript(text: String): Boolean {
    if (text.isEmpty()) return false
    val codePoint = text.codePointAt(0)
    return codePoint in 0x0600..0x06FF || // Arabic
           codePoint in 0x0750..0x077F || // Arabic Supplement
           codePoint in 0x08A0..0x08FF || // Arabic Extended-A
           codePoint in 0x0700..0x074F    // Syriac
}

internal fun containsJoiningScript(text: String): Boolean {
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        val isJoining = cp in 0x0600..0x06FF ||
                        cp in 0x0750..0x077F ||
                        cp in 0x08A0..0x08FF ||
                        cp in 0x0700..0x074F
        if (isJoining) return true
        i += if (cp > 0xFFFF) 2 else 1
    }
    return false
}

internal fun Char.isBidiOrInvisible(): Boolean = when (this) {
    '\u200B', '\u200C', '\u200D', // ZWSP, ZWNJ, ZWJ
    '\u200E', '\u200F',           // LRM, RLM
    '\u202A', '\u202B', '\u202C', '\u202D', '\u202E', // LRE, RLE, PDF, LRO, RLO
    '\u2066', '\u2067', '\u2068', '\u2069', // LRI, RLI, FSI, PDI
    '\uFEFF' -> true // BOM / ZWNBSP
    else -> false
}

internal fun String.stripBidiControls(): String =
    if (this.none { it.isBidiOrInvisible() }) this else this.filterNot { it.isBidiOrInvisible() }

internal fun isRtlText(text: String): Boolean {
    for (ch in text) {
        if (ch.isBidiOrInvisible() || ch.isWhitespace()) continue
        val cp = ch.code
        val isRtlChar =
            cp in 0x0590..0x08FF ||   // Hebrew, Arabic, Syriac, Thaana, Arabic Extended-A
            cp in 0xFB1D..0xFDFF ||   // Hebrew/Arabic presentation forms A
            cp in 0xFE70..0xFEFF     // Arabic presentation forms B
        if (isRtlChar) return true
        if (ch.isLetter()) return false
    }
    return false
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
    textMeasurer: TextMeasurer,
) {
    val density = LocalDensity.current

    val fontSizePx = remember(lyricStyle) { with(density) { lyricStyle.fontSize.toPx() } }
    val gradientWidth = fontSizePx * 1.25f
    val elevationAmount = fontSizePx * 0.05f
    val shadowBlurRadius = fontSizePx * 0.15f
    val extraPaddingPx = fontSizePx * 0.4f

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

        val lineLefts = remember(textLayoutResult) {
            FloatArray(lineCount) { i -> textLayoutResult.getLineLeft(i) }
        }

        val lineRights = remember(textLayoutResult) {
            FloatArray(lineCount) { i -> textLayoutResult.getLineRight(i) }
        }

        val lineStarts = remember(textLayoutResult, lineLefts, lineRights) {
            val starts = FloatArray(lineCount)
            var cum = 0f
            for (i in 0 until lineCount) {
                starts[i] = cum
                cum += maxOf(1f, lineRights[i] - lineLefts[i])
            }
            starts
        }

        val lineWidths = remember(lineLefts, lineRights) {
            FloatArray(lineCount) { i ->
                maxOf(1f, lineRights[i] - lineLefts[i])
            }
        }

        val totalWidth = remember(lineWidths) { lineWidths.sum() }

        val lineIsRtl = remember(textLayoutResult) {
            BooleanArray(lineCount) { i -> textLayoutResult.getParagraphDirection(i) == androidx.compose.ui.text.style.ResolvedTextDirection.Rtl }
        }

        val lineBaselines = remember(textLayoutResult) {
            FloatArray(lineCount) { i -> textLayoutResult.getLineBaseline(i) }
        }

        val charXMap = remember(textLayoutResult, lineStarts) {
            FloatArray(mainText.length + 1) { i ->
                val idx = minOf(i, mainText.length - 1)
                val li = textLayoutResult.getLineForOffset(idx)
                val h = textLayoutResult.getHorizontalPosition(minOf(i, mainText.length), true)
                val local = if (lineIsRtl[li]) {
                    textLayoutResult.getLineRight(li) - h
                } else {
                    h - textLayoutResult.getLineLeft(li)
                }
                lineStarts[li] + local
            }
        }

        fun globalX(offset: Int): Float {
            if (offset < 0) return 0f
            if (offset >= charXMap.size) return totalWidth
            return charXMap[offset]
        }

        val alignedSyllables = remember(words, mainText) {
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
                    val fallbackStripped = searchIdx.coerceAtMost(strippedToOriginal.size - 1)
                    si = strippedToOriginal[fallbackStripped]
                    ei = (si + syl.text.length).coerceAtMost(mainText.length)
                }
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

        fun measureRun(text: String): TextLayoutResult {
            val annotated = androidx.compose.ui.text.buildAnnotatedString {
                append(text)
                addStyle(
                    style = androidx.compose.ui.text.SpanStyle(
                        letterSpacing = lyricStyle.letterSpacing
                    ),
                    start = 0,
                    end = text.length
                )
            }
            return textMeasurer.measure(
                text = annotated,
                style = lyricStyle.copy(
                    textAlign = TextAlign.Start,
                    color = expressiveAccent,
                ),
                constraints = Constraints(),
                skipCache = false, // this little friend causes a lot of troubles somehow when true/false.......
            )
        }

        val clusters = remember(mainText, textLayoutResult, reconstructedWords, alignedSyllables, lyricStyle, isBackground) {
            val metaList = mutableListOf<ClusterMeta>()
            run {
                var i = 0
                while (i < mainText.length) {
                    val start = i
                    val end = if (i + 1 < mainText.length && mainText[i].isHighSurrogate() && mainText[i + 1].isLowSurrogate()) i + 2 else i + 1
                    i = end

                    val li = textLayoutResult.getLineForOffset(start)
                    val eli = textLayoutResult.getLineForOffset(minOf(end, mainText.length - 1))
                    val hStart = textLayoutResult.getHorizontalPosition(start, true)
                    val hEnd = if (li == eli) {
                        textLayoutResult.getHorizontalPosition(end, true)
                    } else {
                        textLayoutResult.getLineRight(li)
                    }
                    val x = minOf(hStart, hEnd)
                    val w = kotlin.math.abs(hEnd - hStart)
                    val y = textLayoutResult.getLineTop(li)

                    metaList.add(ClusterMeta(start = start, end = end, lineIdx = li, x = x, y = y, width = w).apply {
                        isRtl = lineIsRtl[li]
                    })
                }
            }

            fun metaLowerBound(pos: Int): Int {
                var lo = 0; var hi = metaList.size
                while (lo < hi) {
                    val mid = (lo + hi) / 2
                    if (metaList[mid].end <= pos) lo = mid + 1 else hi = mid
                }
                return lo
            }

            fun metasInRange(startIdx: Int, endIdx: Int): List<ClusterMeta> =
                metaList.subList(metaLowerBound(startIdx), metaLowerBound(endIdx))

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
                val wordLen = word.wordLen
                if (wordLen <= 0) continue

                val firstSylText = word.syllables.first().syllable.text
                val isCjk = isCJK(firstSylText)
                val isJoining = isJoiningScript(firstSylText)

                var eligible = wordLen <= 7
                var minMs = 200f
                val wordMinMs = 1000f
                var msRange = 300f

                if (isCjk) {
                    minMs = 400f; msRange = 400f
                }

                if (eligible && !isBackground) {
                    val msPerLetter = (word.wordEndTimeMs - word.wordStartTimeMs).toFloat()

                    if (msPerLetter > wordMinMs) {
                        val wsx = globalX(word.startIndex)
                        val wex = globalX(word.endIndex)
                        val ww = wex - wsx
                        val raw = (msPerLetter - minMs) / msRange
                        val intensity = 0.3f + 0.7f * raw.coerceIn(0f, 1f)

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

                        val wordMetas = metasInRange(word.startIndex, word.endIndex)
                        val numChars = wordMetas.size

                        val baseDelayPerChar = (word.wordEndTimeMs - word.wordStartTimeMs) * 0.09f

                        wordMetas.forEachIndexed { charIdx, m ->
                            m.isHeavy = true
                            m.isJoiningScript = isJoining
                            m.wordStartMs = word.wordStartTimeMs
                            m.wordEndMs = word.wordEndTimeMs
                            m.intensity = intensity
                            val cc = globalX(m.start) + (globalX(m.end) - globalX(m.start)) / 2f
                            m.normX = if (ww > 0f) ((cc - wsx) / ww) * 2f - 1f else 0f
                            m.charDelayMs = (baseDelayPerChar * charIdx).toLong()

                            val positionInWord = if (numChars > 1) charIdx.toFloat() / (numChars - 1).toFloat() else 0f
                            val decayFactor = 1.0f - positionInWord * maxDecayRate
                            val charProgress = intensity * penaltyFactor * decayFactor

                            val baseGrowth = if (numChars <= 3) 0.04f else 0.03f
                            m.charMaxScale = 1.0f + baseGrowth + charProgress * 0.04f
                            m.charShadowIntensity = 0.15f + charProgress * 0.2f

                            val normalizedGrowth = (m.charMaxScale - 1.0f) / 0.08f
                            m.charTranslateYPeak = -normalizedGrowth * 6f
                        }
                    } else {
                        assignSharedElev(word.syllables)
                    }
                } else {
                    assignSharedElev(word.syllables)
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
                    val subLayout = measureRun(mainText.substring(m.start, m.end))
                    val clusterY = lineBaselines[m.lineIdx] - subLayout.getLineBaseline(0)
                    list.add(VisualCluster(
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
                    ))
                    idx++
                } else if (m.isHeavy && m.isJoiningScript) {
                    var j = idx
                    while (
                        j + 1 < metaList.size &&
                        metaList[j + 1].isHeavy &&
                        metaList[j + 1].isJoiningScript &&
                        metaList[j + 1].lineIdx == m.lineIdx &&
                        metaList[j + 1].wordStartMs == m.wordStartMs &&
                        metaList[j + 1].wordEndMs == m.wordEndMs
                    ) {
                        j++
                    }
                    val runMetas = metaList.subList(idx, j + 1)
                    val runLeft = runMetas.minOf { it.x }
                    val runRight = runMetas.maxOf { it.x + it.width }
                    val last = metaList[j]
                    val subLayout = measureRun(mainText.substring(m.start, last.end))
                    val clusterY = lineBaselines[m.lineIdx] - subLayout.getLineBaseline(0)
                    list.add(VisualCluster(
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
                    ))
                    idx = j + 1
                } else {
                    val runSylIdx = sylIndexFor(m)
                    var j = idx
                    while (
                        j + 1 < metaList.size &&
                        !metaList[j + 1].isHeavy &&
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
                    list.add(VisualCluster(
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
                    ))
                    idx = j + 1
                }
            }
            list
        }

        val lineStartTime = remember(words) { words.firstOrNull()?.let { (it.startTime * 1000).toLong() } ?: 0L }
        val lineEndTime   = remember(words) { words.lastOrNull()?.let { (it.endTime   * 1000).toLong() } ?: 0L }
        val effectiveEndTimeMs = adjustedEndTimeMs ?: lineEndTime

        val animState = remember(mainText) { LyricAnimationState() }
        val activeSylIdx = remember(currentPosition, alignedSyllables) {
            var lo = 0; var hi = alignedSyllables.size - 1; var ans = -1
            while (lo <= hi) {
                val mid = (lo + hi) / 2
                val ss = (alignedSyllables[mid].syllable.startTime * 1000).toLong()
                if (ss <= currentPosition) { ans = mid; lo = mid + 1 } else hi = mid - 1
            }
            ans
        }

        val activeS = remember(activeSylIdx, alignedSyllables) {
            alignedSyllables.getOrNull(activeSylIdx)
        }
        val activeLineIdx = remember(activeS, textLayoutResult) {
            if (activeS != null) {
                textLayoutResult.getLineForOffset(activeS.startOffset.coerceIn(0, maxOf(0, mainText.length - 1)))
            } else {
                -1
            }
        }
        val isActiveSylLastOfLine = remember(activeSylIdx, alignedSyllables, activeLineIdx, textLayoutResult) {
            if (activeSylIdx != -1 && activeSylIdx < alignedSyllables.size && activeLineIdx != -1) {
                activeSylIdx == alignedSyllables.lastIndex || (
                    activeSylIdx < alignedSyllables.lastIndex &&
                    textLayoutResult.getLineForOffset(
                        alignedSyllables[activeSylIdx + 1].startOffset.coerceIn(0, maxOf(0, mainText.length - 1))
                    ) > activeLineIdx
                )
            } else {
                false
            }
        }
        val activeSylProgress = remember(currentPosition, activeS) {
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

        val targetCS = if (currentPosition > effectiveEndTimeMs) 1f else 0f
        val targetSS = if (currentPosition in lineStartTime..effectiveEndTimeMs) 1f else 0f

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

        val heavyElevationIndices = remember(clusters) {
            clusters.indices.filter { clusters[it].isHeavy }
        }
        val syllableElevationIndices = remember(alignedSyllables) {
            alignedSyllables.indices.toList()
        }

        heavyElevationIndices.forEach { clusterIdx ->
            val vc = clusters[clusterIdx]
            val startMs = vc.wordStartMs + vc.charDelayMs
            val letterPeak = vc.charTranslateYPeak / 100f * fontSizePx
            val targetElev = if (isActiveLine && currentPosition >= startMs) {
                if (letterPeak != 0f) letterPeak else -elevationAmount
            } else 0f
            val elevAnim = remember(clusterIdx) { animState.elevationFor(packElevationKey(true, clusterIdx.toLong())) }
            LaunchedEffect(targetElev) {
                elevAnim.animateTo(
                    targetElev,
                    tween(durationMillis = 1000, easing = FastOutSlowInEasing)
                )
            }
        }

        syllableElevationIndices.forEach { sIdx ->
            val startMs = (alignedSyllables.getOrNull(sIdx)?.syllable?.startTime?.times(1000))?.toLong() ?: 0L
            val targetElev = if (isActiveLine && currentPosition >= startMs) -elevationAmount else 0f
            val elevAnim = remember(sIdx) { animState.elevationFor(packElevationKey(false, sIdx.toLong())) }
            LaunchedEffect(targetElev) {
                elevAnim.animateTo(
                    targetElev,
                    tween(durationMillis = 1000, easing = FastOutSlowInEasing)
                )
            }
        }

        val lastLinePosition = remember { mutableStateOf(-1L) }
        val seekGeneration = remember { mutableStateOf(0) }
        run {
            val prev = lastLinePosition.value
            if (prev >= 0L && kotlin.math.abs(currentPosition - prev) > 250L) {
                seekGeneration.value += 1
            }
            lastLinePosition.value = currentPosition
        }

        val clusterGrowStates: List<State<Float>> = clusters.mapIndexed { idx, vc ->
            val growDuration = maxOf(1L, ((vc.wordEndMs - vc.wordStartMs) * 1.2f).toLong())
            val charDelayMs = vc.charDelayMs.coerceIn(0L, growDuration - 1)
            val wordActive = isActiveLine && vc.isHeavy && currentPosition >= vc.wordStartMs
            val growAnim = animState.growAnimFor(idx)

            LaunchedEffect(wordActive, seekGeneration.value) {
                if (!wordActive) {
                    if (growAnim.value < 0.05f) {
                        growAnim.snapTo(0f)
                    } else {
                        val remaining = ((1f - growAnim.value) * growDuration).toInt()
                        growAnim.animateTo(1f, tween(durationMillis = remaining, easing = LinearEasing))
                    }
                } else {
                    val elapsedSinceWordStart = currentPosition - vc.wordStartMs
                    val elapsedSinceOwnStart = elapsedSinceWordStart - charDelayMs
                    if (elapsedSinceOwnStart < 0L) {
                        growAnim.snapTo(0f)
                        growAnim.animateTo(
                            1f,
                            tween(durationMillis = growDuration.toInt(), delayMillis = (-elapsedSinceOwnStart).toInt(), easing = LinearEasing)
                        )
                    } else {
                        val progress = (elapsedSinceOwnStart.toFloat() / growDuration.toFloat()).coerceIn(0f, 1f)
                        growAnim.snapTo(progress)
                        val remainingMs = ((1f - progress) * growDuration).toInt()
                        if (remainingMs > 0) {
                            growAnim.animateTo(1f, tween(durationMillis = remainingMs, easing = LinearEasing))
                        }
                    }
                }
            }
            growAnim.asState()
        }

        val curGX by animState.globalX.asState()
        val curColorState by animState.colorState.asState()
        val curSimpleState by animState.simpleState.asState()

        val clusterScales = remember(clusters) { FloatArray(clusters.size) { 1f } }
        val clusterGlowAlphas = remember(clusters) { FloatArray(clusters.size) }
        val clusterIsGlowing = remember(clusters) { BooleanArray(clusters.size) }
        val clusterDrawX = remember(clusters) { FloatArray(clusters.size) }
        val clusterDrawY = remember(clusters) { FloatArray(clusters.size) }
        var anyGlowPossible by remember(clusters) { mutableStateOf(true) }
        val isArabicOrRtl = remember(mainText) { isRtlText(mainText) || containsJoiningScript(mainText) }

        val clusterElevAnims = remember(clusters) {
            Array(clusters.size) { idx ->
                val vc = clusters[idx]
                val key = packElevationKey(vc.isHeavy, if (vc.isHeavy) idx.toLong() else vc.syllableIndex.coerceAtLeast(0).toLong())
                animState.elevationFor(key)
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { text = AnnotatedString(mainText) }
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
                    compositingStrategy = if (isActiveLine) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                }
        ) {
            val litAlpha = 1f
            val unlitAlpha = focusedAlpha
            val litColor = expressiveAccent.copy(alpha = litAlpha)
            val unlitColor = expressiveAccent.copy(alpha = unlitAlpha)
            val pastColor = if (curColorState <= 0f) litColor else lerp(litColor, unlitColor, curColorState)
            val clearShadow = Shadow(color = Color.Transparent, offset = Offset.Zero, blurRadius = 0f)

            val n = clusters.size
            var anyGlow = false

            for (idx in 0 until n) {
                val vc = clusters[idx]
                val growFraction = clusterGrowStates[idx].value
                val elevValue = clusterElevAnims[idx].value

                var scale = 1.0f; var shift = 0f; var glowAlpha = 0f; var translateY = 0f

                val disableGlowAndGrow = isArabicOrRtl || vc.isRtl || vc.isJoiningScript

                if (!disableGlowAndGrow) {
                    if (vc.isHeavy && growFraction > 0f && !vc.disableScale) {

                        val peakP = 0.27f
                        val scalePeak: Float
                        val yPeak: Float

                        if (growFraction <= peakP) {
                            val t = growFraction / peakP
                            val eased = (1f - cos(PI * t).toFloat()) / 2f
                            scalePeak = 1.0f + (vc.charMaxScale - 1.0f) * eased
                            yPeak = vc.charTranslateYPeak / 100f * fontSizePx * eased
                        } else {
                            val t = (growFraction - peakP) / (1f - peakP)
                            val eased = 1f - (1f - t) * (1f - t)
                            scalePeak = vc.charMaxScale + (1.0f - vc.charMaxScale) * eased
                            val yPeakPx = vc.charTranslateYPeak / 100f * fontSizePx
                            yPeak = yPeakPx * (1f - eased)
                        }

                        scale = scalePeak
                        translateY = yPeak

                        val scaleRatio = if (vc.charMaxScale > 1.0f) (scalePeak - 1.0f) / (vc.charMaxScale - 1.0f) else 0f
                        val directionSign = if (vc.isRtl) -1f else 1f
                        shift = directionSign * vc.normX * (fontSizePx * 0.125f * vc.intensity) * scaleRatio * 0.5f

                        val glowT = if (growFraction <= peakP) growFraction / peakP else 1f - ((growFraction - peakP) / (1f - peakP))
                        glowAlpha = (vc.charShadowIntensity * glowT).coerceIn(0f, 1f)
                    } else if (vc.isHeavy && growFraction > 0f && vc.disableScale) {
                        val glowT = if (growFraction <= 0.27f) growFraction / 0.27f else 1f - ((growFraction - 0.27f) / 0.73f)
                        glowAlpha = (vc.charShadowIntensity * glowT).coerceIn(0f, 1f)
                    }
                }

                val drawX = vc.x + shift
                val drawY = vc.y + elevValue + translateY
                val isGlowing = !disableGlowAndGrow && vc.isHeavy && growFraction > 0f

                clusterScales[idx] = scale
                clusterGlowAlphas[idx] = glowAlpha
                clusterIsGlowing[idx] = isGlowing
                clusterDrawX[idx] = drawX
                clusterDrawY[idx] = drawY
                if (isGlowing) anyGlow = true
            }
            anyGlowPossible = anyGlow

            val minVisibleGlowAlpha = 0.02f
            val minGlowBlurRadius = shadowBlurRadius * 0.35f

            if (anyGlow) {
                val transparentAccent = expressiveAccent.copy(alpha = 0f)
                for (idx in 0 until n) {
                    if (clusterIsGlowing[idx]) {
                        val glowAlpha = clusterGlowAlphas[idx]
                        if (glowAlpha < minVisibleGlowAlpha) continue
                        val vc = clusters[idx]
                        val scale = clusterScales[idx]
                        val drawX = clusterDrawX[idx]
                        val drawY = clusterDrawY[idx]
                        val shadow = Shadow(
                            color = expressiveAccent.copy(alpha = glowAlpha),
                            offset = Offset.Zero,
                            blurRadius = maxOf(minGlowBlurRadius, shadowBlurRadius * glowAlpha * 2f)
                        )
                        withTransform({
                            if (scale != 1.0f) scale(scale, scale, pivot = Offset(drawX + extraPaddingPx + vc.width / 2f, drawY + extraPaddingPx))
                        }) {
                            drawText(
                                textLayoutResult = vc.subLayout,
                                topLeft = Offset(drawX + extraPaddingPx, drawY + extraPaddingPx),
                                color = transparentAccent,
                                shadow = shadow,
                                blendMode = BlendMode.Lighten
                            )
                        }
                    }
                }
            }

            val pastBrush = SolidColor(pastColor)
            val unlitBrush = SolidColor(unlitColor)

            for (idx in 0 until n) {
                val vc = clusters[idx]
                val cdScale = clusterScales[idx]
                val cdDrawX = clusterDrawX[idx]
                val cdDrawY = clusterDrawY[idx]
                val isRtlLine = lineIsRtl[vc.lineIdx]
                val ll = lineLefts[vc.lineIdx]
                val lr = lineRights[vc.lineIdx]
                val lgs = lineStarts[vc.lineIdx]
                val lw = lineWidths[vc.lineIdx]
                val cgs = lgs + (if (isRtlLine) lr - (vc.x + vc.width) else vc.x - ll)
                val cge = cgs + vc.width
                val topLeft = Offset(cdDrawX + extraPaddingPx, cdDrawY + extraPaddingPx)

                fun drawClusterBody() {
                    if (!isActiveLine) {
                        val c = lerp(lineColor, expressiveAccent, curSimpleState.coerceIn(0f, 1f))
                        drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, color = c, shadow = clearShadow)
                    } else {
                        val halfGradientWidth = gradientWidth / 2f
                        val localStart = if (isRtlLine) lr - (vc.x + vc.width) else vc.x - ll
                        val localEnd = localStart + vc.width

                        val isPartOfActiveSyl = vc.syllableIndex != -1 && vc.syllableIndex == activeSylIdx
                        val effectiveLineIdx = if (isPartOfActiveSyl) vc.lineIdx else activeLineIdx

                        val rawLocalX = curGX - lgs
                        val brushShift = if (vc.lineIdx == effectiveLineIdx && isActiveSylLastOfLine) {
                            activeSylProgress * halfGradientWidth
                        } else {
                            0f
                        }

                        val localX = when {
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
                            val translate = if (isRtlLine) {
                                lr - localX
                            } else {
                                ll + localX
                            }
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

                            val brush = if (isRtlLine) {
                                Brush.linearGradient(
                                    0.0f to litColor, 0.1f to litColor,
                                    0.9f to unlitColor, 1.0f to unlitColor,
                                    start = Offset(bandEnd - cdDrawX, 0f), end = Offset(bandStart - cdDrawX, 0f)
                                )
                            } else {
                                Brush.linearGradient(
                                    0.0f to litColor, 0.1f to litColor,
                                    0.9f to unlitColor, 1.0f to unlitColor,
                                    start = Offset(bandStart - cdDrawX, 0f), end = Offset(bandEnd - cdDrawX, 0f)
                                )
                            }
                            drawText(textLayoutResult = vc.subLayout, topLeft = topLeft, brush = brush, shadow = clearShadow)
                        }
                    }
                }

                if (cdScale == 1.0f) {
                    drawClusterBody()
                } else {
                    withTransform({
                        scale(cdScale, cdScale, pivot = Offset(cdDrawX + extraPaddingPx + vc.width / 2f, cdDrawY + extraPaddingPx))
                    }) {
                        drawClusterBody()
                    }
                }
            }
        }
    }
}
