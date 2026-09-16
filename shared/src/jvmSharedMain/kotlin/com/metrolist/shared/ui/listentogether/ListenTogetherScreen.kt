package com.metrolist.shared.ui.listentogether

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.metrolist.shared.deviceconnect.DcRoomConnectionState
import com.metrolist.shared.deviceconnect.DcRoomRole
import com.metrolist.shared.deviceconnect.DcRoomSetting
import com.metrolist.shared.deviceconnect.DcSyncState
import com.metrolist.shared.deviceconnect.DeviceConnectPlaybackCoordinator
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
import com.metrolist.shared.generated.resources.device_connect_sync_active
import com.metrolist.shared.generated.resources.device_connect_title
import com.metrolist.shared.generated.resources.general
import com.metrolist.shared.generated.resources.invalid_room_code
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
import com.metrolist.shared.generated.resources.listen_together_disconnected
import com.metrolist.shared.generated.resources.listen_together_end_session
import com.metrolist.shared.generated.resources.listen_together_entry_subtitle
import com.metrolist.shared.generated.resources.listen_together_error
import com.metrolist.shared.generated.resources.listen_together_host
import com.metrolist.shared.generated.resources.listen_together_how_it_works
import com.metrolist.shared.generated.resources.listen_together_how_it_works_body
import com.metrolist.shared.generated.resources.listen_together_how_it_works_bullets
import com.metrolist.shared.generated.resources.listen_together_join_room_title
import com.metrolist.shared.generated.resources.listen_together_leave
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
import com.metrolist.shared.generated.resources.listen_together_pending_suggestions
import com.metrolist.shared.generated.resources.listen_together_pending_users
import com.metrolist.shared.generated.resources.listen_together_reconnecting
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
private val RoomCodeCardRadius = RoundedCornerShape(20.dp)
private val TextFieldRadius = RoundedCornerShape(4.dp)
private val PendingButtonInnerRadius = 5.dp
private val PendingButtonOuterRadius = 20.dp
private val ListenTogetherScreenPadding = 16.dp

@Composable
fun ListenTogetherScreen(
    manager: ListenTogetherManager?,
    deviceConnect: DeviceConnectPlaybackCoordinator,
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

    val deviceConnectState by deviceConnect.state.collectAsState()
    val isDeviceConnectFollower = deviceConnect.isFollowing
    val activeDeviceConnectGroup = deviceConnectState.takeIf { it.sessionId != null }
    val deviceConnectGroup = activeDeviceConnectGroup?.takeIf { isDeviceConnectFollower }
    val groupRoomState =
        activeDeviceConnectGroup?.takeIf {
            (isDeviceConnectFollower || !isInRoom) &&
                (
                    it.roomRole != DcRoomRole.NONE || it.roomCode != null ||
                        (
                            it.roomConnectionState != DcRoomConnectionState.DISCONNECTED &&
                                it.roomConnectionState != DcRoomConnectionState.ERROR
                        )
                )
        }
    if (!isDeviceConnectFollower) ListenTogetherEvents(manager, onEventMessage)

    if (groupRoomState != null) {
        DeviceConnectListenTogetherScreen(
            state = groupRoomState,
            onNavigateBack = onNavigateBack,
            onNavigateToSettings = onNavigateToSettings,
            onCopyText = onCopyText,
            onLeaveRoom = { deviceConnect.leaveRoom() },
            bottomInset = bottomInset,
        )
    } else if (isInRoom && roomState != null) {
        ListenTogetherRoomScreen(
            manager = manager,
            roomState = roomState!!,
            role = role,
            pendingJoinRequests = pendingJoinRequests,
            pendingSuggestions = pendingSuggestions,
            onNavigateBack = onNavigateBack,
            onNavigateToSettings = onNavigateToSettings,
            onCopyText = onCopyText,
            onLeaveRoom =
                if (activeDeviceConnectGroup == null) {
                    null
                } else {
                    { deviceConnect.leaveRoom() }
                },
            bottomInset = bottomInset,
        )
    } else {
        ListenTogetherCreateJoinScreen(
            username = username,
            roomCode = roomCode,
            connectionState = deviceConnectGroup?.roomConnectionState ?: connectionState,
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
                } else if (activeDeviceConnectGroup != null) {
                    deviceConnect.createRoom(username, serverUrl)
                } else {
                    manager.createRoom()
                }
            },
            onJoinRoom = {
                if (username.isBlank()) {
                    usernameError = usernameRequired
                } else if (roomCode.length == 8) {
                    if (activeDeviceConnectGroup != null) {
                        deviceConnect.joinRoom(roomCode, username, serverUrl)
                    } else {
                        manager.joinRoom(roomCode)
                    }
                } else {
                    roomCodeError = invalidRoomCode
                }
            },
            onNavigateBack = onNavigateBack,
            onNavigateToSettings = onNavigateToSettings,
            bottomInset = bottomInset,
        )
    }

    if (deviceConnectGroup == null && isInRoom && pendingQueueImport != null) {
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
private fun DeviceConnectListenTogetherScreen(
    state: DcSyncState,
    onNavigateBack: (() -> Unit)?,
    onNavigateToSettings: () -> Unit,
    onCopyText: (label: String, text: String) -> Unit,
    onLeaveRoom: () -> Unit,
    bottomInset: Dp,
) {
    val copyCodeLabel = stringResource(Res.string.listen_together_copy_code)
    val status =
        when (state.roomConnectionState) {
            DcRoomConnectionState.CONNECTING -> stringResource(Res.string.scrobble_connecting)
            DcRoomConnectionState.CONNECTED -> stringResource(Res.string.listen_together_connected)
            DcRoomConnectionState.RECONNECTING -> stringResource(Res.string.listen_together_reconnecting)
            DcRoomConnectionState.ERROR -> stringResource(Res.string.listen_together_error)
            DcRoomConnectionState.DISCONNECTED -> stringResource(Res.string.listen_together_disconnected)
        }

    ListenTogetherScaffold(onNavigateBack = onNavigateBack) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            contentPadding =
                PaddingValues(
                    start = ListenTogetherScreenPadding,
                    end = ListenTogetherScreenPadding,
                    top = 88.dp,
                    bottom = 24.dp + bottomInset,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                ListenTogetherHero(
                    title = stringResource(Res.string.listen_together),
                    subtitle = stringResource(Res.string.device_connect_title),
                )
            }
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoomCodeCardRadius,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(stringResource(Res.string.device_connect_sync_active), style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
            state.roomCode?.let { roomCode ->
                item {
                    RoomCodeCard(
                        roomCode = roomCode,
                        onCopyLink = null,
                        onCopyCode = { onCopyText(copyCodeLabel, roomCode) },
                    )
                }
            }
            item {
                LeaveRoomButton(
                    isHost = state.roomRole == DcRoomRole.HOST,
                    onClick = onLeaveRoom,
                )
            }
            item {
                SettingsNavigationCard(onClick = onNavigateToSettings)
            }
        }
    }
}

@Composable
fun ListenTogetherSettingsScreen(
    manager: ListenTogetherManager?,
    deviceConnect: DeviceConnectPlaybackCoordinator,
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
    val deviceConnectState by deviceConnect.state.collectAsState()
    val groupSettings = deviceConnectState.takeIf { it.sessionId != null }?.roomSettings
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
                        checked = groupSettings?.autoApproveJoins ?: autoApproveJoinRequests,
                        onCheckedChange = { enabled ->
                            if (groupSettings == null) {
                                manager.setAutoApproveJoinRequests(enabled)
                            } else {
                                deviceConnect.setRoomSetting(DcRoomSetting.AUTO_APPROVE_JOINS, enabled)
                            }
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(Res.string.listen_together_auto_approval_suggestions),
                        description = stringResource(Res.string.listen_together_auto_approval_suggestions_desc),
                        checked = groupSettings?.autoApproveSuggestions ?: autoApproveSongSuggestions,
                        onCheckedChange = { enabled ->
                            if (groupSettings == null) {
                                manager.setAutoApproveSongSuggestions(enabled)
                            } else {
                                deviceConnect.setRoomSetting(DcRoomSetting.AUTO_APPROVE_SUGGESTIONS, enabled)
                            }
                        },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(Res.string.listen_together_sync_volume),
                        description = stringResource(Res.string.listen_together_sync_volume_desc),
                        checked = groupSettings?.syncHostVolume ?: syncHostVolume,
                        onCheckedChange = { enabled ->
                            if (groupSettings == null) {
                                manager.setSyncHostVolume(enabled)
                            } else {
                                deviceConnect.setRoomSetting(DcRoomSetting.SYNC_HOST_VOLUME, enabled)
                            }
                        },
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
            servers.forEach { server ->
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
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 96.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Box(
                    modifier = Modifier.size(136.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Outlined.Block,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = stringResource(Res.string.listen_together_no_blocked_users),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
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
                    modifier = Modifier.weight(1f).height(64.dp),
                    shape = ButtonRadius,
                ) {
                    Icon(MetrolistIcons.Outlined.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(Res.string.listen_together_share_logs))
                }
            }
            val logsLabel = stringResource(Res.string.listen_together_logs)
            IconButton(
                onClick = { onCopyText(logsLabel, logText) },
                modifier = Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Icon(MetrolistIcons.Default.ContentCopy, contentDescription = stringResource(Res.string.copy_logs))
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
            shape = RoundedCornerShape(4.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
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

    ListenTogetherScaffold(onNavigateBack = onNavigateBack) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            contentPadding =
                PaddingValues(
                    start = ListenTogetherScreenPadding,
                    end = ListenTogetherScreenPadding,
                    top = 88.dp,
                    bottom = 24.dp + bottomInset,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                ListenTogetherHero(
                    title = stringResource(Res.string.listen_together),
                    subtitle = stringResource(Res.string.listen_together_entry_subtitle),
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ListenTogetherTextField(
                        value = username,
                        onValueChange = onUsernameChange,
                        label = stringResource(Res.string.username),
                        error = usernameError,
                        onClear = { onUsernameChange("") },
                    )
                    ListenTogetherTextField(
                        value = roomCode,
                        onValueChange = onRoomCodeChange,
                        label = stringResource(Res.string.listen_together_lobby_code),
                        error = roomCodeError,
                        onClear = { onRoomCodeChange("") },
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = onJoinRoom,
                            enabled = !isConnecting && !joinRequestPending,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                            shape = ButtonRadius,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            colors = ButtonDefaults.buttonColors(disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            Text(
                                text = stringResource(Res.string.listen_together_join_room_title),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Button(
                            onClick = onCreateRoom,
                            enabled = !isConnecting && !joinRequestPending,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                            shape = ButtonRadius,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.listen_together_create_room_title),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    val statusText =
                        when {
                            joinRequestPending -> {
                                stringResource(Res.string.listen_together_waiting_for_approval)
                            }

                            connectionState == ListenTogetherConnectionState.CONNECTING -> {
                                stringResource(Res.string.scrobble_connecting)
                            }

                            connectionState == ListenTogetherConnectionState.RECONNECTING -> {
                                stringResource(
                                    Res.string.listen_together_reconnecting,
                                )
                            }

                            connectionState == ListenTogetherConnectionState.ERROR -> {
                                stringResource(Res.string.listen_together_error)
                            }

                            else -> {
                                null
                            }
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
            }
            item {
                SettingsNavigationCard(onClick = onNavigateToSettings)
            }
        }
    }
}

@Composable
private fun ListenTogetherHero(
    title: String,
    subtitle: String,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.SemiBold,
        )
        Icon(
            imageVector = MetrolistIcons.Outlined.Info,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ListenTogetherTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String? = null,
    onClear: () -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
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
        shape = TextFieldRadius,
        colors =
            OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
        trailingIcon = {
            if (value.isNotBlank()) {
                IconButton(onClick = onClear) {
                    Icon(MetrolistIcons.Outlined.Close, contentDescription = stringResource(Res.string.clear))
                }
            }
        },
    )
}

@Composable
private fun ListenTogetherRoomScreen(
    manager: ListenTogetherManager,
    roomState: RoomState,
    role: ListenTogetherRoomRole,
    pendingJoinRequests: List<ListenTogetherJoinRequest>,
    pendingSuggestions: List<ListenTogetherSuggestion>,
    onNavigateBack: (() -> Unit)?,
    onNavigateToSettings: () -> Unit,
    onCopyText: (label: String, text: String) -> Unit,
    onLeaveRoom: (() -> Unit)?,
    bottomInset: Dp,
) {
    val isHost = role == ListenTogetherRoomRole.HOST
    val copyLinkLabel = stringResource(Res.string.listen_together_copy_link)
    val copyCodeLabel = stringResource(Res.string.listen_together_copy_code)

    ListenTogetherScaffold(onNavigateBack = onNavigateBack) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            contentPadding =
                PaddingValues(
                    start = ListenTogetherScreenPadding,
                    end = ListenTogetherScreenPadding,
                    top = 88.dp,
                    bottom = 24.dp + bottomInset,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    text = stringResource(Res.string.listen_together),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            item {
                RoomCodeCard(
                    roomCode = roomState.roomCode,
                    onCopyLink = { manager.roomLink()?.let { onCopyText(copyLinkLabel, it) } },
                    onCopyCode = { onCopyText(copyCodeLabel, roomState.roomCode) },
                )
            }
            item {
                Text(
                    text = stringResource(Res.string.listen_together_connected_users),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            item {
                ConnectedUsersCard(
                    users =
                        roomState.users.ifEmpty {
                            listOf(UserInfo(roomState.hostId, stringResource(Res.string.listen_together_host), true))
                        },
                    hostId = roomState.hostId,
                    isHost = isHost,
                    currentUserId = manager.userId.collectAsState().value,
                    onKick = manager::kickUser,
                    onBlock = manager::blockUser,
                )
            }
            if (isHost && pendingJoinRequests.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(Res.string.listen_together_pending_users),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleMedium,
                    )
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
                    Text(
                        text = stringResource(Res.string.listen_together_pending_suggestions),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                items(pendingSuggestions, key = { it.id }) { suggestion ->
                    PendingSuggestionRow(
                        suggestion = suggestion,
                        onApprove = { manager.approveSuggestion(suggestion.id) },
                        onReject = { manager.rejectSuggestion(suggestion.id) },
                    )
                }
            }
            item {
                LeaveRoomButton(
                    isHost = isHost,
                    onClick = onLeaveRoom ?: manager::leaveRoom,
                )
            }
            item {
                SettingsNavigationCard(onClick = onNavigateToSettings)
            }
        }
    }
}

@Composable
private fun LeaveRoomButton(
    isHost: Boolean,
    onClick: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Button(
            onClick = onClick,
            modifier = Modifier.widthIn(max = 320.dp).height(56.dp).padding(top = 8.dp),
            shape = ButtonRadius,
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
        ) {
            Icon(MetrolistIcons.AutoMirrored.Filled.Logout, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(if (isHost) Res.string.listen_together_end_session else Res.string.listen_together_leave),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListenTogetherScaffold(
    onNavigateBack: (() -> Unit)?,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    if (onNavigateBack != null) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
                        }
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
            )
        },
        content = content,
    )
}

@Composable
private fun SettingsNavigationCard(onClick: () -> Unit) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoomCodeCardRadius,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(stringResource(Res.string.settings), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(Res.string.listen_together_settings_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RoomCodeCard(
    roomCode: String,
    onCopyLink: (() -> Unit)?,
    onCopyCode: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoomCodeCardRadius,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.listen_together_room_code), style = MaterialTheme.typography.titleMedium)
                Text(
                    roomCode.chunked(2).joinToString(""),
                    style = MaterialTheme.typography.headlineMedium,
                    letterSpacing = MaterialTheme.typography.headlineMedium.letterSpacing,
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                onCopyLink?.let {
                    Button(
                        onClick = it,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = ButtonRadius,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(MetrolistIcons.Default.Link, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(Res.string.listen_together_copy_link), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Button(
                    onClick = onCopyCode,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = ButtonRadius,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Icon(MetrolistIcons.Default.ContentCopy, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(Res.string.listen_together_copy_code), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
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
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoomCodeCardRadius,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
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
    Column(
        modifier = Modifier.width(72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier =
                Modifier
                    .size(65.dp)
                    .clip(CircleShape)
                    .background(
                        if (user.isConnected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    ).clickable { menuExpanded = true },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                user.username
                    .firstOrNull()
                    ?.uppercaseChar()
                    ?.toString()
                    .orEmpty(),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                Text(
                    user.username,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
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
        Text(user.username, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
        if (isHost) {
            Text(
                stringResource(Res.string.listen_together_host),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 63.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                Modifier
                    .weight(
                        1f,
                    ).fillMaxSize()
                    .clip(
                        RoundedCornerShape(
                            topStart = 20.dp,
                            bottomStart = 20.dp,
                            topEnd = PendingButtonInnerRadius,
                            bottomEnd = PendingButtonInnerRadius,
                        ),
                    ).background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            leading()
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                subtitle?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        PendingButton(
            onClick = onApprove,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            shape = RoundedCornerShape(PendingButtonInnerRadius),
        ) {
            Icon(MetrolistIcons.Filled.Check, contentDescription = stringResource(Res.string.approve))
        }
        Spacer(modifier = Modifier.width(4.dp))
        PendingButton(
            onClick = onReject,
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
            shape =
                RoundedCornerShape(
                    topStart = PendingButtonInnerRadius,
                    bottomStart = PendingButtonInnerRadius,
                    topEnd = PendingButtonOuterRadius,
                    bottomEnd = PendingButtonOuterRadius,
                ),
        ) {
            Icon(MetrolistIcons.Filled.Close, contentDescription = stringResource(Res.string.reject))
        }
    }
}

@Composable
private fun PendingButton(
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    shape: RoundedCornerShape,
    content: @Composable () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = Modifier.size(52.dp),
        shape = shape,
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor),
    ) {
        content()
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
                    shape = TextFieldRadius,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.primary),
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.End,
                ) {
                    TextButton(onClick = onDismiss, shape = ButtonRadius) { Text(stringResource(Res.string.cancel)) }
                    Button(
                        onClick = {
                            if (text.isBlank()) {
                                error = requiredError
                            } else {
                                onConfirm(text.trim())
                            }
                        },
                        shape = ButtonRadius,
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
