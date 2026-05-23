/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.components

import com.metrolist.composeApp.state.PlayerState

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.composeApp.constants.RepeatMode
import com.metrolist.composeApp.state.AppState
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.theme.ThemeColorExtractor
import com.metrolist.shared.ui.theme.getGradientColors
import com.metrolist.shared.api.lyrics.LyricsUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import java.net.URI
import androidx.compose.animation.core.RepeatMode as AnimationRepeatMode
import com.metrolist.composeApp.state.UiState
import com.metrolist.composeApp.state.LyricsState
import com.metrolist.composeApp.utils.formatDuration

@Composable
fun ExpandedPlayerView(
    onMinimize: (() -> Unit)? = null,
    onMaximize: (() -> Unit)? = null,
    onFocus: (() -> Unit)? = null,
) {
    val seedColor = UiState.seedColor
    val playerBackgroundStyle = Settings.shared.playerBackgroundStyle

    val currentTrack = PlayerState.currentTrack
    val isPlaying = PlayerState.isPlaying
    var showPlayerMenu by remember { mutableStateOf(false) }
    var showLyricsMenu by remember { mutableStateOf(false) }

    // Gradient colors state
    var gradientColors by remember { mutableStateOf<List<Color>>(emptyList()) }

    // Extract color for dynamic theming
    LaunchedEffect(currentTrack?.thumbnail) {
        currentTrack?.thumbnail?.let { url ->
            if (url.isNotBlank()) {
                // Color extraction happens via AsyncImage with extractColor
            }
        }
    }

    // Extract gradient colors when track changes and background style requires it
    LaunchedEffect(currentTrack?.thumbnail, playerBackgroundStyle) {
        if (playerBackgroundStyle == PlayerBackgroundStyle.GRADIENT ||
            playerBackgroundStyle == PlayerBackgroundStyle.ANIMATED_GRADIENT
        ) {
            currentTrack?.thumbnail?.let { url ->
                if (url.isNotBlank()) {
                    withContext(Dispatchers.IO) {
                        try {
                            val connection = URI(url).toURL().openConnection()
                            connection.setRequestProperty("User-Agent", "Mozilla/5.0")
                            val bytes = connection.getInputStream().readAllBytes()
                            val skiaImage = Image.makeFromEncoded(bytes)
                            val extractedColors = ThemeColorExtractor().extractGradientColors(skiaImage)
                            withContext(Dispatchers.Main) {
                                gradientColors = extractedColors
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                            // Fallback to seed color based gradient
                            gradientColors = getGradientColors(seedColor)
                        }
                    }
                }
            }
        } else {
            gradientColors = emptyList()
        }
    }

    // Full-screen overlay that completely covers everything including top bar
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val width = maxWidth
            val height = maxHeight
            val aspectRatio = width / height
            val isWide = width > 900.dp || aspectRatio > 1.2f
            val isUltrawide = aspectRatio > 2.0f
            val isPortrait = height > width

            // Background based on playerBackgroundStyle
            when (playerBackgroundStyle) {
                PlayerBackgroundStyle.BLURRED_ARTWORK -> {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .blur(60.dp)
                                .scale(1.2f),
                    ) {
                        AsyncImage(
                            url = currentTrack?.thumbnail ?: "",
                            modifier = Modifier.fillMaxSize(),
                            extractColor = true,
                        )
                    }

                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.5f)),
                    )
                }

                PlayerBackgroundStyle.GRADIENT -> {
                    // Use extracted gradient colors or fallback to seed color gradient
                    val colors =
                        remember(gradientColors, seedColor) {
                            if (gradientColors.isNotEmpty()) {
                                gradientColors
                            } else {
                                getGradientColors(seedColor)
                            }
                        }

                    if (colors.isNotEmpty()) {
                        val gradientColorStops =
                            if (colors.size >= 3) {
                                arrayOf(
                                    0.0f to colors[0],
                                    0.5f to colors[1],
                                    1.0f to colors[2],
                                )
                            } else {
                                arrayOf(
                                    0.0f to colors[0],
                                    0.6f to colors[0].copy(alpha = 0.7f),
                                    1.0f to Color.Black,
                                )
                            }
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Brush.verticalGradient(colorStops = gradientColorStops))
                                .background(Color.Black.copy(alpha = 0.2f)),
                        )
                    }
                }

                PlayerBackgroundStyle.ANIMATED_GRADIENT -> {
                    // Use extracted gradient colors or fallback to seed color gradient
                    val colors =
                        remember(gradientColors, seedColor) {
                            if (gradientColors.isNotEmpty()) {
                                gradientColors
                            } else {
                                getGradientColors(seedColor)
                            }
                        }

                    if (colors.isNotEmpty()) {
                        val transition = rememberInfiniteTransition(label = "animatedGradient")
                        val phase by transition.animateFloat(
                            initialValue = 0f,
                            targetValue = 1f,
                            animationSpec =
                                infiniteRepeatable(
                                    tween(20000, easing = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)),
                                    AnimationRepeatMode.Reverse,
                                ),
                            label = "phase",
                        )

                        val color1 = colors.getOrElse(0) { seedColor }
                        val color2 = colors.getOrElse(1) { seedColor.copy(alpha = 0.7f) }
                        val color3 = colors.getOrElse(2) { Color.Black }

                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colorStops =
                                            arrayOf(
                                                0.0f to color1.copy(alpha = 0.5f + phase * 0.5f),
                                                0.5f to color2.copy(alpha = 0.7f + phase * 0.3f),
                                                1.0f to color3,
                                            ),
                                    ),
                                ).background(Color.Black.copy(alpha = 0.2f)),
                        )
                    }
                }
            }

            // ========================================
            // MAIN CONTENT LAYOUT
            // ========================================
            if (isWide) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = if (isUltrawide) width * 0.1f else 32.dp, vertical = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier =
                            Modifier
                                .weight(if (isUltrawide) 0.8f else 1f)
                                .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth(if (isUltrawide) 0.7f else 0.8f)
                                    .aspectRatio(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                url = currentTrack?.thumbnail ?: "",
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(16.dp))
                                        .shadow(24.dp, RoundedCornerShape(16.dp)),
                                extractColor = true,
                            )
                        }

                        Spacer(Modifier.height(20.dp))

                        // Song Info
                        Row(
                            modifier = Modifier.fillMaxWidth(0.8f), // Match album art width
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    currentTrack?.title ?: "Not Playing",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    currentTrack?.artists?.joinToString { it.name } ?: "",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }

                            // Three dot menu next to song info
                            IconButton(
                                onClick = { showPlayerMenu = true },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.MoreVert,
                                    contentDescription = "More options",
                                    tint = Color.White.copy(alpha = 0.6f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        // Progress Bar
                        val position by PlayerState.player.currentPosition.collectAsState()
                        val duration by PlayerState.player.duration.collectAsState()
                        val progress = if (duration > 0) position.toFloat() / duration.toFloat() else 0f

                        var extrapolatedProgress by remember { mutableStateOf(progress) }
                        LaunchedEffect(position, duration, PlayerState.isPlaying) {
                            if (duration <= 0) {
                                extrapolatedProgress = 0f
                                return@LaunchedEffect
                            }
                            if (!PlayerState.isPlaying) {
                                extrapolatedProgress = progress
                                return@LaunchedEffect
                            }
                            val startPos = position
                            val startTime = System.currentTimeMillis()
                            while (isActive) {
                                val elapsed = System.currentTimeMillis() - startTime
                                extrapolatedProgress =
                                    ((startPos + elapsed).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                                delay(16L)
                            }
                        }

                        PlayerSlider(
                            value = extrapolatedProgress,
                            onValueChange = { newValue ->
                                PlayerState.seekTo(newValue)
                            },
                            onValueChangeFinished = {},
                            style = Settings.shared.sliderStyle,
                            isPlaying = PlayerState.isPlaying,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth(0.8f).height(32.dp),
                            isFocused = true,
                        )

                        // Time display - vertically stacked, matches slider width
                        Row(
                            modifier = Modifier.fillMaxWidth(0.8f).padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                formatDuration(position),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f),
                            )
                            Text(
                                formatDuration(duration),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f),
                            )
                        }

                        Spacer(Modifier.height(24.dp))

                        // Main Controls - pill buttons with weight animation
                        ExpandedControls(
                            isPlaying = isPlaying,
                            onPrevious = { PlayerState.skipPrevious() },
                            onPlayPause = { PlayerState.togglePlay() },
                            onNext = { PlayerState.skipNext() },
                        )
                    }

                    Box(
                        modifier =
                            Modifier
                                .weight(if (isUltrawide) 1.2f else 1f)
                                .fillMaxHeight()
                                .background(Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .widthIn(max = 640.dp)
                                    .fillMaxHeight(),
                        ) {
                            val lyricsRaw = LyricsState.currentLyrics ?: ""
                            val playerPos by PlayerState.player.currentPosition.collectAsState(0L)
                            val lyrics = remember(lyricsRaw) { LyricsUtils.parseLyrics(lyricsRaw) }
                            val colorScheme = MaterialTheme.colorScheme
                            var isSelectionMode by remember { mutableStateOf(false) }
                            val selectedIndices = remember { mutableStateListOf<Int>() }
                            val textSize = Settings.shared.lyricsTextSize * 1.5f

                            LyricsView(
                            lyrics = lyrics,
                            provider = LyricsState.currentLyricsProvider,
                            currentPosition = playerPos,
                            onSeek = { pos -> if (Settings.shared.lyricsClickToSeek) PlayerState.player.seekTo(pos) },
                            isLoading = LyricsState.isLyricsLoading,
                            textSize = textSize,
                            isSelectionMode = isSelectionMode,
                            selectedIndices = selectedIndices.toSet(),
                            onToggleSelection = { idx ->
                                if (selectedIndices.contains(idx)) {
                                    selectedIndices.remove(idx)
                                    if (selectedIndices.isEmpty()) isSelectionMode = false
                                } else {
                                    selectedIndices.add(idx)
                                }
                            },
                        )

                        if (showLyricsMenu) {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .clickable(
                                            indication = null,
                                            interactionSource = remember { MutableInteractionSource() },
                                        ) { showLyricsMenu = false },
                            )
                        }

                        Row(
                            modifier = Modifier.align(Alignment.TopEnd).padding(32.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box {
                                IconButton(
                                    onClick = { showLyricsMenu = !showLyricsMenu },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.MoreVert,
                                        contentDescription = "Lyrics menu",
                                        tint = Color.White.copy(alpha = 0.6f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                if (showLyricsMenu) {
                                    LyricsActionsMenuCard(
                                        colorScheme = colorScheme,
                                        onDismiss = { showLyricsMenu = false },
                                        modifier =
                                            Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 44.dp),
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                modifier =
                                    Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            showLyricsMenu = false
                                            PlayerState.isExpanded = false
                                        }
                                        .padding(4.dp),
                                tint = Color.White.copy(alpha = 0.7f),
                            )
                        }

                        LyricsSelectionActions(
                            isSelectionMode = isSelectionMode,
                            selectedIndices = selectedIndices,
                            lyrics = lyrics,
                            colorScheme = colorScheme,
                            onDismiss = {
                                isSelectionMode = false
                                selectedIndices.clear()
                            },
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp)
                        )
                    }
                    }
                }
            } else {
                // Narrow: Album art on top, controls below, lyrics at bottom
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = if (isPortrait) 48.dp else 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Close button (top)
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.TopEnd,
                    ) {
                        IconButton(
                            onClick = { PlayerState.isExpanded = false },
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Exit",
                                tint = Color.White.copy(alpha = 0.7f),
                            )
                        }
                    }

                    // Album Art
                    Box(
                        modifier =
                            Modifier
                                .weight(if (isPortrait) 1.2f else 1f)
                                .aspectRatio(1f)
                                .fillMaxWidth(if (isPortrait) 0.9f else 0.7f),
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            url = currentTrack?.thumbnail ?: "",
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .shadow(24.dp, RoundedCornerShape(12.dp)),
                            extractColor = false,
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    // Song Info
                    Text(
                        currentTrack?.title ?: "Not Playing",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        currentTrack?.artists?.joinToString { it.name } ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1,
                    )

                    Spacer(Modifier.height(16.dp))

                    // Controls
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { PlayerState.shuffleEnabled = !PlayerState.shuffleEnabled }) {
                            Icon(Icons.Outlined.Shuffle, "Shuffle", tint = Color.White.copy(alpha = 0.7f))
                        }
                        IconButton(onClick = { PlayerState.skipPrevious() }) {
                            Icon(
                                Icons.Rounded.SkipPrevious,
                                "Previous",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        FilledIconButton(
                            onClick = { PlayerState.togglePlay() },
                            colors =
                                IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                        ) {
                            Icon(
                                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                "Play",
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        IconButton(onClick = { PlayerState.skipNext() }) {
                            Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        IconButton(onClick = {
                            PlayerState.repeatMode =
                                when (PlayerState.repeatMode) {
                                    RepeatMode.OFF -> RepeatMode.ALL
                                    RepeatMode.ALL -> RepeatMode.ONE
                                    RepeatMode.ONE -> RepeatMode.OFF
                                }
                        }) {
                            Icon(Icons.Outlined.Repeat, "Repeat", tint = Color.White.copy(alpha = 0.7f))
                        }
                    }

                    // Progress - using PlayerSlider for consistent styling with bottom player
                    val position by PlayerState.player.currentPosition.collectAsState()
                    val duration by PlayerState.player.duration.collectAsState()
                    val progress = if (duration > 0) position.toFloat() / duration.toFloat() else 0f

                    // Extrapolated progress for smooth animation
                    var extrapolatedProgress by remember { mutableStateOf(progress) }
                    LaunchedEffect(position, duration, PlayerState.isPlaying) {
                        if (duration <= 0) {
                            extrapolatedProgress = 0f
                            return@LaunchedEffect
                        }
                        if (!PlayerState.isPlaying) {
                            extrapolatedProgress = progress
                            return@LaunchedEffect
                        }
                        val startPos = position
                        val startTime = System.currentTimeMillis()
                        while (isActive) {
                            val elapsed = System.currentTimeMillis() - startTime
                            extrapolatedProgress =
                                ((startPos + elapsed).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                            delay(16L)
                        }
                    }

                    PlayerSlider(
                        value = extrapolatedProgress,
                        onValueChange = { newValue ->
                            PlayerState.seekTo(newValue)
                        },
                        onValueChangeFinished = {},
                        style = Settings.shared.sliderStyle,
                        isPlaying = PlayerState.isPlaying,
                        color = seedColor,
                        modifier = Modifier.fillMaxWidth().height(32.dp),
                        isFocused = true,
                    )

                    Spacer(Modifier.height(8.dp))

                    // Lyrics
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .background(Color.Transparent),
                    ) {
                        val lyricsRaw = LyricsState.currentLyrics ?: ""
                        val playerPos by PlayerState.player.currentPosition.collectAsState(0L)
                        val lyrics = remember(lyricsRaw) { LyricsUtils.parseLyrics(lyricsRaw) }
                        val colorScheme = MaterialTheme.colorScheme
                        var isSelectionMode by remember { mutableStateOf(false) }
                        val selectedIndices = remember { mutableStateListOf<Int>() }
                        val textSize = Settings.shared.lyricsTextSize * 1.5f

                        LyricsView(
                            lyrics = lyrics,
                            provider = LyricsState.currentLyricsProvider,
                            currentPosition = playerPos,
                            onSeek = { pos -> if (Settings.shared.lyricsClickToSeek) PlayerState.player.seekTo(pos) },
                            isLoading = LyricsState.isLyricsLoading,
                            textSize = textSize,
                            isSelectionMode = isSelectionMode,
                            selectedIndices = selectedIndices.toSet(),
                            onToggleSelection = { idx ->
                                if (selectedIndices.contains(idx)) {
                                    selectedIndices.remove(idx)
                                    if (selectedIndices.isEmpty()) isSelectionMode = false
                                } else {
                                    selectedIndices.add(idx)
                                }
                            },
                        )

                        if (showLyricsMenu) {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .clickable(
                                            indication = null,
                                            interactionSource = remember { MutableInteractionSource() },
                                        ) { showLyricsMenu = false },
                            )
                        }

                        Box(modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                            Box {
                                IconButton(
                                    onClick = { showLyricsMenu = !showLyricsMenu },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.MoreVert,
                                        contentDescription = "Lyrics menu",
                                        tint = Color.White.copy(alpha = 0.6f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                if (showLyricsMenu) {
                                    LyricsActionsMenuCard(
                                        colorScheme = colorScheme,
                                        onDismiss = { showLyricsMenu = false },
                                        modifier =
                                            Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 44.dp),
                                    )
                                }
                            }
                        }

                        if (isSelectionMode) {
                            Row(
                                modifier =
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 32.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = {
                                        isSelectionMode = false
                                        selectedIndices.clear()
                                    },
                                    colors =
                                        ButtonDefaults.buttonColors(
                                            containerColor = colorScheme.surfaceVariant,
                                            contentColor = colorScheme.onSurfaceVariant,
                                        ),
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Icon(Icons.Default.Close, null, Modifier.padding(end = 8.dp))
                                    Text("Cancel")
                                }
                                Button(
                                    onClick = {
                                        val text =
                                            selectedIndices
                                                .sorted()
                                                .mapNotNull { lyrics.getOrNull(it)?.text }
                                                .joinToString("\n")
                                        AppState.copyToClipboard(text)
                                        isSelectionMode = false
                                        selectedIndices.clear()
                                    },
                                    colors =
                                        ButtonDefaults.buttonColors(
                                            containerColor = colorScheme.primaryContainer,
                                            contentColor = colorScheme.onPrimaryContainer,
                                        ),
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Icon(Icons.Default.ContentCopy, null, Modifier.padding(end = 8.dp))
                                    Text("Copy")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showPlayerMenu) {
            PlayerMenuPanel(
                colorScheme = MaterialTheme.colorScheme,
                onDismiss = { showPlayerMenu = false },
                onShowAddToPlaylistDialog = {
                    PlayerState.currentTrack?.let { song ->
                        PlayerState.showAddToPlaylistSong = song
                        PlayerState.fetchUserPlaylists()
                    }
                    showPlayerMenu = false
                },
                onShowDetailsDialog = {
                    showPlayerMenu = false
                },
                onShowSleepTimerDialog = {
                    showPlayerMenu = false
                },
            )
        }
    }
}
