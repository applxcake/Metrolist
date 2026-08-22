/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.LyricsState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.lyrics.rememberSmoothLyricsPosition
import com.metrolist.shared.ui.components.lyrics.words.LyricsAnimationStyle
import com.metrolist.shared.ui.components.lyrics.words.WordLevelLyrics

@Composable
fun ActiveLyricsLine(
    modifier: Modifier = Modifier,
    textColor: Color = Color.White,
    compact: Boolean = false,
) {
    val showLyricsOnPlayer = Settings.shared.showLyricsOnPlayer
    val lyricsDrawerOpen = UiState.showLyricsDrawer
    val lyrics = LyricsState.currentLyricsEntries
    val currentPosition by PlayerState.player.currentPosition.collectAsState(0L)
    val isPlaying = PlayerState.isPlaying
    val timingOffsetMs = LyricsState.currentLyricsOffsetMs

    // Only show if setting is enabled and full lyrics drawer is closed
    val isVisible = showLyricsOnPlayer && !lyricsDrawerOpen && lyrics.isNotEmpty()

    val smoothPosition = rememberSmoothLyricsPosition(currentPosition, isPlaying, PlayerState.currentTrack?.id)
    val lyricsPosition = smoothPosition - timingOffsetMs

    val currentLineIndex =
        remember(lyrics, lyricsPosition) {
            LyricsUtils.findCurrentLineIndex(lyrics, lyricsPosition)
        }

    val currentLine = lyrics.getOrNull(currentLineIndex)
    val nextLine = lyrics.getOrNull(currentLineIndex + 1)

    val lineEndTime =
        currentLine?.let {
            LyricsUtils.getLineEndTime(it, nextLine)
        } ?: 0L

    val inSignificantGap =
        currentLine != null && nextLine != null &&
            lyricsPosition > lineEndTime && (nextLine.time - lineEndTime) > 5000L

    val afterLastLine =
        currentLine != null && nextLine == null &&
            lyricsPosition > lineEndTime + 2000L

    val isBeforeFirstLine =
        currentLineIndex == -1 && (lyrics.firstOrNull()?.time ?: 0L) > 5000L && lyricsPosition < (lyrics.firstOrNull()?.time ?: 0L)

    val isLineVisible = isVisible && currentLine != null && !inSignificantGap && !afterLastLine && !isBeforeFirstLine

    AnimatedVisibility(
        visible = isLineVisible,
        enter = fadeIn(animationSpec = tween(500)),
        exit = fadeOut(animationSpec = tween(500)),
        modifier = modifier,
    ) {
        Box(
            modifier = if (compact) Modifier.fillMaxWidth() else Modifier.padding(top = 10.dp).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = currentLine,
                transitionSpec = {
                    (
                        fadeIn(animationSpec = tween(400, delayMillis = 90)) +
                            slideInVertically(
                                initialOffsetY = { it / 2 },
                                animationSpec = tween(400, delayMillis = 90),
                            )
                    ).togetherWith(fadeOut(animationSpec = tween(400)))
                },
                label = "activeLyricLineSwitch",
            ) { line ->
                if (line != null) {
                    val isRomanizationEnabled = Settings.shared.lyricsRomanizationEnabled
                    val romanizeAsMain =
                        isRomanizationEnabled && Settings.shared.lyricsRomanizeAsMain && !line.romanizedText.isNullOrBlank()

                    val textToShow =
                        when {
                            romanizeAsMain -> line.romanizedText!!
                            !line.translatedText.isNullOrBlank() -> line.translatedText!!
                            else -> line.text
                        }

                    val words = (if (romanizeAsMain) line.romanizedWords else line.words)?.filter { !it.isBackground }
                    val animStyle = LyricsAnimationStyle.fromString(Settings.shared.lyricsAnimationStyle)
                    val isWordAnimEnabled = animStyle != LyricsAnimationStyle.NONE && !words.isNullOrEmpty()

                    val textMeasurer = rememberTextMeasurer()

                    val style =
                        if (compact) {
                            MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = textColor,
                                textAlign = TextAlign.Center,
                            )
                        } else {
                            MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = textColor,
                                textAlign = TextAlign.Center,
                            )
                        }

                    val isActiveLineForHighlight = lyricsPosition in line.time..lineEndTime

                    Box(
                        modifier =
                            Modifier
                                .widthIn(max = if (compact) 600.dp else 800.dp)
                                .fillMaxWidth()
                                .padding(horizontal = if (compact) 0.dp else 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isWordAnimEnabled) {
                            WordLevelLyrics(
                                mainText = textToShow,
                                words = words,
                                isActiveLine = isActiveLineForHighlight,
                                currentPosition = lyricsPosition,
                                adjustedEndTimeMs = null,
                                lyricStyle = style,
                                lineColor = textColor,
                                expressiveAccent = textColor,
                                isBackground = false,
                                focusedAlpha = 0.35f,
                                alignment = TextAlign.Center,
                                textMeasurer = textMeasurer,
                                isPlaying = isPlaying,
                                animationStyle = animStyle,
                                romanizedWords = if (romanizeAsMain) line.words else line.romanizedWords,
                                romanizedText = if (romanizeAsMain) line.text else line.romanizedText,
                            )
                        } else {
                            Text(
                                text = textToShow,
                                style = style,
                                color = if (isActiveLineForHighlight) textColor else textColor.copy(alpha = 0.35f),
                                softWrap = true,
                                overflow = TextOverflow.Visible,
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
        }
    }
}
