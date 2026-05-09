/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.state.AppState
import com.metrolist.composeApp.state.SettingsState

@Composable
fun PrivacySettingsScreen(colorScheme: ColorScheme) {
    var showClearListenConfirm by remember { mutableStateOf(false) }
    var showClearSearchConfirm by remember { mutableStateOf(false) }
    var showDurationPicker by remember { mutableStateOf(false) }

    if (showClearListenConfirm) {
        AlertDialog(
            onDismissRequest = { showClearListenConfirm = false },
            title = { Text("Clear listen history?") },
            text = { Text("This will permanently delete all locally stored play history. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    AppState.clearListenHistory()
                    showClearListenConfirm = false
                }) {
                    Text("Clear", color = colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearListenConfirm = false }) { Text("Cancel") }
            },
        )
    }

    if (showClearSearchConfirm) {
        AlertDialog(
            onDismissRequest = { showClearSearchConfirm = false },
            title = { Text("Clear search history?") },
            text = { Text("This will remove all saved search queries. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    AppState.clearSearchHistory()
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

    if (showDurationPicker) {
        val options = listOf(5f, 10f, 15f, 30f, 60f)
        AlertDialog(
            onDismissRequest = { showDurationPicker = false },
            title = { Text("History save delay") },
            text = {
                Column {
                    options.forEach { option ->
                        TextButton(
                            onClick = {
                                AppState.updateHistoryDuration(option)
                                showDurationPicker = false
                            },
                        ) {
                            Text(
                                "${option.toInt()} seconds",
                                fontWeight = if (SettingsState.historyDuration == option) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDurationPicker = false }) { Text("Cancel") }
            },
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState()),
    ) {
        Text(
            "Privacy",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 24.dp),
        )

        SettingsGroup(
            title = "History & Data",
            colorScheme = colorScheme,
            searchKeywords = listOf("history", "data", "privacy", "cache", "analytics"),
        ) {
            SettingsToggle(
                title = "Pause listen history",
                subtitle = "Stops recording played songs to your local history",
                checked = SettingsState.pauseListenHistory,
                onCheckedChange = { AppState.togglePauseListenHistory(it) },
                colorScheme = colorScheme,
            )

            SettingsToggle(
                title = "Sync history to YouTube",
                subtitle = "Send played songs to your YouTube Music history",
                checked = SettingsState.syncHistoryToYouTube,
                onCheckedChange = { AppState.toggleSyncHistoryToYouTube(it) },
                colorScheme = colorScheme,
            )

            SettingsActionRow(
                title = "History save delay",
                subtitle = "${SettingsState.historyDuration.toInt()} seconds",
                colorScheme = colorScheme,
                onClick = { showDurationPicker = true },
            )

            SettingsActionRow(
                title = "Clear listen history",
                subtitle = "Permanently deletes all locally stored play history",
                colorScheme = colorScheme,
                onClick = { showClearListenConfirm = true },
            )

            SettingsToggle(
                title = "Pause search history",
                subtitle = "Stops saving your search queries",
                checked = SettingsState.pauseSearchHistory,
                onCheckedChange = { AppState.togglePauseSearchHistory(it) },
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
}
