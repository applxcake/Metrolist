/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.desktop.listentogether.ListenTogetherManager
import com.metrolist.desktop.listentogether.ListenTogetherServers
import com.metrolist.desktop.listentogether.LogEntry
import com.metrolist.desktop.listentogether.LogLevel
import com.metrolist.desktop.state.ListenTogetherState
import com.metrolist.desktop.state.UiState
import kotlinx.coroutines.launch

@Composable
fun ListenTogetherSettingsScreen(colorScheme: ColorScheme) {
    val manager = ListenTogetherState.listenTogetherManager
    val autoApproveJoins by manager.autoApproveJoins.collectAsState()
    val autoApproveSuggestions by manager.autoApproveSuggestions.collectAsState()
    val syncVolume by manager.syncHostVolumeEnabled.collectAsState()
    val serverUrl by manager.serverUrl.collectAsState()
    val blockedUsers by manager.blockedUsernames.collectAsState()
    val savedUsername by manager.username.collectAsState()
    val pairedRoomCode by manager.pairedRoomCode.collectAsState()
    val autoJoinPairedRoom by manager.autoJoinPairedRoom.collectAsState()

    var showLogsDialog by remember { mutableStateOf(false) }
    var showBlockedUsersDialog by remember { mutableStateOf(false) }
    var showServerUrlDialog by remember { mutableStateOf(false) }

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
                    "Listen Together",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        item {
            SettingsGroup(
                title = "General",
                colorScheme = colorScheme,
                searchKeywords = listOf("username", "account", "profile"),
            ) {
                SettingsActionRow(
                    title = "Username",
                    subtitle = savedUsername.ifBlank { "Not set" },
                    colorScheme = colorScheme,
                    onClick = { /* Could add username change dialog here if needed */ },
                )
            }
        }

        item {
            SettingsGroup(
                title = "Server",
                colorScheme = colorScheme,
                searchKeywords = listOf("server", "url", "websocket", "connection"),
            ) {
                SettingsActionRow(
                    title = "Server URL",
                    subtitle = serverUrl,
                    colorScheme = colorScheme,
                    onClick = { showServerUrlDialog = true },
                )
            }
        }

        item {
            SettingsGroup(
                title = "Host Options",
                colorScheme = colorScheme,
                searchKeywords = listOf("host", "approve", "join", "suggestions"),
            ) {
                SettingsToggle(
                    title = "Auto-approve Join Requests",
                    subtitle = "Automatically allow users to join your room",
                    checked = autoApproveJoins,
                    onCheckedChange = { manager.setAutoApproveJoins(it) },
                    colorScheme = colorScheme,
                )

                SettingsToggle(
                    title = "Auto-approve Suggestions",
                    subtitle = "Automatically add suggested tracks to the queue",
                    checked = autoApproveSuggestions,
                    onCheckedChange = { manager.setAutoApproveSuggestions(it) },
                    colorScheme = colorScheme,
                )
            }
        }

        item {
            SettingsGroup(
                title = "Guest Options",
                colorScheme = colorScheme,
                searchKeywords = listOf("guest", "sync", "volume", "pair", "paired", "devices"),
            ) {
                SettingsToggle(
                    title = "Sync Volume with Host",
                    subtitle = "Match your volume level to the host's volume",
                    checked = syncVolume,
                    onCheckedChange = { manager.setSyncVolume(it) },
                    colorScheme = colorScheme,
                )

                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Paired devices",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        "Save a shared room code so your devices can quickly join the same Listen Together session.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = pairedRoomCode,
                        onValueChange = { manager.setPairedRoomCode(it) },
                        label = { Text("Shared Room Code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-join paired room")
                            Text(
                                "When active, this device joins the saved room code on startup if possible.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = autoJoinPairedRoom,
                            onCheckedChange = { manager.setAutoJoinPairedRoom(it) },
                        )
                    }
                }
            }
        }

        item {
            SettingsGroup(
                title = "Privacy & Maintenance",
                colorScheme = colorScheme,
                searchKeywords = listOf("blocked", "users", "privacy", "logs", "debug"),
            ) {
                SettingsActionRow(
                    title = "Blocked Users",
                    subtitle = "${blockedUsers.size} users blocked",
                    colorScheme = colorScheme,
                    onClick = { showBlockedUsersDialog = true },
                )

                SettingsActionRow(
                    title = "View Logs",
                    subtitle = "Debug and connection logs",
                    colorScheme = colorScheme,
                    onClick = { showLogsDialog = true },
                )
            }
        }

        item {
            SettingsGroup(
                title = "About",
                colorScheme = colorScheme,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            tint = colorScheme.primary,
                        )
                        Text(
                            "How it works",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    Text(
                        "Listen Together allows you to listen to music in sync with friends. " +
                            "The host controls playback and guests follow along automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        "• Create a room to become the host\n" +
                            "• Share your room code with friends\n" +
                            "• Guests can join using the room code\n" +
                            "• Only the host can control playback",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (showLogsDialog) {
        LogsDialog(
            manager = manager,
            colorScheme = colorScheme,
            onDismiss = { showLogsDialog = false },
        )
    }

    if (showBlockedUsersDialog) {
        BlockedUsersDialog(
            manager = manager,
            colorScheme = colorScheme,
            onDismiss = { showBlockedUsersDialog = false },
        )
    }

    if (showServerUrlDialog) {
        ServerUrlDialog(
            currentUrl = serverUrl,
            colorScheme = colorScheme,
            onDismiss = { showServerUrlDialog = false },
            onSave = { newUrl ->
                manager.setServerUrl(newUrl)
                showServerUrlDialog = false
            },
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun LogsDialog(
    manager: ListenTogetherManager,
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
) {
    val logs by manager.logs.collectAsState()
    val clipboardManager = LocalClipboard.current
    val scope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Card(
            modifier =
                Modifier
                    .size(width = 800.dp, height = 600.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Listen Together Logs",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = {
                                val logText =
                                    logs.joinToString("\n") { entry ->
                                        "[${entry.timestamp}] ${entry.level}: ${entry.message}${entry.details?.let { " - $it" } ?: ""}"
                                    }
                                scope.launch {
                                    clipboardManager.setClipEntry(ClipEntry(AnnotatedString(logText)))
                                }
                            },
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy All", tint = colorScheme.onSurfaceVariant)
                        }

                        IconButton(onClick = { manager.clearLogs() }) {
                            Icon(Icons.Default.Delete, contentDescription = "Clear Logs", tint = colorScheme.onSurfaceVariant)
                        }

                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = colorScheme.onSurfaceVariant)
                        }
                    }
                }

                HorizontalDivider(color = colorScheme.outlineVariant)

                if (logs.isEmpty()) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "No logs available",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .weight(1f),
                    ) {
                        items(logs.reversed()) { entry ->
                            LogEntryItem(entry = entry, colorScheme = colorScheme)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogEntryItem(entry: LogEntry, colorScheme: ColorScheme) {
    val backgroundColor =
        when (entry.level) {
            LogLevel.ERROR -> colorScheme.errorContainer.copy(alpha = 0.3f)
            LogLevel.WARNING -> colorScheme.secondaryContainer.copy(alpha = 0.3f)
            LogLevel.DEBUG -> colorScheme.surfaceContainerHighest.copy(alpha = 0.3f)
            else -> Color.Transparent
        }

    val textColor =
        when (entry.level) {
            LogLevel.ERROR -> colorScheme.onErrorContainer
            LogLevel.WARNING -> colorScheme.onSecondaryContainer
            else -> colorScheme.onSurface
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(backgroundColor)
                .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                entry.timestamp,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
            )

            Text(
                entry.level.name,
                style = MaterialTheme.typography.bodySmall,
                color =
                    when (entry.level) {
                        LogLevel.ERROR -> colorScheme.error
                        LogLevel.WARNING -> colorScheme.secondary
                        LogLevel.INFO -> colorScheme.primary
                        LogLevel.DEBUG -> colorScheme.onSurfaceVariant
                    },
                fontWeight = FontWeight.Bold,
            )
        }

        Text(
            entry.message,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
        )

        entry.details?.let { details ->
            Text(
                details,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BlockedUsersDialog(
    manager: ListenTogetherManager,
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
) {
    val blockedUsers by manager.blockedUsernames.collectAsState()
    var newUsername by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Blocked Users") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newUsername,
                        onValueChange = { newUsername = it },
                        label = { Text("Username to block") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )

                    Button(
                        onClick = {
                            if (newUsername.isNotBlank()) {
                                manager.blockUser(newUsername.trim())
                                newUsername = ""
                            }
                        },
                        enabled = newUsername.isNotBlank(),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Block")
                    }
                }

                if (blockedUsers.isEmpty()) {
                    Text(
                        "No blocked users",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        blockedUsers.forEach { username ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors =
                                    CardDefaults.cardColors(
                                        containerColor = colorScheme.errorContainer.copy(alpha = 0.2f),
                                    ),
                            ) {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier.size(32.dp).clip(CircleShape).background(colorScheme.errorContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                Icons.Default.Person,
                                                contentDescription = null,
                                                tint = colorScheme.onErrorContainer,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Text(
                                            username,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = colorScheme.onSurface,
                                        )
                                    }

                                    IconButton(
                                        onClick = { manager.unblockUser(username) },
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Unblock",
                                            tint = colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun ServerUrlDialog(
    currentUrl: String,
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var url by remember { mutableStateOf(currentUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Server URL") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("WebSocket URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    "Use the default server or enter a custom WebSocket URL",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )

                TextButton(
                    onClick = { url = ListenTogetherServers.defaultServerUrl },
                    modifier = Modifier.align(Alignment.Start),
                ) {
                    Text("Reset to Default")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(url) },
                enabled = url.isNotBlank() && (url.startsWith("ws://") || url.startsWith("wss://")),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
