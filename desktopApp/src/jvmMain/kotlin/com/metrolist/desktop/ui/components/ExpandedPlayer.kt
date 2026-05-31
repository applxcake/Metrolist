/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.state.LyricsState
import com.metrolist.shared.utils.formatDuration
import com.metrolist.shared.model.RepeatMode
import com.metrolist.desktop.constants.BottomPlayerHeight
import com.metrolist.shared.settings.PlayerBackgroundStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.theme.getGradientColors
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.LyricsView
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.RepeatMode as AnimationRepeatMode

@Composable
fun ExpandedPlayerView(
    onMinimize: (() -> Unit)? = null,
    onMaximize: (() -> Unit)? = null,
    onFocus: (() -> Unit)? = null,
) {
    val currentTrack = PlayerState.currentTrack
    val isPlaying = PlayerState.isPlaying
    var selectedTab by remember { mutableStateOf(0) }
    val tabs = listOf("Lyrics", "Queue", "Up Next")
    
    // YouTube Music style: Bottom sheet that slides up, keeping bottom player visible
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val maxHeight = maxHeight - BottomPlayerHeight
        
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(maxHeight),
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Handle bar for dragging
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(32.dp)
                            .height(4.dp)
                            .background(
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                RoundedCornerShape(2.dp)
                            )
                    )
                }
                
                // Header with album art and song info
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Album art
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(8.dp))
                    ) {
                        AsyncImage(
                            url = currentTrack?.thumbnail ?: "",
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    
                    Spacer(Modifier.width(16.dp))
                    
                    // Song info
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            currentTrack?.title ?: "Not Playing",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            currentTrack?.artists?.joinToString { it.name } ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    
                    // Close button
                    IconButton(onClick = { PlayerState.isExpanded = false }) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
                
                // Tab row
                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = { Text(title) }
                        )
                    }
                }
                
                // Tab content
                Box(modifier = Modifier.fillMaxSize()) {
                    when (selectedTab) {
                        0 -> LyricsTabContent()
                        1 -> QueueTabContent()
                        2 -> UpNextTabContent()
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsTabContent() {
    val lyricsRaw = LyricsState.currentLyrics ?: ""
    val playerPos by PlayerState.player.currentPosition.collectAsState(0L)
    val lyrics = remember(lyricsRaw) { LyricsUtils.parseLyrics(lyricsRaw) }
    val textSize = Settings.shared.lyricsTextSize * 1.2f
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        LyricsView(
            lyrics = lyrics,
            provider = LyricsState.currentLyricsProvider,
            currentPosition = playerPos,
            onSeek = { pos -> if (Settings.shared.lyricsClickToSeek) PlayerState.player.seekTo(pos) },
            isLoading = LyricsState.isLyricsLoading,
            isSelectionMode = false,
            selectedIndices = emptySet(),
            onToggleSelection = {},
        )
    }
}

@Composable
private fun QueueTabContent() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text("Queue content coming soon", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun UpNextTabContent() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text("Up next content coming soon", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
