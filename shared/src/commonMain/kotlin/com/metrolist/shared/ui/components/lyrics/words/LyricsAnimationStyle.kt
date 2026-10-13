/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics.words

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import com.metrolist.shared.model.WordTimestamp
import com.metrolist.shared.settings.Settings

enum class LyricsAnimationStyle(
    val id: String,
    val label: String,
) {
    APPLE("Apple", "Apple"),
    EXPRESSIVE("Expressive", "Expressive"),
    SIMPLE("Simple", "Simple"),
    NONE("None", "None"),
    ;

    companion object {
        fun fromString(value: String?): LyricsAnimationStyle {
            if (value == null) return APPLE
            return when (value.uppercase()) {
                "APPLE" -> APPLE
                "EXPRESSIVE", "GLOW", "SLIDE" -> EXPRESSIVE
                "SIMPLE", "FADE", "KARAOKE" -> SIMPLE
                "NONE" -> NONE
                else -> APPLE
            }
        }
    }
}

@Composable
fun WordLevelLyrics(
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
    animationStyle: LyricsAnimationStyle = LyricsAnimationStyle.fromString(Settings.shared.lyricsAnimationStyle),
    romanizedWords: List<WordTimestamp>? = null,
    romanizedText: String? = null,
    showSyllableRomanization: Boolean =
        Settings.shared.lyricsRomanizationEnabled &&
                Settings.shared.lyricsSyllableRomanizationEnabled,
    prewarmMasks: Boolean = isActiveLine,
) {
    val ranges = remember(words) { shapingWordRanges(words) }
    val shapedWords = remember(words, ranges) { mergeShapingWords(words, ranges) }
    val shapedRomanizedWords =
        remember(romanizedWords, ranges) {
            romanizedWords?.let { if (it.size == words.size) mergeShapingWords(it, ranges) else it }
        }
    when (animationStyle) {
        LyricsAnimationStyle.APPLE -> {
            AppleWordAnimation(
                mainText = mainText,
                words = shapedWords,
                isActiveLine = isActiveLine,
                positionProvider = positionProvider,
                adjustedEndTimeMs = adjustedEndTimeMs,
                lyricStyle = lyricStyle,
                lineColor = lineColor,
                expressiveAccent = expressiveAccent,
                isBackground = isBackground,
                focusedAlpha = focusedAlpha,
                alignment = alignment,
                textMeasurer = textMeasurer,
                isPlaying = isPlaying,
                romanizedWords = shapedRomanizedWords,
                romanizedText = romanizedText,
                showSyllableRomanization = showSyllableRomanization,
                prewarmMasks = prewarmMasks,
            )
        }

        LyricsAnimationStyle.EXPRESSIVE -> {
            ExpressiveWordAnimation(
                mainText = mainText,
                words = shapedWords,
                isActiveLine = isActiveLine,
                positionProvider = positionProvider,
                adjustedEndTimeMs = adjustedEndTimeMs,
                lyricStyle = lyricStyle,
                lineColor = lineColor,
                expressiveAccent = expressiveAccent,
                isBackground = isBackground,
                focusedAlpha = focusedAlpha,
                alignment = alignment,
                textMeasurer = textMeasurer,
                isPlaying = isPlaying,
                romanizedWords = shapedRomanizedWords,
                romanizedText = romanizedText,
                showSyllableRomanization = showSyllableRomanization,
                prewarmMasks = prewarmMasks,
            )
        }

        LyricsAnimationStyle.SIMPLE -> {
            SimpleWordAnimation(
                mainText = mainText,
                words = shapedWords,
                isActiveLine = isActiveLine,
                positionProvider = positionProvider,
                adjustedEndTimeMs = adjustedEndTimeMs,
                lyricStyle = lyricStyle,
                lineColor = lineColor,
                expressiveAccent = expressiveAccent,
                isBackground = isBackground,
                focusedAlpha = focusedAlpha,
                alignment = alignment,
                textMeasurer = textMeasurer,
                isPlaying = isPlaying,
                romanizedWords = shapedRomanizedWords,
                romanizedText = romanizedText,
                showSyllableRomanization = showSyllableRomanization,
            )
        }

        LyricsAnimationStyle.NONE -> {}
    }
}
