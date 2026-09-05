package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.desktop.state.LyricsState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.lyrics.words.LyricsAnimationStyle
import com.metrolist.shared.ui.components.lyrics.words.WordLevelLyrics
import com.metrolist.shared.ui.components.lyrics.words.buildFormattedMainText
import com.metrolist.shared.ui.components.lyrics.words.isRtlText
import kotlin.math.roundToInt

@Composable
fun SubtitleOverlay(
    currentPosition: Long,
    offset: IntOffset,
    onOffsetChange: (IntOffset) -> Unit,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 120.dp,
) {
    val lyrics = LyricsState.currentLyricsEntries
    if (lyrics.isEmpty()) return

    val lyricsOffsetMs = LyricsState.currentLyricsOffsetMs
    val lyricsPosition = currentPosition - lyricsOffsetMs

    val currentLineIndex = LyricsUtils.findCurrentLineIndex(lyrics, lyricsPosition)
    val currentLine = lyrics.getOrNull(currentLineIndex)
    val nextLine = lyrics.getOrNull(currentLineIndex + 1)

    val lineEndTime =
        if (currentLine != null) {
            LyricsUtils.getLineEndTime(currentLine, nextLine)
        } else {
            0L
        }

    val inSignificantGap =
        currentLine != null &&
            nextLine != null &&
            lyricsPosition > lineEndTime &&
            (nextLine.time - lineEndTime) > 5000L

    val afterLastLine =
        currentLine != null &&
            nextLine == null &&
            lyricsPosition > lineEndTime + 2000L

    val isBeforeFirstLine =
        currentLineIndex == -1 &&
            (lyrics.firstOrNull()?.time ?: 0L) > 5000L &&
            lyricsPosition < (lyrics.firstOrNull()?.time ?: 0L)

    val isVisible = currentLine != null && !inSignificantGap && !afterLastLine && !isBeforeFirstLine

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .padding(bottom = bottomPadding.coerceAtLeast(0.dp), start = 32.dp, end = 32.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier =
                Modifier
                    .offset { offset }
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onOffsetChange(
                                IntOffset(
                                    (offset.x + dragAmount.x).roundToInt(),
                                    (offset.y + dragAmount.y).roundToInt(),
                                ),
                            )
                        }
                    },
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.wrapContentSize(Alignment.Center).widthIn(min = 160.dp, max = 800.dp),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = currentLine,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(200)) + slideInVertically(initialOffsetY = { it / 4 }))
                                .togetherWith(fadeOut(animationSpec = tween(200)))
                        },
                        label = "subtitleContentSwitch",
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

                            val currentWords = (if (romanizeAsMain) line.romanizedWords else line.words)?.filter { !it.isBackground }
                            val animStyle = LyricsAnimationStyle.fromString(Settings.shared.lyricsAnimationStyle)
                            val isWordAnimEnabled = animStyle != LyricsAnimationStyle.NONE && !currentWords.isNullOrEmpty()

                            val textMeasurer = rememberTextMeasurer()
                            val density = LocalDensity.current
                            val subtitleFontSize = Settings.shared.subtitleTextSize.sp
                            val isRtlContent = isRtlText(textToShow)
                            val style =
                                MaterialTheme.typography.titleMedium.copy(
                                    fontSize = subtitleFontSize,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    textDirection = if (isRtlContent) TextDirection.ContentOrRtl else TextDirection.ContentOrLtr,
                                )

                            val showSyllables =
                                Settings.shared.lyricsRomanizationEnabled &&
                                    Settings.shared.lyricsSyllableRomanizationEnabled &&
                                    !isRtlContent

                            val textToMeasure =
                                if (showSyllables && currentWords != null) {
                                    buildFormattedMainText(
                                        mainText = textToShow,
                                        words = currentWords,
                                        romanizedWords = if (romanizeAsMain) line.words else line.romanizedWords,
                                        romanizedText = if (romanizeAsMain) line.text else line.romanizedText,
                                        lyricStyle = style,
                                        textMeasurer = textMeasurer,
                                        widthPx = 8000,
                                        fontSizePx = with(density) { style.fontSize.toPx() },
                                    )
                                } else {
                                    textToShow
                                }

                            val measuredWidth =
                                remember(textToMeasure, style, density) {
                                    val measured =
                                        textMeasurer.measure(
                                            text = textToMeasure,
                                            style = style,
                                        )
                                    with(density) { measured.size.width.toDp() }
                                }

                            val isActiveLineForHighlight = lyricsPosition >= line.time && lyricsPosition <= lineEndTime

                            if (isWordAnimEnabled) {
                                Box(
                                    modifier = Modifier.widthIn(min = 120.dp, max = 800.dp).width(minOf(800.dp, measuredWidth + 48.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    WordLevelLyrics(
                                        mainText = textToShow,
                                        words = currentWords,
                                        isActiveLine = isActiveLineForHighlight,
                                        currentPosition = lyricsPosition,
                                        adjustedEndTimeMs = if (lineEndTime != Long.MAX_VALUE) lineEndTime else null,
                                        lyricStyle = style,
                                        lineColor = Color.White.copy(alpha = 0.35f),
                                        expressiveAccent = Color.White,
                                        isBackground = false,
                                        focusedAlpha = 0.35f,
                                        alignment = TextAlign.Center,
                                        textMeasurer = textMeasurer,
                                        isPlaying = PlayerState.isPlaying,
                                        animationStyle = animStyle,
                                        romanizedWords = if (romanizeAsMain) line.words else line.romanizedWords,
                                        romanizedText = if (romanizeAsMain) line.text else line.romanizedText,
                                    )
                                }
                            } else {
                                val color by animateColorAsState(
                                    if (isActiveLineForHighlight) Color.White else Color.White.copy(alpha = 0.35f),
                                    label = "lineSyncColor",
                                )
                                Text(
                                    text = textToShow,
                                    style = style,
                                    color = color,
                                    softWrap = true,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
