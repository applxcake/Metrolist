package com.metrolist.shared.ui.listentogether

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.about
import com.metrolist.shared.generated.resources.account
import com.metrolist.shared.generated.resources.add
import com.metrolist.shared.generated.resources.approve
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.block
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.clear
import com.metrolist.shared.generated.resources.copy_logs
import com.metrolist.shared.generated.resources.general
import com.metrolist.shared.generated.resources.invalid_room_code
import com.metrolist.shared.generated.resources.join_room
import com.metrolist.shared.generated.resources.kick_user
import com.metrolist.shared.generated.resources.listen_together
import com.metrolist.shared.generated.resources.listen_together_add_custom_server
import com.metrolist.shared.generated.resources.listen_together_add_queue_title
import com.metrolist.shared.generated.resources.listen_together_add_tracks_to_queue
import com.metrolist.shared.generated.resources.listen_together_auto_approval_joins
import com.metrolist.shared.generated.resources.listen_together_auto_approval_joins_desc
import com.metrolist.shared.generated.resources.listen_together_auto_approval_suggestions
import com.metrolist.shared.generated.resources.listen_together_auto_approval_suggestions_desc
import com.metrolist.shared.generated.resources.listen_together_blocked_by_host
import com.metrolist.shared.generated.resources.listen_together_blocked_users
import com.metrolist.shared.generated.resources.listen_together_blocked_users_count
import com.metrolist.shared.generated.resources.listen_together_connected
import com.metrolist.shared.generated.resources.listen_together_connected_users
import com.metrolist.shared.generated.resources.listen_together_copy_code
import com.metrolist.shared.generated.resources.listen_together_copy_link
import com.metrolist.shared.generated.resources.listen_together_create_room_title
import com.metrolist.shared.generated.resources.listen_together_description
import com.metrolist.shared.generated.resources.listen_together_disconnected
import com.metrolist.shared.generated.resources.listen_together_end_session
import com.metrolist.shared.generated.resources.listen_together_enter_code_hint
import com.metrolist.shared.generated.resources.listen_together_enter_code_title
import com.metrolist.shared.generated.resources.listen_together_entry_subtitle
import com.metrolist.shared.generated.resources.listen_together_error
import com.metrolist.shared.generated.resources.listen_together_host
import com.metrolist.shared.generated.resources.listen_together_host_card_desc
import com.metrolist.shared.generated.resources.listen_together_host_card_title
import com.metrolist.shared.generated.resources.listen_together_how_it_works
import com.metrolist.shared.generated.resources.listen_together_how_it_works_body
import com.metrolist.shared.generated.resources.listen_together_how_it_works_bullets
import com.metrolist.shared.generated.resources.listen_together_join_room_title
import com.metrolist.shared.generated.resources.listen_together_join_tab
import com.metrolist.shared.generated.resources.listen_together_join_with_code
import com.metrolist.shared.generated.resources.listen_together_leave
import com.metrolist.shared.generated.resources.listen_together_listening
import com.metrolist.shared.generated.resources.listen_together_lobby_code
import com.metrolist.shared.generated.resources.listen_together_log_host_changed
import com.metrolist.shared.generated.resources.listen_together_log_join_rejected
import com.metrolist.shared.generated.resources.listen_together_log_joined_room
import com.metrolist.shared.generated.resources.listen_together_log_kicked_from_room
import com.metrolist.shared.generated.resources.listen_together_log_reconnected_to_room
import com.metrolist.shared.generated.resources.listen_together_log_room_created
import com.metrolist.shared.generated.resources.listen_together_log_server_error
import com.metrolist.shared.generated.resources.listen_together_log_suggestion_received
import com.metrolist.shared.generated.resources.listen_together_log_user_joined
import com.metrolist.shared.generated.resources.listen_together_log_user_left
import com.metrolist.shared.generated.resources.listen_together_log_waiting_for_buffers
import com.metrolist.shared.generated.resources.listen_together_logs
import com.metrolist.shared.generated.resources.listen_together_no_blocked_users
import com.metrolist.shared.generated.resources.listen_together_no_logs
import com.metrolist.shared.generated.resources.listen_together_not_configured
import com.metrolist.shared.generated.resources.listen_together_now_playing
import com.metrolist.shared.generated.resources.listen_together_pending_suggestions
import com.metrolist.shared.generated.resources.listen_together_pending_users
import com.metrolist.shared.generated.resources.listen_together_reconnecting
import com.metrolist.shared.generated.resources.listen_together_room
import com.metrolist.shared.generated.resources.listen_together_room_code
import com.metrolist.shared.generated.resources.listen_together_room_created
import com.metrolist.shared.generated.resources.listen_together_server
import com.metrolist.shared.generated.resources.listen_together_server_url
import com.metrolist.shared.generated.resources.listen_together_servers
import com.metrolist.shared.generated.resources.listen_together_settings_description
import com.metrolist.shared.generated.resources.listen_together_share_logs
import com.metrolist.shared.generated.resources.listen_together_suggest_tracks_to_host
import com.metrolist.shared.generated.resources.listen_together_sync_volume
import com.metrolist.shared.generated.resources.listen_together_sync_volume_desc
import com.metrolist.shared.generated.resources.listen_together_username_required
import com.metrolist.shared.generated.resources.listen_together_users
import com.metrolist.shared.generated.resources.listen_together_waiting_for_approval
import com.metrolist.shared.generated.resources.listen_together_you_are_blocked
import com.metrolist.shared.generated.resources.not_set
import com.metrolist.shared.generated.resources.ok
import com.metrolist.shared.generated.resources.reject
import com.metrolist.shared.generated.resources.remove_server
import com.metrolist.shared.generated.resources.replace
import com.metrolist.shared.generated.resources.required
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.scrobble_connecting
import com.metrolist.shared.generated.resources.scrobble_connection_failed
import com.metrolist.shared.generated.resources.server_logs
import com.metrolist.shared.generated.resources.server_logs_desc
import com.metrolist.shared.generated.resources.settings
import com.metrolist.shared.generated.resources.suggest
import com.metrolist.shared.generated.resources.together
import com.metrolist.shared.generated.resources.unblock
import com.metrolist.shared.generated.resources.username
import com.metrolist.shared.generated.resources.username_to_block
import com.metrolist.shared.listentogether.ListenTogetherConnectionState
import com.metrolist.shared.listentogether.ListenTogetherEvent
import com.metrolist.shared.listentogether.ListenTogetherJoinRequest
import com.metrolist.shared.listentogether.ListenTogetherLogEntry
import com.metrolist.shared.listentogether.ListenTogetherManager
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.listentogether.ListenTogetherServer
import com.metrolist.shared.listentogether.ListenTogetherSuggestion
import com.metrolist.shared.listentogether.ListenTogetherText
import com.metrolist.shared.listentogether.network.RejectionReasons
import com.metrolist.shared.listentogether.network.RoomState
import com.metrolist.shared.listentogether.network.TrackInfo
import com.metrolist.shared.listentogether.network.UserInfo
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val ButtonRadius = RoundedCornerShape(100.dp)
private val GroupShape = RoundedCornerShape(20.dp)
private val ListenTogetherScreenPadding = 16.dp

@Composable
fun ListenTogetherScreen(
    manager: ListenTogetherManager?,
    onNavigateBack: (() -> Unit)?,
    onNavigateToSettings: () -> Unit,
    onCopyText: (label: String, text: String) -> Unit,
    onEventMessage: (message: String, isFailure: Boolean) -> Unit = { _, _ -> },
    bottomInset: Dp = 0.dp,
) {
    if (manager == null) {
        ListenTogetherUnavailable(onNavigateBack, bottomInset)
        return
    }

    val isInRoom by manager.isInRoom.collectAsState()
    val roomState by manager.roomState.collectAsState()
    val role by manager.role.collectAsState()
    val username by manager.username.collectAsState()
    val serverUrl by manager.serverUrl.collectAsState()
    val connectionState by manager.connectionState.collectAsState()
    val joinRequestPending by manager.joinRequestPending.collectAsState()
    val pendingJoinRequests by manager.pendingJoinRequests.collectAsState()
    val pendingSuggestions by manager.pendingSuggestions.collectAsState()
    val pendingQueueImport by manager.pendingQueueImport.collectAsState()
    var roomCode by remember(manager) { mutableStateOf("") }
    var usernameError by remember { mutableStateOf<String?>(null) }
    var roomCodeError by remember { mutableStateOf<String?>(null) }
    val usernameRequired = stringResource(Res.string.listen_together_username_required)
    val invalidRoomCode = stringResource(Res.string.invalid_room_code)

    ListenTogetherEvents(manager, onEventMessage)

    if (isInRoom && roomState != null) {
        ListenTogetherRoomScreen(
            manager = manager,
            roomState = roomState!!,
            role = role,
            connectionState = connectionState,
            pendingJoinRequests = pendingJoinRequests,
            pendingSuggestions = pendingSuggestions,
            onNavigateBack = onNavigateBack,
            onNavigateToSettings = onNavigateToSettings,
            onCopyText = onCopyText,
            bottomInset = bottomInset,
        )
    } else {
        ListenTogetherCreateJoinScreen(
            username = username,
            roomCode = roomCode,
            connectionState = connectionState,
            joinRequestPending = joinRequestPending,
            usernameError = usernameError,
            roomCodeError = roomCodeError,
            onUsernameChange = {
                usernameError = null
                manager.setUsername(it)
            },
            onRoomCodeChange = {
                roomCodeError = null
                roomCode = it.filter { char -> char.isLetterOrDigit() }.take(8).uppercase()
            },
            onCreateRoom = {
                if (username.isBlank()) {
                    usernameError = usernameRequired
                } else {
                    manager.createRoom()
                }
            },
            onJoinRoom = {
                if (username.isBlank()) {
                    usernameError = usernameRequired
                } else if (roomCode.length == 8) {
                    manager.joinRoom(roomCode)
                } else {
                    roomCodeError = invalidRoomCode
                }
            },
            onNavigateBack = onNavigateBack,
            onNavigateToSettings = onNavigateToSettings,
            bottomInset = bottomInset,
        )
    }

    if (isInRoom && pendingQueueImport != null) {
        val pending = pendingQueueImport!!
        val isHost = role == ListenTogetherRoomRole.HOST
        AlertDialog(
            onDismissRequest = manager::cancelQueueImport,
            title = { Text(stringResource(Res.string.listen_together_add_queue_title, pending.title)) },
            text = {
                Text(
                    if (isHost) {
                        pluralStringResource(
                            Res.plurals.listen_together_add_tracks_to_queue,
                            pending.songs.size,
                            pending.songs.size,
                        )
                    } else {
                        pluralStringResource(
                            Res.plurals.listen_together_suggest_tracks_to_host,
                            pending.songs.size,
                            pending.songs.size,
                        )
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = manager::addPendingQueueImport) {
                    Text(stringResource(if (isHost) Res.string.add else Res.string.suggest))
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = manager::cancelQueueImport) { Text(stringResource(Res.string.cancel)) }
                    TextButton(
                        enabled = isHost,
                        onClick = manager::replaceWithPendingQueueImport,
                    ) { Text(stringResource(Res.string.replace)) }
                }
            },
        )
    }
}

@Composable
fun ListenTogetherSettingsScreen(
    manager: ListenTogetherManager?,
    onNavigateBack: () -> Unit,
    onNavigateToServer: () -> Unit,
    onNavigateToBlockedUsers: () -> Unit,
    onNavigateToLogs: () -> Unit,
    bottomInset: Dp = 0.dp,
) {
    if (manager == null) {
        ListenTogetherUnavailable(onNavigateBack, bottomInset)
        return
    }

    val username by manager.username.collectAsState()
    val serverUrl by manager.serverUrl.collectAsState()
    val servers by manager.servers.collectAsState()
    val blockedUsers by manager.blockedUsernames.collectAsState()
    val autoApproveJoinRequests by manager.autoApproveJoinRequests.collectAsState()
    val autoApproveSongSuggestions by manager.autoApproveSongSuggestions.collectAsState()
    val syncHostVolume by manager.syncHostVolume.collectAsState()
    var showUsernameDialog by remember { mutableStateOf(false) }

    SettingsSubScreen(
        title = stringResource(Res.string.listen_together),
        onNavigateBack = onNavigateBack,
        bottomInset = bottomInset,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(Res.string.account),
            items =
                listOf(
                    SettingsSubScreenItem(
                        title = stringResource(Res.string.username),
                        description = username.ifBlank { stringResource(Res.string.not_set) },
                        onClick = { showUsernameDialog = true },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(Res.string.listen_together_blocked_users),
                        description =
                            blockedUsers.size.takeIf { it > 0 }?.let {
                                pluralStringResource(Res.plurals.listen_together_blocked_users_count, it, it)
                            },
                        onClick = onNavigateToBlockedUsers,
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(Res.string.general),
            items =
                listOf(
                    SettingsSubScreenItem(
                        title = stringResource(Res.string.listen_together_server),
                        description = servers.firstOrNull { it.url == serverUrl }?.let { "${it.name} - ${it.location}" } ?: serverUrl,
                        onClick = onNavigateToServer,
                    ),
                    SwitchSettingsItem(
                        title = stringResource(Res.string.listen_together_auto_approval_joins),
                        description = stringResource(Res.string.listen_together_auto_approval_joins_desc),
                        checked = autoApproveJoinRequests,
                        onCheckedChange = manager::setAutoApproveJoinRequests,
                    ),
                    SwitchSettingsItem(
                        title = stringResource(Res.string.listen_together_auto_approval_suggestions),
                        description = stringResource(Res.string.listen_together_auto_approval_suggestions_desc),
                        checked = autoApproveSongSuggestions,
                        onCheckedChange = manager::setAutoApproveSongSuggestions,
                    ),
                    SwitchSettingsItem(
                        title = stringResource(Res.string.listen_together_sync_volume),
                        description = stringResource(Res.string.listen_together_sync_volume_desc),
                        checked = syncHostVolume,
                        onCheckedChange = manager::setSyncHostVolume,
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(Res.string.listen_together_logs),
            items =
                listOf(
                    SettingsSubScreenItem(
                        title = stringResource(Res.string.server_logs),
                        description = stringResource(Res.string.server_logs_desc),
                        onClick = onNavigateToLogs,
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(Res.string.about),
            items =
                listOf(
                    SettingsSubScreenItem(
                        title = stringResource(Res.string.listen_together_how_it_works),
                        description =
                            stringResource(Res.string.listen_together_how_it_works_body) +
                                "\n\n" +
                                stringResource(Res.string.listen_together_how_it_works_bullets),
                    ),
                ),
        )
    }

    if (showUsernameDialog) {
        ListenTogetherTextDialog(
            title = stringResource(Res.string.username),
            label = stringResource(Res.string.username),
            value = username,
            confirmText = stringResource(Res.string.ok),
            onDismiss = { showUsernameDialog = false },
            onConfirm = {
                manager.setUsername(it)
                showUsernameDialog = false
            },
        )
    }
}

@Composable
fun ListenTogetherServerScreen(
    manager: ListenTogetherManager?,
    onNavigateBack: () -> Unit,
    bottomInset: Dp = 0.dp,
) {
    if (manager == null) {
        ListenTogetherUnavailable(onNavigateBack, bottomInset)
        return
    }

    val servers by manager.servers.collectAsState()
    val selectedServerUrl by manager.serverUrl.collectAsState()
    var showCustomServerDialog by remember { mutableStateOf(false) }

    SettingsSubScreen(
        title = stringResource(Res.string.listen_together_server),
        onNavigateBack = onNavigateBack,
        bottomInset = bottomInset,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCustomServerDialog = true },
                shape = ButtonRadius,
                icon = { Icon(MetrolistIcons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(Res.string.listen_together_add_custom_server)) },
            )
        },
    ) {
        SettingsSubScreenGroup(title = stringResource(Res.string.listen_together_servers)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                servers.forEach { server ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        shape = GroupShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        ServerRow(
                            server = server,
                            selected = server.url == selectedServerUrl,
                            onClick = { manager.setServerUrl(server.url) },
                            onRemove =
                                if (server.isCustom) {
                                    { manager.removeCustomServer(server.url) }
                                } else {
                                    null
                                },
                        )
                    }
                }
            }
        }
    }

    if (showCustomServerDialog) {
        ListenTogetherTextDialog(
            title = stringResource(Res.string.listen_together_add_custom_server),
            label = stringResource(Res.string.listen_together_server_url),
            value = "",
            confirmText = stringResource(Res.string.save),
            onDismiss = { showCustomServerDialog = false },
            onConfirm = {
                manager.addCustomServer(it)
                showCustomServerDialog = false
            },
        )
    }
}

@Composable
fun ListenTogetherBlockedUsersScreen(
    manager: ListenTogetherManager?,
    onNavigateBack: () -> Unit,
    bottomInset: Dp = 0.dp,
) {
    if (manager == null) {
        ListenTogetherUnavailable(onNavigateBack, bottomInset)
        return
    }

    val blockedUsers by manager.blockedUsernames.collectAsState()
    var showBlockDialog by remember { mutableStateOf(false) }

    SettingsSubScreen(
        title = stringResource(Res.string.listen_together_blocked_users),
        onNavigateBack = onNavigateBack,
        bottomInset = bottomInset,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showBlockDialog = true },
                shape = ButtonRadius,
                icon = { Icon(MetrolistIcons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(Res.string.block)) },
            )
        },
    ) {
        if (blockedUsers.isEmpty()) {
            Text(
                text = stringResource(Res.string.listen_together_no_blocked_users),
                modifier = Modifier.padding(24.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            SettingsSubScreenGroup(
                title = stringResource(Res.string.listen_together_users),
                items =
                    blockedUsers.sorted().map { username ->
                        SettingsSubScreenItem(
                            title = username,
                            trailingContent = {
                                IconButton(onClick = { manager.unblockUser(username) }) {
                                    Icon(MetrolistIcons.Rounded.LockOpen, contentDescription = stringResource(Res.string.unblock))
                                }
                            },
                        )
                    },
            )
        }
    }

    if (showBlockDialog) {
        ListenTogetherTextDialog(
            title = stringResource(Res.string.block),
            label = stringResource(Res.string.username_to_block),
            value = "",
            confirmText = stringResource(Res.string.block),
            onDismiss = { showBlockDialog = false },
            onConfirm = {
                manager.blockUser(it)
                showBlockDialog = false
            },
        )
    }
}

@Composable
fun ListenTogetherLogsScreen(
    manager: ListenTogetherManager?,
    onNavigateBack: () -> Unit,
    onCopyText: (label: String, text: String) -> Unit,
    onShareText: ((String) -> Unit)? = null,
    bottomInset: Dp = 0.dp,
) {
    if (manager == null) {
        ListenTogetherUnavailable(onNavigateBack, bottomInset)
        return
    }

    val logs by manager.logs.collectAsState()
    val logText = remember(logs) { logs.toShareText() }
    val logScrollState = rememberScrollState()

    SettingsSubScreen(
        title = stringResource(Res.string.listen_together_logs),
        onNavigateBack = onNavigateBack,
        bottomInset = bottomInset,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { manager.clearLogs() },
                shape = ButtonRadius,
                icon = { Icon(MetrolistIcons.Filled.Close, contentDescription = null) },
                text = { Text(stringResource(Res.string.clear)) },
            )
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            onShareText?.let { shareText ->
                Button(
                    onClick = { shareText(logText) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(MetrolistIcons.Outlined.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(Res.string.listen_together_share_logs))
                }
            }
            val logsLabel = stringResource(Res.string.listen_together_logs)
            IconButton(
                onClick = { onCopyText(logsLabel, logText) },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(MetrolistIcons.Default.ContentCopy, contentDescription = stringResource(Res.string.copy_logs))
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
            shape = GroupShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Text(
                text = logText.ifBlank { stringResource(Res.string.listen_together_no_logs) },
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                        .verticalScroll(logScrollState),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ListenTogetherCreateJoinScreen(
    username: String,
    roomCode: String,
    connectionState: ListenTogetherConnectionState,
    joinRequestPending: Boolean,
    usernameError: String?,
    roomCodeError: String?,
    onUsernameChange: (String) -> Unit,
    onRoomCodeChange: (String) -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onNavigateBack: (() -> Unit)?,
    onNavigateToSettings: () -> Unit,
    bottomInset: Dp,
) {
    val isConnecting =
        connectionState == ListenTogetherConnectionState.CONNECTING ||
            connectionState == ListenTogetherConnectionState.RECONNECTING
    val enabled = !isConnecting && !joinRequestPending
    var joinMode by remember { mutableStateOf(false) }
    var showUsernameDialog by remember { mutableStateOf(false) }

    if (showUsernameDialog) {
        ListenTogetherTextDialog(
            title = stringResource(Res.string.username),
            label = stringResource(Res.string.username),
            value = username,
            confirmText = stringResource(Res.string.save),
            onDismiss = { showUsernameDialog = false },
            onConfirm = {
                onUsernameChange(it)
                showUsernameDialog = false
            },
        )
    }

    ListenTogetherScaffold(
        onNavigateBack = if (joinMode) ({ joinMode = false }) else onNavigateBack,
        title = if (joinMode) stringResource(Res.string.together) else "",
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            contentPadding =
                PaddingValues(
                    start = ListenTogetherScreenPadding,
                    end = ListenTogetherScreenPadding,
                    top = 8.dp,
                    bottom = 24.dp + bottomInset,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (joinMode) {
                item {
                    HostJoinTabs(onSelectHost = { joinMode = false })
                }
                item {
                    Column(
                        modifier = Modifier.padding(top = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.listen_together_enter_code_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = stringResource(Res.string.listen_together_enter_code_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item {
                    RoomCodeInput(
                        value = roomCode,
                        onValueChange = onRoomCodeChange,
                        error = roomCodeError,
                        large = true,
                    )
                }
                item {
                    Button(
                        onClick = onJoinRoom,
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Text(stringResource(Res.string.join_room))
                    }
                }
                usernameError?.let { message ->
                    item { ErrorText(message) }
                }
                item {
                    JoinStatusText(connectionState, joinRequestPending)
                }
            } else {
                item {
                    HeroHeader()
                }
                item {
                    UsernameRow(
                        username = username,
                        error = usernameError,
                        onEdit = { showUsernameDialog = true },
                    )
                }
                item {
                    HostCard(enabled = enabled, onCreateRoom = onCreateRoom)
                }
                item {
                    JoinCard(
                        roomCode = roomCode,
                        roomCodeError = roomCodeError,
                        connectionState = connectionState,
                        joinRequestPending = joinRequestPending,
                        enabled = enabled,
                        onRoomCodeChange = onRoomCodeChange,
                        onJoinRoom = onJoinRoom,
                        onOpenJoin = { joinMode = true },
                    )
                }
            }
            item {
                SettingsNavigationCard(onClick = onNavigateToSettings)
            }
        }
    }
}

@Composable
private fun HeroHeader() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(Res.string.listen_together).replaceFirst(' ', '\n'),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 36.sp,
            )
            Text(
                text = stringResource(Res.string.listen_together_entry_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            modifier =
                Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = MetrolistIcons.Outlined.Group,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp),
            )
        }
    }
}

@Composable
private fun ErrorText(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun UsernameRow(
    username: String,
    error: String?,
    onEdit: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text =
                        username
                            .firstOrNull()
                            ?.uppercaseChar()
                            ?.toString()
                            .orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = username.ifBlank { stringResource(Res.string.not_set) },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(Res.string.username),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedIconButton(onClick = onEdit) {
                Icon(MetrolistIcons.Outlined.Edit, contentDescription = stringResource(Res.string.username))
            }
        }
        error?.let { ErrorText(it) }
    }
}

@Composable
private fun HostCard(
    enabled: Boolean,
    onCreateRoom: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(Res.string.listen_together_host_card_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(Res.string.listen_together_host_card_desc),
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(
                onClick = onCreateRoom,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onPrimary,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
            ) {
                Text(stringResource(Res.string.listen_together_create_room_title))
            }
        }
    }
}

@Composable
private fun JoinCard(
    roomCode: String,
    roomCodeError: String?,
    connectionState: ListenTogetherConnectionState,
    joinRequestPending: Boolean,
    enabled: Boolean,
    onRoomCodeChange: (String) -> Unit,
    onJoinRoom: () -> Unit,
    onOpenJoin: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(Res.string.listen_together_join_with_code),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onOpenJoin),
            )
            RoomCodeInput(
                value = roomCode,
                onValueChange = onRoomCodeChange,
                error = roomCodeError,
            )
            OutlinedButton(
                onClick = onJoinRoom,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(stringResource(Res.string.listen_together_join_room_title))
            }
            JoinStatusText(connectionState, joinRequestPending)
        }
    }
}

@Composable
private fun JoinStatusText(
    connectionState: ListenTogetherConnectionState,
    joinRequestPending: Boolean,
) {
    val statusText =
        when {
            joinRequestPending -> stringResource(Res.string.listen_together_waiting_for_approval)
            connectionState == ListenTogetherConnectionState.CONNECTING -> stringResource(Res.string.scrobble_connecting)
            connectionState == ListenTogetherConnectionState.RECONNECTING -> stringResource(Res.string.listen_together_reconnecting)
            connectionState == ListenTogetherConnectionState.ERROR -> stringResource(Res.string.listen_together_error)
            else -> null
        }
    statusText?.let {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (joinRequestPending) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/** Segmented Host | Join switch shown on the join screen. Join is the selected segment. */
@Composable
private fun HostJoinTabs(onSelectHost: () -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(4.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClick = onSelectHost)
                    .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(Res.string.listen_together_host),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(Res.string.listen_together_join_tab),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

/** Lobby code entry drawn as one cell per character; a hidden text field receives the input. */
@Composable
private fun RoomCodeInput(
    value: String,
    onValueChange: (String) -> Unit,
    error: String?,
    large: Boolean = false,
    length: Int = 8,
) {
    var focused by remember { mutableStateOf(false) }
    val label = stringResource(Res.string.listen_together_lobby_code)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done,
                ),
            cursorBrush = SolidColor(Color.Transparent),
            textStyle = TextStyle(color = Color.Transparent),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
                    .semantics { contentDescription = label },
            decorationBox = { innerTextField ->
                Box {
                    Box(modifier = Modifier.size(1.dp).alpha(0f)) { innerTextField() }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (large) 8.dp else 6.dp),
                    ) {
                        repeat(length) { index ->
                            val isActive = focused && index == value.length.coerceAtMost(length - 1)
                            val borderColor =
                                when {
                                    error != null -> MaterialTheme.colorScheme.error
                                    isActive || index < value.length -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                            Box(
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .height(if (large) 60.dp else 52.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isActive) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                                        ).border(if (isActive) 2.dp else 1.dp, borderColor, RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = value.getOrNull(index)?.toString().orEmpty(),
                                    style =
                                        if (large) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
            },
        )
        error?.let { ErrorText(it) }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp),
    )
}

@Composable
private fun ListenTogetherRoomScreen(
    manager: ListenTogetherManager,
    roomState: RoomState,
    role: ListenTogetherRoomRole,
    connectionState: ListenTogetherConnectionState,
    pendingJoinRequests: List<ListenTogetherJoinRequest>,
    pendingSuggestions: List<ListenTogetherSuggestion>,
    onNavigateBack: (() -> Unit)?,
    onNavigateToSettings: () -> Unit,
    onCopyText: (label: String, text: String) -> Unit,
    bottomInset: Dp,
) {
    val isHost = role == ListenTogetherRoomRole.HOST
    val copyLinkLabel = stringResource(Res.string.listen_together_copy_link)
    val copyCodeLabel = stringResource(Res.string.listen_together_copy_code)
    val hostLabel = stringResource(Res.string.listen_together_host)
    val users = roomState.users.ifEmpty { listOf(UserInfo(roomState.hostId, hostLabel, true)) }
    val status =
        when (connectionState) {
            ListenTogetherConnectionState.CONNECTING -> stringResource(Res.string.scrobble_connecting)
            ListenTogetherConnectionState.RECONNECTING -> stringResource(Res.string.listen_together_reconnecting)
            ListenTogetherConnectionState.ERROR -> stringResource(Res.string.listen_together_error)
            ListenTogetherConnectionState.DISCONNECTED -> stringResource(Res.string.listen_together_disconnected)
            else -> stringResource(Res.string.listen_together_connected)
        }

    ListenTogetherScaffold(
        onNavigateBack = onNavigateBack,
        title = stringResource(Res.string.listen_together_room),
        actions = {
            IconButton(onClick = { manager.roomLink()?.let { onCopyText(copyLinkLabel, it) } }) {
                Icon(MetrolistIcons.Outlined.Share, contentDescription = copyLinkLabel)
            }
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            contentPadding =
                PaddingValues(
                    start = ListenTogetherScreenPadding,
                    end = ListenTogetherScreenPadding,
                    top = 8.dp,
                    bottom = 24.dp + bottomInset,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                RoomCodeCard(
                    roomCode = roomState.roomCode,
                    onCopyCode = { onCopyText(copyCodeLabel, roomState.roomCode) },
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.listen_together_connected_users) + " \u00b7 " + users.size,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        status,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            item {
                ConnectedUsersCard(
                    users = users,
                    hostId = roomState.hostId,
                    isHost = isHost,
                    currentUserId = manager.userId.collectAsState().value,
                    onKick = manager::kickUser,
                    onBlock = manager::blockUser,
                )
            }
            if (isHost && pendingJoinRequests.isNotEmpty()) {
                item {
                    SectionTitle(stringResource(Res.string.listen_together_pending_users))
                }
                items(pendingJoinRequests, key = { it.userId }) { request ->
                    PendingJoinRequestRow(
                        request = request,
                        onApprove = { manager.approveJoin(request.userId) },
                        onReject = { manager.rejectJoin(request.userId) },
                    )
                }
            }
            if (isHost && pendingSuggestions.isNotEmpty()) {
                item {
                    SectionTitle(stringResource(Res.string.listen_together_pending_suggestions))
                }
                items(pendingSuggestions, key = { it.id }) { suggestion ->
                    PendingSuggestionRow(
                        suggestion = suggestion,
                        onApprove = { manager.approveSuggestion(suggestion.id) },
                        onReject = { manager.rejectSuggestion(suggestion.id) },
                    )
                }
            }
            roomState.currentTrack?.let { track ->
                item {
                    NowPlayingCard(track = track, positionMs = roomState.position)
                }
            }
            item {
                LeaveRoomButton(
                    isHost = isHost,
                    onClick = manager::leaveRoom,
                )
            }
            item {
                SettingsNavigationCard(onClick = onNavigateToSettings)
            }
        }
    }
}

@Composable
private fun NowPlayingCard(
    track: TrackInfo,
    positionMs: Long,
) {
    val progress = if (track.duration > 0) (positionMs.toFloat() / track.duration).coerceIn(0f, 1f) else 0f
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(Res.string.listen_together_now_playing),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

@Composable
private fun LeaveRoomButton(
    isHost: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(top = 8.dp),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                contentColor = MaterialTheme.colorScheme.error,
            ),
    ) {
        Text(
            text = stringResource(if (isHost) Res.string.listen_together_end_session else Res.string.listen_together_leave),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListenTogetherScaffold(
    onNavigateBack: (() -> Unit)?,
    title: String,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val navigationIcon: @Composable () -> Unit = {
        if (onNavigateBack != null) {
            IconButton(onClick = onNavigateBack) {
                Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
            }
        }
    }
    val colors =
        TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.SemiBold) },
                navigationIcon = navigationIcon,
                actions = actions,
                colors = colors,
                scrollBehavior = scrollBehavior,
            )
        },
        content = content,
    )
}

@Composable
private fun SettingsNavigationCard(onClick: () -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = MetrolistIcons.Outlined.Settings,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = stringResource(Res.string.listen_together_settings_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RoomCodeCard(
    roomCode: String,
    onCopyCode: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(Res.string.listen_together_room_code),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = roomCode.chunked(4).joinToString(" "),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.sp,
                color = MaterialTheme.colorScheme.primary,
            )
            OutlinedButton(onClick = onCopyCode, modifier = Modifier.heightIn(min = 40.dp)) {
                Text(stringResource(Res.string.listen_together_copy_code))
            }
        }
    }
}

@Composable
private fun ConnectedUsersCard(
    users: List<UserInfo>,
    hostId: String,
    isHost: Boolean,
    currentUserId: String?,
    onKick: (String) -> Unit,
    onBlock: (UserInfo) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        users.forEach { user ->
            ConnectedUserAvatar(
                user = user,
                isHost = user.userId == hostId,
                showKick = isHost && user.userId != currentUserId,
                onKick = { onKick(user.userId) },
                onBlock = { onBlock(user) },
            )
        }
    }
}

@Composable
private fun ConnectedUserAvatar(
    user: UserInfo,
    isHost: Boolean,
    showKick: Boolean,
    onKick: () -> Unit,
    onBlock: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable { menuExpanded = true }
                .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box {
            Box(
                modifier =
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (user.isConnected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    user.username
                        .firstOrNull()
                        ?.uppercaseChar()
                        ?.toString()
                        .orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color =
                        if (user.isConnected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                )
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                if (showKick) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.kick_user)) },
                        leadingIcon = { Icon(MetrolistIcons.AutoMirrored.Filled.Logout, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onKick()
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.block)) },
                    leadingIcon = { Icon(MetrolistIcons.Outlined.Block, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onBlock()
                    },
                )
            }
        }
        Text(user.username, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        when {
            isHost -> {
                Text(
                    stringResource(Res.string.listen_together_host),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier =
                        Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }

            user.isConnected -> {
                Text(
                    stringResource(Res.string.listen_together_listening),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            else -> {
                Text(
                    stringResource(Res.string.listen_together_disconnected),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PendingJoinRequestRow(
    request: ListenTogetherJoinRequest,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    PendingActionRow(
        leading = { AvatarLetter(request.username) },
        title = request.username,
        subtitle = null,
        onApprove = onApprove,
        onReject = onReject,
    )
}

@Composable
private fun PendingSuggestionRow(
    suggestion: ListenTogetherSuggestion,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    PendingActionRow(
        leading = { TrackThumb(suggestion.trackInfo) },
        title = suggestion.trackInfo.title,
        subtitle = suggestion.trackInfo.artist,
        onApprove = onApprove,
        onReject = onReject,
    )
}

@Composable
private fun PendingActionRow(
    leading: @Composable () -> Unit,
    title: String,
    subtitle: String?,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = GroupShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            leading()
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                subtitle?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onApprove) {
                Icon(MetrolistIcons.Filled.Check, contentDescription = stringResource(Res.string.approve))
            }
            IconButton(onClick = onReject) {
                Icon(MetrolistIcons.Filled.Close, contentDescription = stringResource(Res.string.reject))
            }
        }
    }
}

@Composable
private fun AvatarLetter(text: String) {
    Box(
        modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text
                .firstOrNull()
                ?.uppercaseChar()
                ?.toString()
                .orEmpty(),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun TrackThumb(trackInfo: TrackInfo) {
    Box(
        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            trackInfo.title
                .firstOrNull()
                ?.uppercaseChar()
                ?.toString()
                .orEmpty(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ServerRow(
    server: ListenTogetherServer,
    selected: Boolean,
    onClick: () -> Unit,
    onRemove: (() -> Unit)?,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(modifier = Modifier.weight(1f)) {
            Text(server.name, style = MaterialTheme.typography.titleMedium)
            Text(
                "${server.location} - ${server.operator}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                server.url,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        onRemove?.let {
            IconButton(onClick = it) {
                Icon(
                    MetrolistIcons.Default.Delete,
                    contentDescription = stringResource(Res.string.remove_server),
                )
            }
        }
    }
}

@Composable
private fun ListenTogetherTextDialog(
    title: String,
    label: String,
    value: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember(value) { mutableStateOf(value) }
    var error by remember(value) { mutableStateOf<String?>(null) }
    val requiredError = stringResource(Res.string.required)
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        error = null
                    },
                    label = { Text(label) },
                    isError = error != null,
                    supportingText =
                        error?.let {
                            {
                                Text(
                                    text = it,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                )
                            }
                        },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
                    Button(
                        onClick = {
                            if (text.isBlank()) {
                                error = requiredError
                            } else {
                                onConfirm(text.trim())
                            }
                        },
                    ) { Text(confirmText) }
                }
            }
        }
    }
}

@Composable
private fun ListenTogetherUnavailable(
    onNavigateBack: (() -> Unit)?,
    bottomInset: Dp,
) {
    SettingsSubScreen(
        title = stringResource(Res.string.listen_together),
        onNavigateBack = onNavigateBack,
        bottomInset = bottomInset,
    ) {
        SettingsSubScreenGroup {
            Text(stringResource(Res.string.listen_together_not_configured), modifier = Modifier.padding(24.dp))
        }
    }
}

@Composable
private fun ListenTogetherEvents(
    manager: ListenTogetherManager,
    onMessage: (message: String, isFailure: Boolean) -> Unit,
) {
    val messages =
        mapOf(
            ListenTogetherText.CONNECTION_FAILED to stringResource(Res.string.scrobble_connection_failed),
            ListenTogetherText.ROOM_CREATED to stringResource(Res.string.listen_together_log_room_created),
            ListenTogetherText.JOINED_ROOM to stringResource(Res.string.listen_together_log_joined_room),
            ListenTogetherText.JOIN_REJECTED to stringResource(Res.string.listen_together_log_join_rejected),
            ListenTogetherText.KICKED to stringResource(Res.string.listen_together_log_kicked_from_room),
            ListenTogetherText.SERVER_ERROR to stringResource(Res.string.listen_together_log_server_error),
            ListenTogetherText.BLOCKED_BY_HOST to stringResource(Res.string.listen_together_blocked_by_host),
            ListenTogetherText.BUFFER_WAIT to stringResource(Res.string.listen_together_log_waiting_for_buffers),
            ListenTogetherText.HOST_CHANGED to stringResource(Res.string.listen_together_log_host_changed),
            ListenTogetherText.USER_JOINED to stringResource(Res.string.listen_together_log_user_joined),
            ListenTogetherText.USER_LEFT to stringResource(Res.string.listen_together_log_user_left),
            ListenTogetherText.RECONNECTED to stringResource(Res.string.listen_together_log_reconnected_to_room),
            ListenTogetherText.SUGGESTION_RECEIVED to stringResource(Res.string.listen_together_log_suggestion_received),
        )
    val roomCode =
        manager.roomState
            .collectAsState()
            .value
            ?.roomCode
    val roomCreatedMessage = roomCode?.let { stringResource(Res.string.listen_together_room_created, it) }
    val blockedByHostMessage = stringResource(Res.string.listen_together_blocked_by_host)
    val userIsBlockedMessage = stringResource(Res.string.listen_together_you_are_blocked)
    val currentMessages by rememberUpdatedState(messages)
    val currentRoomCreatedMessage by rememberUpdatedState(roomCreatedMessage)
    val currentBlockedByHostMessage by rememberUpdatedState(blockedByHostMessage)
    val currentUserIsBlockedMessage by rememberUpdatedState(userIsBlockedMessage)
    val currentOnMessage by rememberUpdatedState(onMessage)

    LaunchedEffect(manager) {
        manager.events.collect { event ->
            when (event) {
                is ListenTogetherEvent.Notice -> {
                    currentOnMessage(
                        if (event.key == ListenTogetherText.ROOM_CREATED) {
                            currentRoomCreatedMessage ?: currentMessages.getValue(event.key)
                        } else {
                            currentMessages.getValue(event.key)
                        },
                        false,
                    )
                }

                is ListenTogetherEvent.Failure -> {
                    val message =
                        when (event.reason) {
                            RejectionReasons.BLOCKED_BY_HOST -> currentBlockedByHostMessage
                            RejectionReasons.USER_IS_BLOCKED -> currentUserIsBlockedMessage
                            else -> currentMessages.getValue(event.key)
                        }
                    currentOnMessage(message, true)
                }

                is ListenTogetherEvent.Reconnecting -> {
                    return@collect
                }
            }
        }
    }
}

private fun List<ListenTogetherLogEntry>.toShareText(): String =
    joinToString(separator = "\n") { entry ->
        buildString {
            append(entry.timestamp)
            append(" - ")
            append(entry.level.name)
            append(": ")
            append(entry.message)
        }
    }
