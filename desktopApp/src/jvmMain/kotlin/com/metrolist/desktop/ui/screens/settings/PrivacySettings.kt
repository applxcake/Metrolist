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
    var historyDelayExpanded by remember { mutableStateOf(false) }
    var dislikedSongsExpanded by remember { mutableStateOf(false) }
    var blockedArtistsExpanded by remember { mutableStateOf(false) }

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
            Material3SettingsGroup(
                title = "History & Data",
                colorScheme = colorScheme,
                searchKeywords = listOf("history", "data", "privacy", "cache", "analytics"),
                items =
                    buildList {
                        add(
                            Material3SettingsItem(
                                title = { Text("Sentry error reporting") },
                                description = {
                                    Text(
                                        "Send crashes and playback diagnostics including track metadata, stream clients, and user agents",
                                    )
                                },
                                checked = Settings.shared.sentryEnabled,
                                onClick = { SentryManager.setEnabled(!Settings.shared.sentryEnabled) },
                                trailingContent = { SettingsSwitch(checked = Settings.shared.sentryEnabled, enabled = true) },
                            ),
                        )

                        add(
                            Material3SettingsItem(
                                title = { Text("Pause listen history") },
                                description = { Text("Stops recording played songs to your local history") },
                                checked = Settings.shared.pauseListenHistory,
                                onClick = { Settings.shared.pauseListenHistory = !Settings.shared.pauseListenHistory },
                                trailingContent = { SettingsSwitch(checked = Settings.shared.pauseListenHistory, enabled = true) },
                            ),
                        )

                        add(
                            Material3SettingsItem(
                                title = { Text("History save delay") },
                                description = { Text("${Settings.shared.historyDuration.toInt()} seconds") },
                                trailingContent = { SettingsChevron(expanded = historyDelayExpanded, colorScheme = colorScheme) },
                                onClick = { historyDelayExpanded = !historyDelayExpanded },
                            ),
                        )

                        if (historyDelayExpanded) {
                            add(
                                Material3SettingsItem(
                                    title = {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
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
                                    },
                                    enabled = true,
                                    onClick = null,
                                ),
                            )
                        }

                        add(
                            Material3SettingsItem(
                                title = { Text("Pause search history") },
                                description = { Text("Stops saving your search queries") },
                                checked = Settings.shared.pauseSearchHistory,
                                onClick = { Settings.shared.pauseSearchHistory = !Settings.shared.pauseSearchHistory },
                                trailingContent = { SettingsSwitch(checked = Settings.shared.pauseSearchHistory, enabled = true) },
                            ),
                        )

                        add(
                            Material3SettingsItem(
                                title = { Text("Clear search history") },
                                description = { Text("Removes all saved search queries") },
                                onClick = { showClearSearchConfirm = true },
                            ),
                        )
                    },
            )
        }

        item {
            Material3SettingsGroup(
                title = "Logs & Debugging",
                colorScheme = colorScheme,
                searchKeywords = listOf("logs", "debug", "export", "crash"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = { Text("Enable application logging") },
                            description = { Text("Save app logs to disk for debugging (disabled by default)") },
                            checked = Settings.shared.enableLogging,
                            onClick = {
                                Settings.shared.enableLogging = !Settings.shared.enableLogging
                                AppLogger.setEnabled(Settings.shared.enableLogging)
                            },
                            trailingContent = { SettingsSwitch(checked = Settings.shared.enableLogging, enabled = true) },
                        ),
                        Material3SettingsItem(
                            title = { Text("View application logs") },
                            description = { Text("View and export app logs for debugging") },
                            onClick = { UiState.showLogViewer = true },
                        ),
                        Material3SettingsItem(
                            title = { Text("Open log folder") },
                            description = { Text("Open the directory containing log files") },
                            onClick = {
                                try {
                                    java.awt.Desktop
                                        .getDesktop()
                                        .open(AppLogger.getLogDirectory())
                                } catch (e: Exception) {
                                    AppLogger.warning("PrivacySettings", "Could not open log directory", e)
                                }
                            },
                        ),
                    ),
            )
        }

        item {
            Material3SettingsGroup(
                title = "Blocklists",
                colorScheme = colorScheme,
                searchKeywords = listOf("blocked", "blocklist", "songs", "artists", "recommendations", "queue", "stats"),
                items =
                    buildList {
                        add(
                            Material3SettingsItem(
                                title = { Text("Disliked songs") },
                                description = { Text("${dislikedSongs.size} songs disliked") },
                                trailingContent = { SettingsChevron(expanded = dislikedSongsExpanded, colorScheme = colorScheme) },
                                onClick = { dislikedSongsExpanded = !dislikedSongsExpanded },
                            ),
                        )

                        if (dislikedSongsExpanded) {
                            add(
                                Material3SettingsItem(
                                    title = {
                                        BlocklistItems(
                                            emptyTitle = "No disliked songs",
                                            items =
                                                dislikedSongs.map { song ->
                                                    song.title to
                                                        song.artistNames.joinToString(", ").ifBlank { song.id }
                                                },
                                            onRemove = { index ->
                                                if (!SongLikeState.removeDislike(dislikedSongs[index].id)) {
                                                    BlockedContent.unblockSong(dislikedSongs[index].id)
                                                }
                                                blocklistVersion++
                                            },
                                            colorScheme = colorScheme,
                                        )
                                    },
                                    enabled = true,
                                    onClick = null,
                                ),
                            )
                        }

                        add(
                            Material3SettingsItem(
                                title = { Text("Blocked artists") },
                                description = { Text("${blockedArtists.size} artists blocked") },
                                trailingContent = { SettingsChevron(expanded = blockedArtistsExpanded, colorScheme = colorScheme) },
                                onClick = { blockedArtistsExpanded = !blockedArtistsExpanded },
                            ),
                        )

                        if (blockedArtistsExpanded) {
                            add(
                                Material3SettingsItem(
                                    title = {
                                        BlocklistItems(
                                            emptyTitle = "No blocked artists",
                                            items = blockedArtists.map { artist -> artist.name to artist.id },
                                            onRemove = { index ->
                                                BlockedContent.unblockArtist(blockedArtists[index].id)
                                                blocklistVersion++
                                            },
                                            colorScheme = colorScheme,
                                        )
                                    },
                                    enabled = true,
                                    onClick = null,
                                ),
                            )
                        }
                    },
            )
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
        modifier = Modifier.fillMaxWidth(),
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
