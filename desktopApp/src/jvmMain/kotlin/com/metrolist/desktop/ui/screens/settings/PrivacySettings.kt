/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.SearchState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.utils.AppLogger
import com.metrolist.desktop.utils.SentryManager
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState

@Composable
fun PrivacySettingsScreen(colorScheme: ColorScheme) {
    var showClearSearchConfirm by remember { mutableStateOf(false) }
    var blocklistVersion by remember { mutableStateOf(0) }
    val dislikedSongs =
        remember(blocklistVersion, Settings.shared.blockedSongsJson, Settings.shared.blockedSongIds, Settings.shared.dislikedSongIds) {
            BlockedContent.songs()
        }
    val blockedArtists =
        remember(blocklistVersion, Settings.shared.blockedArtistsJson, Settings.shared.blockedArtistIds) {
            BlockedContent.artists()
        }

    if (showClearSearchConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showClearSearchConfirm = false },
            title = { Text("Clear search history?") },
            text = { Text("This will remove all saved search queries. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    SearchState.clearSearchHistory()
                    showClearSearchConfirm = false
                }) {
                    Text("Clear", color = colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearSearchConfirm = false }) { Text("Cancel") }
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Privacy",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        item {
            SettingsGroup(
                title = "History & Data",
                colorScheme = colorScheme,
                searchKeywords = listOf("history", "data", "privacy", "cache", "analytics"),
            ) {
                SettingsToggle(
                    title = "Sentry error reporting",
                    subtitle = "Send crashes and playback diagnostics including track metadata, stream clients, and user agents",
                    checked = Settings.shared.sentryEnabled,
                    onCheckedChange = SentryManager::setEnabled,
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Pause listen history",
                    subtitle = "Stops recording played songs to your local history",
                    checked = Settings.shared.pauseListenHistory,
                    onCheckedChange = { Settings.shared.pauseListenHistory = it },
                    colorScheme = colorScheme,
                )

                var historyDelayExpanded by remember { mutableStateOf(false) }
                SettingsExpandableActionRow(
                    title = "History save delay",
                    subtitle = "${Settings.shared.historyDuration.toInt()} seconds",
                    colorScheme = colorScheme,
                    expanded = historyDelayExpanded,
                    onToggle = { historyDelayExpanded = !historyDelayExpanded },
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val options = listOf(5f, 10f, 15f, 30f, 60f)
                        options.forEach { option ->
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            Settings.shared.historyDuration = option
                                            historyDelayExpanded = false
                                        }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = Settings.shared.historyDuration == option,
                                    onClick = {
                                        Settings.shared.historyDuration = option
                                        historyDelayExpanded = false
                                    },
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "${option.toInt()} seconds",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                SettingsToggle(
                    title = "Pause search history",
                    subtitle = "Stops saving your search queries",
                    checked = Settings.shared.pauseSearchHistory,
                    onCheckedChange = { Settings.shared.pauseSearchHistory = it },
                    colorScheme = colorScheme,
                )

                SettingsActionRow(
                    title = "Clear search history",
                    subtitle = "Removes all saved search queries",
                    colorScheme = colorScheme,
                    onClick = { showClearSearchConfirm = true },
                )
            }
        }

        item {
            SettingsGroup(
                title = "Logs & Debugging",
                colorScheme = colorScheme,
                searchKeywords = listOf("logs", "debug", "export", "crash"),
            ) {
                SettingsToggle(
                    title = "Enable application logging",
                    subtitle = "Save app logs to disk for debugging (disabled by default)",
                    checked = Settings.shared.enableLogging,
                    onCheckedChange = {
                        Settings.shared.enableLogging = it
                        AppLogger.setEnabled(it)
                    },
                    colorScheme = colorScheme,
                )

                SettingsActionRow(
                    title = "View application logs",
                    subtitle = "View and export app logs for debugging",
                    colorScheme = colorScheme,
                    onClick = {
                        UiState.showLogViewer = true
                    },
                )

                SettingsActionRow(
                    title = "Open log folder",
                    subtitle = "Open the directory containing log files",
                    colorScheme = colorScheme,
                    onClick = {
                        try {
                            java.awt.Desktop
                                .getDesktop()
                                .open(AppLogger.getLogDirectory())
                        } catch (e: Exception) {
                            AppLogger.warning("PrivacySettings", "Could not open log directory", e)
                        }
                    },
                )
            }
        }

        item {
            SettingsGroup(
                title = "Blocklists",
                colorScheme = colorScheme,
                searchKeywords = listOf("blocked", "blocklist", "songs", "artists", "recommendations", "queue", "stats"),
            ) {
                var dislikedSongsExpanded by remember { mutableStateOf(false) }
                SettingsExpandableActionRow(
                    title = "Disliked songs",
                    subtitle = "${dislikedSongs.size} songs disliked",
                    colorScheme = colorScheme,
                    expanded = dislikedSongsExpanded,
                    onToggle = { dislikedSongsExpanded = !dislikedSongsExpanded },
                ) {
                    BlocklistItems(
                        emptyTitle = "No disliked songs",
                        items = dislikedSongs.map { song -> song.title to song.artistNames.joinToString(", ").ifBlank { song.id } },
                        onRemove = { index ->
                            if (!SongLikeState.removeDislike(dislikedSongs[index].id)) {
                                BlockedContent.unblockSong(dislikedSongs[index].id)
                            }
                            blocklistVersion++
                        },
                        colorScheme = colorScheme,
                    )
                }

                var blockedArtistsExpanded by remember { mutableStateOf(false) }
                SettingsExpandableActionRow(
                    title = "Blocked artists",
                    subtitle = "${blockedArtists.size} artists blocked",
                    colorScheme = colorScheme,
                    expanded = blockedArtistsExpanded,
                    onToggle = { blockedArtistsExpanded = !blockedArtistsExpanded },
                ) {
                    BlocklistItems(
                        emptyTitle = "No blocked artists",
                        items = blockedArtists.map { artist -> artist.name to artist.id },
                        onRemove = { index ->
                            BlockedContent.unblockArtist(blockedArtists[index].id)
                            blocklistVersion++
                        },
                        colorScheme = colorScheme,
                    )
                }
            }
        }
    }
}

@Composable
private fun BlocklistItems(
    emptyTitle: String,
    items: List<Pair<String, String>>,
    onRemove: (Int) -> Unit,
    colorScheme: ColorScheme,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (items.isEmpty()) {
            Text(
                emptyTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )
        } else {
            items.forEachIndexed { index, (title, subtitle) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { onRemove(index) }) {
                        Text("Unblock")
                    }
                }
            }
        }
    }
}
