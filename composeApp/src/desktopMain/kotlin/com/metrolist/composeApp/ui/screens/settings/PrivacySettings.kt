/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.state.AppState
import com.metrolist.composeApp.state.SettingsState
import com.metrolist.composeApp.state.PlayerState
import com.metrolist.composeApp.state.SearchState
import com.metrolist.composeApp.utils.AppLogger
import kotlinx.coroutines.launch

@Composable
fun PrivacySettingsScreen(colorScheme: ColorScheme) {
    var showClearListenConfirm by remember { mutableStateOf(false) }
    var showClearSearchConfirm by remember { mutableStateOf(false) }
    var showDurationPicker by remember { mutableStateOf(false) }
    var showLogsDialog by remember { mutableStateOf(false) }
    var logContent by remember { mutableStateOf("") }
    var isExportingLogs by remember { mutableStateOf(false) }
    var exportMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    if (showClearListenConfirm) {
        AlertDialog(
            onDismissRequest = { showClearListenConfirm = false },
            title = { Text("Clear listen history?") },
            text = { Text("This will permanently delete all locally stored play history. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    PlayerState.clearListenHistory()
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
                                SettingsState.historyDuration = option.toFloat()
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

    if (showLogsDialog) {
        AlertDialog(
            onDismissRequest = { showLogsDialog = false },
            title = { Text("Application Logs") },
            text = {
                Column {
                    if (logContent.isBlank()) {
                        Text("No logs available")
                    } else {
                        androidx.compose.foundation.layout.Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .height(400.dp)
                                    .padding(8.dp),
                        ) {
                            androidx.compose.foundation.lazy.LazyColumn {
                                items(logContent.lines().size) { index ->
                                    Text(
                                        logContent.lines()[index],
                                        style =
                                            MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLogsDialog = false }) { Text("Close") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            isExportingLogs = true
                            try {
                                val logDir = AppLogger.getLogDirectory()
                                val timestamp =
                                    java.time.LocalDateTime
                                        .now()
                                        .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
                                val zipFile = java.io.File(logDir, "metrolist-logs-$timestamp.zip")

                                val success = AppLogger.exportLogs(zipFile)
                                if (success) {
                                    exportMessage = "Logs exported to: ${zipFile.absolutePath}"
                                    try {
                                        java.awt.Desktop.getDesktop().open(logDir)
                                    } catch (e: Exception) {
                                        AppLogger.warning("PrivacySettings", "Could not open log directory", e)
                                    }
                                } else {
                                    exportMessage = "Failed to export logs"
                                }
                            } catch (e: Exception) {
                                exportMessage = "Error: ${e.message}"
                                AppLogger.error("PrivacySettings", "Failed to export logs", e)
                            } finally {
                                isExportingLogs = false
                            }
                        }
                    },
                    enabled = !isExportingLogs,
                ) {
                    if (isExportingLogs) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = androidx.compose.ui.Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text("Export Logs")
                    }
                }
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
                onCheckedChange = { SettingsState.pauseListenHistory = it },
                colorScheme = colorScheme,
            )

            SettingsToggle(
                title = "Sync history to YouTube",
                subtitle = "Send played songs to your YouTube Music history",
                checked = SettingsState.syncHistoryToYouTube,
                onCheckedChange = { SettingsState.syncHistoryToYouTube = it },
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
                onCheckedChange = { SettingsState.pauseSearchHistory = it },
                colorScheme = colorScheme,
            )

            SettingsActionRow(
                title = "Clear search history",
                subtitle = "Removes all saved search queries",
                colorScheme = colorScheme,
                onClick = { showClearSearchConfirm = true },
            )
        }

        SettingsGroup(
            title = "Logs & Debugging",
            colorScheme = colorScheme,
            searchKeywords = listOf("logs", "debug", "export", "crash"),
        ) {
            SettingsToggle(
                title = "Enable application logging",
                subtitle = "Save app logs to disk for debugging (disabled by default)",
                checked = SettingsState.enableLogging,
                onCheckedChange = {
                    SettingsState.enableLogging = it
                    AppLogger.setEnabled(it)
                },
                colorScheme = colorScheme,
            )

            SettingsActionRow(
                title = "View application logs",
                subtitle = "View and export app logs for debugging",
                colorScheme = colorScheme,
                onClick = {
                    scope.launch {
                        try {
                            val logFiles = AppLogger.getLogFiles()
                            logContent =
                                logFiles
                                    .take(3)
                                    .joinToString("\n\n---\n\n") { file ->
                                        "--- ${file.name} ---\n${file.readText().takeLast(10000)}"
                                    }
                            showLogsDialog = true
                        } catch (e: Exception) {
                            logContent = "Failed to load logs: ${e.message}"
                            showLogsDialog = true
                        }
                    }
                },
            )

            SettingsActionRow(
                title = "Open log folder",
                subtitle = "Open the directory containing log files",
                colorScheme = colorScheme,
                onClick = {
                    try {
                        java.awt.Desktop.getDesktop().open(AppLogger.getLogDirectory())
                    } catch (e: Exception) {
                        AppLogger.warning("PrivacySettings", "Could not open log directory", e)
                    }
                },
            )
        }
    }
}
