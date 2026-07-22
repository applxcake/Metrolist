/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.utils.AppLogger
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import kotlinx.coroutines.launch

@Composable
fun ApplicationLogsDialog(onDismiss: () -> Unit) {
    var logContent by remember { mutableStateOf<String?>(null) }
    var isExportingLogs by remember { mutableStateOf(false) }
    var exportMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        logContent =
            try {
                val logFiles = AppLogger.getLogFiles()
                if (logFiles.isEmpty()) {
                    ""
                } else {
                    logFiles
                        .take(3)
                        .joinToString("\n\n---\n\n") { file ->
                            "--- ${file.name} ---\n${file.readText().takeLast(10000)}"
                        }
                }
            } catch (e: Exception) {
                "Failed to load logs: ${e.message}"
            }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Application Logs") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                exportMessage?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }

                when {
                    logContent == null -> {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(120.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ContainedLoadingIndicator()
                        }
                    }

                    logContent.isNullOrBlank() -> {
                        Text("No logs available")
                    }

                    else -> {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 400.dp)
                                    .padding(8.dp),
                        ) {
                            LazyColumn {
                                val lines = logContent?.lines() ?: return@LazyColumn
                                items(lines) { line ->
                                    Text(
                                        line,
                                        style =
                                            MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Normal,
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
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
                                    .format(
                                        java.time.format.DateTimeFormatter
                                            .ofPattern("yyyyMMdd-HHmmss"),
                                    )
                            val zipFile = java.io.File(logDir, "metrolist-logs-$timestamp.zip")

                            val success = AppLogger.exportLogs(zipFile)
                            exportMessage =
                                if (success) {
                                    "Logs exported to: ${zipFile.absolutePath}"
                                } else {
                                    "Failed to export logs"
                                }
                        } catch (e: Exception) {
                            exportMessage = "Error: ${e.message}"
                            AppLogger.error("ApplicationLogsDialog", "Failed to export logs", e)
                        } finally {
                            isExportingLogs = false
                        }
                    }
                },
                enabled = !isExportingLogs,
            ) {
                if (isExportingLogs) {
                    ContainedLoadingIndicator(modifier = Modifier.size(24.dp))
                } else {
                    Text("Export Logs")
                }
            }
        },
        modifier = Modifier.fillMaxWidth(0.9f).widthIn(max = 760.dp).heightIn(max = 600.dp),
    )
}
