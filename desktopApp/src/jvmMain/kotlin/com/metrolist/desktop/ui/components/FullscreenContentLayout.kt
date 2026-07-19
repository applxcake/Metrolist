package com.metrolist.desktop.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.LyricsState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.lyrics.LyricsView
import com.metrolist.desktop.utils.SkiaCacheCleaner
import com.metrolist.shared.ui.icons.MetrolistIcons

@Composable
fun FullscreenContentLayout(
    currentTrack: SongItem?,
    isPlaying: Boolean,
    artworkSize: Dp,
    isWide: Boolean,
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 1800.dp)
                .fillMaxHeight(),
        ) {
            if (isWide) {
                Row(Modifier.fillMaxSize()) {
                    PlayerContentColumn(
                        currentTrack = currentTrack,
                        isPlaying = isPlaying,
                        artworkSize = artworkSize,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )

                    if (UiState.showLyricsDrawer) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(modifier = Modifier.fillMaxWidth().widthIn(max = 700.dp).padding(end = 32.dp)) {
                                LyricsSection()
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(24.dp))

                    Icon(
                        imageVector = MetrolistIcons.Default.Close,
                        contentDescription = "Close",
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(end = 24.dp)
                            .size(32.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { PlayerState.isExpanded = false },
                            )
                            .padding(4.dp),
                        tint = Color.White.copy(alpha = 0.7f),
                    )

                    Spacer(Modifier.height(16.dp))

                    PlayerCoreContent(
                        currentTrack = currentTrack,
                        isPlaying = isPlaying,
                        artworkSize = artworkSize,
                    )

                    Spacer(Modifier.height(24.dp))

                    if (UiState.showLyricsDrawer) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .heightIn(min = 200.dp, max = 400.dp),
                        ) {
                            LyricsSection()
                        }
                    }

                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }
}

                      @Composable
                      private fun LyricsSection() {
                          val lyricsRaw = LyricsState.currentLyrics ?: ""
                          val playerPos by PlayerState.player.currentPosition.collectAsState(0L)
                          val lyricsDoc = remember(lyricsRaw) { LyricsUtils.parseMlxDocument(lyricsRaw) }
                          val enrichedLyrics = LyricsState.currentLyricsEntries
                          val lyrics = remember(lyricsDoc, enrichedLyrics) { enrichedLyrics.ifEmpty { lyricsDoc?.lines ?: LyricsUtils.parseLyrics(lyricsRaw) } }
                          val colorScheme = MaterialTheme.colorScheme
                          var isSelectionMode by remember { mutableStateOf(false) }
                          val selectedIndices = remember { mutableStateListOf<Int>() }

                          Box(modifier = Modifier.fillMaxSize()) {
                               LyricsView(
                                    noLyricsText = "No lyrics for this track",
                                    autoScrollText = "Auto scroll",
                                    lyricsProvidedBy = { provider -> "Lyrics provided by $provider" },
                                    lyrics = lyrics,
                                    agents = lyricsDoc?.agents ?: LyricsState.currentLyricsAgents,
                                    provider = LyricsState.currentLyricsProvider,
                                    currentPosition = playerPos,
                                    timingOffsetMs = LyricsState.currentLyricsOffsetMs,
                                    isPlaying = PlayerState.isPlaying,
                                    onSeek = { pos -> if (Settings.shared.lyricsClickToSeek) PlayerState.player.seekTo(pos) },
                                    isLoading = LyricsState.isLyricsLoading,
                                    onLyricsClosed = { SkiaCacheCleaner.schedulePurge() },
                                    textSizeMultiplier = 1.2f,
                                  isSelectionMode = isSelectionMode,
                                  selectedIndices = selectedIndices.toSet(),
                                  onToggleSelection = { idx ->
                                      if (selectedIndices.contains(idx)) { selectedIndices.remove(idx); if (selectedIndices.isEmpty()) isSelectionMode = false }
                                      else { selectedIndices.add(idx) }
                                  },
                              )

        if (isSelectionMode) {
            Row(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { isSelectionMode = false; selectedIndices.clear() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.surfaceVariant, contentColor = colorScheme.onSurfaceVariant,
                    ), shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(MetrolistIcons.Default.Close, null, Modifier.padding(end = 8.dp))
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val text = selectedIndices.sorted().mapNotNull { lyrics.getOrNull(it)?.text }.joinToString("\n")
                        com.metrolist.desktop.state.AppState.copyToClipboard(text)
                        isSelectionMode = false; selectedIndices.clear()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primaryContainer, contentColor = colorScheme.onPrimaryContainer,
                    ), shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(MetrolistIcons.Default.ContentCopy, null, Modifier.padding(end = 8.dp))
                    Text("Copy")
                }
            }
        }
    }
}
