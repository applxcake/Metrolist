/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.desktop.listentogether.ConnectionState
import com.metrolist.desktop.listentogether.JoinRequest
import com.metrolist.desktop.listentogether.ListenTogetherManager
import com.metrolist.desktop.listentogether.Suggestion
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.shared.listentogether.network.RoomState
import com.metrolist.shared.listentogether.network.TrackInfo
import com.metrolist.shared.listentogether.network.UserInfo
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.utils.formatDuration

@Composable
fun ListenTogetherScreen(manager: ListenTogetherManager) {
    val connectionState by manager.connectionState.collectAsState()
    val roomState by manager.roomState.collectAsState()
    val isInRoom by manager.isInRoom.collectAsState()
    val isHost by manager.isHost.collectAsState()
    val pendingJoinRequests by manager.pendingJoinRequests.collectAsState()
    val pendingSuggestions by manager.pendingSuggestions.collectAsState()
    val savedUsername by manager.username.collectAsState()

    var showLeaveDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (savedUsername.isBlank()) {
            manager.setUsername("User_${(System.currentTimeMillis() % 10000).toString().padStart(4, '0')}")
        }
    }

    if (!isInRoom) {
        ListenTogetherWelcomeScreen(
            manager = manager,
            connectionState = connectionState,
        )
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            val navItems =
                buildList {
                    add(NavItem.Room)
                    add(NavItem.Users)
                    if (isHost) add(NavItem.Requests)
                }
            var selectedNav by remember { mutableIntStateOf(0) }

            PrimaryTabRow(selectedTabIndex = selectedNav) {
                navItems.forEachIndexed { index, item ->
                    val hasBadge =
                        when (item) {
                            NavItem.Requests -> pendingJoinRequests.isNotEmpty() || pendingSuggestions.isNotEmpty()
                            else -> false
                        }
                    val badgeCount =
                        when (item) {
                            NavItem.Requests -> (pendingJoinRequests.size + pendingSuggestions.size)
                            else -> 0
                        }

                    Tab(
                        selected = selectedNav == index,
                        onClick = { selectedNav = index },
                        icon = {
                            if (hasBadge) {
                                BadgedBox(
                                    badge = { Badge { Text(badgeCount.toString()) } },
                                ) { Icon(item.icon, contentDescription = item.label) }
                            } else {
                                Icon(item.icon, contentDescription = item.label)
                            }
                        },
                        text = { Text(item.label) },
                    )
                }
            }

            AnimatedContent(
                targetState = selectedNav,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { navIndex ->
                Box(contentAlignment = Alignment.TopCenter) {
                    when (navItems.getOrNull(navIndex)) {
                        NavItem.Room -> {
                            RoomSection(
                                manager = manager,
                                roomState = roomState,
                                connectionState = connectionState,
                                isHost = isHost,
                                onShowLeaveDialog = { showLeaveDialog = true },
                            )
                        }

                        NavItem.Users -> {
                            UsersSection(
                                roomState = roomState,
                                isHost = isHost,
                                currentUserId = manager.userId.value,
                                onKickUser = { manager.kickUser(it) },
                            )
                        }

                        NavItem.Requests -> {
                            RequestsSection(
                                manager = manager,
                                pendingJoinRequests = pendingJoinRequests,
                                pendingSuggestions = pendingSuggestions,
                            )
                        }

                        null -> {}
                    }
                }
            }
        }
    }

    if (showLeaveDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = { Text("Leave Room") },
            text = { Text("Are you sure you want to leave this Listen Together session?") },
            confirmButton = {
                Button(onClick = {
                    manager.leaveRoom()
                    showLeaveDialog = false
                }) { Text("Leave") }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDialog = false }) { Text("Cancel") }
            },
        )
    }
}

private enum class NavItem(
    val icon: ImageVector,
    val label: String,
) {
    Room(MetrolistIcons.Default.Headphones, "Room"),
    Users(MetrolistIcons.Outlined.Group, "Users"),
    Requests(MetrolistIcons.Default.PersonAdd, "Requests"),
}

// ── Welcome / Join Screen ──────────────────────────────────────────────

@Composable
private fun ListenTogetherWelcomeScreen(
    manager: ListenTogetherManager,
    connectionState: ConnectionState,
) {
    val savedUsername by manager.username.collectAsState()
    val pairedRoomCode by manager.pairedRoomCode.collectAsState()
    val autoJoinPairedRoom by manager.autoJoinPairedRoom.collectAsState()
    var username by remember { mutableStateOf(savedUsername) }
    var roomCode by remember { mutableStateOf("") }

    LaunchedEffect(savedUsername) {
        if (savedUsername.isNotBlank() && username.isBlank()) {
            username = savedUsername
        }
    }

    val usernameValid = username.isNotBlank()
    val roomCodeValid = roomCode.length == 8

    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(80.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors =
                                            listOf(
                                                MaterialTheme.colorScheme.primaryContainer,
                                                MaterialTheme.colorScheme.secondaryContainer,
                                            ),
                                    ),
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            MetrolistIcons.Default.Headphones,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }

                    Text(
                        "Listen Together",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )

                    Text(
                        "Listen to music with friends in real-time",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    HorizontalDivider()

                    OutlinedTextField(
                        value = username,
                        onValueChange = {
                            username = it
                            manager.setUsername(it)
                        },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = connectionState != ConnectionState.CONNECTING,
                        isError = username.isNotEmpty() && !usernameValid,
                        shape = RoundedCornerShape(12.dp),
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                    )

                    OutlinedTextField(
                        value = roomCode,
                        onValueChange = {
                            val filtered = it.filter { it.isLetterOrDigit() }.take(8)
                            roomCode = filtered.uppercase()
                        },
                        label = { Text("Room Code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = usernameValid,
                        isError = roomCode.isNotEmpty() && !roomCodeValid,
                        supportingText =
                            if (roomCode.isEmpty() || roomCodeValid) {
                                null
                            } else {
                                { Text("Room codes contain 8 characters") }
                            },
                        shape = RoundedCornerShape(12.dp),
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                        keyboardOptions =
                            KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Done,
                            ),
                        keyboardActions =
                            KeyboardActions(
                                onDone = {
                                    if (roomCodeValid && usernameValid) {
                                        manager.joinRoom(roomCode)
                                    }
                                },
                            ),
                    )

                    if (pairedRoomCode.isNotBlank()) {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    "Paired devices",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    "Saved room: $pairedRoomCode",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    if (autoJoinPairedRoom) "Auto-join is enabled for this device." else "Auto-join is disabled for this device.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                    val compactActions = maxWidth < 340.dp
                                    if (compactActions) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FilledTonalButton(
                                                onClick = {
                                                    roomCode = pairedRoomCode
                                                    if (usernameValid && pairedRoomCode.length == 8) manager.joinRoom(pairedRoomCode)
                                                },
                                                enabled =
                                                    usernameValid && pairedRoomCode.length == 8 &&
                                                        connectionState != ConnectionState.CONNECTING,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) { Text("Join paired room") }
                                            OutlinedButton(
                                                onClick = { AppState.copyToClipboard(pairedRoomCode) },
                                                modifier = Modifier.fillMaxWidth(),
                                            ) { Text("Copy") }
                                        }
                                    } else {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FilledTonalButton(
                                                onClick = {
                                                    roomCode = pairedRoomCode
                                                    if (usernameValid && pairedRoomCode.length == 8) manager.joinRoom(pairedRoomCode)
                                                },
                                                enabled =
                                                    usernameValid && pairedRoomCode.length == 8 &&
                                                        connectionState != ConnectionState.CONNECTING,
                                                shape = RoundedCornerShape(10.dp),
                                            ) {
                                                Icon(
                                                    MetrolistIcons.Default.Link,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Join paired room")
                                            }
                                            OutlinedButton(
                                                onClick = { AppState.copyToClipboard(pairedRoomCode) },
                                                shape = RoundedCornerShape(10.dp),
                                            ) {
                                                Icon(
                                                    MetrolistIcons.Default.ContentCopy,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Copy")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val compactActions = maxWidth < 340.dp
                        if (compactActions) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { if (usernameValid) manager.createRoom() },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = usernameValid && connectionState != ConnectionState.CONNECTING,
                                ) { Text("Create Room") }
                                Button(
                                    onClick = { if (roomCodeValid && usernameValid) manager.joinRoom(roomCode) },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = roomCodeValid && usernameValid && connectionState != ConnectionState.CONNECTING,
                                ) { Text("Join Room") }
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button(
                                    onClick = { if (usernameValid) manager.createRoom() },
                                    modifier = Modifier.weight(1f),
                                    enabled = usernameValid && connectionState != ConnectionState.CONNECTING,
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(MetrolistIcons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Create Room")
                                }

                                Button(
                                    onClick = {
                                        if (roomCodeValid && usernameValid) manager.joinRoom(roomCode)
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = roomCodeValid && usernameValid && connectionState != ConnectionState.CONNECTING,
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(MetrolistIcons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Join Room")
                                }
                            }
                        }
                    }
                }
            }

            when (connectionState) {
                ConnectionState.CONNECTING -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.width(160.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    ) {
                        ContainedLoadingIndicator()
                        Text(
                            "Connecting...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                ConnectionState.ERROR -> {
                    Row(
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(MetrolistIcons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            "Connection failed. Please try again.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { manager.forceReconnect() }) { Text("Retry") }
                }

                else -> {}
            }
        }
    }
}

// ── Room Tab ────────────────────────────────────────────────────────────

@Composable
private fun RoomSection(
    manager: ListenTogetherManager,
    roomState: RoomState?,
    connectionState: ConnectionState,
    isHost: Boolean,
    onShowLeaveDialog: () -> Unit,
) {
    val pairedRoomCode by manager.pairedRoomCode.collectAsState()
    val autoJoinPairedRoom by manager.autoJoinPairedRoom.collectAsState()
    val playerPosition by PlayerState.player.currentPosition.collectAsState(0L)
    var showSuggestDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RoomHeaderCard(
            roomState = roomState,
            connectionState = connectionState,
            onCopyCode = {
                manager.copyRoomCode(roomState?.roomCode ?: "")
            },
            onLeaveRoom = onShowLeaveDialog,
            onReconnect = { manager.forceReconnect() },
        )

        roomState?.roomCode?.let { roomCode ->
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "Paired devices",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (pairedRoomCode == roomCode) {
                            if (autoJoinPairedRoom) "This room is saved for paired-device auto-join." else "This room is saved, but auto-join is currently off."
                        } else {
                            "Save this room if you want your other devices to reconnect to the same shared playback session."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AssistChip(
                            onClick = {
                                manager.setPairedRoomCode(roomCode)
                                manager.setAutoJoinPairedRoom(true)
                            },
                            label = { Text(if (pairedRoomCode == roomCode) "Saved as paired room" else "Pair this room") },
                            leadingIcon = {
                                Icon(
                                    if (pairedRoomCode == roomCode) MetrolistIcons.Default.Check else MetrolistIcons.Default.Link,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                        )
                        OutlinedButton(
                            onClick = { manager.copyRoomCode(roomCode) },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(MetrolistIcons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy code")
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxSize().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionLabel("Now Playing")

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val currentTrack = roomState?.currentTrack
                    if (currentTrack != null) {
                        val liveId = PlayerState.currentTrack?.id
                        val effectivePosition = if (liveId != null && liveId == currentTrack.id) playerPosition else roomState.position
                        CurrentTrackCard(
                            track = currentTrack,
                            isPlaying = roomState.isPlaying,
                            position = effectivePosition,
                        )
                    } else {
                        EmptyTrackCard()
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionLabel("Queue (${roomState?.queue?.size ?: 0})")

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    if (roomState?.queue.isNullOrEmpty()) {
                        item {
                            OutlinedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "Queue is empty",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        items(roomState.queue) { track ->
                            QueueItemRow(track)
                        }
                    }

                    if (!isHost) {
                        item {
                            FilledTonalButton(
                                onClick = { showSuggestDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(MetrolistIcons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Suggest a Track")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSuggestDialog) {
        SuggestTrackDialog(
            onDismiss = { showSuggestDialog = false },
            onSuggest = { track ->
                manager.suggestTrack(track)
                showSuggestDialog = false
            },
        )
    }
}

// ── Room Header ─────────────────────────────────────────────────────────

@Composable
private fun RoomHeaderCard(
    roomState: RoomState?,
    connectionState: ConnectionState,
    onCopyCode: () -> Unit,
    onLeaveRoom: () -> Unit,
    onReconnect: () -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors =
            CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Listen Together",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }

                IconButton(onClick = onLeaveRoom) {
                    Icon(
                        MetrolistIcons.Default.Close,
                        contentDescription = "Leave Room",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                val statusColor =
                    when (connectionState) {
                        ConnectionState.CONNECTED -> Color(0xFF4CAF50)
                        ConnectionState.CONNECTING, ConnectionState.RECONNECTING -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.error
                    }
                val statusText =
                    when (connectionState) {
                        ConnectionState.CONNECTED -> "Connected"
                        ConnectionState.CONNECTING -> "Connecting..."
                        ConnectionState.RECONNECTING -> "Reconnecting..."
                        ConnectionState.DISCONNECTED -> "Disconnected"
                        ConnectionState.ERROR -> "Connection Error"
                    }

                Box(Modifier.size(8.dp).clip(CircleShape).background(statusColor))
                Spacer(Modifier.width(6.dp))
                Text(
                    statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                )
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))
            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        "Room Code",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = roomState?.roomCode ?: "",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        letterSpacing = 6.sp,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onCopyCode,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(MetrolistIcons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Code")
                    }

                    if (connectionState == ConnectionState.ERROR || connectionState == ConnectionState.DISCONNECTED) {
                        Button(
                            onClick = onReconnect,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Reconnect")
                        }
                    }
                }
            }
        }
    }
}

// ── Current Track ───────────────────────────────────────────────────────

@Composable
private fun CurrentTrackCard(
    track: TrackInfo,
    isPlaying: Boolean,
    position: Long,
) {
    val progress = if (track.duration > 0) (position.toFloat() / track.duration).coerceIn(0f, 1f) else 0f

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                AsyncImage(
                    url = track.thumbnail ?: "",
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)),
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Now Playing",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        track.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    track.album?.let { album ->
                        Text(
                            album,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color =
                        if (isPlaying) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                ) {
                    Icon(
                        if (isPlaying) MetrolistIcons.Rounded.PlayArrow else MetrolistIcons.Rounded.Pause,
                        contentDescription = if (isPlaying) "Playing" else "Paused",
                        tint =
                            if (isPlaying) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        modifier = Modifier.size(32.dp).padding(6.dp),
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            LinearProgressIndicator(
                progress = { progress },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    formatDuration(position),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    formatDuration(track.duration),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyTrackCard() {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    MetrolistIcons.Outlined.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "No track playing",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ── Users Tab ───────────────────────────────────────────────────────────

@Composable
private fun UsersSection(
    roomState: RoomState?,
    isHost: Boolean,
    currentUserId: String?,
    onKickUser: (String) -> Unit,
) {
    val users = roomState?.users ?: emptyList()
    val hostId = roomState?.hostId

    LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 800.dp).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            SectionLabel("Users (${users.size})")
        }

        items(users) { user ->
            UserCard(
                user = user,
                isHostUser = user.userId == hostId,
                isCurrentUser = user.userId == currentUserId,
                canKick = isHost && user.userId != currentUserId,
                onKick = { onKickUser(user.userId) },
            )
        }
    }
}

// ── Requests Tab ────────────────────────────────────────────────────────

@Composable
private fun RequestsSection(
    manager: ListenTogetherManager,
    pendingJoinRequests: List<JoinRequest>,
    pendingSuggestions: List<Suggestion>,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 800.dp).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            SectionLabel("Join Requests (${pendingJoinRequests.size})")
        }

        if (pendingJoinRequests.isEmpty()) {
            item {
                OutlinedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "No pending requests",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(pendingJoinRequests) { request ->
                JoinRequestCard(
                    request = request,
                    onApprove = { manager.approveJoin(request.userId) },
                    onReject = { manager.rejectJoin(request.userId) },
                )
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            SectionLabel("Suggestions (${pendingSuggestions.size})")
        }

        if (pendingSuggestions.isEmpty()) {
            item {
                OutlinedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "No pending suggestions",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(pendingSuggestions) { suggestion ->
                SuggestionCard(
                    suggestion = suggestion,
                    onApprove = { manager.approveSuggestion(suggestion.id) },
                    onReject = { manager.rejectSuggestion(suggestion.id) },
                )
            }
        }
    }
}

// ── Shared Components ───────────────────────────────────────────────────

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun UserCard(
    user: UserInfo,
    isHostUser: Boolean,
    isCurrentUser: Boolean,
    canKick: Boolean,
    onKick: () -> Unit,
) {
    var showKickDialog by remember { mutableStateOf(false) }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors =
            CardDefaults.outlinedCardColors(
                containerColor =
                    if (isCurrentUser) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (isHostUser) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (isHostUser) MetrolistIcons.Default.Star else MetrolistIcons.Outlined.Person,
                    contentDescription = null,
                    tint =
                        if (isHostUser) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "${user.username}${if (isCurrentUser) " (You)" else ""}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    if (isHostUser) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(4.dp),
                        ) {
                            Text(
                                "HOST",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                if (!user.isConnected) {
                    Text(
                        "Disconnected",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            if (canKick) {
                FilledTonalIconButton(
                    onClick = { showKickDialog = true },
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        MetrolistIcons.Default.Close,
                        contentDescription = "Kick",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }

    if (showKickDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showKickDialog = false },
            title = { Text("Kick ${user.username}?") },
            text = { Text("This user will be removed from the room.") },
            confirmButton = {
                Button(
                    onClick = {
                        onKick()
                        showKickDialog = false
                    },
                    colors =
                        androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                        ),
                ) { Text("Kick") }
            },
            dismissButton = {
                TextButton(onClick = { showKickDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun JoinRequestCard(
    request: JoinRequest,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    MetrolistIcons.Outlined.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(request.username, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text("Wants to join", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilledTonalIconButton(
                    onClick = onReject,
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        MetrolistIcons.Default.Close,
                        contentDescription = "Reject",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
                FilledIconButton(
                    onClick = onApprove,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(MetrolistIcons.Default.Check, contentDescription = "Approve", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun SuggestionCard(
    suggestion: Suggestion,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    MetrolistIcons.Default.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    suggestion.trackInfo.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        suggestion.trackInfo.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        " · by ${suggestion.fromUsername}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilledTonalIconButton(
                    onClick = onReject,
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        MetrolistIcons.Default.Close,
                        contentDescription = "Reject",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
                FilledIconButton(
                    onClick = onApprove,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(MetrolistIcons.Default.PlayArrow, contentDescription = "Add to Queue", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun SuggestTrackDialog(
    onDismiss: () -> Unit,
    onSuggest: (TrackInfo) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("") }
    var album by remember { mutableStateOf("") }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Suggest a Track") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Track Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("Artist") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text("Album (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSuggest(
                        TrackInfo(
                            id = "",
                            title = title,
                            artist = artist,
                            album = album.ifBlank { null },
                            duration = 0L,
                        ),
                    )
                },
                enabled = title.isNotBlank() && artist.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
            ) { Text("Suggest") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun QueueItemRow(track: TrackInfo) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AsyncImage(
                url = track.thumbnail ?: "",
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)),
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    track.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Text(
                formatDuration(track.duration),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
