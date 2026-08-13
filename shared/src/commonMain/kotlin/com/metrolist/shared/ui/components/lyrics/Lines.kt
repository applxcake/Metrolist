package com.metrolist.shared.ui.components.lyrics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.WordTimestamp
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.lyrics.words.LyricsAnimationStyle
import com.metrolist.shared.ui.components.lyrics.words.WordLevelLyrics as DelegatedWordLevelLyrics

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
    isPlaying: Boolean = true,
) {
    val animStyle =
        remember(Settings.shared.lyricsAnimationStyle) {
            LyricsAnimationStyle.fromString(Settings.shared.lyricsAnimationStyle)
        }
    val hasRealWords = !entry.words.isNullOrEmpty() || !entry.romanizedWords.isNullOrEmpty()
    val isWordAnimEnabled = isLrcSynced && animStyle != LyricsAnimationStyle.NONE && hasRealWords

    val isRomanizationEnabled = Settings.shared.lyricsRomanizationEnabled
    val romanizeAsMain = isRomanizationEnabled && Settings.shared.lyricsRomanizeAsMain && !entry.romanizedText.isNullOrBlank()
    val mainText = if (romanizeAsMain) entry.romanizedText else entry.text
    val allWords =
        if (romanizeAsMain) {
            entry.romanizedWords ?: entry.words
        } else {
            entry.words
        }
    val mainWords = remember(allWords) { allWords?.filter { !it.isBackground }.takeIf { !it.isNullOrEmpty() } }
    val bgWords =
        remember(allWords) {
            allWords
                ?.filter { it.isBackground }
                ?.map { it.copy(text = it.text.replace("(", "").replace(")", "")) }
                .takeIf { !it.isNullOrEmpty() }
        }
    val hasBg = bgWords != null

    val colorScheme = MaterialTheme.colorScheme
    val lyricsTextSize = Settings.shared.lyricsTextSize * textSizeMultiplier
    val lyricsLineSpacing = Settings.shared.lyricsLineSpacing

    val activeAlpha = 1f
    val targetFocusedAlpha =
        if (isSelectionMode) {
            0.35f
        } else if (!isAutoScrollEnabled) {
            0.6f
        } else {
            0.15f
        }
    val targetAlpha =
        if (isActive) {
            activeAlpha
        } else if (isSelectionMode) {
            0.4f
        } else if (!isAutoScrollEnabled) {
            0.6f
        } else if (isLrcSynced) {
            when (distance) {
                0 -> targetFocusedAlpha
                1, 2 -> 0.12f
                3 -> 0.09f
                else -> 0.06f
            }
        } else {
            0.6f
        }

    val staggerDurationMs = (750 + staggerDelayMs).toInt()
    val scaleStaggerDurationMs = (800 + staggerDelayMs * 2).toInt()
    val animatedAlpha by animateFloatAsState(
        targetAlpha,
        tween(staggerDurationMs, easing = FastOutSlowInEasing),
        label = "lyricsLineAlpha",
    )
    val animatedFocusedAlpha by animateFloatAsState(
        targetFocusedAlpha,
        tween(staggerDurationMs, easing = FastOutSlowInEasing),
        label = "lyricsFocusedAlpha",
    )
    val visibilityFactor by animateFloatAsState(
        if (isActive || isSelectionMode) 1f else 0f,
        tween(250, easing = FastOutSlowInEasing),
        label = "lyricsLineVisibility",
    )

    val targetScale =
        if (isActive || !isAutoScrollEnabled || isSelectionMode) {
            1.0f
        } else if (isLrcSynced) {
            when (distance) {
                0, 1 -> 0.97f
                2, 3 -> 0.93f
                4 -> 0.90f
                else -> 0.85f
            }
        } else {
            0.92f
        }
    val animatedScaleState =
        animateFloatAsState(
            targetScale,
            tween(scaleStaggerDurationMs, easing = FastOutSlowInEasing),
            label = "lyricsLineScale",
        )
    val lineColor = textColor.copy(alpha = animatedAlpha)

    val isRtlContent = remember(entry.text) { isRtlText(entry.text) }
    val hasJoiningScript = remember(entry.text) { containsJoiningScript(entry.text) }

    val bodyFontFamily = MaterialTheme.typography.bodyLarge.fontFamily
    val mainStyle =
        remember(lyricsTextSize, lyricsLineSpacing, hasJoiningScript, alignment, isRtlContent, bodyFontFamily) {
            TextStyle(
                fontSize = lyricsTextSize.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = (lyricsTextSize * lyricsLineSpacing).sp,
                letterSpacing = if (hasJoiningScript) 0.sp else (-0.5).sp,
                textAlign = alignment,
                textDirection = if (isRtlContent) TextDirection.ContentOrRtl else TextDirection.ContentOrLtr,
                fontFamily = bodyFontFamily,
                textMotion = TextMotion.Animated,
                lineHeightStyle =
                    LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.Both,
                    ),
            )
        }

    val bgStyle =
        remember(mainStyle, lyricsTextSize, lyricsLineSpacing) {
            mainStyle.copy(
                fontSize = (lyricsTextSize * 0.7f).sp,
                lineHeight = (lyricsTextSize * 0.7f * lyricsLineSpacing).sp,
            )
        }

    val romanBgStyle =
        remember(bgStyle, lyricsTextSize, lyricsLineSpacing) {
            bgStyle.copy(
                fontSize = (lyricsTextSize * 0.7f * 0.7f).sp,
                lineHeight = (lyricsTextSize * 0.7f * 0.7f * lyricsLineSpacing).sp,
            )
        }

    val bgText =
        remember(bgWords) {
            bgWords?.joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }?.trim() ?: ""
        }

    val hAlign =
        when (alignment) {
            TextAlign.Center -> Alignment.CenterHorizontally
            TextAlign.End -> Alignment.End
            else -> Alignment.Start
        }

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val s = animatedScaleState.value
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin.Center
                }.then(
                    if (isSelected) {
                        Modifier
                            .background(
                                color = colorScheme.primary.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(12.dp),
                            ).clip(RoundedCornerShape(12.dp))
                    } else {
                        Modifier
                    },
                ).then(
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
                ).padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment =
            when (alignment) {
                TextAlign.Center -> Alignment.Center
                TextAlign.End -> Alignment.CenterEnd
                else -> Alignment.CenterStart
            },
    ) {
        Column(horizontalAlignment = hAlign) {
            val bgMargin = 10.dp
            val bgBeforeMain =
                remember(mainWords, bgWords) {
                    val mainStart = mainWords?.firstOrNull()?.startTime
                    val bgStart = bgWords?.firstOrNull()?.startTime
                    mainStart != null && bgStart != null && bgStart < mainStart
                }
            val expandFromPos = if (bgBeforeMain) Alignment.Bottom else Alignment.Top
            val shrinkTowardsPos = if (bgBeforeMain) Alignment.Bottom else Alignment.Top

            val mainContent: @Composable () -> Unit = {
                // Main vocal
                if (isWordAnimEnabled && distance <= 2 && !mainWords.isNullOrEmpty()) {
                    WordLevelLyrics(
                        mainText = mainText,
                        words = mainWords,
                        isActiveLine = isActive,
                        currentPosition = currentPosition,
                        adjustedEndTimeMs = adjustedEndTimeMs,
                        lyricStyle = mainStyle,
                        lineColor = lineColor,
                        expressiveAccent = textColor,
                        isBackground = false,
                        focusedAlpha = animatedFocusedAlpha,
                        alignment = alignment,
                        textMeasurer = textMeasurer,
                        isPlaying = isPlaying,
                        animationStyle = animStyle,
                        romanizedWords = entry.romanizedWords,
                        romanizedText = entry.romanizedText,
                    )
                } else {
                    Text(
                        text = mainText,
                        style = mainStyle.copy(color = lineColor),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            val bgContent: @Composable () -> Unit = {
                //  Background/harmony vocal
                if (hasBg && bgText.isNotBlank()) {
                    val targetBgAlpha = (0.8f * visibilityFactor).coerceAtLeast(0.65f)
                    val animDuration = 360
                    val fadeDuration = animDuration / 2
                    AnimatedVisibility(
                        visible = isActive || isSelectionMode,
                        enter =
                            fadeIn(tween(fadeDuration, easing = FastOutSlowInEasing)) +
                                expandVertically(
                                    animationSpec = tween(animDuration, easing = FastOutSlowInEasing),
                                    expandFrom = expandFromPos,
                                    clip = false,
                                ) +
                                slideInVertically(
                                    animationSpec = tween(animDuration, easing = FastOutSlowInEasing),
                                    initialOffsetY = { fullHeight -> if (bgBeforeMain) -fullHeight / 3 else fullHeight / 3 },
                                ),
                        exit =
                            fadeOut(tween(fadeDuration, easing = FastOutSlowInEasing)) +
                                shrinkVertically(
                                    animationSpec = tween(animDuration, easing = FastOutSlowInEasing),
                                    shrinkTowards = shrinkTowardsPos,
                                    clip = false,
                                ) +
                                slideOutVertically(
                                    animationSpec = tween(animDuration, easing = FastOutSlowInEasing),
                                    targetOffsetY = { fullHeight -> if (bgBeforeMain) -fullHeight / 3 else fullHeight / 3 },
                                ),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .padding(
                                        top = if (bgBeforeMain) 0.dp else bgMargin,
                                        bottom = if (bgBeforeMain) bgMargin else 0.dp,
                                    ).graphicsLayer {
                                        alpha = targetBgAlpha
                                        clip = false
                                    },
                        ) {
                            if (isWordAnimEnabled && distance <= 2 && bgWords.isNotEmpty()) {
                                WordLevelLyrics(
                                    mainText = bgText,
                                    words = bgWords,
                                    isActiveLine = isActive,
                                    currentPosition = currentPosition,
                                    adjustedEndTimeMs = adjustedEndTimeMs,
                                    lyricStyle = bgStyle,
                                    lineColor = textColor,
                                    expressiveAccent = textColor,
                                    isBackground = true,
                                    focusedAlpha = animatedFocusedAlpha,
                                    alignment = alignment,
                                    textMeasurer = textMeasurer,
                                    isPlaying = isPlaying,
                                    animationStyle = animStyle,
                                )
                            } else if (bgText.isNotBlank()) {
                                Text(
                                    text = bgText,
                                    style = bgStyle.copy(color = textColor),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            val romanizeAsMainSetting = isRomanizationEnabled && Settings.shared.lyricsRomanizeAsMain
            val roman =
                remember(entry.romanizedText, entry.text, isRomanizationEnabled) {
                    if (isRomanizationEnabled) {
                        entry.romanizedText?.takeIf { it.isNotBlank() && it != entry.text }
                    } else {
                        null
                    }
                }
            val translated =
                remember(entry.translatedText, entry.text, roman) {
                    entry.translatedText?.takeIf { it.isNotBlank() && it != entry.text && it != roman }
                }

            val romanMainWords =
                remember(roman, entry.romanizedWords) {
                    entry.romanizedWords?.filter { !it.isBackground }?.takeIf { !it.isNullOrEmpty() }
                }
            val romanBgWords =
                remember(roman, entry.romanizedWords) {
                    entry.romanizedWords
                        ?.filter { it.isBackground }
                        ?.map { it.copy(text = it.text.replace("(", "").replace(")", "")) }
                        ?.takeIf { !it.isNullOrEmpty() }
                }
            val romanMainText =
                remember(roman, romanMainWords) {
                    if (!romanMainWords.isNullOrEmpty()) {
                        romanMainWords.joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }.trim()
                    } else {
                        roman.orEmpty()
                    }
                }
            val romanBgText =
                remember(romanBgWords) {
                    romanBgWords?.joinToString("") { it.text + if (it.hasTrailingSpace) " " else "" }?.trim() ?: ""
                }

            val isSyllableRomanizationActive =
                isWordAnimEnabled && distance <= 2 && !mainWords.isNullOrEmpty() && isRomanizationEnabled && !romanizeAsMainSetting &&
                    Settings.shared.lyricsSyllableRomanizationEnabled &&
                    !isRtlContent
            val romanMainContent: @Composable () -> Unit = {
                if (!isSyllableRomanizationActive) {
                    if (romanizeAsMainSetting && roman != null) {
                        val origWords = remember(entry.words) { entry.words?.filter { !it.isBackground }.takeIf { !it.isNullOrEmpty() } }
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                        ) {
                            if (distance <= 2 && isWordAnimEnabled && !origWords.isNullOrEmpty()) {
                                WordLevelLyrics(
                                    mainText = entry.text,
                                    words = origWords,
                                    isActiveLine = true,
                                    currentPosition = currentPosition,
                                    adjustedEndTimeMs = adjustedEndTimeMs,
                                    lyricStyle = bgStyle,
                                    lineColor = lineColor,
                                    expressiveAccent = textColor,
                                    isBackground = false,
                                    focusedAlpha = animatedFocusedAlpha,
                                    alignment = alignment,
                                    textMeasurer = textMeasurer,
                                    animationStyle = animStyle,
                                    isPlaying = isPlaying,
                                )
                            } else {
                                Text(
                                    text = entry.text,
                                    style = bgStyle.copy(color = lineColor),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    } else if (roman != null && romanMainText.isNotBlank()) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                        ) {
                            if (distance <= 2 && isWordAnimEnabled && !romanMainWords.isNullOrEmpty()) {
                                WordLevelLyrics(
                                    mainText = romanMainText,
                                    words = romanMainWords,
                                    isActiveLine = true,
                                    currentPosition = currentPosition,
                                    adjustedEndTimeMs = adjustedEndTimeMs,
                                    lyricStyle = bgStyle,
                                    lineColor = lineColor,
                                    expressiveAccent = textColor,
                                    isBackground = false,
                                    focusedAlpha = animatedFocusedAlpha,
                                    alignment = alignment,
                                    textMeasurer = textMeasurer,
                                    animationStyle = animStyle,
                                    isPlaying = isPlaying,
                                )
                            } else {
                                Text(
                                    text = romanMainText,
                                    style = bgStyle.copy(color = lineColor),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            val romanBgContent: @Composable () -> Unit = {
                if (!romanizeAsMainSetting && roman != null && romanBgText.isNotBlank()) {
                    val targetBgAlpha = (0.8f * visibilityFactor).coerceAtLeast(0.65f)
                    val animDuration = 360
                    val fadeDuration = animDuration / 2
                    AnimatedVisibility(
                        visible = isActive || isSelectionMode,
                        enter =
                            fadeIn(tween(fadeDuration, easing = FastOutSlowInEasing)) +
                                expandVertically(
                                    animationSpec = tween(animDuration, easing = FastOutSlowInEasing),
                                    expandFrom = expandFromPos,
                                    clip = false,
                                ) +
                                slideInVertically(
                                    animationSpec = tween(animDuration, easing = FastOutSlowInEasing),
                                    initialOffsetY = { fullHeight -> if (bgBeforeMain) -fullHeight / 3 else fullHeight / 3 },
                                ),
                        exit =
                            fadeOut(tween(fadeDuration, easing = FastOutSlowInEasing)) +
                                shrinkVertically(
                                    animationSpec = tween(animDuration, easing = FastOutSlowInEasing),
                                    shrinkTowards = shrinkTowardsPos,
                                    clip = false,
                                ) +
                                slideOutVertically(
                                    animationSpec = tween(animDuration, easing = FastOutSlowInEasing),
                                    targetOffsetY = { fullHeight -> if (bgBeforeMain) -fullHeight / 3 else fullHeight / 3 },
                                ),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .graphicsLayer {
                                        alpha = targetBgAlpha
                                        clip = false
                                    },
                        ) {
                            if (distance <= 2 && isWordAnimEnabled && !romanBgWords.isNullOrEmpty()) {
                                WordLevelLyrics(
                                    mainText = romanBgText,
                                    words = romanBgWords,
                                    isActiveLine = true,
                                    currentPosition = currentPosition,
                                    adjustedEndTimeMs = adjustedEndTimeMs,
                                    lyricStyle = romanBgStyle,
                                    lineColor = lineColor,
                                    expressiveAccent = textColor,
                                    isBackground = true,
                                    focusedAlpha = animatedFocusedAlpha,
                                    alignment = alignment,
                                    textMeasurer = textMeasurer,
                                    animationStyle = animStyle,
                                    isPlaying = isPlaying,
                                )
                            } else {
                                Text(
                                    text = romanBgText,
                                    style = romanBgStyle.copy(color = lineColor),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            if (bgBeforeMain) {
                bgContent()
                romanBgContent()
                mainContent()
                romanMainContent()
            } else {
                mainContent()
                romanMainContent()
                bgContent()
                romanBgContent()
            }

            if (translated != null) {
                Text(
                    text = translated,
                    style = bgStyle.copy(color = lineColor),
                    textAlign = alignment,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                )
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
    isPlaying: Boolean = true,
    romanizedWords: List<WordTimestamp>? = null,
    romanizedText: String? = null,
    showSyllableRomanization: Boolean =
        Settings.shared.lyricsRomanizationEnabled && !Settings.shared.lyricsRomanizeAsMain &&
            Settings.shared.lyricsSyllableRomanizationEnabled,
) {
    DelegatedWordLevelLyrics(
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
        isPlaying = isPlaying,
        romanizedWords = romanizedWords,
        romanizedText = romanizedText,
        showSyllableRomanization = showSyllableRomanization,
    )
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

internal class AlignedSyllable(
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
        codePoint in 0x0700..0x074F // Syriac
}

internal fun containsJoiningScript(text: String): Boolean {
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        val isJoining =
            cp in 0x0600..0x06FF ||
                cp in 0x0750..0x077F ||
                cp in 0x08A0..0x08FF ||
                cp in 0x0700..0x074F
        if (isJoining) return true
        i += if (cp > 0xFFFF) 2 else 1
    }
    return false
}

internal fun Char.isBidiOrInvisible(): Boolean =
    when (this) {
        '\u200B', '\u200C', '\u200D', // ZWSP, ZWNJ, ZWJ
        '\u200E', '\u200F', // LRM, RLM
        '\u202A', '\u202B', '\u202C', '\u202D', '\u202E', // LRE, RLE, PDF, LRO, RLO
        '\u2066', '\u2067', '\u2068', '\u2069', // LRI, RLI, FSI, PDI
        '\uFEFF',
        -> true

        // BOM / ZWNBSP
        else -> false
    }

internal fun String.stripBidiControls(): String =
    if (this.none { it.isBidiOrInvisible() }) this else this.filterNot { it.isBidiOrInvisible() }

internal fun isRtlText(text: String): Boolean {
    for (ch in text) {
        if (ch.isBidiOrInvisible() || ch.isWhitespace()) continue
        val cp = ch.code
        val isRtlChar =
            cp in 0x0590..0x08FF || // Hebrew, Arabic, Syriac, Thaana, Arabic Extended-A
                cp in 0xFB1D..0xFDFF || // Hebrew/Arabic presentation forms A
                cp in 0xFE70..0xFEFF // Arabic presentation forms B
        if (ch.isLetter()) return isRtlChar
    }
    return false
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
    isPlaying: Boolean = true,
    animationStyle: LyricsAnimationStyle = LyricsAnimationStyle.fromString(Settings.shared.lyricsAnimationStyle),
    romanizedWords: List<WordTimestamp>? = null,
    romanizedText: String? = null,
    showSyllableRomanization: Boolean =
        Settings.shared.lyricsRomanizationEnabled && !Settings.shared.lyricsRomanizeAsMain &&
            Settings.shared.lyricsSyllableRomanizationEnabled,
) {
    DelegatedWordLevelLyrics(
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
        isPlaying = isPlaying,
        animationStyle = animationStyle,
        romanizedWords = romanizedWords,
        romanizedText = romanizedText,
        showSyllableRomanization = showSyllableRomanization,
    )
}
