package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.deviceconnect.DesktopDeviceConnect
import com.metrolist.shared.deviceconnect.DeviceConnectManager
import com.metrolist.shared.deviceconnect.LogLevel
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.connect
import com.metrolist.shared.generated.resources.copy_logs
import com.metrolist.shared.generated.resources.device_connect_account_mismatch
import com.metrolist.shared.generated.resources.device_connect_beta
import com.metrolist.shared.generated.resources.device_connect_devices
import com.metrolist.shared.generated.resources.device_connect_disconnect
import com.metrolist.shared.generated.resources.device_connect_discovered
import com.metrolist.shared.generated.resources.device_connect_enable
import com.metrolist.shared.generated.resources.device_connect_handshaking
import com.metrolist.shared.generated.resources.device_connect_log
import com.metrolist.shared.generated.resources.device_connect_log_all
import com.metrolist.shared.generated.resources.device_connect_log_events
import com.metrolist.shared.generated.resources.device_connect_log_frames
import com.metrolist.shared.generated.resources.device_connect_loopback
import com.metrolist.shared.generated.resources.device_connect_name_hint
import com.metrolist.shared.generated.resources.device_connect_name_label
import com.metrolist.shared.generated.resources.device_connect_name_placeholder
import com.metrolist.shared.generated.resources.device_connect_no_devices
import com.metrolist.shared.generated.resources.device_connect_open_mode
import com.metrolist.shared.generated.resources.device_connect_peer_status
import com.metrolist.shared.generated.resources.device_connect_rescan
import com.metrolist.shared.generated.resources.device_connect_running
import com.metrolist.shared.generated.resources.device_connect_summary
import com.metrolist.shared.generated.resources.device_connect_this_device
import com.metrolist.shared.generated.resources.device_connect_title
import com.metrolist.shared.generated.resources.disable
import com.metrolist.shared.generated.resources.error_title
import com.metrolist.shared.generated.resources.listen_together_connected
import com.metrolist.shared.generated.resources.listen_together_disconnected
import com.metrolist.shared.generated.resources.scrobble_connecting
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private enum class DeviceConnectLogFilter {
    EVENTS,
    FRAMES,
    ALL,
}

@Composable
internal fun DeviceConnectSettingsScreen(
    onNavigateBack: () -> Unit,
    onCopyLogs: (String) -> Unit,
) {
    val manager = DesktopDeviceConnect.manager
    val state by manager.state.collectAsState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var deviceName by remember { mutableStateOf(Settings.shared.deviceConnectDeviceName) }
    var logFilter by remember { mutableStateOf(DeviceConnectLogFilter.ALL) }
    val commitDeviceName = {
        focusManager.clearFocus()
        val trimmed = deviceName.trim()
        if (trimmed != Settings.shared.deviceConnectDeviceName) manager.updateDeviceName(trimmed)
    }
    val visibleLog =
        when (logFilter) {
            DeviceConnectLogFilter.EVENTS -> state.log.filter { it.level != LogLevel.DEBUG }
            DeviceConnectLogFilter.FRAMES -> state.log.filter { it.level == LogLevel.DEBUG }
            DeviceConnectLogFilter.ALL -> state.log
        }

    Column(modifier = Modifier.fillMaxWidth()) {
        TopAppBar(
            title = { Text(stringResource(Res.string.device_connect_title)) },
            navigationIcon = {
                IconButton(
                    onClick = {
                        commitDeviceName()
                        onNavigateBack()
                    },
                ) {
                    Icon(
                        imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(Res.string.back),
                    )
                }
            },
        )
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(Res.string.device_connect_beta), style = MaterialTheme.typography.labelMedium)
            Text(
                stringResource(Res.string.device_connect_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (state.enabled) Res.string.disable else Res.string.device_connect_enable),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.weight(1f))
                Switch(
                    checked = state.enabled,
                    onCheckedChange = { enabled ->
                        if (enabled) scope.launch { manager.enable(Unit) } else manager.disable()
                    },
                )
            }

            OutlinedTextField(
                value = deviceName,
                onValueChange = { deviceName = it },
                label = { Text(stringResource(Res.string.device_connect_name_label)) },
                placeholder = { Text(stringResource(Res.string.device_connect_name_placeholder)) },
                supportingText = { Text(stringResource(Res.string.device_connect_name_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commitDeviceName() }),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .onFocusChanged { if (!it.isFocused) commitDeviceName() },
            )

            if (state.enabled) {
                Text(
                    stringResource(Res.string.device_connect_running, state.serverPort, state.localAddress),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(Res.string.device_connect_this_device, state.localDeviceName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (state.anonymous) {
                Text(
                    stringResource(Res.string.device_connect_open_mode),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            HorizontalDivider()
            Text(stringResource(Res.string.device_connect_devices), style = MaterialTheme.typography.titleMedium)
            if (state.peers.isEmpty()) {
                Text(
                    stringResource(Res.string.device_connect_no_devices),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.peers.forEach { peer ->
                    DeviceConnectPeerRow(
                        peer = peer,
                        onConnect = { manager.connectToDiscovered(peer.id) },
                        onDisconnect = { manager.disconnect(peer.id) },
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = manager::loopbackTest, enabled = state.enabled) {
                    Text(stringResource(Res.string.device_connect_loopback))
                }
                OutlinedButton(onClick = manager::rescan, enabled = state.enabled) {
                    Text(stringResource(Res.string.device_connect_rescan))
                }
                OutlinedButton(
                    onClick = { onCopyLogs(visibleLog.joinToString("\n") { it.formatted }) },
                    enabled = visibleLog.isNotEmpty(),
                ) {
                    Text(stringResource(Res.string.copy_logs))
                }
            }

            HorizontalDivider()
            Text(
                stringResource(Res.string.device_connect_log),
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = logFilter == DeviceConnectLogFilter.EVENTS,
                    onClick = { logFilter = DeviceConnectLogFilter.EVENTS },
                    label = { Text(stringResource(Res.string.device_connect_log_events)) },
                )
                FilterChip(
                    selected = logFilter == DeviceConnectLogFilter.FRAMES,
                    onClick = { logFilter = DeviceConnectLogFilter.FRAMES },
                    label = { Text(stringResource(Res.string.device_connect_log_frames)) },
                )
                FilterChip(
                    selected = logFilter == DeviceConnectLogFilter.ALL,
                    onClick = { logFilter = DeviceConnectLogFilter.ALL },
                    label = { Text(stringResource(Res.string.device_connect_log_all)) },
                )
            }
            visibleLog.forEach { entry ->
                Text(entry.formatted, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun DeviceConnectPeerRow(
    peer: DeviceConnectManager.PeerDevice,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val stateText =
        when (peer.state) {
            DeviceConnectManager.PeerState.CONNECTED -> stringResource(Res.string.listen_together_connected)
            DeviceConnectManager.PeerState.CONNECTING -> stringResource(Res.string.scrobble_connecting)
            DeviceConnectManager.PeerState.HANDSHAKING -> stringResource(Res.string.device_connect_handshaking)
            DeviceConnectManager.PeerState.ACCOUNT_MISMATCH -> stringResource(Res.string.device_connect_account_mismatch)
            DeviceConnectManager.PeerState.ERROR -> stringResource(Res.string.error_title)
            DeviceConnectManager.PeerState.DISCONNECTED -> stringResource(Res.string.listen_together_disconnected)
            else -> stringResource(Res.string.device_connect_discovered)
        }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(peer.name.ifBlank { peer.id }, style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(Res.string.device_connect_peer_status, peer.host, peer.port, stateText),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (peer.model.isNotBlank()) {
                Text(
                    peer.model,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (peer.state == DeviceConnectManager.PeerState.CONNECTED) {
            Button(onClick = onDisconnect) { Text(stringResource(Res.string.device_connect_disconnect)) }
        } else if (peer.state != DeviceConnectManager.PeerState.ACCOUNT_MISMATCH &&
            peer.state != DeviceConnectManager.PeerState.CONNECTING &&
            peer.state != DeviceConnectManager.PeerState.HANDSHAKING
        ) {
            Button(onClick = onConnect) { Text(stringResource(Res.string.connect)) }
        }
    }
}
