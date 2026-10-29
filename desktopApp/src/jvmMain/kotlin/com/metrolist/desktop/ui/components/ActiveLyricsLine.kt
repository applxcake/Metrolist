/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.playback.LyricsState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.lyrics.ActiveLyricsLineContent
import com.metrolist.shared.ui.components.lyrics.rememberCaptionLyricsPositionState

@Composable
fun ActiveLyricsLine(
    modifier: Modifier = Modifier,
    textColor: Color = Color.White,
    compact: Boolean = false,
) {
    val showLyricsOnPlayer = Settings.shared.showLyricsOnPlayer
    val lyricsDrawerOpen = UiState.showLyricsDrawer
    val lyrics = LyricsState.currentLyricsEntries
    if (!showLyricsOnPlayer || lyricsDrawerOpen || !LyricsUtils.hasPlaybackTiming(lyrics)) return

    val castState by PlayerState.castManager.state.collectAsState()
    val isPlaying = PlayerState.isPlaying
    val timingOffsetMs = LyricsState.currentLyricsOffsetMs

    val lyricsPositionState =
        rememberCaptionLyricsPositionState(
            lyrics = lyrics,
            currentPositionFlow = PlayerState.playbackPosition,
            isPlaying = isPlaying,
            songId = PlayerState.currentTrack?.id,
            timingOffsetMs = timingOffsetMs,
            isCasting = castState.isConnected,
            enabled = !UiState.videoFullscreenObscuresPlayer,
        )
    val currentLineIndex by remember(lyrics, lyricsPositionState) {
        derivedStateOf(structuralEqualityPolicy()) { LyricsUtils.findCurrentLineIndex(lyrics, lyricsPositionState.value) }
    }

    val currentLine = lyrics.getOrNull(currentLineIndex)
    val nextLine = lyrics.getOrNull(currentLineIndex + 1)

    val lineEndTime =
        currentLine?.let {
            LyricsUtils.getLineEndTime(it, nextLine)
        } ?: 0L

    val isLineVisible by remember(lyrics, currentLineIndex, currentLine, nextLine, lineEndTime, lyricsPositionState) {
        derivedStateOf(structuralEqualityPolicy()) {
            val lyricsPosition = lyricsPositionState.value
            val inSignificantGap =
                currentLine != null && nextLine != null &&
                    lyricsPosition > lineEndTime && (nextLine.time - lineEndTime) > 5000L

            val afterLastLine =
                currentLine != null && nextLine == null &&
                    lyricsPosition > lineEndTime + 2000L

            val isBeforeFirstLine =
                currentLineIndex == -1 && (lyrics.firstOrNull()?.time ?: 0L) > 5000L && lyricsPosition < (lyrics.firstOrNull()?.time ?: 0L)

            currentLine != null && !inSignificantGap && !afterLastLine && !isBeforeFirstLine
        }
    }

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
                targetState = currentLine to lineEndTime,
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
            ) { (line, displayedLineEndTime) ->
                if (line != null) {
                    val style =
                        if (compact) {
                            MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                        } else {
                            MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                        }
                    val isActive by remember(line, displayedLineEndTime, lyricsPositionState) {
                        derivedStateOf(structuralEqualityPolicy()) { lyricsPositionState.value in line.time..displayedLineEndTime }
                    }
                    ActiveLyricsLineContent(
                        entry = line,
                        isActive = isActive,
                        positionProvider = { lyricsPositionState.value },
                        lineEndTimeMs = displayedLineEndTime,
                        isPlaying = isPlaying,
                        textColor = textColor,
                        lyricStyle = style,
                        textMeasurer = rememberTextMeasurer(),
                        maxLines = 2,
                    )
                }
            }
        }
    }
}
