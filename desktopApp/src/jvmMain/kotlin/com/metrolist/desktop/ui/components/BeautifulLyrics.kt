package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.desktop.state.AppState
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.WordTimestamp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Beautiful Lyrics - YouTube Music style lyrics with word-by-word progress animation.
 * Supports multiple animation styles matching the Android app:
 * - FADE: Alpha fade based on word progress
 * - GLOW: Gradient fill with glow effect
 * - SLIDE: Horizontal gradient fill with breathing effect
 * - KARAOKE: Classic karaoke-style gradient fill
 * - APPLE: Apple Music style with smooth alpha/weight transitions
 * - NONE: Plain text with no word animation
 */

// Simple linear easing for natural karaoke feel
// The branch uses linear progress which feels more natural for word-by-word
private fun smoothStep(t: Float): Float {
    return t.coerceIn(0f, 1f)
}

/**
 * Check if a lyric line is currently active based on position
 */
private fun isLineActive(
    line: LyricsEntry,
    nextLine: LyricsEntry?,
    currentPositionMs: Long
): Boolean {
    val lineEnd = nextLine?.time ?: Long.MAX_VALUE
    return currentPositionMs >= line.time && currentPositionMs < lineEnd
}

/**
 * Check if a line has been sung (is in the past)
 */
private fun isLinePast(
    line: LyricsEntry,
    nextLine: LyricsEntry?,
    currentPositionMs: Long
): Boolean {
    val lineEnd = nextLine?.time ?: Long.MAX_VALUE
    return currentPositionMs >= lineEnd
}

/**
 * Create annotated string for FADE animation style - gradient fill with fade
 */
private fun createFadeAnnotatedString(
    line: LyricsEntry,
    currentPositionMs: Long,
    accentColor: Color,
    isActive: Boolean
): AnnotatedString {
    return buildAnnotatedString {
        val words = line.words
        
        if (words.isNullOrEmpty()) {
            val alpha = if (isActive) 1f else 0.7f
            withStyle(SpanStyle(color = accentColor.copy(alpha = alpha), fontWeight = FontWeight.Bold)) {
                append(line.text)
            }
        } else {
            words.forEachIndexed { wordIndex, word ->
                // Convert seconds (Double) to milliseconds (Long) for comparison with currentPositionMs
                val wordStartMs = (word.startTime * 1000).toLong()
                val wordEndMs = (word.endTime * 1000).toLong()
                val wordDurationMs = wordEndMs - wordStartMs
                
                val isWordActive = isActive && currentPositionMs >= wordStartMs && currentPositionMs <= wordEndMs
                val hasWordPassed = isActive && currentPositionMs > wordEndMs
                
                val fadeProgress = when {
                    isWordActive && wordDurationMs > 0 -> {
                        val elapsed = currentPositionMs - wordStartMs
                        val linear = (elapsed.toFloat() / wordDurationMs).coerceIn(0f, 1f)
                        smoothStep(linear)
                    }
                    hasWordPassed -> 1f
                    else -> 0f
                }
                
                if (isWordActive && wordDurationMs > 0) {
                    // Active word with gradient fill animation - SMOOTH TRANSITION
                    val fadeBrush = Brush.horizontalGradient(
                        0.0f to accentColor,  // Filled portion - full color
                        (fadeProgress * 0.85f).coerceIn(0f, 1f) to accentColor,
                        (fadeProgress * 0.95f).coerceIn(0f, 1f) to accentColor.copy(alpha = 0.95f),
                        fadeProgress to accentColor.copy(alpha = 0.7f),
                        (fadeProgress + 0.08f).coerceIn(0f, 1f) to accentColor.copy(alpha = 0.35f),
                        1.0f to accentColor.copy(alpha = 0.2f),
                    )
                    
                    withStyle(
                        SpanStyle(
                            brush = fadeBrush,
                            fontWeight = FontWeight.ExtraBold,
                            shadow = Shadow(
                                color = accentColor.copy(alpha = 0.2f * fadeProgress),
                                offset = Offset.Zero,
                                blurRadius = 3f,  // Reduced from 10f
                            ),
                        )
                    ) {
                        append(word.text)
                    }
                } else if (hasWordPassed) {
                    withStyle(
                        SpanStyle(
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            shadow = Shadow(
                                color = accentColor.copy(alpha = 0.1f),
                                offset = Offset.Zero,
                                blurRadius = 2f,  // Reduced from 6f
                            ),
                        )
                    ) {
                        append(word.text)
                    }
                } else {
                    // Future or inactive word
                    val wordAlpha = if (!isActive) 0.55f else 0.4f
                    withStyle(
                        SpanStyle(
                            color = accentColor.copy(alpha = wordAlpha),
                            fontWeight = FontWeight.Medium,
                        )
                    ) {
                        append(word.text)
                    }
                }
                
                if (wordIndex < words.size - 1) append(" ")
            }
        }
    }
}

/**
 * Create annotated string for GLOW animation style - gradient fill with glow
 */
private fun createGlowAnnotatedString(
    line: LyricsEntry,
    currentPositionMs: Long,
    accentColor: Color,
    isActive: Boolean
): AnnotatedString {
    return buildAnnotatedString {
        val words = line.words
        
        if (words.isNullOrEmpty()) {
            val alpha = if (isActive) 1f else 0.7f
            withStyle(SpanStyle(color = accentColor.copy(alpha = alpha), fontWeight = FontWeight.Bold)) {
                append(line.text)
            }
        } else {
            words.forEachIndexed { wordIndex, word ->
                // Convert seconds (Double) to milliseconds (Long) for comparison with currentPositionMs
                val wordStartMs = (word.startTime * 1000).toLong()
                val wordEndMs = (word.endTime * 1000).toLong()
                val wordDurationMs = wordEndMs - wordStartMs
                
                val isWordActive = isActive && currentPositionMs >= wordStartMs && currentPositionMs <= wordEndMs
                val hasWordPassed = isActive && currentPositionMs > wordEndMs
                
                val fillProgress = when {
                    isWordActive && wordDurationMs > 0 -> {
                        val linear = ((currentPositionMs - wordStartMs).toFloat() / wordDurationMs).coerceIn(0f, 1f)
                        smoothStep(linear)
                    }
                    hasWordPassed -> 1f
                    else -> 0f
                }
                
                val glowIntensity = fillProgress * fillProgress
                
                if (isWordActive && wordDurationMs > 0) {
                    // Active word with gradient fill animation - SMOOTH TRANSITION
                    val glowBrush = Brush.horizontalGradient(
                        0.0f to accentColor,  // Filled portion - full color
                        (fillProgress * 0.85f).coerceIn(0f, 1f) to accentColor,  // Most of filled area
                        (fillProgress * 0.95f).coerceIn(0f, 1f) to accentColor.copy(alpha = 0.95f),  // Start transition
                        fillProgress to accentColor.copy(alpha = 0.7f),  // Mid transition
                        (fillProgress + 0.08f).coerceIn(0f, 1f) to accentColor.copy(alpha = 0.35f),  // Gradual fade
                        1.0f to accentColor.copy(alpha = 0.2f),  // Unfilled portion - dim
                    )
                    
                    withStyle(
                        SpanStyle(
                            brush = glowBrush,
                            fontWeight = FontWeight.ExtraBold,
                            shadow = Shadow(
                                color = accentColor.copy(alpha = 0.3f * glowIntensity),
                                offset = Offset(0f, 0f),
                                blurRadius = 4f,  // Reduced from 28f - much less blur
                            ),
                        )
                    ) {
                        append(word.text)
                    }
                } else if (hasWordPassed) {
                    // Passed word - full color with subtle glow
                    withStyle(
                        SpanStyle(
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            shadow = Shadow(
                                color = accentColor.copy(alpha = 0.15f),
                                offset = Offset.Zero,
                                blurRadius = 2f,  // Reduced from 8f
                            ),
                        )
                    ) {
                        append(word.text)
                    }
                } else {
                    // Future or inactive word
                    val wordColor = if (!isActive) accentColor.copy(alpha = 0.5f) else accentColor.copy(alpha = 0.35f)
                    withStyle(
                        SpanStyle(
                            color = wordColor,
                            fontWeight = FontWeight.Medium,
                        )
                    ) {
                        append(word.text)
                    }
                }
                
                if (wordIndex < words.size - 1) append(" ")
            }
        }
    }
}

/**
 * Create annotated string for KARAOKE animation style (gradient fill)
 */
private fun createKaraokeAnnotatedString(
    line: LyricsEntry,
    currentPositionMs: Long,
    accentColor: Color,
    isActive: Boolean
): AnnotatedString {
    return buildAnnotatedString {
        val words = line.words
        
        if (words.isNullOrEmpty()) {
            val alpha = if (isActive) 1f else 0.7f
            withStyle(SpanStyle(color = accentColor.copy(alpha = alpha), fontWeight = FontWeight.Bold)) {
                append(line.text)
            }
        } else {
            words.forEachIndexed { wordIndex, word ->
                // Convert seconds (Double) to milliseconds (Long) for comparison with currentPositionMs
                val wordStartMs = (word.startTime * 1000).toLong()
                val wordEndMs = (word.endTime * 1000).toLong()
                val wordDurationMs = wordEndMs - wordStartMs
                
                val isWordActive = isActive && currentPositionMs >= wordStartMs && currentPositionMs < wordEndMs
                val hasWordPassed = isActive && currentPositionMs >= wordEndMs
                
                if (isWordActive && wordDurationMs > 0) {
                    val timeElapsed = currentPositionMs - wordStartMs
                    val linearProgress = (timeElapsed.toFloat() / wordDurationMs).coerceIn(0f, 1f)
                    val fillProgress = smoothStep(linearProgress)
                    val glowIntensity = fillProgress * fillProgress
                    
                    // KARAOKE gradient - SMOOTH TRANSITION
                    val wordBrush = Brush.horizontalGradient(
                        0.0f to accentColor,  // Filled portion - full color
                        (fillProgress * 0.85f).coerceIn(0f, 1f) to accentColor,
                        (fillProgress * 0.95f).coerceIn(0f, 1f) to accentColor.copy(alpha = 0.95f),
                        fillProgress to accentColor.copy(alpha = 0.7f),
                        (fillProgress + 0.08f).coerceIn(0f, 1f) to accentColor.copy(alpha = 0.35f),
                        1.0f to accentColor.copy(alpha = 0.25f),
                    )
                    
                    withStyle(
                        SpanStyle(
                            brush = wordBrush,
                            fontWeight = FontWeight.ExtraBold,
                            shadow = Shadow(
                                color = accentColor.copy(alpha = 0.3f * glowIntensity),
                                offset = Offset.Zero,
                                blurRadius = 3f,  // Reduced from 16f
                            ),
                        )
                    ) {
                        append(word.text)
                    }
                } else if (hasWordPassed && isActive) {
                    withStyle(
                        SpanStyle(
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            shadow = Shadow(
                                color = accentColor.copy(alpha = 0.15f),
                                offset = Offset.Zero,
                                blurRadius = 2f,  // Reduced from 8f
                            ),
                        )
                    ) {
                        append(word.text)
                    }
                } else {
                    // Android: inactive line uses lineColor, future words use 0.4f
                    val wordColor = if (!isActive) accentColor.copy(alpha = 0.7f) else accentColor.copy(alpha = 0.4f)
                    withStyle(style = SpanStyle(color = wordColor, fontWeight = FontWeight.Medium)) {
                        append(word.text)
                    }
                }
                
                if (wordIndex < words.size - 1) append(" ")
            }
        }
    }
}

/**
 * Create annotated string for APPLE animation style - smooth gradient fill with Apple-like easing
 */
private fun createAppleAnnotatedString(
    line: LyricsEntry,
    currentPositionMs: Long,
    accentColor: Color,
    isActive: Boolean
): AnnotatedString {
    return buildAnnotatedString {
        val words = line.words
        
        if (words.isNullOrEmpty()) {
            val alpha = if (isActive) 1f else 0.7f
            withStyle(SpanStyle(color = accentColor.copy(alpha = alpha), fontWeight = FontWeight.Bold)) {
                append(line.text)
            }
        } else {
            words.forEachIndexed { wordIndex, word ->
                // Convert seconds (Double) to milliseconds (Long) for comparison with currentPositionMs
                val wordStartMs = (word.startTime * 1000).toLong()
                val wordEndMs = (word.endTime * 1000).toLong()
                val wordDurationMs = wordEndMs - wordStartMs
                
                val isWordActive = isActive && currentPositionMs >= wordStartMs && currentPositionMs < wordEndMs
                val hasWordPassed = isActive && currentPositionMs >= wordEndMs
                
                val rawProgress = when {
                    isWordActive && wordDurationMs > 0 -> {
                        val elapsed = currentPositionMs - wordStartMs
                        (elapsed.toFloat() / wordDurationMs).coerceIn(0f, 1f)
                    }
                    hasWordPassed -> 1f
                    else -> 0f
                }
                
                val smoothProgress = smoothStep(rawProgress)
                val glowIntensity = smoothProgress * smoothProgress
                
                if (isWordActive && wordDurationMs > 0) {
                    // Active word with smooth gradient fill - SMOOTH TRANSITION
                    val appleBrush = Brush.horizontalGradient(
                        0.0f to accentColor,  // Filled portion - full color
                        (smoothProgress * 0.85f).coerceIn(0f, 1f) to accentColor,
                        (smoothProgress * 0.95f).coerceIn(0f, 1f) to accentColor.copy(alpha = 0.95f),
                        smoothProgress to accentColor.copy(alpha = 0.7f),
                        (smoothProgress + 0.08f).coerceIn(0f, 1f) to accentColor.copy(alpha = 0.35f),
                        1.0f to accentColor.copy(alpha = 0.2f),
                    )
                    
                    withStyle(
                        SpanStyle(
                            brush = appleBrush,
                            fontWeight = FontWeight.ExtraBold,
                            shadow = Shadow(
                                color = accentColor.copy(alpha = 0.15f + (0.15f * glowIntensity)),
                                offset = Offset.Zero,
                                blurRadius = 3f,  // Reduced from 10f-22f
                            ),
                        )
                    ) {
                        append(word.text)
                    }
                } else if (hasWordPassed) {
                    withStyle(
                        SpanStyle(
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            shadow = Shadow(
                                color = accentColor.copy(alpha = 0.1f),
                                offset = Offset.Zero,
                                blurRadius = 2f,  // Reduced from 8f
                            ),
                        )
                    ) {
                        append(word.text)
                    }
                } else {
                    // Future or inactive word
                    val wordAlpha = if (!isActive) 0.55f else 0.4f
                    withStyle(
                        SpanStyle(
                            color = accentColor.copy(alpha = wordAlpha),
                            fontWeight = FontWeight.SemiBold,
                        )
                    ) {
                        append(word.text)
                    }
                }
                
                if (wordIndex < words.size - 1) append(" ")
            }
        }
    }
}

/**
 * Create annotated string for SLIDE animation style (gradient fill)
 */
private fun createSlideAnnotatedString(
    line: LyricsEntry,
    currentPositionMs: Long,
    accentColor: Color,
    isActive: Boolean
): AnnotatedString {
    return buildAnnotatedString {
        val words = line.words
        
        if (words.isNullOrEmpty()) {
            val alpha = if (isActive) 1f else 0.7f
            withStyle(SpanStyle(color = accentColor.copy(alpha = alpha), fontWeight = FontWeight.Bold)) {
                append(line.text)
            }
        } else {
            words.forEachIndexed { wordIndex, word ->
                // Convert seconds (Double) to milliseconds (Long) for comparison with currentPositionMs
                val wordStartMs = (word.startTime * 1000).toLong()
                val wordEndMs = (word.endTime * 1000).toLong()
                val wordDurationMs = wordEndMs - wordStartMs
                
                val isWordActive = isActive && currentPositionMs >= wordStartMs && currentPositionMs < wordEndMs
                val hasWordPassed = isActive && currentPositionMs >= wordEndMs
                
                if (isWordActive && wordDurationMs > 0) {
                    val timeElapsed = currentPositionMs - wordStartMs
                    val fillProgress = (timeElapsed.toFloat() / wordDurationMs).coerceIn(0f, 1f)
                    val breatheValue = (timeElapsed % 3000) / 3000f
                    val breatheEffect = (kotlin.math.sin(breatheValue * Math.PI.toFloat() * 2f) * 0.03f).coerceIn(0f, 0.03f)
                    val glowIntensity = (0.3f + fillProgress * 0.7f + breatheEffect).coerceIn(0f, 1.1f)
                    
                    // SLIDE gradient - SMOOTH TRANSITION with breathing
                    val slideBrush = Brush.horizontalGradient(
                        0.0f to accentColor,  // Filled portion - full color
                        (fillProgress * 0.85f).coerceIn(0f, 1f) to accentColor,
                        (fillProgress * 0.95f).coerceIn(0f, 1f) to accentColor.copy(alpha = 0.95f),
                        fillProgress to accentColor.copy(alpha = 0.7f),
                        (fillProgress + 0.08f).coerceIn(0f, 1f) to accentColor.copy(alpha = 0.35f),
                        1.0f to accentColor.copy(alpha = 0.15f),
                    )
                    
                    withStyle(
                        SpanStyle(
                            brush = slideBrush,
                            fontWeight = FontWeight.ExtraBold,
                            shadow = Shadow(
                                color = accentColor.copy(alpha = 0.2f * glowIntensity),
                                offset = Offset(0f, 0f),
                                blurRadius = 3f,  // Reduced from 14f-18f
                            ),
                        )
                    ) {
                        append(word.text)
                    }
                } else if (hasWordPassed && isActive) {
                    withStyle(
                        SpanStyle(
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            shadow = Shadow(
                                color = accentColor.copy(alpha = 0.15f),
                                offset = Offset(0f, 0f),
                                blurRadius = 2f,  // Reduced from 12f
                            ),
                        )
                    ) {
                        append(word.text)
                    }
                } else {
                    // Android SLIDE: inactive uses lineColor, future uses 0.35f
                    val wordColor = if (!isActive) accentColor.copy(alpha = 0.7f) else accentColor.copy(alpha = 0.35f)
                    withStyle(style = SpanStyle(color = wordColor, fontWeight = FontWeight.Medium)) {
                        append(word.text)
                    }
                }
                
                if (wordIndex < words.size - 1) append(" ")
            }
        }
    }
}

/**
 * Create annotated string for NONE animation style (no word-by-word, just active/inactive)
 * Android NONE style: inactive line = 0.7f, active = 1f
 */
private fun createNoneAnnotatedString(
    line: LyricsEntry,
    accentColor: Color,
    isActive: Boolean
): AnnotatedString {
    return buildAnnotatedString {
        // Android: lineColor = expressiveAccent.copy(alpha = 0.7f) for inactive
        val alpha = when {
            isActive -> 1f
            else -> 0.7f
        }
        val weight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold
        val shadow = if (isActive) {
            Shadow(
                color = accentColor.copy(alpha = 0.15f),
                offset = Offset.Zero,
                blurRadius = 2f,  // Reduced from 8f
            )
        } else null
        
        withStyle(SpanStyle(color = accentColor.copy(alpha = alpha), fontWeight = weight, shadow = shadow)) {
            append(line.text)
        }
    }
}

/**
 * Create word progress annotated string based on animation style
 */
private fun createWordProgressAnnotatedString(
    line: LyricsEntry,
    currentPositionMs: Long,
    accentColor: Color,
    isActive: Boolean,
    animationStyle: String
): AnnotatedString {
    val hasWordTimings = line.words?.isNotEmpty() == true
    
    return when {
        !hasWordTimings || animationStyle == "NONE" -> {
            createNoneAnnotatedString(line, accentColor, isActive)
        }
        animationStyle == "FADE" -> {
            createFadeAnnotatedString(line, currentPositionMs, accentColor, isActive)
        }
        animationStyle == "GLOW" -> {
            createGlowAnnotatedString(line, currentPositionMs, accentColor, isActive)
        }
        animationStyle == "KARAOKE" -> {
            createKaraokeAnnotatedString(line, currentPositionMs, accentColor, isActive)
        }
        animationStyle == "SLIDE" -> {
            createSlideAnnotatedString(line, currentPositionMs, accentColor, isActive)
        }
        animationStyle == "APPLE" -> {
            createAppleAnnotatedString(line, currentPositionMs, accentColor, isActive)
        }
        else -> {
            createAppleAnnotatedString(line, currentPositionMs, accentColor, isActive)
        }
    }
}

/**
 * Beautiful lyrics line composable with word progress animation
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BeautifulLyricsLine(
    line: LyricsEntry,
    nextLine: LyricsEntry?,
    currentPositionMs: Long,
    isActive: Boolean,
    isPast: Boolean,
    accentColor: Color,
    animationStyle: String,
    textSize: Float,
    lineSpacing: Float,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    isSelected: Boolean = false
) {
    val colorScheme = MaterialTheme.colorScheme
    
    // Line alpha based on state (matching Android app)
    val targetAlpha = when {
        isSelected -> 1f
        isActive -> 1f
        isPast -> 0.85f
        else -> 0.7f
    }
    val alpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = 300),
        label = "lyricAlpha"
    )
    
    // Scale for active line
    val targetScale = if (isActive || isSelected) 1.02f else 1f
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = 300),
        label = "lyricScale"
    )
    
    // Font size
    val fontSize = if (isActive || isSelected) (textSize + 8).sp else textSize.sp
    val lineHeight = if (isActive || isSelected) ((textSize + 8) * lineSpacing).sp else (textSize * lineSpacing).sp
    
    val annotatedText = remember(line, currentPositionMs, isActive, animationStyle) {
        createWordProgressAnnotatedString(
            line = line,
            currentPositionMs = currentPositionMs,
            accentColor = accentColor,
            isActive = isActive,
            animationStyle = animationStyle
        )
    }
    
    val modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .combinedClickable(
            onClick = { onClick?.invoke() },
            onLongClick = { onLongClick?.invoke() }
        )
        .background(
            if (isSelected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
            } else {
                Color.Transparent
            }
        )
        .padding(vertical = 8.dp, horizontal = 16.dp)
    
    Box(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = annotatedText,
            fontSize = fontSize,
            lineHeight = lineHeight,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    this.alpha = alpha
                    scaleX = scale
                    scaleY = scale
                }
        )
    }
}

/**
 * Beautiful Lyrics view with word-by-word progress animation
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BeautifulLyricsView() {
    val lyricsRaw = AppState.currentLyrics
    val lyrics = remember(lyricsRaw) { parseLyricsForDisplay(lyricsRaw) }
    val isLrcSynced = remember(lyricsRaw, lyrics) {
        lyricsRaw?.trimStart()?.startsWith("[") == true && lyrics.isNotEmpty()
    }
    
    val playerPos by AppState.player.currentPosition.collectAsState(0L)
    val lazyListState = rememberLazyListState()
    val colorScheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    
    // Settings
    val animationStyle = AppState.lyricsAnimationStyle
    val glowEffect = AppState.lyricsGlowEffect
    val textSize = AppState.lyricsTextSize
    val lineSpacing = AppState.lyricsLineSpacing
    val clickToSeek = AppState.lyricsClickToSeek
    
    // Use accent color from seed color
    // Use Material theme primary for lyrics color (matching Android app)
    // For gradient/acrylic backgrounds, use white for better visibility
    val accentColor = if (AppState.useAnimatedAlbumGradient) {
        Color.White
    } else {
        colorScheme.primary
    }
    
    // Extrapolated position for smooth animation
    var effectivePosition by remember { mutableLongStateOf(0L) }
    LaunchedEffect(playerPos, AppState.isPlaying) {
        val basePos = playerPos
        val baseTime = System.currentTimeMillis()
        while (isActive) {
            effectivePosition = if (AppState.isPlaying) {
                basePos + (System.currentTimeMillis() - baseTime)
            } else {
                basePos
            }
            delay(16L) // ~60fps
        }
    }
    
    val currentLineIndex = remember(effectivePosition, lyrics, isLrcSynced) {
        if (!isLrcSynced || lyrics.isEmpty()) -1
        else lyrics.indexOfLast { it.time <= effectivePosition }.coerceAtLeast(0)
    }
    
    // Auto-scroll state
    var isAutoScrollEnabled by remember { mutableStateOf(true) }
    var isAutoScrolling by remember { mutableStateOf(false) }
    var previousLineIndex by remember { mutableIntStateOf(-1) }
    
    // Selection mode state
    var isSelectionModeActive by remember { mutableStateOf(false) }
    val selectedIndices = remember { mutableStateListOf<Int>() }
    
    // Stop auto-scroll when user scrolls manually
    LaunchedEffect(lazyListState.isScrollInProgress) {
        if (lazyListState.isScrollInProgress && !isAutoScrolling) {
            isAutoScrollEnabled = false
        }
    }
    
    // Smooth scroll to centered line
    suspend fun performSmoothScroll(targetIndex: Int, duration: Int = 1500) {
        if (isAutoScrolling) return
        isAutoScrolling = true
        try {
            val itemInfo = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }
            if (itemInfo != null) {
                val viewportHeight = lazyListState.layoutInfo.viewportEndOffset - lazyListState.layoutInfo.viewportStartOffset
                val center = lazyListState.layoutInfo.viewportStartOffset + (viewportHeight / 2)
                val itemCenter = itemInfo.offset + itemInfo.size / 2
                val offset = itemCenter - center
                
                if (kotlin.math.abs(offset) > 10) {
                    lazyListState.animateScrollBy(
                        value = offset.toFloat(),
                        animationSpec = tween(durationMillis = duration),
                    )
                }
            } else {
                lazyListState.scrollToItem(targetIndex)
            }
        } finally {
            isAutoScrolling = false
        }
    }
    
    // Auto-scroll when line changes
    LaunchedEffect(currentLineIndex, isLrcSynced) {
        if (!isLrcSynced) return@LaunchedEffect
        if (currentLineIndex >= 0 && isAutoScrollEnabled && !isAutoScrolling) {
            if (currentLineIndex != previousLineIndex || previousLineIndex == -1) {
                performSmoothScroll(maxOf(0, currentLineIndex), 1500)
            }
        }
        previousLineIndex = currentLineIndex
    }
    
    // Reset auto-scroll when lyrics change
    LaunchedEffect(lyricsRaw) { 
        isAutoScrollEnabled = true
        previousLineIndex = -1
    }
    
    // Clear selection when lyrics change
    LaunchedEffect(lyrics) {
        isSelectionModeActive = false
        selectedIndices.clear()
    }
    
    // Determine effective animation style (GLOW setting overrides style)
    val effectiveAnimationStyle = if (glowEffect && animationStyle != "GLOW") {
        // If glow effect is enabled but style isn't GLOW, use GLOW
        "GLOW"
    } else {
        animationStyle
    }
    
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (lyrics.isEmpty()) {
            Text(
                "No lyrics available",
                style = MaterialTheme.typography.bodyLarge,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        } else {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(
                        remember {
                            object : NestedScrollConnection {
                                override fun onPostScroll(
                                    consumed: Offset,
                                    available: Offset,
                                    source: NestedScrollSource,
                                ): Offset {
                                    if (source == NestedScrollSource.UserInput) {
                                        isAutoScrollEnabled = false
                                    }
                                    return super.onPostScroll(consumed, available, source)
                                }
                            }
                        }
                    )
            ) {
                item { Spacer(modifier = Modifier.height(200.dp)) }
                
                itemsIndexed(lyrics) { index, line ->
                    val nextLine = lyrics.getOrNull(index + 1)
                    val isActive = isLineActive(line, nextLine, effectivePosition)
                    val isPast = isLinePast(line, nextLine, effectivePosition)
                    val isSelected = selectedIndices.contains(index)
                    
                    BeautifulLyricsLine(
                        line = line,
                        nextLine = nextLine,
                        currentPositionMs = effectivePosition,
                        isActive = isActive,
                        isPast = isPast,
                        accentColor = accentColor,
                        animationStyle = effectiveAnimationStyle,
                        textSize = textSize,
                        lineSpacing = lineSpacing,
                        onClick = {
                            if (isSelectionModeActive) {
                                if (isSelected) {
                                    selectedIndices.remove(index)
                                    if (selectedIndices.isEmpty()) isSelectionModeActive = false
                                } else {
                                    selectedIndices.add(index)
                                }
                            } else if (clickToSeek && isLrcSynced) {
                                AppState.player.seekTo(line.time.coerceAtLeast(0))
                            }
                        },
                        onLongClick = {
                            if (!isSelectionModeActive) {
                                isSelectionModeActive = true
                                selectedIndices.add(index)
                            } else if (!isSelected) {
                                selectedIndices.add(index)
                            }
                        },
                        isSelected = isSelected
                    )
                }
                
                item { Spacer(modifier = Modifier.height(200.dp)) }
            }
        }
        
        // Auto-scroll re-enable button
        Box(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
        ) {
            AnimatedVisibility(
                visible = !isAutoScrollEnabled && isLrcSynced && !isSelectionModeActive,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                Button(
                    onClick = {
                        scope.launch {
                            performSmoothScroll(maxOf(0, currentLineIndex), 1500)
                        }
                        isAutoScrollEnabled = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primaryContainer,
                        contentColor = colorScheme.onPrimaryContainer
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Default.Sync,
                        contentDescription = "Sync to current position",
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text("Sync")
                }
            }
            
            // Selection mode buttons
            AnimatedVisibility(
                visible = isSelectionModeActive,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {
                            isSelectionModeActive = false
                            selectedIndices.clear()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.surfaceVariant,
                            contentColor = colorScheme.onSurfaceVariant
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Default.Close,
                            contentDescription = "Cancel",
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text("Cancel")
                    }
                    
                    Button(
                        onClick = {
                            if (selectedIndices.isNotEmpty()) {
                                val selectedText = selectedIndices.sorted()
                                    .mapNotNull { lyrics.getOrNull(it)?.text }
                                    .joinToString("\n")
                                if (selectedText.isNotBlank()) {
                                    AppState.copyToClipboard(selectedText)
                                }
                                isSelectionModeActive = false
                                selectedIndices.clear()
                            }
                        },
                        enabled = selectedIndices.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Default.ContentCopy,
                            contentDescription = "Copy",
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text("Copy (${selectedIndices.size})")
                    }
                }
            }
        }
    }
}

/**
 * Beautiful lyrics view for fullscreen with larger text
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BeautifulLyricsFullscreen() {
    val lyricsRaw = AppState.currentLyrics
    val lyrics = remember(lyricsRaw) { parseLyricsForDisplay(lyricsRaw) }
    val isLrcSynced = remember(lyricsRaw, lyrics) {
        lyricsRaw?.trimStart()?.startsWith("[") == true && lyrics.isNotEmpty()
    }
    
    val playerPos by AppState.player.currentPosition.collectAsState(0L)
    val lazyListState = rememberLazyListState()
    val colorScheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    
    // Settings
    val animationStyle = AppState.lyricsAnimationStyle
    val glowEffect = AppState.lyricsGlowEffect
    val textSize = AppState.lyricsTextSize + 12f // Larger for fullscreen
    val lineSpacing = AppState.lyricsLineSpacing
    val clickToSeek = AppState.lyricsClickToSeek
    
    // Use Material theme primary for lyrics color (matching Android app)
    // For gradient/acrylic backgrounds, use white for better visibility
    val accentColor = if (AppState.useAnimatedAlbumGradient) {
        Color.White
    } else {
        colorScheme.primary
    }
    
    var effectivePosition by remember { mutableLongStateOf(0L) }
    LaunchedEffect(playerPos, AppState.isPlaying) {
        val basePos = playerPos
        val baseTime = System.currentTimeMillis()
        while (isActive) {
            effectivePosition = if (AppState.isPlaying) {
                basePos + (System.currentTimeMillis() - baseTime)
            } else {
                basePos
            }
            delay(16L)
        }
    }
    
    val currentLineIndex = remember(effectivePosition, lyrics, isLrcSynced) {
        if (!isLrcSynced || lyrics.isEmpty()) -1
        else lyrics.indexOfLast { it.time <= effectivePosition }.coerceAtLeast(0)
    }
    
    var isAutoScrollEnabled by remember { mutableStateOf(true) }
    var isAutoScrolling by remember { mutableStateOf(false) }
    var previousLineIndex by remember { mutableIntStateOf(-1) }
    var isSelectionModeActive by remember { mutableStateOf(false) }
    val selectedIndices = remember { mutableStateListOf<Int>() }
    
    LaunchedEffect(lazyListState.isScrollInProgress) {
        if (lazyListState.isScrollInProgress && !isAutoScrolling) {
            isAutoScrollEnabled = false
        }
    }
    
    suspend fun performSmoothScroll(targetIndex: Int, duration: Int = 1500) {
        if (isAutoScrolling) return
        isAutoScrolling = true
        try {
            val itemInfo = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }
            if (itemInfo != null) {
                val viewportHeight = lazyListState.layoutInfo.viewportEndOffset - lazyListState.layoutInfo.viewportStartOffset
                val center = lazyListState.layoutInfo.viewportStartOffset + (viewportHeight / 2)
                val itemCenter = itemInfo.offset + itemInfo.size / 2
                val offset = itemCenter - center
                
                if (kotlin.math.abs(offset) > 10) {
                    lazyListState.animateScrollBy(
                        value = offset.toFloat(),
                        animationSpec = tween(durationMillis = duration),
                    )
                }
            } else {
                lazyListState.scrollToItem(targetIndex)
            }
        } finally {
            isAutoScrolling = false
        }
    }
    
    LaunchedEffect(currentLineIndex, isLrcSynced) {
        if (!isLrcSynced) return@LaunchedEffect
        if (currentLineIndex >= 0 && isAutoScrollEnabled && !isAutoScrolling) {
            if (currentLineIndex != previousLineIndex || previousLineIndex == -1) {
                performSmoothScroll(maxOf(0, currentLineIndex), 1500)
            }
        }
        previousLineIndex = currentLineIndex
    }
    
    LaunchedEffect(lyricsRaw) { 
        isAutoScrollEnabled = true
        previousLineIndex = -1
    }
    
    LaunchedEffect(lyrics) {
        isSelectionModeActive = false
        selectedIndices.clear()
    }
    
    val effectiveAnimationStyle = if (glowEffect && animationStyle != "GLOW") "GLOW" else animationStyle
    
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (lyrics.isEmpty()) {
            Text(
                "No lyrics available",
                style = MaterialTheme.typography.headlineMedium,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        } else {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(
                        remember {
                            object : NestedScrollConnection {
                                override fun onPostScroll(
                                    consumed: Offset,
                                    available: Offset,
                                    source: NestedScrollSource,
                                ): Offset {
                                    if (source == NestedScrollSource.UserInput) {
                                        isAutoScrollEnabled = false
                                    }
                                    return super.onPostScroll(consumed, available, source)
                                }
                            }
                        }
                    )
            ) {
                item { Spacer(modifier = Modifier.height(300.dp)) }
                
                itemsIndexed(lyrics) { index, line ->
                    val nextLine = lyrics.getOrNull(index + 1)
                    val isActive = isLineActive(line, nextLine, effectivePosition)
                    val isPast = isLinePast(line, nextLine, effectivePosition)
                    val isSelected = selectedIndices.contains(index)
                    
                    BeautifulLyricsLine(
                        line = line,
                        nextLine = nextLine,
                        currentPositionMs = effectivePosition,
                        isActive = isActive,
                        isPast = isPast,
                        accentColor = accentColor,
                        animationStyle = effectiveAnimationStyle,
                        textSize = textSize,
                        lineSpacing = lineSpacing,
                        onClick = {
                            if (isSelectionModeActive) {
                                if (isSelected) {
                                    selectedIndices.remove(index)
                                    if (selectedIndices.isEmpty()) isSelectionModeActive = false
                                } else {
                                    selectedIndices.add(index)
                                }
                            } else if (clickToSeek && isLrcSynced) {
                                AppState.player.seekTo(line.time.coerceAtLeast(0))
                            }
                        },
                        onLongClick = {
                            if (!isSelectionModeActive) {
                                isSelectionModeActive = true
                                selectedIndices.add(index)
                            } else if (!isSelected) {
                                selectedIndices.add(index)
                            }
                        },
                        isSelected = isSelected
                    )
                }
                
                item { Spacer(modifier = Modifier.height(300.dp)) }
            }
        }
        
        // Auto-scroll re-enable button
        Box(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp)
        ) {
            AnimatedVisibility(
                visible = !isAutoScrollEnabled && isLrcSynced && !isSelectionModeActive,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                Button(
                    onClick = {
                        scope.launch {
                            performSmoothScroll(maxOf(0, currentLineIndex), 1500)
                        }
                        isAutoScrollEnabled = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primaryContainer,
                        contentColor = colorScheme.onPrimaryContainer
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Default.Sync,
                        contentDescription = "Sync to current position",
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text("Sync")
                }
            }
            
            // Selection mode buttons
            AnimatedVisibility(
                visible = isSelectionModeActive,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {
                            isSelectionModeActive = false
                            selectedIndices.clear()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.surfaceVariant,
                            contentColor = colorScheme.onSurfaceVariant
                        ),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Default.Close,
                            contentDescription = "Cancel",
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text("Cancel")
                    }
                    
                    Button(
                        onClick = {
                            if (selectedIndices.isNotEmpty()) {
                                val selectedText = selectedIndices.sorted()
                                    .mapNotNull { lyrics.getOrNull(it)?.text }
                                    .joinToString("\n")
                                if (selectedText.isNotBlank()) {
                                    AppState.copyToClipboard(selectedText)
                                }
                                isSelectionModeActive = false
                                selectedIndices.clear()
                            }
                        },
                        enabled = selectedIndices.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Default.ContentCopy,
                            contentDescription = "Copy",
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text("Copy (${selectedIndices.size})")
                    }
                }
            }
        }
    }
}
