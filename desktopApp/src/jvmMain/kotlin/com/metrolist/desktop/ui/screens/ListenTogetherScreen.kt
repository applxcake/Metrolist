/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialShapes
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
import androidx.compose.material3.toShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add_to_queue
import com.metrolist.shared.generated.resources.album_optional
import com.metrolist.shared.generated.resources.approve
import com.metrolist.shared.generated.resources.artist
import com.metrolist.shared.generated.resources.auto_join_disabled_for_device
import com.metrolist.shared.generated.resources.auto_join_enabled_for_device
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.copy
import com.metrolist.shared.generated.resources.copy_code
import com.metrolist.shared.generated.resources.create_room
import com.metrolist.shared.generated.resources.join_paired_room
import com.metrolist.shared.generated.resources.join_room
import com.metrolist.shared.generated.resources.kick
import com.metrolist.shared.generated.resources.kick_user_confirm
import com.metrolist.shared.generated.resources.kick_user_desc
import com.metrolist.shared.generated.resources.leave
import com.metrolist.shared.generated.resources.leave_room
import com.metrolist.shared.generated.resources.leave_room_confirm
import com.metrolist.shared.generated.resources.now_playing
import com.metrolist.shared.generated.resources.pair_this_room
import com.metrolist.shared.generated.resources.paired_devices
import com.metrolist.shared.generated.resources.paired_room_save_hint
import com.metrolist.shared.generated.resources.paired_room_saved_autojoin_off
import com.metrolist.shared.generated.resources.paired_room_saved_autojoin_on
import com.metrolist.shared.generated.resources.reconnect
import com.metrolist.shared.generated.resources.reject
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.room_code
import com.metrolist.shared.generated.resources.room_code_hint
import com.metrolist.shared.generated.resources.saved_as_paired_room
import com.metrolist.shared.generated.resources.saved_room_with_code
import com.metrolist.shared.generated.resources.suggest
import com.metrolist.shared.generated.resources.suggest_track
import com.metrolist.shared.generated.resources.suggested_by_user
import com.metrolist.shared.generated.resources.track_title
import com.metrolist.shared.generated.resources.tray_paused
import com.metrolist.shared.generated.resources.tray_playing
import com.metrolist.shared.generated.resources.username
import com.metrolist.shared.generated.resources.wants_to_join
import com.metrolist.shared.listentogether.ListenTogetherConnectionState
import com.metrolist.shared.listentogether.ListenTogetherJoinRequest
import com.metrolist.shared.listentogether.ListenTogetherManager
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.listentogether.ListenTogetherSuggestion
import com.metrolist.shared.listentogether.network.RoomState
import com.metrolist.shared.listentogether.network.TrackInfo
import com.metrolist.shared.listentogether.network.UserInfo
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.MdSpacing
import com.metrolist.shared.utils.formatDuration
import org.jetbrains.compose.resources.stringResource

@Composable
fun ListenTogetherScreen(manager: ListenTogetherManager) {
    val connectionState by manager.connectionState.collectAsState()
    val roomState by manager.roomState.collectAsState()
    val isInRoom by manager.isInRoom.collectAsState()
    val role by manager.role.collectAsState()
    val isHost = role == ListenTogetherRoomRole.HOST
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

            PrimaryTabRow(
                selectedTabIndex = selectedNav,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurface,
                divider = {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                },
            ) {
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
                        selectedContentColor = MaterialTheme.colorScheme.primary,
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        icon = {
                            if (hasBadge) {
                                BadgedBox(
                                    badge = {
                                        Badge {
                                            Text(badgeCount.toString(), style = MaterialTheme.typography.labelSmall)
                                        }
                                    },
                                ) { Icon(item.icon, contentDescription = item.label, modifier = Modifier.size(20.dp)) }
                            } else {
                                Icon(item.icon, contentDescription = item.label, modifier = Modifier.size(20.dp))
                            }
                        },
                        text = {
                            Text(
                                item.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (selectedNav == index) FontWeight.Bold else FontWeight.Medium,
                            )
                        },
                    )
                }
            }

            AnimatedContent(
                targetState = selectedNav,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { navIndex ->
                Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize()) {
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
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = {
                Text(
                    stringResource(Res.string.leave_room),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = { Text(stringResource(Res.string.leave_room_confirm), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(
                    onClick = {
                        manager.leaveRoom()
                        showLeaveDialog = false
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(Res.string.leave)) }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDialog = false }, shape = CircleShape) { Text(stringResource(Res.string.cancel)) }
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
    connectionState: ListenTogetherConnectionState,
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

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().padding(MdSpacing.md),
        contentAlignment = Alignment.Center,
    ) {
        val wide = maxWidth >= 960.dp

        if (wide) {
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 1040.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MdSpacing.xl),
            ) {
                ListenTogetherHero(
                    wide = true,
                    modifier = Modifier.weight(0.42f),
                )
                ListenTogetherForm(
                    manager = manager,
                    connectionState = connectionState,
                    username = username,
                    onUsernameChange = { username = it },
                    roomCode = roomCode,
                    onRoomCodeChange = { roomCode = it },
                    usernameValid = usernameValid,
                    roomCodeValid = roomCodeValid,
                    pairedRoomCode = pairedRoomCode,
                    autoJoinPairedRoom = autoJoinPairedRoom,
                    showHeading = false,
                    modifier = Modifier.weight(0.58f),
                )
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
            ) {
                ListenTogetherHero(wide = false)
                ListenTogetherForm(
                    manager = manager,
                    connectionState = connectionState,
                    username = username,
                    onUsernameChange = { username = it },
                    roomCode = roomCode,
                    onRoomCodeChange = { roomCode = it },
                    usernameValid = usernameValid,
                    roomCodeValid = roomCodeValid,
                    pairedRoomCode = pairedRoomCode,
                    autoJoinPairedRoom = autoJoinPairedRoom,
                    showHeading = true,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ListenTogetherHero(
    wide: Boolean,
    modifier: Modifier = Modifier,
) {
    val heroScale = remember { Animatable(0.86f) }
    LaunchedEffect(Unit) {
        heroScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioLowBouncy),
        )
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
    ) {
        Surface(
            modifier =
                Modifier
                    .size(if (wide) 104.dp else 72.dp)
                    .graphicsLayer {
                        scaleX = heroScale.value
                        scaleY = heroScale.value
                    },
            shape = MaterialShapes.Cookie9Sided.toShape(),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Icon(
                MetrolistIcons.Default.Headphones,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(if (wide) 26.dp else 18.dp),
            )
        }

        if (wide) {
            Text(
                "Listen Together",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                "Listen to music with friends in real-time",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 320.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ListenTogetherForm(
    manager: ListenTogetherManager,
    connectionState: ListenTogetherConnectionState,
    username: String,
    onUsernameChange: (String) -> Unit,
    roomCode: String,
    onRoomCodeChange: (String) -> Unit,
    usernameValid: Boolean,
    roomCodeValid: Boolean,
    pairedRoomCode: String,
    autoJoinPairedRoom: Boolean,
    showHeading: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
    ) {
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(MdSpacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MdSpacing.md),
            ) {
                if (showHeading) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(MdSpacing.xxs),
                    ) {
                        Text(
                            "Listen Together",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Text(
                            "Listen to music with friends in real-time",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        onUsernameChange(it)
                        manager.setUsername(it)
                    },
                    label = { Text(stringResource(Res.string.username)) },
                    leadingIcon = {
                        Icon(
                            MetrolistIcons.Outlined.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = connectionState != ListenTogetherConnectionState.CONNECTING,
                    isError = username.isNotEmpty() && !usernameValid,
                    shape = MaterialTheme.shapes.medium,
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                )

                OutlinedTextField(
                    value = roomCode,
                    onValueChange = {
                        val filtered = it.filter { c -> c.isLetterOrDigit() }.take(8)
                        onRoomCodeChange(filtered.uppercase())
                    },
                    label = { Text(stringResource(Res.string.room_code)) },
                    leadingIcon = {
                        Icon(
                            MetrolistIcons.Default.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = usernameValid,
                    isError = roomCode.isNotEmpty() && !roomCodeValid,
                    supportingText =
                        if (roomCode.isEmpty() || roomCodeValid) {
                            null
                        } else {
                            { Text(stringResource(Res.string.room_code_hint)) }
                        },
                    shape = MaterialTheme.shapes.medium,
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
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
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(MdSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                        ) {
                            Text(
                                stringResource(Res.string.paired_devices),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                stringResource(Res.string.saved_room_with_code, pairedRoomCode),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                if (autoJoinPairedRoom) {
                                    stringResource(Res.string.auto_join_enabled_for_device)
                                } else {
                                    stringResource(Res.string.auto_join_disabled_for_device)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val compactActions = maxWidth < 340.dp
                                if (compactActions) {
                                    Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                                        FilledTonalButton(
                                            onClick = {
                                                onRoomCodeChange(pairedRoomCode)
                                                if (usernameValid && pairedRoomCode.length == 8) manager.joinRoom(pairedRoomCode)
                                            },
                                            enabled =
                                                usernameValid && pairedRoomCode.length == 8 &&
                                                    connectionState != ListenTogetherConnectionState.CONNECTING,
                                            modifier = Modifier.fillMaxWidth(),
                                            shapes = ButtonDefaults.shapes(),
                                        ) { Text(stringResource(Res.string.join_paired_room)) }
                                        OutlinedButton(
                                            onClick = { AppState.copyToClipboard(pairedRoomCode) },
                                            modifier = Modifier.fillMaxWidth(),
                                            shapes = ButtonDefaults.shapes(),
                                        ) { Text(stringResource(Res.string.copy)) }
                                    }
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                                        FilledTonalButton(
                                            onClick = {
                                                onRoomCodeChange(pairedRoomCode)
                                                if (usernameValid && pairedRoomCode.length == 8) manager.joinRoom(pairedRoomCode)
                                            },
                                            enabled =
                                                usernameValid && pairedRoomCode.length == 8 &&
                                                    connectionState != ListenTogetherConnectionState.CONNECTING,
                                            shapes = ButtonDefaults.shapes(),
                                        ) {
                                            Icon(
                                                MetrolistIcons.Default.Link,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(MdSpacing.xs))
                                            Text(stringResource(Res.string.join_paired_room))
                                        }
                                        OutlinedButton(
                                            onClick = { AppState.copyToClipboard(pairedRoomCode) },
                                            shapes = ButtonDefaults.shapes(),
                                        ) {
                                            Icon(
                                                MetrolistIcons.Default.ContentCopy,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(MdSpacing.xs))
                                            Text(stringResource(Res.string.copy))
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
                        Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                            Button(
                                onClick = { if (usernameValid) manager.createRoom() },
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                enabled = usernameValid && connectionState != ListenTogetherConnectionState.CONNECTING,
                                shapes = ButtonDefaults.shapes(),
                            ) { Text(stringResource(Res.string.create_room)) }
                            Button(
                                onClick = { if (roomCodeValid && usernameValid) manager.joinRoom(roomCode) },
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                enabled = roomCodeValid && usernameValid && connectionState != ListenTogetherConnectionState.CONNECTING,
                                shapes = ButtonDefaults.shapes(),
                            ) { Text(stringResource(Res.string.join_room)) }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(MdSpacing.sm)) {
                            Button(
                                onClick = { if (usernameValid) manager.createRoom() },
                                modifier = Modifier.weight(1f).height(52.dp),
                                enabled = usernameValid && connectionState != ListenTogetherConnectionState.CONNECTING,
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Icon(MetrolistIcons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(MdSpacing.xs))
                                Text(stringResource(Res.string.create_room))
                            }

                            Button(
                                onClick = {
                                    if (roomCodeValid && usernameValid) manager.joinRoom(roomCode)
                                },
                                modifier = Modifier.weight(1f).height(52.dp),
                                enabled = roomCodeValid && usernameValid && connectionState != ListenTogetherConnectionState.CONNECTING,
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Icon(MetrolistIcons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(MdSpacing.xs))
                                Text(stringResource(Res.string.join_room))
                            }
                        }
                    }
                }
            }
        }

        ListenTogetherConnectionStatus(
            connectionState = connectionState,
            onRetry = { manager.forceReconnect() },
        )
    }
}

@Composable
private fun ListenTogetherConnectionStatus(
    connectionState: ListenTogetherConnectionState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = connectionState,
        modifier = modifier.fillMaxWidth(),
        transitionSpec = {
            (
                fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                    slideInVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { it / 6 }
            ) togetherWith
                (
                    fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                        slideOutVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { -it / 6 }
                )
        },
        label = "lt-connection-status",
    ) { state ->
        when (state) {
            ListenTogetherConnectionState.CONNECTING -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    ContainedLoadingIndicator()
                    Text(
                        "Connecting...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            ListenTogetherConnectionState.ERROR -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.xxs),
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                    ) {
                        Icon(MetrolistIcons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            "Connection failed. Please try again.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    TextButton(onClick = onRetry, shape = CircleShape) { Text(stringResource(Res.string.retry)) }
                }
            }

            else -> {}
        }
    }
}

// ── Room Tab ────────────────────────────────────────────────────────────

@Composable
private fun RoomSection(
    manager: ListenTogetherManager,
    roomState: RoomState?,
    connectionState: ListenTogetherConnectionState,
    isHost: Boolean,
    onShowLeaveDialog: () -> Unit,
) {
    val pairedRoomCode by manager.pairedRoomCode.collectAsState()
    val autoJoinPairedRoom by manager.autoJoinPairedRoom.collectAsState()
    val playerPosition by PlayerState.player.currentPosition.collectAsState(0L)
    var showSuggestDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        RoomHeaderCard(
            roomState = roomState,
            connectionState = connectionState,
            onCopyCode = {
                manager.copyRoomCode()?.let(AppState::copyToClipboard)
            },
            onLeaveRoom = onShowLeaveDialog,
            onReconnect = { manager.forceReconnect() },
        )

        roomState?.roomCode?.let { roomCode ->
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        stringResource(Res.string.paired_devices),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        if (pairedRoomCode == roomCode) {
                            if (autoJoinPairedRoom) {
                                stringResource(Res.string.paired_room_saved_autojoin_on)
                            } else {
                                stringResource(Res.string.paired_room_saved_autojoin_off)
                            }
                        } else {
                            stringResource(Res.string.paired_room_save_hint)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AssistChip(
                            onClick = {
                                manager.setPairedRoomCode(roomCode)
                                manager.setAutoJoinPairedRoom(true)
                            },
                            label = {
                                Text(
                                    if (pairedRoomCode ==
                                        roomCode
                                    ) {
                                        stringResource(Res.string.saved_as_paired_room)
                                    } else {
                                        stringResource(Res.string.pair_this_room)
                                    },
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    if (pairedRoomCode == roomCode) MetrolistIcons.Default.Check else MetrolistIcons.Default.Link,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            shape = CircleShape,
                            colors =
                                AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                ),
                        )
                        OutlinedButton(
                            onClick = { AppState.copyToClipboard(roomCode) },
                            shape = CircleShape,
                        ) {
                            Icon(MetrolistIcons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(Res.string.copy_code))
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxSize().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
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
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SectionLabel("Queue (${roomState?.queue?.size ?: 0})")

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    if (roomState?.queue.isNullOrEmpty()) {
                        item {
                            OutlinedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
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
                                modifier = Modifier.fillMaxWidth().height(44.dp),
                                shape = CircleShape,
                            ) {
                                Icon(MetrolistIcons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(Res.string.suggest_track))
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

// ── Room Header Card ───────────────────────────────────────────────────

@Composable
private fun RoomHeaderCard(
    roomState: RoomState?,
    connectionState: ListenTogetherConnectionState,
    onCopyCode: () -> Unit,
    onLeaveRoom: () -> Unit,
    onReconnect: () -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors =
            CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Listen Together",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f),
                ) {
                    IconButton(onClick = onLeaveRoom, modifier = Modifier.size(36.dp)) {
                        Icon(
                            MetrolistIcons.Default.Close,
                            contentDescription = stringResource(Res.string.leave_room),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.6f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val statusColor =
                        when (connectionState) {
                            ListenTogetherConnectionState.CONNECTED -> Color(0xFF4CAF50)

                            ListenTogetherConnectionState.CONNECTING,
                            ListenTogetherConnectionState.RECONNECTING,
                            -> MaterialTheme.colorScheme.secondary

                            else -> MaterialTheme.colorScheme.error
                        }
                    val statusText =
                        when (connectionState) {
                            ListenTogetherConnectionState.CONNECTED -> "Connected"
                            ListenTogetherConnectionState.CONNECTING -> "Connecting..."
                            ListenTogetherConnectionState.RECONNECTING -> "Reconnecting..."
                            ListenTogetherConnectionState.DISCONNECTED -> "Disconnected"
                            ListenTogetherConnectionState.ERROR -> "Connection Error"
                        }

                    Box(Modifier.size(8.dp).clip(CircleShape).background(statusColor))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        statusText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))
            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        "ROOM CODE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                        letterSpacing = 1.5.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = roomState?.roomCode ?: "",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        letterSpacing = 6.sp,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onCopyCode,
                        shape = CircleShape,
                        colors =
                            ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        border = ButtonDefaults.outlinedButtonBorder(enabled = true),
                    ) {
                        Icon(MetrolistIcons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(Res.string.copy_code))
                    }

                    if (
                        connectionState == ListenTogetherConnectionState.ERROR ||
                        connectionState == ListenTogetherConnectionState.DISCONNECTED
                    ) {
                        Button(
                            onClick = onReconnect,
                            shape = CircleShape,
                        ) {
                            Text(stringResource(Res.string.reconnect))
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
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                AsyncImage(
                    url = track.thumbnail ?: "",
                    modifier = Modifier.size(76.dp).clip(MaterialTheme.shapes.large),
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(Res.string.now_playing).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 1.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        track.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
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
                    shape = CircleShape,
                    color =
                        if (isPlaying) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                ) {
                    Icon(
                        if (isPlaying) MetrolistIcons.Rounded.PlayArrow else MetrolistIcons.Rounded.Pause,
                        contentDescription =
                            if (isPlaying) {
                                stringResource(
                                    Res.string.tray_playing,
                                )
                            } else {
                                stringResource(Res.string.tray_paused)
                            },
                        tint =
                            if (isPlaying) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        modifier = Modifier.size(36.dp).padding(8.dp),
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
                        .height(6.dp)
                        .clip(MaterialTheme.shapes.extraSmall),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    formatDuration(position),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    formatDuration(track.duration),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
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
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(36.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    MetrolistIcons.Outlined.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "No track playing",
                    style = MaterialTheme.typography.titleMedium,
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
    pendingJoinRequests: List<ListenTogetherJoinRequest>,
    pendingSuggestions: List<ListenTogetherSuggestion>,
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
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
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
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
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
        fontWeight = FontWeight.Bold,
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
        shape = MaterialTheme.shapes.large,
        colors =
            CardDefaults.outlinedCardColors(
                containerColor =
                    if (isCurrentUser) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
            ),
        border =
            if (isCurrentUser) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            } else {
                CardDefaults.outlinedCardBorder()
            },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(44.dp)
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
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${user.username}${if (isCurrentUser) " (You)" else ""}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (isHostUser) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = CircleShape,
                        ) {
                            Text(
                                "HOST",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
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
                    modifier = Modifier.size(36.dp),
                    shape = CircleShape,
                ) {
                    Icon(
                        MetrolistIcons.Default.Close,
                        contentDescription = stringResource(Res.string.kick),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    if (showKickDialog) {
        AlertDialog(
            onDismissRequest = { showKickDialog = false },
            title = {
                Text(
                    stringResource(Res.string.kick_user_confirm, user.username),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = { Text(stringResource(Res.string.kick_user_desc), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(
                    onClick = {
                        onKick()
                        showKickDialog = false
                    },
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                        ),
                    shape = CircleShape,
                ) { Text(stringResource(Res.string.kick)) }
            },
            dismissButton = {
                TextButton(onClick = { showKickDialog = false }, shape = CircleShape) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }
}

@Composable
private fun JoinRequestCard(
    request: ListenTogetherJoinRequest,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    MetrolistIcons.Outlined.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(request.username, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(Res.string.wants_to_join),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(
                    onClick = onReject,
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                    modifier = Modifier.size(36.dp),
                    shape = CircleShape,
                ) {
                    Icon(
                        MetrolistIcons.Default.Close,
                        contentDescription = stringResource(Res.string.reject),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
                FilledIconButton(
                    onClick = onApprove,
                    modifier = Modifier.size(36.dp),
                    shape = CircleShape,
                ) {
                    Icon(
                        MetrolistIcons.Default.Check,
                        contentDescription = stringResource(Res.string.approve),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SuggestionCard(
    suggestion: ListenTogetherSuggestion,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(44.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    MetrolistIcons.Default.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    suggestion.trackInfo.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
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
                        stringResource(Res.string.suggested_by_user, suggestion.fromUsername),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(
                    onClick = onReject,
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                    modifier = Modifier.size(36.dp),
                    shape = CircleShape,
                ) {
                    Icon(
                        MetrolistIcons.Default.Close,
                        contentDescription = stringResource(Res.string.reject),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
                FilledIconButton(
                    onClick = onApprove,
                    modifier = Modifier.size(36.dp),
                    shape = CircleShape,
                ) {
                    Icon(
                        MetrolistIcons.Default.PlayArrow,
                        contentDescription = stringResource(Res.string.add_to_queue),
                        modifier = Modifier.size(18.dp),
                    )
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(Res.string.suggest_track),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(Res.string.track_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text(stringResource(Res.string.artist)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                )
                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text(stringResource(Res.string.album_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors =
                        OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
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
                shape = CircleShape,
            ) { Text(stringResource(Res.string.suggest)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) { Text(stringResource(Res.string.cancel)) }
        },
    )
}

@Composable
private fun QueueItemRow(track: TrackInfo) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                url = track.thumbnail ?: "",
                modifier = Modifier.size(44.dp).clip(MaterialTheme.shapes.small),
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    track.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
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
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
