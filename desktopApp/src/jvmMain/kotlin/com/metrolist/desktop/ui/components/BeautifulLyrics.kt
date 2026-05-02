/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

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
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.desktop.state.AppState
import com.metrolist.shared.model.LyricsEntry
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch


private fun smoothStep(t: Float): Float {
    return t.coerceIn(0f, 1f)
}


private fun isLineActive(
    line: LyricsEntry,
    nextLine: LyricsEntry?,
    currentPositionMs: Long
): Boolean {
    val lineEnd = nextLine?.time ?: Long.MAX_VALUE
    return currentPositionMs >= line.time && currentPositionMs < lineEnd
}


private fun isLinePast(
    line: LyricsEntry,
    nextLine: LyricsEntry?,
    currentPositionMs: Long
): Boolean {
    val lineEnd = nextLine?.time ?: Long.MAX_VALUE
    return currentPositionMs >= lineEnd
}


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
                    
                    val fadeBrush = Brush.horizontalGradient(
                        0.0f to accentColor,  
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
                                blurRadius = 3f,  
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
                                blurRadius = 2f,  
                            ),
                        )
                    ) {
                        append(word.text)
                    }
                } else {
                    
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
                    
                    val glowBrush = Brush.horizontalGradient(
                        0.0f to accentColor,  
                        (fillProgress * 0.85f).coerceIn(0f, 1f) to accentColor,  
                        (fillProgress * 0.95f).coerceIn(0f, 1f) to accentColor.copy(alpha = 0.95f),  
                        fillProgress to accentColor.copy(alpha = 0.7f),  
                        (fillProgress + 0.08f).coerceIn(0f, 1f) to accentColor.copy(alpha = 0.35f),  
                        1.0f to accentColor.copy(alpha = 0.2f),  
                    )

                    withStyle(
                        SpanStyle(
                            brush = glowBrush,
                            fontWeight = FontWeight.ExtraBold,
                            shadow = Shadow(
                                color = accentColor.copy(alpha = 0.3f * glowIntensity),
                                offset = Offset(0f, 0f),
                                blurRadius = 4f,  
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
                                color = accentColor.copy(alpha = 0.15f),
                                offset = Offset.Zero,
                                blurRadius = 2f,  
                            ),
                        )
                    ) {
                        append(word.text)
                    }
                } else {
                    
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

                    
                    val wordBrush = Brush.horizontalGradient(
                        0.0f to accentColor,  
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
                                blurRadius = 3f,  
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
                                blurRadius = 2f,  
                            ),
                        )
                    ) {
                        append(word.text)
                    }
                } else {
                    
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
                    
                    val appleBrush = Brush.horizontalGradient(
                        0.0f to accentColor,  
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
                                blurRadius = 3f,  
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
                                blurRadius = 2f,  
                            ),
                        )
                    ) {
                        append(word.text)
                    }
                } else {
                    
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
                
                val wordStartMs = (word.startTime * 1000).toLong()
                val wordEndMs = (word.endTime * 1000).toLong()
                val wordDurationMs = wordEndMs - wordStartMs

                val isWordActive = isActive && currentPositionMs >= wordStartMs && currentPositionMs < wordEndMs
                val hasWordPassed = isActive && currentPositionMs >= wordEndMs

                if (isWordActive && wordDurationMs > 0) {
                    val timeElapsed = currentPositionMs - wordStartMs
                    val fillProgress = (timeElapsed.toFloat() / wordDurationMs).coerceIn(0f, 1f)
                    val breatheValue = (timeElapsed % 3000) / 3000f
                    val breatheEffect =
                        (kotlin.math.sin(breatheValue * Math.PI.toFloat() * 2f) * 0.03f).coerceIn(0f, 0.03f)
                    val glowIntensity = (0.3f + fillProgress * 0.7f + breatheEffect).coerceIn(0f, 1.1f)

                    
                    val slideBrush = Brush.horizontalGradient(
                        0.0f to accentColor,  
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
                                blurRadius = 3f,  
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
                                blurRadius = 2f,  
                            ),
                        )
                    ) {
                        append(word.text)
                    }
                } else {
                    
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


private fun createNoneAnnotatedString(
    line: LyricsEntry,
    accentColor: Color,
    isActive: Boolean
): AnnotatedString {
    return buildAnnotatedString {
        
        val alpha = when {
            isActive -> 1f
            else -> 0.7f
        }
        val weight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold
        val shadow = if (isActive) {
            Shadow(
                color = accentColor.copy(alpha = 0.15f),
                offset = Offset.Zero,
                blurRadius = 2f,  
            )
        } else null

        withStyle(SpanStyle(color = accentColor.copy(alpha = alpha), fontWeight = weight, shadow = shadow)) {
            append(line.text)
        }
    }
}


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

    
    val targetScale = if (isActive || isSelected) 1.02f else 1f
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = 300),
        label = "lyricScale"
    )

    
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

    
    val animationStyle = AppState.lyricsAnimationStyle
    val glowEffect = AppState.lyricsGlowEffect
    val textSize = AppState.lyricsTextSize
    val lineSpacing = AppState.lyricsLineSpacing
    val clickToSeek = AppState.lyricsClickToSeek

    
    
    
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
                val viewportHeight =
                    lazyListState.layoutInfo.viewportEndOffset - lazyListState.layoutInfo.viewportStartOffset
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

    
    val effectiveAnimationStyle = if (glowEffect && animationStyle != "GLOW") {
        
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

    
    val animationStyle = AppState.lyricsAnimationStyle
    val glowEffect = AppState.lyricsGlowEffect
    val textSize = AppState.lyricsTextSize + 12f 
    val lineSpacing = AppState.lyricsLineSpacing
    val clickToSeek = AppState.lyricsClickToSeek

    
    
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
                val viewportHeight =
                    lazyListState.layoutInfo.viewportEndOffset - lazyListState.layoutInfo.viewportStartOffset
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
