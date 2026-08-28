/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.desktop.state.ListenTogetherState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.about
import com.metrolist.shared.generated.resources.account
import com.metrolist.shared.generated.resources.add_custom_server
import com.metrolist.shared.generated.resources.app_logs
import com.metrolist.shared.generated.resources.auto_approve_join
import com.metrolist.shared.generated.resources.auto_approve_join_desc
import com.metrolist.shared.generated.resources.auto_approve_suggestions
import com.metrolist.shared.generated.resources.auto_approve_suggestions_desc
import com.metrolist.shared.generated.resources.auto_join_paired
import com.metrolist.shared.generated.resources.auto_join_paired_desc
import com.metrolist.shared.generated.resources.block
import com.metrolist.shared.generated.resources.blocked_user_count
import com.metrolist.shared.generated.resources.blocked_users
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.choose_server_or_add_custom
import com.metrolist.shared.generated.resources.clear_logs
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.copy_all
import com.metrolist.shared.generated.resources.custom_ws_url
import com.metrolist.shared.generated.resources.display_name
import com.metrolist.shared.generated.resources.general
import com.metrolist.shared.generated.resources.listen_together_blocked_users
import com.metrolist.shared.generated.resources.listen_together_how_it_works
import com.metrolist.shared.generated.resources.listen_together_how_it_works_body
import com.metrolist.shared.generated.resources.listen_together_how_it_works_bullets
import com.metrolist.shared.generated.resources.listen_together_log_title
import com.metrolist.shared.generated.resources.listen_together_no_blocked_users
import com.metrolist.shared.generated.resources.listen_together_server
import com.metrolist.shared.generated.resources.listen_together_settings_description
import com.metrolist.shared.generated.resources.listen_together_title
import com.metrolist.shared.generated.resources.logs_cleared
import com.metrolist.shared.generated.resources.logs_copied_to_clipboard
import com.metrolist.shared.generated.resources.no_logs_available
import com.metrolist.shared.generated.resources.not_set
import com.metrolist.shared.generated.resources.paired_devices
import com.metrolist.shared.generated.resources.remove_server
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.selected
import com.metrolist.shared.generated.resources.server
import com.metrolist.shared.generated.resources.server_logs
import com.metrolist.shared.generated.resources.server_logs_desc
import com.metrolist.shared.generated.resources.shared_room_code
import com.metrolist.shared.generated.resources.sync_host_volume
import com.metrolist.shared.generated.resources.sync_host_volume_desc
import com.metrolist.shared.generated.resources.unblock
import com.metrolist.shared.generated.resources.username
import com.metrolist.shared.generated.resources.username_to_block
import com.metrolist.shared.generated.resources.username_to_block_hint
import com.metrolist.shared.listentogether.ListenTogetherLogEntry
import com.metrolist.shared.listentogether.ListenTogetherLogLevel
import com.metrolist.shared.listentogether.ListenTogetherManager
import com.metrolist.shared.listentogether.ListenTogetherServer
import com.metrolist.shared.listentogether.network.isAllowedListenTogetherServerUrl
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
fun ListenTogetherSettingsScreen(colorScheme: ColorScheme) {
    val manager = ListenTogetherState.listenTogetherManager
    val autoApproveJoins by manager.autoApproveJoinRequests.collectAsState()
    val autoApproveSuggestions by manager.autoApproveSongSuggestions.collectAsState()
    val syncVolume by manager.syncHostVolume.collectAsState()
    val serverUrl by manager.serverUrl.collectAsState()
    val servers by manager.servers.collectAsState()
    val blockedUsers by manager.blockedUsernames.collectAsState()
    val savedUsername by manager.username.collectAsState()
    val pairedRoomCode by manager.pairedRoomCode.collectAsState()
    val autoJoinPairedRoom by manager.autoJoinPairedRoom.collectAsState()

    var showUsernameDialog by remember { mutableStateOf(false) }
    var showLogsDialog by remember { mutableStateOf(false) }
    var showBlockedUsersDialog by remember { mutableStateOf(false) }
    var showServerUrlDialog by remember { mutableStateOf(false) }

    val notSetText = stringResource(Res.string.not_set)
    val noBlockedUsersText = stringResource(Res.string.username_to_block_hint)
    val logsCopiedMessage = stringResource(Res.string.logs_copied_to_clipboard)
    val logsClearedMessage = stringResource(Res.string.logs_cleared)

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
                    stringResource(Res.string.listen_together_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        item {
            Material3SettingsGroup(
                title = stringResource(Res.string.account),
                colorScheme = colorScheme,
                searchKeywords = listOf("username", "account", "profile", "blocked", "users", "privacy"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.username)) },
                            description = { Text(savedUsername.ifBlank { notSetText }) },
                            enabled = true,
                            onClick = { showUsernameDialog = true },
                        ),
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.blocked_users)) },
                            description = {
                                Text(
                                    blockedUsers.size
                                        .takeIf { it > 0 }
                                        ?.let { stringResource(Res.string.blocked_user_count, it) }
                                        ?: noBlockedUsersText,
                                )
                            },
                            enabled = true,
                            onClick = { showBlockedUsersDialog = true },
                        ),
                    ),
            )
        }

        item {
            Material3SettingsGroup(
                title = stringResource(Res.string.general),
                colorScheme = colorScheme,
                searchKeywords =
                    listOf(
                        "server",
                        "url",
                        "websocket",
                        "connection",
                        "host",
                        "approve",
                        "join",
                        "suggestions",
                        "sync",
                        "volume",
                    ),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.server)) },
                            description = {
                                Text(servers.firstOrNull { it.url == serverUrl }?.let { "${it.name} - ${it.location}" } ?: serverUrl)
                            },
                            enabled = true,
                            onClick = { showServerUrlDialog = true },
                        ),
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.auto_approve_join)) },
                            description = { Text(stringResource(Res.string.auto_approve_join_desc)) },
                            enabled = true,
                            checked = autoApproveJoins,
                            onClick = { manager.setAutoApproveJoinRequests(!autoApproveJoins) },
                            trailingContent = { SettingsSwitch(checked = autoApproveJoins, enabled = true) },
                        ),
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.auto_approve_suggestions)) },
                            description = { Text(stringResource(Res.string.auto_approve_suggestions_desc)) },
                            enabled = true,
                            checked = autoApproveSuggestions,
                            onClick = { manager.setAutoApproveSongSuggestions(!autoApproveSuggestions) },
                            trailingContent = { SettingsSwitch(checked = autoApproveSuggestions, enabled = true) },
                        ),
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.sync_host_volume)) },
                            description = { Text(stringResource(Res.string.sync_host_volume_desc)) },
                            enabled = true,
                            checked = syncVolume,
                            onClick = { manager.setSyncHostVolume(!syncVolume) },
                            trailingContent = { SettingsSwitch(checked = syncVolume, enabled = true) },
                        ),
                    ),
            )
        }

        item {
            Material3SettingsGroup(
                title = stringResource(Res.string.paired_devices),
                colorScheme = colorScheme,
                searchKeywords = listOf("pair", "paired", "devices", "room", "auto join"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        stringResource(Res.string.listen_together_settings_description),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedTextField(
                                        value = pairedRoomCode,
                                        onValueChange = { manager.setPairedRoomCode(it) },
                                        label = { Text(stringResource(Res.string.shared_room_code)) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            },
                            enabled = true,
                            onClick = null,
                        ),
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.auto_join_paired)) },
                            description = { Text(stringResource(Res.string.auto_join_paired_desc)) },
                            enabled = true,
                            checked = autoJoinPairedRoom,
                            onClick = { manager.setAutoJoinPairedRoom(!autoJoinPairedRoom) },
                            trailingContent = { SettingsSwitch(checked = autoJoinPairedRoom, enabled = true) },
                        ),
                    ),
            )
        }

        item {
            Material3SettingsGroup(
                title = stringResource(Res.string.app_logs),
                colorScheme = colorScheme,
                searchKeywords = listOf("logs", "debug", "server", "connection"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = { Text(stringResource(Res.string.server_logs)) },
                            description = { Text(stringResource(Res.string.server_logs_desc)) },
                            enabled = true,
                            onClick = { showLogsDialog = true },
                        ),
                    ),
            )
        }

        item {
            Material3SettingsGroup(
                title = stringResource(Res.string.about),
                colorScheme = colorScheme,
                searchKeywords = listOf("about", "how it works", "room", "host", "guest", "friends", "sync"),
                items =
                    listOf(
                        Material3SettingsItem(
                            title = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            MetrolistIcons.Default.Info,
                                            contentDescription = null,
                                            tint = colorScheme.primary,
                                        )
                                        Text(
                                            stringResource(Res.string.listen_together_how_it_works),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }

                                    Text(
                                        stringResource(Res.string.listen_together_how_it_works_body),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurfaceVariant,
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Text(
                                        stringResource(Res.string.listen_together_how_it_works_bullets),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            enabled = true,
                            onClick = null,
                        ),
                    ),
            )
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

    if (showUsernameDialog) {
        UsernameDialog(
            currentUsername = savedUsername,
            onDismiss = { showUsernameDialog = false },
            onSave = { username ->
                manager.setUsername(username)
                showUsernameDialog = false
            },
        )
    }

    if (showServerUrlDialog) {
        ServerDialog(
            manager = manager,
            selectedUrl = serverUrl,
            servers = servers,
            colorScheme = colorScheme,
            onDismiss = { showServerUrlDialog = false },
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
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val logsCopiedMessage = stringResource(Res.string.logs_copied_to_clipboard)
    val logsClearedMessage = stringResource(Res.string.logs_cleared)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Card(
            modifier =
                Modifier
                    .padding(16.dp)
                    .widthIn(max = 800.dp)
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .fillMaxHeight(),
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
                        stringResource(Res.string.listen_together_log_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = {
                                val logText =
                                    logs.joinToString("\n") { entry ->
                                        "[${entry.timestamp}] ${entry.level}: ${entry.message}"
                                    }
                                scope.launch {
                                    clipboardManager.setClipEntry(ClipEntry(AnnotatedString(logText)))
                                    statusMessage = logsCopiedMessage
                                }
                            },
                        ) {
                            Icon(
                                MetrolistIcons.Default.ContentCopy,
                                contentDescription = stringResource(Res.string.copy_all),
                                tint = colorScheme.onSurfaceVariant,
                            )
                        }

                        IconButton(onClick = {
                            manager.clearLogs()
                            statusMessage = logsClearedMessage
                        }) {
                            Icon(
                                MetrolistIcons.Default.Delete,
                                contentDescription = stringResource(Res.string.clear_logs),
                                tint = colorScheme.onSurfaceVariant,
                            )
                        }

                        IconButton(onClick = onDismiss) {
                            Icon(
                                MetrolistIcons.Default.Close,
                                contentDescription = stringResource(Res.string.close),
                                tint = colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                HorizontalDivider(color = colorScheme.outlineVariant)

                statusMessage?.let { message ->
                    Text(
                        message,
                        modifier =
                            Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics {
                                liveRegion = LiveRegionMode.Polite
                            },
                        color = colorScheme.onSurfaceVariant,
                    )
                }

                if (logs.isEmpty()) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(Res.string.no_logs_available),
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
private fun LogEntryItem(
    entry: ListenTogetherLogEntry,
    colorScheme: ColorScheme,
) {
    val backgroundColor =
        when (entry.level) {
            ListenTogetherLogLevel.ERROR -> colorScheme.errorContainer.copy(alpha = 0.3f)
            ListenTogetherLogLevel.WARNING -> colorScheme.secondaryContainer.copy(alpha = 0.3f)
            ListenTogetherLogLevel.DEBUG -> colorScheme.surfaceContainerHighest.copy(alpha = 0.3f)
            else -> Color.Transparent
        }

    val textColor =
        when (entry.level) {
            ListenTogetherLogLevel.ERROR -> colorScheme.onErrorContainer
            ListenTogetherLogLevel.WARNING -> colorScheme.onSecondaryContainer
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
                        ListenTogetherLogLevel.ERROR -> colorScheme.error
                        ListenTogetherLogLevel.WARNING -> colorScheme.secondary
                        ListenTogetherLogLevel.INFO -> colorScheme.primary
                        ListenTogetherLogLevel.DEBUG -> colorScheme.onSurfaceVariant
                    },
                fontWeight = FontWeight.Bold,
            )
        }

        Text(
            entry.message,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
        )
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
        title = { Text(stringResource(Res.string.listen_together_blocked_users)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                BoxWithConstraints {
                    val compact = maxWidth < 360.dp
                    if (compact) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newUsername,
                                onValueChange = { newUsername = it },
                                label = { Text(stringResource(Res.string.username_to_block)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = {
                                    manager.blockUser(newUsername.trim())
                                    newUsername = ""
                                },
                                enabled = newUsername.isNotBlank(),
                                modifier = Modifier.align(Alignment.End),
                            ) { Text(stringResource(Res.string.block)) }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = newUsername,
                                onValueChange = { newUsername = it },
                                label = { Text(stringResource(Res.string.username_to_block)) },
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
                                Icon(MetrolistIcons.Default.Add, contentDescription = stringResource(Res.string.block))
                            }
                        }
                    }
                }

                if (blockedUsers.isEmpty()) {
                    Text(
                        stringResource(Res.string.listen_together_no_blocked_users),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(blockedUsers.toList()) { username ->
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
                                                MetrolistIcons.Default.Person,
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
                                            MetrolistIcons.Default.Close,
                                            contentDescription = stringResource(Res.string.unblock),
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
                Text(stringResource(Res.string.close))
            }
        },
        modifier = Modifier.fillMaxWidth(0.9f).widthIn(max = 560.dp).heightIn(max = 560.dp),
    )
}

@Composable
private fun UsernameDialog(
    currentUsername: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var username by remember(currentUsername) { mutableStateOf(currentUsername) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.username)) },
        text = {
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text(stringResource(Res.string.display_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(username.trim()) },
                enabled = username.isNotBlank(),
            ) {
                Text(stringResource(Res.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.cancel))
            }
        },
        modifier = Modifier.fillMaxWidth(0.9f).widthIn(max = 480.dp),
    )
}

@Composable
private fun ServerDialog(
    manager: ListenTogetherManager,
    selectedUrl: String,
    servers: List<ListenTogetherServer>,
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
) {
    var customUrl by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.listen_together_server)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(Res.string.choose_server_or_add_custom),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )

                LazyColumn(
                    modifier = Modifier.heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(servers) { server ->
                        ServerRow(
                            server = server,
                            selected = selectedUrl == server.url,
                            colorScheme = colorScheme,
                            onSelect = {
                                manager.setServerUrl(server.url)
                                onDismiss()
                            },
                            onRemove = if (server.isCustom) ({ manager.removeCustomServer(server.url) }) else null,
                        )
                    }
                }

                HorizontalDivider(color = colorScheme.outlineVariant)

                OutlinedTextField(
                    value = customUrl,
                    onValueChange = { customUrl = it },
                    label = { Text(stringResource(Res.string.custom_ws_url)) },
                    placeholder = { Text("wss://example.com/ws") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Button(
                    onClick = {
                        manager.addCustomServer(customUrl)
                        customUrl = ""
                    },
                    enabled = isAllowedListenTogetherServerUrl(customUrl.trim()),
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text(stringResource(Res.string.add_custom_server))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.close))
            }
        },
        modifier = Modifier.fillMaxWidth(0.9f).widthIn(max = 640.dp).heightIn(max = 600.dp),
    )
}

@Composable
private fun ServerRow(
    server: ListenTogetherServer,
    selected: Boolean,
    colorScheme: ColorScheme,
    onSelect: () -> Unit,
    onRemove: (() -> Unit)?,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .selectable(
                    selected = selected,
                    role = Role.RadioButton,
                    onClick = onSelect,
                ),
        colors =
            CardDefaults.cardColors(
                containerColor = if (selected) colorScheme.secondaryContainer else colorScheme.surfaceVariant.copy(alpha = 0.3f),
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    server.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurface,
                )
                Text(
                    "${server.location} • ${server.url}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant,
                )
            }

            if (selected) {
                Text(
                    stringResource(Res.string.selected),
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (onRemove != null) {
                IconButton(onClick = onRemove) {
                    Icon(
                        MetrolistIcons.Default.Close,
                        contentDescription = stringResource(Res.string.remove_server),
                        tint = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
