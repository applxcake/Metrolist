/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.AppState
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.LyricsEntry

/**
 * Beautiful Lyrics view using the high-fidelity DesktopLyricsView.
 */
@Composable
fun BeautifulLyricsView() {
    val lyricsRaw = AppState.currentLyrics ?: ""
    val playerPos by AppState.player.currentPosition.collectAsState(0L)
    
    val lyrics = remember<List<LyricsEntry>>(lyricsRaw) { LyricsUtils.parseLyrics(lyricsRaw) }
    
    // Selection mode state
    var isSelectionModeActive by remember { mutableStateOf(false) }
    val selectedIndices = remember { mutableStateListOf<Int>() }

    // Determine text size based on settings
    val textSize = AppState.lyricsTextSize

    Box(modifier = Modifier.fillMaxSize()) {
        DesktopLyricsView(
            lyrics = lyrics,
            provider = AppState.currentLyricsProvider,
            currentPosition = playerPos,
            onSeek = { pos -> 
                if (AppState.lyricsClickToSeek) AppState.player.seekTo(pos) 
            },
            isLoading = AppState.isLyricsLoading,
            textSize = textSize,
            isSelectionMode = isSelectionModeActive,
            selectedIndices = selectedIndices.toSet(),
            onToggleSelection = { idx ->
                if (selectedIndices.contains(idx)) {
                    selectedIndices.remove(idx)
                    if (selectedIndices.isEmpty()) isSelectionModeActive = false
                } else {
                    selectedIndices.add(idx)
                }
            }
        )
    }
}

/**
 * Fullscreen lyrics overlay using the high-fidelity DesktopLyricsView.
 */
@Composable
fun BeautifulLyricsFullscreen() {
    val lyricsRaw = AppState.currentLyrics ?: ""
    val lyrics = remember<List<LyricsEntry>>(lyricsRaw) { LyricsUtils.parseLyrics(lyricsRaw) }
    val playerPos by AppState.player.currentPosition.collectAsState(0L)
    val colorScheme = MaterialTheme.colorScheme
    
    var isSelectionModeActive by remember { mutableStateOf(false) }
    val selectedIndices = remember { mutableStateListOf<Int>() }

    val accentColor = if (AppState.useAnimatedAlbumGradient) Color.White else colorScheme.primary
    val textSize = (AppState.lyricsTextSize * 1.5f)
    
    Box(modifier = Modifier.fillMaxSize()) {
        DesktopLyricsView(
            lyrics = lyrics,
            provider = AppState.currentLyricsProvider,
            currentPosition = playerPos,
            onSeek = { pos -> 
                if (AppState.lyricsClickToSeek) AppState.player.seekTo(pos) 
            },
            isLoading = AppState.isLyricsLoading,
            textSize = textSize,
            isSelectionMode = isSelectionModeActive,
            selectedIndices = selectedIndices.toSet(),
            onToggleSelection = { idx ->
                if (selectedIndices.contains(idx)) {
                    selectedIndices.remove(idx)
                    if (selectedIndices.isEmpty()) isSelectionModeActive = false
                } else {
                    selectedIndices.add(idx)
                }
            }
        )

        // Close button
        Box(modifier = Modifier.align(Alignment.TopEnd).padding(32.dp)) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close",
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { AppState.isExpanded = false }
                    .padding(4.dp),
                tint = accentColor.copy(alpha = 0.7f)
            )
        }

        // Selection mode re-enable / copy
        if (isSelectionModeActive) {
            Row(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    Icon(Icons.Default.Close, null, Modifier.padding(end = 8.dp))
                    Text("Cancel")
                }
                
                Button(
                    onClick = {
                        val selectedText = selectedIndices.sorted()
                            .mapNotNull<Int, String> { idx -> lyrics.getOrNull(idx)?.text }
                            .joinToString("\n")
                        AppState.copyToClipboard(selectedText)
                        isSelectionModeActive = false
                        selectedIndices.clear()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primaryContainer,
                        contentColor = colorScheme.onPrimaryContainer
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, null, Modifier.padding(end = 8.dp))
                    Text("Copy")
                }
            }
        }
    }
}
