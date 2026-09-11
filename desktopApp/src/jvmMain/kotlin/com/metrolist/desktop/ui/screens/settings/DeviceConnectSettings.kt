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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.deviceconnect.DesktopDeviceConnect
import com.metrolist.shared.deviceconnect.DeviceConnectAudioOutputs
import com.metrolist.shared.deviceconnect.DeviceConnectManager
import com.metrolist.shared.deviceconnect.DeviceConnectPlaybackStatus
import com.metrolist.shared.deviceconnect.LogLevel
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.approve
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.connect
import com.metrolist.shared.generated.resources.copy_logs
import com.metrolist.shared.generated.resources.device_connect_account_mismatch
import com.metrolist.shared.generated.resources.device_connect_beta
import com.metrolist.shared.generated.resources.device_connect_devices
import com.metrolist.shared.generated.resources.device_connect_disconnect
import com.metrolist.shared.generated.resources.device_connect_discovered
import com.metrolist.shared.generated.resources.device_connect_enable
import com.metrolist.shared.generated.resources.device_connect_forget
import com.metrolist.shared.generated.resources.device_connect_forget_message
import com.metrolist.shared.generated.resources.device_connect_forget_title
import com.metrolist.shared.generated.resources.device_connect_log
import com.metrolist.shared.generated.resources.device_connect_log_all
import com.metrolist.shared.generated.resources.device_connect_log_events
import com.metrolist.shared.generated.resources.device_connect_log_frames
import com.metrolist.shared.generated.resources.device_connect_name_hint
import com.metrolist.shared.generated.resources.device_connect_name_label
import com.metrolist.shared.generated.resources.device_connect_name_placeholder
import com.metrolist.shared.generated.resources.device_connect_no_devices
import com.metrolist.shared.generated.resources.device_connect_offline
import com.metrolist.shared.generated.resources.device_connect_pair
import com.metrolist.shared.generated.resources.device_connect_pair_code_accessibility
import com.metrolist.shared.generated.resources.device_connect_pair_code_message
import com.metrolist.shared.generated.resources.device_connect_pair_same_account_message
import com.metrolist.shared.generated.resources.device_connect_pair_title
import com.metrolist.shared.generated.resources.device_connect_paired
import com.metrolist.shared.generated.resources.device_connect_pairing
import com.metrolist.shared.generated.resources.device_connect_peer_status
import com.metrolist.shared.generated.resources.device_connect_rescan
import com.metrolist.shared.generated.resources.device_connect_running
import com.metrolist.shared.generated.resources.device_connect_signed_out_pairing
import com.metrolist.shared.generated.resources.device_connect_summary
import com.metrolist.shared.generated.resources.device_connect_this_device
import com.metrolist.shared.generated.resources.device_connect_title
import com.metrolist.shared.generated.resources.device_connect_waiting_approval
import com.metrolist.shared.generated.resources.device_connect_waiting_peer
import com.metrolist.shared.generated.resources.disable
import com.metrolist.shared.generated.resources.error_title
import com.metrolist.shared.generated.resources.listen_together_connected
import com.metrolist.shared.generated.resources.listen_together_disconnected
import com.metrolist.shared.generated.resources.reject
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
    val playbackState by manager.playbackSync.state.collectAsState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var deviceName by remember { mutableStateOf(Settings.shared.deviceConnectDeviceName) }
    var logFilter by remember { mutableStateOf(DeviceConnectLogFilter.ALL) }
    var forgetTarget by remember { mutableStateOf<DeviceConnectManager.PairedDevice?>(null) }
    val approvalRequest = state.pairingRequests.firstOrNull { it.requiresApproval }
    val pairedIds = state.pairedDevices.mapTo(mutableSetOf()) { it.deviceId }
    val visiblePeerIds = state.peers.mapTo(mutableSetOf()) { it.id }
    val offlinePairedDevices = state.pairedDevices.filterNot { it.deviceId in visiblePeerIds }

    LaunchedEffect(Unit) {
        manager.refreshPairingState()
    }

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
            DeviceConnectPlaybackStatus(playbackState)
            DeviceConnectAudioOutputs(playbackState, state, manager.playbackSync::setAudioOutput)
            Text(
                stringResource(Res.string.device_connect_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (state.serverRunning) Res.string.disable else Res.string.device_connect_enable),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.weight(1f))
                Switch(
                    checked = Settings.shared.deviceConnectEnabled,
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

            if (state.serverRunning) {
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
                    stringResource(Res.string.device_connect_signed_out_pairing),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider()
            Text(stringResource(Res.string.device_connect_devices), style = MaterialTheme.typography.titleMedium)
            if (state.peers.isEmpty() && offlinePairedDevices.isEmpty()) {
                Text(
                    stringResource(Res.string.device_connect_no_devices),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.peers.forEach { peer ->
                    val pairingRequest = state.pairingRequests.firstOrNull { it.deviceId == peer.id }
                    DeviceConnectPeerRow(
                        peer = peer,
                        isPaired = peer.id in pairedIds,
                        isGroupMember = peer.id in playbackState.members,
                        pairingRequest = pairingRequest,
                        onConnect = { manager.connectToDiscovered(peer.id) },
                        onDisconnect = { manager.disconnect(peer.id) },
                        onForget = {
                            forgetTarget = state.pairedDevices.firstOrNull { it.deviceId == peer.id }
                        },
                    )
                }
                offlinePairedDevices.forEach { pairedDevice ->
                    DeviceConnectOfflinePairedRow(
                        pairedDevice = pairedDevice,
                        onForget = { forgetTarget = pairedDevice },
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = manager::rescan, enabled = state.serverRunning) {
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

    if (approvalRequest != null) {
        DeviceConnectPairingDialog(
            request = approvalRequest,
            onApprove = { manager.approvePairing(approvalRequest.requestId) },
            onReject = { manager.rejectPairing(approvalRequest.requestId) },
        )
    } else {
        forgetTarget?.let { target ->
            AlertDialog(
                onDismissRequest = { forgetTarget = null },
                title = {
                    Text(
                        stringResource(
                            Res.string.device_connect_forget_title,
                            target.deviceName.ifBlank { target.deviceId },
                        ),
                    )
                },
                text = { Text(stringResource(Res.string.device_connect_forget_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            scope.launch { manager.forget(target.deviceId) }
                            forgetTarget = null
                        },
                    ) {
                        Text(stringResource(Res.string.device_connect_forget))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { forgetTarget = null }) {
                        Text(stringResource(Res.string.cancel))
                    }
                },
            )
        }
    }
}

@Composable
private fun DeviceConnectPeerRow(
    peer: DeviceConnectManager.PeerDevice,
    isPaired: Boolean,
    isGroupMember: Boolean,
    pairingRequest: DeviceConnectManager.PairingRequest?,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onForget: () -> Unit,
) {
    val stateText =
        when {
            pairingRequest?.requiresApproval == true -> {
                stringResource(Res.string.device_connect_waiting_approval)
            }

            pairingRequest != null -> {
                stringResource(Res.string.device_connect_waiting_peer)
            }

            peer.state == DeviceConnectManager.PeerState.CONNECTED && isGroupMember -> {
                stringResource(Res.string.listen_together_connected)
            }

            peer.state == DeviceConnectManager.PeerState.CONNECTED -> {
                stringResource(Res.string.device_connect_paired)
            }

            peer.state == DeviceConnectManager.PeerState.CONNECTING -> {
                stringResource(Res.string.scrobble_connecting)
            }

            peer.state == DeviceConnectManager.PeerState.HANDSHAKING -> {
                stringResource(Res.string.device_connect_pairing)
            }

            peer.state == DeviceConnectManager.PeerState.ACCOUNT_MISMATCH -> {
                stringResource(Res.string.device_connect_account_mismatch)
            }

            peer.state == DeviceConnectManager.PeerState.ERROR -> {
                stringResource(Res.string.error_title)
            }

            peer.state == DeviceConnectManager.PeerState.DISCONNECTED -> {
                stringResource(Res.string.listen_together_disconnected)
            }

            isPaired -> {
                stringResource(Res.string.device_connect_paired)
            }

            else -> {
                stringResource(Res.string.device_connect_discovered)
            }
        }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
    ) {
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
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                peer.state == DeviceConnectManager.PeerState.CONNECTED && isGroupMember -> {
                    OutlinedButton(onClick = onDisconnect) {
                        Text(stringResource(Res.string.device_connect_disconnect))
                    }
                }

                pairingRequest != null -> {
                    OutlinedButton(onClick = onDisconnect) {
                        Text(stringResource(Res.string.device_connect_disconnect))
                    }
                }

                peer.state != DeviceConnectManager.PeerState.CONNECTING &&
                    peer.state != DeviceConnectManager.PeerState.HANDSHAKING -> {
                    Button(onClick = onConnect) {
                        Text(
                            stringResource(
                                if (isPaired) Res.string.connect else Res.string.device_connect_pair,
                            ),
                        )
                    }
                }
            }
            if (isPaired) {
                TextButton(onClick = onForget) {
                    Text(stringResource(Res.string.device_connect_forget))
                }
            }
        }
    }
}

@Composable
private fun DeviceConnectOfflinePairedRow(
    pairedDevice: DeviceConnectManager.PairedDevice,
    onForget: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
    ) {
        Text(pairedDevice.deviceName.ifBlank { pairedDevice.deviceId }, style = MaterialTheme.typography.bodyMedium)
        Text(
            stringResource(Res.string.device_connect_offline),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (pairedDevice.model.isNotBlank()) {
            Text(
                pairedDevice.model,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(onClick = {}, enabled = false) {
                Text(stringResource(Res.string.connect))
            }
            TextButton(onClick = onForget) {
                Text(stringResource(Res.string.device_connect_forget))
            }
        }
    }
}

@Composable
private fun DeviceConnectPairingDialog(
    request: DeviceConnectManager.PairingRequest,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    val deviceName = request.deviceName.ifBlank { request.deviceId }
    AlertDialog(
        onDismissRequest = onReject,
        title = { Text(stringResource(Res.string.device_connect_pair_title, deviceName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (request.sas.isBlank()) {
                    Text(stringResource(Res.string.device_connect_pair_same_account_message, deviceName))
                } else {
                    Text(stringResource(Res.string.device_connect_pair_code_message, deviceName))
                    val spokenCode = request.sas.toCharArray().joinToString(" ")
                    val codeDescription =
                        stringResource(Res.string.device_connect_pair_code_accessibility, spokenCode)
                    Text(
                        request.sas,
                        modifier = Modifier.clearAndSetSemantics { contentDescription = codeDescription },
                        style = MaterialTheme.typography.displaySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onApprove) {
                Text(stringResource(Res.string.approve))
            }
        },
        dismissButton = {
            TextButton(onClick = onReject) {
                Text(stringResource(Res.string.reject))
            }
        },
    )
}
