package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.desktop.state.AppState
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.WordTimestamp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

// ── LRC parsing regexes ────────────────────────────────────────────────────

private val lineRegex        = Regex("""^\[(\d{2}):(\d{2})\.(\d{2,3})]\s?(.*)$""")
private val wordTagRegex     = Regex("""<(\d{1,2}):(\d{2})\.(\d{2,3})>\s*([^<]*)""")
private val betterWordRegex  = Regex("""^<([^>]+)>$""")
private val agentRegex       = Regex("""\{agent:([^}]+)\}""")

private fun parseTimeMs(min: Long, sec: Long, msStr: String): Long {
    val millis = if (msStr.length == 3) msStr.toLong() else msStr.toLong() * 10
    return min * 60_000 + sec * 1000 + millis
}

private fun decodeHtmlEntities(text: String): String = text
    .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
    .replace("&quot;", "\"").replace("&apos;", "'").replace("&#x27;", "'")
    .replace("&#39;", "'").replace("&nbsp;", "\u00A0")
    .replace("&#x2019;", "\u2019").replace("&#x2018;", "\u2018")
    .replace("&#x201C;", "\u201C").replace("&#x201D;", "\u201D")

/** Parse BetterLyrics `<word:startSecs:endSecs|word2:start:end|...>` word-data line. */
private fun parseBetterLyricsWords(data: String): List<WordTimestamp>? {
    val words = data.split("|").mapNotNull { segment ->
        val tokens = segment.split(":")
        if (tokens.size == 3) {
            val text    = decodeHtmlEntities(tokens[0].trim())
            val startSecs = tokens[1].toDoubleOrNull() ?: return@mapNotNull null
            val endSecs   = tokens[2].toDoubleOrNull() ?: return@mapNotNull null
            if (text.isNotBlank()) WordTimestamp(text, startSecs, endSecs) else null
        } else null
    }
    return words.ifEmpty { null }
}

/**
 * Parse an LRC string (with optional BetterLyrics word-data lines and
 * {agent:v1/v2} / {bg} prefixes) into a list of [LyricsEntry].
 */
fun parseLrc(lyrics: String): List<LyricsEntry> {
    if (!lyrics.trimStart().startsWith("[")) return emptyList()
    val lines  = lyrics.lines()
    val result = mutableListOf<LyricsEntry>()
    var i = 0
    while (i < lines.size) {
        val line  = lines[i].trim()
        val match = lineRegex.matchEntire(line)
        if (match != null) {
            val lineTime = parseTimeMs(
                match.groupValues[1].toLong(),
                match.groupValues[2].toLong(),
                match.groupValues[3]
            )
            var rawText = decodeHtmlEntities(match.groupValues[4])

            // Extract agent prefix: {agent:v1}, {agent:v2}, {agent:v1000}
            val agentMatch = agentRegex.find(rawText)
            val agent      = agentMatch?.groupValues?.get(1)
            if (agentMatch != null) rawText = rawText.replace(agentMatch.value, "")

            // Extract background-vocal prefix: {bg}
            val isBackground = rawText.startsWith("{bg}")
            if (isBackground) rawText = rawText.removePrefix("{bg}")

            rawText = rawText.trim()

            if (wordTagRegex.containsMatchIn(rawText)) {
                // Inline rich-sync: [mm:ss.ms]<mm:ss.ms> word <mm:ss.ms> word …
                val wordMatches = wordTagRegex.findAll(rawText).toList()
                val words = wordMatches.mapIndexedNotNull { idx, wm ->
                    val wordText = decodeHtmlEntities(wm.groupValues[4].trim())
                    if (wordText.isBlank()) null
                    else {
                        val wordStartMs = parseTimeMs(
                            wm.groupValues[1].toLong(), wm.groupValues[2].toLong(), wm.groupValues[3]
                        )
                        val wordEndMs = wordMatches.getOrNull(idx + 1)?.let {
                            parseTimeMs(it.groupValues[1].toLong(), it.groupValues[2].toLong(), it.groupValues[3])
                        } ?: (wordStartMs + 500L)
                        // Convert to seconds for WordTimestamp
                        WordTimestamp(wordText, wordStartMs / 1000.0, wordEndMs / 1000.0)
                    }
                }
                val plainText = rawText.replace(Regex("""<\d{1,2}:\d{2}\.\d{2,3}>\s*"""), "").trim()
                result.add(LyricsEntry(
                    lineTime,
                    plainText.ifBlank { words.joinToString(" ") { it.text } },
                    words.ifEmpty { null },
                    agent = agent,
                    isBackground = isBackground
                ))
            } else {
                // Check if the NEXT line is a BetterLyrics word-data line: <word:start:end|…>
                val nextLine        = lines.getOrNull(i + 1)?.trim() ?: ""
                val betterWordMatch = betterWordRegex.matchEntire(nextLine)
                val words = if (betterWordMatch != null) {
                    parseBetterLyricsWords(betterWordMatch.groupValues[1]).also { i++ }
                } else null

                result.add(LyricsEntry(lineTime, rawText, words, agent = agent, isBackground = isBackground))
            }
        }
        i++
    }
    return result.sortedBy { it.time }
}

/**
 * Lyrics as shown in the player: LRC (tagged), or plain text lines (one [LyricsEntry] per line).
 * Matches provider output from [AppState] (LRCLib, BetterLyrics, SimpMusic, LyricsPlus, YouTube).
 */
fun parseLyricsForDisplay(raw: String?): List<LyricsEntry> {
    if (raw.isNullOrBlank()) return emptyList()
    val t = raw.trim()
    if (t.equals("Lyrics not found", ignoreCase = true)) return emptyList()
    if (t.startsWith("[")) return parseLrc(raw)
    return t.lines().mapIndexedNotNull { idx, line ->
        val text = line.trim()
        if (text.isEmpty()) null else LyricsEntry(time = idx * 100L, text = text)
    }
}

// ── Main composable ────────────────────────────────────────────────────────

@Composable
fun DesktopLyricsView(
    transparentBackground: Boolean = false
) {
    val lyricsRaw = AppState.currentLyrics
    val loading = AppState.isLyricsLoading
    val provider = AppState.currentLyricsProvider
    val lyrics = remember(lyricsRaw) { parseLyricsForDisplay(lyricsRaw) }
    val isLrcSynced = remember(lyricsRaw, lyrics) {
        lyricsRaw?.trimStart()?.startsWith("[") == true && lyrics.isNotEmpty()
    }
    val isNotFound = remember(lyricsRaw) {
        lyricsRaw?.trim().equals("Lyrics not found", ignoreCase = true) == true
    }

    val playerPos by AppState.player.currentPosition.collectAsState(0L)
    val lazyListState = rememberLazyListState()
    val colorScheme = MaterialTheme.colorScheme

    var effectivePosition by remember { mutableLongStateOf(0L) }
    LaunchedEffect(playerPos, AppState.isPlaying) {
        val basePos = playerPos
        val baseTime = System.currentTimeMillis()
        while (isActive) {
            effectivePosition = if (AppState.isPlaying) basePos + (System.currentTimeMillis() - baseTime) else basePos
            delay(8L)
        }
    }

    // Use active line indices set for overlapping line support (duets, background vocals)
    val activeLineIndices = remember(effectivePosition, lyrics, isLrcSynced) {
        if (!isLrcSynced || lyrics.isEmpty()) emptySet()
        else com.metrolist.shared.api.lyrics.LyricsUtils.findActiveLineIndices(lyrics, effectivePosition)
    }
    
    val currentLineIndex = remember(activeLineIndices) {
        if (activeLineIndices.isEmpty()) -1
        else activeLineIndices
            .filter { lyrics.getOrNull(it)?.isBackground == false }
            .maxOrNull()
            ?: activeLineIndices.maxOrNull()
            ?: -1
    }

    var isAutoScrollEnabled by remember { mutableStateOf(true) }
    var isAutoScrolling by remember { mutableStateOf(false) }
    val resyncTrigger = remember { mutableStateOf(0) }

    LaunchedEffect(lazyListState.isScrollInProgress) {
        if (lazyListState.isScrollInProgress && !isAutoScrolling && isLrcSynced) isAutoScrollEnabled = false
    }
    LaunchedEffect(currentLineIndex, isLrcSynced) {
        if (!isLrcSynced) return@LaunchedEffect
        if (currentLineIndex >= 0 && isAutoScrollEnabled) {
            isAutoScrolling = true
            lazyListState.animateScrollToItem(maxOf(0, currentLineIndex - 2))
            isAutoScrolling = false
        }
    }
    LaunchedEffect(resyncTrigger.value, isLrcSynced) {
        if (!isLrcSynced) return@LaunchedEffect
        if (resyncTrigger.value > 0 && currentLineIndex >= 0) {
            isAutoScrolling = true
            lazyListState.animateScrollToItem(maxOf(0, currentLineIndex - 2))
            isAutoScrolling = false
        }
    }
    LaunchedEffect(lyricsRaw) { isAutoScrollEnabled = true }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            loading -> CircularProgressIndicator(color = colorScheme.primary)
            isNotFound -> Text(
                "Lyrics not found",
                style = MaterialTheme.typography.bodyLarge,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                fontWeight = FontWeight.Medium
            )
            lyrics.isEmpty() -> Text(
                "No lyrics for this track",
                style = MaterialTheme.typography.bodyLarge,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
            else -> {
                val surfaceColor = if (transparentBackground) {
                    Color.Transparent
                } else {
                    colorScheme.surfaceContainerLow.copy(alpha = 0.85f)
                }
                val surfaceTonal = if (transparentBackground) 0.dp else 1.dp
                
                Box(modifier = Modifier.fillMaxSize()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(20.dp),
                        tonalElevation = surfaceTonal,
                        color = surfaceColor
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                state = lazyListState,
                                contentPadding = PaddingValues(top = 72.dp, bottom = 96.dp)
                            ) {
                                if (provider != null) {
                                    item {
                                        Text(
                                            text = "Source · $provider",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colorScheme.primary.copy(alpha = 0.85f),
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(bottom = 16.dp)
                                        )
                                    }
                                }
                                itemsIndexed(lyrics, key = { idx, e -> "${idx}_${e.time}_${e.text.take(32)}" }) { idx, entry ->
                                    val active = if (!isLrcSynced) true else activeLineIndices.contains(idx)
                                    val past = if (!isLrcSynced) false else idx < currentLineIndex
                                    val bgVisible = entry.isBackground && (activeLineIndices.contains(idx) || 
                                        activeLineIndices.contains(idx - 1))
                                    LyricsLine(
                                        entry = entry,
                                        isActive = active || bgVisible,
                                        isPast = past,
                                        effectivePosition = effectivePosition,
                                        activeColor = colorScheme.primary,
                                        onSeek = {
                                            if (isLrcSynced) AppState.player.seekTo(entry.time)
                                        }
                                    )
                                }
                            }
                            // Top / bottom expressive fades (Material 3 depth)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .align(Alignment.TopCenter)
                            ) {
                                Canvas(Modifier.fillMaxSize()) {
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            0f to colorScheme.surfaceContainerLow,
                                            1f to Color.Transparent
                                        )
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(72.dp)
                                    .align(Alignment.BottomCenter)
                            ) {
                                Canvas(Modifier.fillMaxSize()) {
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            0f to Color.Transparent,
                                            1f to colorScheme.surfaceContainerLow
                                        )
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = !isAutoScrollEnabled && isLrcSynced,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp),
                        enter = fadeIn(tween(220)),
                        exit = fadeOut(tween(180))
                    ) {
                        FilledTonalButton(
                            onClick = { isAutoScrollEnabled = true; resyncTrigger.value++ },
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Follow playback", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

// ── Line renderer ──────────────────────────────────────────────────────────

/**
 * Map agent string → horizontal text alignment.
 *   v1    = leading singer  → start-aligned
 *   v2    = secondary singer → end-aligned
 *   other / null / v1000 → centred (background vocals also centred)
 */
private fun agentTextAlign(agent: String?, isBackground: Boolean): TextAlign = when {
    isBackground     -> TextAlign.Center
    agent == "v1"    -> TextAlign.Start
    agent == "v2"    -> TextAlign.End
    else             -> TextAlign.Center
}

private fun agentWordRowAlign(agent: String?, isBackground: Boolean): Arrangement.Horizontal = when {
    isBackground     -> Arrangement.Center
    agent == "v1"    -> Arrangement.Start
    agent == "v2"    -> Arrangement.End
    else             -> Arrangement.Center
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LyricsLine(
    entry: LyricsEntry,
    isActive: Boolean,
    isPast: Boolean,
    effectivePosition: Long,
    activeColor: Color,
    onSeek: () -> Unit
) {
    val words        = entry.words
    val agent        = entry.agent
    val isBackground = entry.isBackground

    // Background vocals are rendered slightly smaller and more transparent
    val bgScale     = if (isBackground) 0.85f else 1f
    val isFullscreen = AppState.isExpanded
    val activeFontSp = if (isBackground) (if (isFullscreen) 28.sp else 18.sp) else (if (isFullscreen) 35.sp else 22.sp)
    val idleFontSp   = if (isBackground) (if (isFullscreen) 22.sp else 15.sp) else (if (isFullscreen) 28.sp else 18.sp)
    val activeLineHSp = if (isBackground) (if (isFullscreen) 38.sp else 25.sp) else (if (isFullscreen) 48.sp else 30.sp)
    val idleLineHSp   = if (isBackground) (if (isFullscreen) 32.sp else 22.sp) else (if (isFullscreen) 40.sp else 26.sp)
    val bgAlphaMul   = if (isBackground) 0.8f else 1f

    val textAlign   = agentTextAlign(agent, isBackground)
    val wordAlign   = agentWordRowAlign(agent, isBackground)
    val fillModifier = Modifier.fillMaxWidth()

    if (words != null) {
        // ── Word-synced line ──────────────────────────────────────────────
        FlowRow(
            modifier = fillModifier
                .padding(vertical = 4.dp)
                .clickable { onSeek() },
            horizontalArrangement = wordAlign
        ) {
            words.forEachIndexed { idx, word ->
                val isWordActive = isActive &&
                        effectivePosition >= word.startTime &&
                        effectivePosition < word.endTime
                val hasWordPassed = (isActive && effectivePosition >= word.endTime) || isPast

                val targetAlpha = when {
                    hasWordPassed || isWordActive -> 1f * bgAlphaMul
                    isActive                      -> 0.35f * bgAlphaMul   // upcoming word in active line
                    isPast                        -> 0.6f * bgAlphaMul    // past line words
                    else                          -> 0.35f * bgAlphaMul   // future line words
                }
                val alpha by animateFloatAsState(
                    targetValue    = targetAlpha,
                    animationSpec  = tween(durationMillis = 80, easing = FastOutSlowInEasing),
                    label          = "wordAlpha"
                )
                val glowIntensity by animateFloatAsState(
                    targetValue   = if (isWordActive) 1f else 0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label         = "wordGlow"
                )
                val fontWeight = when {
                    hasWordPassed -> FontWeight.Bold
                    isWordActive  -> FontWeight.ExtraBold
                    else          -> FontWeight.Medium
                }

                Text(
                    text       = if (idx < words.lastIndex) "${word.text} " else word.text,
                    color      = activeColor.copy(alpha = alpha),
                    fontWeight = fontWeight,
                    fontSize   = if (isActive) activeFontSp else idleFontSp,
                    lineHeight = if (isActive) activeLineHSp else idleLineHSp,
                    style      = if (glowIntensity > 0.02f) LocalTextStyle.current.copy(
                        shadow = Shadow(
                            color      = activeColor.copy(alpha = 0.8f * glowIntensity),
                            offset     = Offset.Zero,
                            blurRadius = 18f * glowIntensity
                        )
                    ) else LocalTextStyle.current,
                    textAlign  = textAlign
                )
            }
        }
    } else {
        // ── Plain / future line ───────────────────────────────────────────
        val targetAlpha = when {
            isActive -> 1f    * bgAlphaMul
            isPast   -> 0.6f  * bgAlphaMul
            else     -> 0.35f * bgAlphaMul
        }
        val alpha by animateFloatAsState(
            targetValue   = targetAlpha,
            animationSpec = tween(durationMillis = 200),
            label         = "lineAlpha"
        )
        Text(
            text       = entry.text,
            fontSize   = if (isActive) activeFontSp else idleFontSp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            textAlign  = textAlign,
            lineHeight = if (isActive) activeLineHSp else idleLineHSp,
            color      = activeColor.copy(alpha = alpha),
            modifier   = fillModifier
                .padding(vertical = 2.dp)
                .clickable { onSeek() }
        )
    }
}
