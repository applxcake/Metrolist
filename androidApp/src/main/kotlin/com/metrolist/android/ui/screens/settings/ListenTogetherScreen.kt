package com.metrolist.android.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.listentogether.listenTogetherText
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.ui.tv.tvVerticalScrollFocus
import com.metrolist.android.utils.startActivitySafely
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

private val ButtonRadius = RoundedCornerShape(100.dp)
private val RoomCodeCardRadius = RoundedCornerShape(20.dp)
private val TextFieldRadius = RoundedCornerShape(4.dp)
private val PendingButtonInnerRadius = 5.dp
private val PendingButtonOuterRadius = 20.dp
private val ListenTogetherScreenPadding = 16.dp

@Composable
fun ListenTogetherScreen(
    onNavigateBack: () -> Unit,
    onNavigateToSettings: () -> Unit,
) {
    val manager = LocalListenTogetherManager.current
    if (manager == null) {
        ListenTogetherUnavailable(onNavigateBack)
        return
    }

    val isInRoom by manager.isInRoom.collectAsState()
    val roomState by manager.roomState.collectAsState()
    val role by manager.role.collectAsState()
    val username by manager.username.collectAsState()
    val connectionState by manager.connectionState.collectAsState()
    val pendingJoinRequests by manager.pendingJoinRequests.collectAsState()
    val pendingSuggestions by manager.pendingSuggestions.collectAsState()
    val pendingQueueImport by manager.pendingQueueImport.collectAsState()
    var roomCode by remember { mutableStateOf("") }
    var usernameError by remember { mutableStateOf<String?>(null) }
    var roomCodeError by remember { mutableStateOf<String?>(null) }
    val usernameRequired = stringResource(R.string.listen_together_username_required)
    val invalidRoomCode = stringResource(R.string.invalid_room_code)

    ListenTogetherEvents(manager)

    if (isInRoom && roomState != null) {
        ListenTogetherRoomScreen(
            manager = manager,
            roomState = roomState!!,
            role = role,
            pendingJoinRequests = pendingJoinRequests,
            pendingSuggestions = pendingSuggestions,
            onNavigateBack = onNavigateBack,
            onNavigateToSettings = onNavigateToSettings,
        )
    } else {
        ListenTogetherCreateJoinScreen(
            username = username,
            roomCode = roomCode,
            connectionState = connectionState,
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
        )
    }

    if (isInRoom && pendingQueueImport != null) {
        val pending = pendingQueueImport!!
        val isHost = role == ListenTogetherRoomRole.HOST
        AlertDialog(
            onDismissRequest = manager::cancelQueueImport,
            title = { Text(stringResource(R.string.listen_together_add_queue_title, pending.title)) },
            text = {
                Text(
                    if (isHost) {
                        pluralStringResource(
                            R.plurals.listen_together_add_tracks_to_queue,
                            pending.songs.size,
                            pending.songs.size,
                        )
                    } else {
                        pluralStringResource(
                            R.plurals.listen_together_suggest_tracks_to_host,
                            pending.songs.size,
                            pending.songs.size,
                        )
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = manager::addPendingQueueImport) {
                    Text(stringResource(if (isHost) R.string.add else R.string.suggest))
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = manager::cancelQueueImport) { Text(stringResource(R.string.cancel)) }
                    TextButton(
                        enabled = isHost,
                        onClick = manager::replaceWithPendingQueueImport,
                    ) { Text(stringResource(R.string.replace)) }
                }
            },
        )
    }
}

@Composable
fun ListenTogetherSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToServer: () -> Unit,
    onNavigateToBlockedUsers: () -> Unit,
    onNavigateToLogs: () -> Unit,
) {
    val manager = LocalListenTogetherManager.current
    if (manager == null) {
        ListenTogetherUnavailable(onNavigateBack)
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
        title = stringResource(R.string.listen_together),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.account),
            items =
                listOf(
                    SettingsSubScreenItem(
                        title = stringResource(R.string.username),
                        description = username.ifBlank { stringResource(R.string.not_set) },
                        onClick = { showUsernameDialog = true },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.listen_together_blocked_users),
                        description =
                            blockedUsers.size.takeIf { it > 0 }?.let {
                                pluralStringResource(R.plurals.listen_together_blocked_users_count, it, it)
                            },
                        onClick = onNavigateToBlockedUsers,
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.general),
            items =
                listOf(
                    SettingsSubScreenItem(
                        title = stringResource(R.string.listen_together_server),
                        description = servers.firstOrNull { it.url == serverUrl }?.let { "${it.name} - ${it.location}" } ?: serverUrl,
                        onClick = onNavigateToServer,
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.listen_together_auto_approval_joins),
                        description = stringResource(R.string.listen_together_auto_approval_joins_desc),
                        checked = autoApproveJoinRequests,
                        onCheckedChange = manager::setAutoApproveJoinRequests,
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.listen_together_auto_approval_suggestions),
                        description = stringResource(R.string.listen_together_auto_approval_suggestions_desc),
                        checked = autoApproveSongSuggestions,
                        onCheckedChange = manager::setAutoApproveSongSuggestions,
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.listen_together_sync_volume),
                        description = stringResource(R.string.listen_together_sync_volume_desc),
                        checked = syncHostVolume,
                        onCheckedChange = manager::setSyncHostVolume,
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.listen_together_logs),
            items =
                listOf(
                    SettingsSubScreenItem(
                        title = stringResource(R.string.listen_together_server),
                        description = servers.firstOrNull { it.url == serverUrl }?.let { "${it.name} - ${it.location}" } ?: serverUrl,
                        onClick = onNavigateToLogs,
                    ),
                ),
        )
    }

    if (showUsernameDialog) {
        ListenTogetherTextDialog(
            title = stringResource(R.string.username),
            label = stringResource(R.string.username),
            value = username,
            confirmText = stringResource(R.string.ok),
            onDismiss = { showUsernameDialog = false },
            onConfirm = {
                manager.setUsername(it)
                showUsernameDialog = false
            },
        )
    }
}

@Composable
fun ListenTogetherServerScreen(onNavigateBack: () -> Unit) {
    val manager = LocalListenTogetherManager.current
    if (manager == null) {
        ListenTogetherUnavailable(onNavigateBack)
        return
    }

    val servers by manager.servers.collectAsState()
    val selectedServerUrl by manager.serverUrl.collectAsState()
    var showCustomServerDialog by remember { mutableStateOf(false) }

    SettingsSubScreen(
        title = stringResource(R.string.listen_together_server),
        onNavigateBack = onNavigateBack,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCustomServerDialog = true },
                shape = ButtonRadius,
                icon = { Icon(MetrolistIcons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.listen_together_add_custom_server)) },
            )
        },
    ) {
        SettingsSubScreenGroup(title = stringResource(R.string.listen_together_servers)) {
            servers.forEach { server ->
                ServerRow(
                    server = server,
                    selected = server.url == selectedServerUrl,
                    onClick = { manager.setServerUrl(server.url) },
                )
            }
        }
    }

    if (showCustomServerDialog) {
        ListenTogetherTextDialog(
            title = stringResource(R.string.listen_together_add_custom_server),
            label = stringResource(R.string.listen_together_server_url),
            value = "",
            confirmText = stringResource(R.string.save),
            onDismiss = { showCustomServerDialog = false },
            onConfirm = {
                manager.addCustomServer(it)
                showCustomServerDialog = false
            },
        )
    }
}

@Composable
fun ListenTogetherBlockedUsersScreen(onNavigateBack: () -> Unit) {
    val manager = LocalListenTogetherManager.current
    if (manager == null) {
        ListenTogetherUnavailable(onNavigateBack)
        return
    }

    val blockedUsers by manager.blockedUsernames.collectAsState()

    SettingsSubScreen(
        title = stringResource(R.string.listen_together_blocked_users),
        onNavigateBack = onNavigateBack,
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
                    text = stringResource(R.string.listen_together_no_blocked_users),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        } else {
            SettingsSubScreenGroup(
                title = stringResource(R.string.listen_together_users),
                items =
                    blockedUsers.sorted().map { username ->
                        SettingsSubScreenItem(
                            title = username,
                            trailingContent = {
                                IconButton(onClick = { manager.unblockUser(username) }) {
                                    Icon(MetrolistIcons.Rounded.LockOpen, contentDescription = stringResource(R.string.unblock))
                                }
                            },
                        )
                    },
            )
        }
    }
}

@Composable
fun ListenTogetherLogsScreen(onNavigateBack: () -> Unit) {
    val manager = LocalListenTogetherManager.current
    if (manager == null) {
        ListenTogetherUnavailable(onNavigateBack)
        return
    }

    val context = LocalContext.current
    val resources = LocalResources.current
    val logs by manager.logs.collectAsState()
    val logText = remember(logs) { logs.toShareText() }
    val logScrollState = rememberScrollState()

    SettingsSubScreen(
        title = stringResource(R.string.listen_together_logs),
        onNavigateBack = onNavigateBack,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { manager.clearLogs() },
                shape = ButtonRadius,
                icon = { Icon(MetrolistIcons.Filled.Close, contentDescription = null) },
                text = { Text(stringResource(R.string.clear)) },
            )
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = {
                    val shareIntent =
                        android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_TEXT, logText)
                        }
                    context.startActivitySafely(
                        android.content.Intent.createChooser(shareIntent, resources.getString(R.string.listen_together_share_logs)),
                    )
                },
                modifier = Modifier.weight(1f).height(64.dp),
                shape = ButtonRadius,
            ) {
                Icon(MetrolistIcons.Outlined.Share, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.listen_together_share_logs))
            }
            IconButton(
                onClick = { context.copyToClipboard(resources.getString(R.string.listen_together_logs), logText) },
                modifier = Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Icon(MetrolistIcons.Default.ContentCopy, contentDescription = stringResource(R.string.copy_logs))
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
            shape = RoundedCornerShape(4.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
        ) {
            Text(
                text = logText.ifBlank { stringResource(R.string.listen_together_no_logs) },
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                        .verticalScroll(logScrollState)
                        .tvVerticalScrollFocus(logScrollState),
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
    usernameError: String?,
    roomCodeError: String?,
    onUsernameChange: (String) -> Unit,
    onRoomCodeChange: (String) -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToSettings: () -> Unit,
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
                    bottom = 24.dp + LocalMiniPlayerBottomInset.current,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                ListenTogetherHero(
                    title = stringResource(R.string.listen_together),
                    subtitle = stringResource(R.string.listen_together_entry_subtitle),
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ListenTogetherTextField(
                        value = username,
                        onValueChange = onUsernameChange,
                        label = stringResource(R.string.username),
                        error = usernameError,
                        onClear = { onUsernameChange("") },
                    )
                    ListenTogetherTextField(
                        value = roomCode,
                        onValueChange = onRoomCodeChange,
                        label = stringResource(R.string.listen_together_lobby_code),
                        error = roomCodeError,
                        onClear = { onRoomCodeChange("") },
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = onJoinRoom,
                            enabled = !isConnecting,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                            shape = ButtonRadius,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            colors = ButtonDefaults.buttonColors(disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            Text(
                                text = stringResource(R.string.listen_together_join_room_title),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Button(
                            onClick = onCreateRoom,
                            enabled = !isConnecting,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                            shape = ButtonRadius,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.listen_together_create_room_title),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    val statusText =
                        when (connectionState) {
                            ListenTogetherConnectionState.CONNECTING -> {
                                stringResource(R.string.listen_together_connecting)
                            }

                            ListenTogetherConnectionState.RECONNECTING -> {
                                stringResource(
                                    R.string.listen_together_reconnecting,
                                )
                            }

                            ListenTogetherConnectionState.ERROR -> {
                                stringResource(R.string.listen_together_error)
                            }

                            else -> {
                                null
                            }
                        }
                    statusText?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier =
                                Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                        )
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
        modifier = Modifier.fillMaxWidth().tvFocusHighlight(TextFieldRadius),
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
                    Icon(MetrolistIcons.Outlined.Close, contentDescription = stringResource(R.string.clear))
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
    onNavigateBack: () -> Unit,
    onNavigateToSettings: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val isHost = role == ListenTogetherRoomRole.HOST

    ListenTogetherScaffold(onNavigateBack = onNavigateBack) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            contentPadding =
                PaddingValues(
                    start = ListenTogetherScreenPadding,
                    end = ListenTogetherScreenPadding,
                    top = 88.dp,
                    bottom = 24.dp + LocalMiniPlayerBottomInset.current,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.listen_together),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            item {
                RoomCodeCard(
                    roomCode = roomState.roomCode,
                    onCopyLink = {
                        manager.roomLink()?.let {
                            context.copyToClipboard(
                                resources.getString(R.string.listen_together_copy_link),
                                it,
                            )
                        }
                    },
                    onCopyCode = { context.copyToClipboard(resources.getString(R.string.listen_together_copy_code), roomState.roomCode) },
                )
            }
            item {
                Text(
                    text = stringResource(R.string.listen_together_connected_users),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            item {
                ConnectedUsersCard(
                    users =
                        roomState.users.ifEmpty {
                            listOf(UserInfo(roomState.hostId, stringResource(R.string.listen_together_host), true))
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
                        text = stringResource(R.string.listen_together_pending_users),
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
                        text = stringResource(R.string.listen_together_pending_suggestions),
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
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Button(
                        onClick = manager::leaveRoom,
                        modifier = Modifier.fillMaxWidth(0.58f).height(100.dp).padding(top = 8.dp),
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
                            text = stringResource(if (isHost) R.string.listen_together_end_session else R.string.listen_together_leave),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            item {
                SettingsNavigationCard(onClick = onNavigateToSettings)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListenTogetherScaffold(
    onNavigateBack: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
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
            Text(stringResource(R.string.settings), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.listen_together_settings_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RoomCodeCard(
    roomCode: String,
    onCopyLink: () -> Unit,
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
                Text(stringResource(R.string.listen_together_room_code), style = MaterialTheme.typography.titleMedium)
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
                Button(
                    onClick = onCopyLink,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = ButtonRadius,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Icon(MetrolistIcons.Default.Link, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.listen_together_copy_link), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onCopyCode,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = ButtonRadius,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Icon(MetrolistIcons.Default.ContentCopy, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.listen_together_copy_code), maxLines = 2, overflow = TextOverflow.Ellipsis)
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
                    ).tvFocusHighlight(CircleShape)
                    .clickable { menuExpanded = true },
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
                        text = { Text(stringResource(R.string.kick_user)) },
                        leadingIcon = { Icon(MetrolistIcons.AutoMirrored.Filled.Logout, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onKick()
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.block)) },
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
                stringResource(R.string.listen_together_host),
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
            Icon(MetrolistIcons.Filled.Check, contentDescription = stringResource(R.string.approve))
        }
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
            Icon(MetrolistIcons.Filled.Close, contentDescription = stringResource(R.string.reject))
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
        modifier = Modifier.width(48.dp).heightIn(min = 63.dp),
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
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .tvFocusHighlight(
                    RoundedCornerShape(12.dp),
                ).clickable(onClick = onClick)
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
    val requiredError = stringResource(R.string.required)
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
                    modifier = Modifier.fillMaxWidth().tvFocusHighlight(TextFieldRadius),
                    singleLine = true,
                    shape = TextFieldRadius,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.primary),
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.End,
                ) {
                    TextButton(onClick = onDismiss, shape = ButtonRadius) { Text(stringResource(R.string.cancel)) }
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
private fun ListenTogetherUnavailable(onNavigateBack: () -> Unit) {
    SettingsSubScreen(
        title = stringResource(R.string.listen_together),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup {
            Text(stringResource(R.string.listen_together_not_configured), modifier = Modifier.padding(24.dp))
        }
    }
}

@Composable
private fun ListenTogetherEvents(manager: ListenTogetherManager) {
    val context = LocalContext.current
    val resources = LocalResources.current
    LaunchedEffect(manager, resources) {
        manager.events.collect { event ->
            when (event) {
                is ListenTogetherEvent.Notice -> {
                    val message =
                        if (event.key == ListenTogetherText.ROOM_CREATED) {
                            manager.roomState.value?.roomCode?.let {
                                resources.getString(R.string.listen_together_room_created, it)
                            } ?: context.listenTogetherText(event.key)
                        } else {
                            context.listenTogetherText(event.key)
                        }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }

                is ListenTogetherEvent.Failure -> {
                    val message =
                        when (event.reason) {
                            RejectionReasons.BLOCKED_BY_HOST -> resources.getString(R.string.listen_together_blocked_by_host)
                            RejectionReasons.USER_IS_BLOCKED -> resources.getString(R.string.listen_together_you_are_blocked)
                            else -> context.listenTogetherText(event.key)
                        }
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                }

                is ListenTogetherEvent.Reconnecting -> {
                    return@collect
                }
            }
        }
    }
}

private fun Context.copyToClipboard(
    label: String,
    text: String,
) {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(this, getString(R.string.copied), Toast.LENGTH_SHORT).show()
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
