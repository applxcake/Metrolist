package com.metrolist.android.ui.screens.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Switch
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.R
import com.metrolist.android.listentogether.AndroidListenTogetherManager

@Composable
fun ListenTogetherScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val manager = LocalListenTogetherManager.current

    if (manager == null) {
        SettingsSubScreen(
            title = stringResource(R.string.listen_together_title),
            onNavigateBack = onNavigateBack,
        ) {
            SettingsSubScreenGroup {
                Text(
                    text = stringResource(R.string.listen_together_not_configured),
                    modifier = Modifier.padding(24.dp),
                )
            }
        }
        return
    }

    val connectionState by manager.connectionState.collectAsState()
    val roomState by manager.roomState.collectAsState()
    val role by manager.role.collectAsState()
    val usernameState by manager.username.collectAsState()
    val serverUrlState by manager.serverUrl.collectAsState()
    val isInRoom by manager.isInRoom.collectAsState()
    val pairedRoomCode by manager.pairedRoomCode.collectAsState()
    val autoJoinPairedRoom by manager.autoJoinPairedRoom.collectAsState()

    var username by remember(usernameState) { mutableStateOf(usernameState) }
    var serverUrl by remember(serverUrlState) { mutableStateOf(serverUrlState) }
    var roomCode by remember { mutableStateOf("") }
    val usernameEmptyMessage = stringResource(R.string.error_username_empty)

    LaunchedEffect(Unit) {
        manager.events.collect { event ->
            when (event) {
                is AndroidListenTogetherManager.Event.ToastMessage -> Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                is AndroidListenTogetherManager.Event.Error -> Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    SettingsSubScreen(
        title = stringResource(R.string.listen_together_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.listen_together_description),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(24.dp))

                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        manager.setUsername(it)
                    },
                    label = { Text(stringResource(R.string.enter_username)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !isInRoom,
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = {
                        serverUrl = it
                        manager.setServerUrl(it)
                    },
                    label = { Text(stringResource(R.string.listen_together_server_url)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !isInRoom,
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (pairedRoomCode.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Paired room: $pairedRoomCode", style = MaterialTheme.typography.bodyMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Auto-join paired room")
                        Switch(
                            checked = autoJoinPairedRoom,
                            onCheckedChange = { manager.setAutoJoinPairedRoom(it) },
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            roomCode = pairedRoomCode
                            if (username.isNotBlank() && pairedRoomCode.length == 8) manager.joinRoom(pairedRoomCode)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Join paired room")
                    }
                }

                if (!isInRoom) {
                    OutlinedTextField(
                        value = roomCode,
                        onValueChange = { roomCode = it.filter { ch -> ch.isLetterOrDigit() }.take(8).uppercase() },
                        label = { Text(stringResource(R.string.enter_room_code)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = {
                                if (username.isBlank()) {
                                    Toast.makeText(context, usernameEmptyMessage, Toast.LENGTH_SHORT).show()
                                } else {
                                    manager.createRoom()
                                }
                            },
                            modifier = Modifier.weight(1f).height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Text(
                                stringResource(R.string.listen_together_create_room),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                if (username.isBlank()) {
                                    Toast.makeText(context, usernameEmptyMessage, Toast.LENGTH_SHORT).show()
                                } else if (roomCode.length == 8) {
                                    manager.joinRoom(roomCode)
                                }
                            },
                            modifier = Modifier.weight(1f).height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Text(
                                stringResource(R.string.listen_together_join_room),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                } else {
                    Text(
                        text = "${stringResource(R.string.listen_together_connected)} · ${role.name.lowercase().replaceFirstChar { it.uppercase() }}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    roomState?.let { room ->
                        Text("Room code: ${room.roomCode}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { manager.pairCurrentRoom() },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (pairedRoomCode == room.roomCode) "Paired room saved" else "Pair this room")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Users: ${room.users.size}")
                        Text("Host: ${room.users.firstOrNull { it.userId == room.hostId }?.username ?: room.hostId}")
                        Text("Now playing: ${room.currentTrack?.title ?: "Nothing yet"}")
                        if (room.queue.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Queue (${room.queue.size})", fontWeight = FontWeight.SemiBold)
                            room.queue.take(5).forEach { track ->
                                Text("• ${track.title}")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { manager.requestSync() },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.resync))
                        }
                        Button(
                            onClick = { manager.leaveRoom() },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Leave room")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = when (connectionState) {
                        AndroidListenTogetherManager.ConnectionState.CONNECTED -> stringResource(R.string.listen_together_connected)
                        AndroidListenTogetherManager.ConnectionState.CONNECTING -> "Connecting…"
                        AndroidListenTogetherManager.ConnectionState.RECONNECTING -> stringResource(R.string.listen_together_reconnecting)
                        AndroidListenTogetherManager.ConnectionState.ERROR -> "Connection error"
                        AndroidListenTogetherManager.ConnectionState.DISCONNECTED -> stringResource(R.string.listen_together_disconnected)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
