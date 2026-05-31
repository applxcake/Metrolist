package com.metrolist.shared.ui.components.lyrics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.WordTimestamp
import com.metrolist.shared.settings.Settings

@Composable
internal fun InlineLyricsLine(
    entry: LyricsEntry,
    isActive: Boolean,
    distance: Int,
    currentPosition: Long,
    isAutoScrollEnabled: Boolean,
    isLrcSynced: Boolean,
    onSeek: () -> Unit,
    alignment: TextAlign,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    textSizeMultiplier: Float = 1.0f,
) {
    val words = entry.words
    val isBackground = entry.isBackground
    val colorScheme = MaterialTheme.colorScheme

    val lyricsTextSize = Settings.shared.lyricsTextSize * textSizeMultiplier
    val lyricsLineSpacing = Settings.shared.lyricsLineSpacing

    val fontSizeSp = if (isBackground) (lyricsTextSize * 0.7f).sp else lyricsTextSize.sp
    val lineHeightSp =
        if (isBackground) (lyricsTextSize * 0.7f * lyricsLineSpacing).sp else (lyricsTextSize * lyricsLineSpacing).sp

    val inactiveAlpha = if (isBackground) 0.08f else 0.2f
    val activeAlpha = 1f
    val focusedAlpha = if (isBackground) 0.5f else 0.3f
    val targetAlpha =
        if (isBackground || isActive || isSelectionMode) {
            activeAlpha
        } else if (isAutoScrollEnabled) {
            when (distance) {
                0 -> focusedAlpha
                1 -> 0.2f
                2 -> 0.2f
                3 -> 0.15f
                4 -> 0.1f
                else -> 0.08f
            }
        } else {
            inactiveAlpha
        }

    val animatedAlpha by animateFloatAsState(targetAlpha, tween(250), label = "lyricsLineAlpha")
    val visibilityFactor by animateFloatAsState(
        if (isActive || isSelectionMode) 1f else 0f,
        tween(250),
        label = "lyricsLineVisibility",
    )
    val lineColor = Color.White.copy(alpha = if (isBackground) focusedAlpha else animatedAlpha)
    val expressiveAccent = Color.White

    val lyricStyle =
        TextStyle(
            fontSize = fontSizeSp,
            fontWeight = FontWeight.Bold,
            fontStyle = if (isBackground) FontStyle.Italic else FontStyle.Normal,
            lineHeight = lineHeightSp,
            letterSpacing = (-0.5).sp,
            textAlign = alignment,
            lineHeightStyle =
                LineHeightStyle(
                    alignment = LineHeightStyle.Alignment.Center,
                    trim = LineHeightStyle.Trim.Both,
                ),
        )

    val mainText = if (isBackground) entry.text.removePrefix("(").removeSuffix(")") else entry.text

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(
                    if (isBackground) {
                        Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val h = (placeable.height * visibilityFactor).toInt()
                            layout(placeable.width, h) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                    } else {
                        Modifier
                    },
                ).graphicsLayer {
                    alpha = if (isBackground) visibilityFactor else 1f
                    if (isBackground) clip = true
                }.background(
                    color = if (isSelected) colorScheme.primary.copy(alpha = 0.15f) else Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                ).clip(RoundedCornerShape(12.dp))
                .clickable { onSeek() }
                .padding(
                    top = if (isBackground) 0.dp else 12.dp,
                    bottom = if (isBackground) (2.dp.value * visibilityFactor).dp else 12.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
        contentAlignment =
            when (alignment) {
                TextAlign.Center -> Alignment.Center
                TextAlign.End -> Alignment.CenterEnd
                else -> Alignment.CenterStart
            },
    ) {
        if (isLrcSynced && !words.isNullOrEmpty() && (isActive || distance <= 3) && !isSelectionMode) {
            WordLevelLyrics(
                mainText = mainText,
                words = words,
                isActiveLine = isActive,
                currentPosition = currentPosition,
                lyricStyle = lyricStyle,
                lineColor = lineColor,
                expressiveAccent = expressiveAccent,
                isBackground = isBackground,
                focusedAlpha = focusedAlpha,
                alignment = alignment,
            )
        } else {
            Text(
                text = mainText,
                style = lyricStyle.copy(color = lineColor),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

expect fun String.containsRtl(): Boolean

@Composable
expect fun WordLevelLyrics(
    mainText: String,
    words: List<WordTimestamp>,
    isActiveLine: Boolean,
    currentPosition: Long,
    lyricStyle: TextStyle,
    lineColor: Color,
    expressiveAccent: Color,
    isBackground: Boolean,
    focusedAlpha: Float,
    alignment: TextAlign,
)
