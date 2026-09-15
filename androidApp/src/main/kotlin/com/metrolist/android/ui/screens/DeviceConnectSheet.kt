/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Device Connect controls, paired devices, and connection diagnostics.
 */

package com.metrolist.android.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.deviceconnect.AndroidDeviceConnect
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.shared.deviceconnect.DeviceConnectAudioOutputs
import com.metrolist.shared.deviceconnect.DeviceConnectDeviceTypeIcon
import com.metrolist.shared.deviceconnect.DeviceConnectManager
import com.metrolist.shared.deviceconnect.DeviceConnectPairingDialog
import com.metrolist.shared.deviceconnect.DeviceConnectPicker
import com.metrolist.shared.deviceconnect.DeviceConnectPlaybackStatus
import com.metrolist.shared.deviceconnect.LogLevel
import com.metrolist.shared.deviceconnect.deviceConnectDeviceMetadata
import com.metrolist.shared.deviceconnect.deviceConnectPeerStatus
import com.metrolist.shared.deviceconnect.getDeviceModelString
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.launch

/** Log view filters for the Device Connect debug sheet. */
private enum class LogFilter { EVENTS, FRAMES, ALL }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerDeviceConnectSheet(onDismissRequest: () -> Unit) {
    val context = LocalContext.current
    val manager = AndroidDeviceConnect.manager
    val state by manager.state.collectAsState()
    val playbackState by manager.playbackSync.state.collectAsState()
    val scope = rememberCoroutineScope()
    val requiredPermission = AndroidDeviceConnect.requiredLocalNetworkPermission()
    var permissionGranted by remember { mutableStateOf(AndroidDeviceConnect.canUseLocalNetwork(context)) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            permissionGranted = granted
            if (granted) scope.launch { manager.enable(context.applicationContext) }
        }

    LaunchedEffect(Unit) {
        manager.refreshPairingState()
        if (Settings.shared.deviceConnectEnabled && permissionGranted && !manager.state.value.enabled) {
            manager.restoreIfEnabled(context.applicationContext)
        }
    }

    AdaptiveModalBottomSheet(onDismissRequest = onDismissRequest) {
        DeviceConnectPicker(
            state = state,
            syncState = playbackState,
            onEnable = {
                if (permissionGranted || requiredPermission == null) {
                    scope.launch { manager.enable(context.applicationContext) }
                } else {
                    launcher.launch(requiredPermission)
                }
            },
            onConnect = manager::connectToDiscovered,
            onSetAudioOutput = manager.playbackSync::setAudioOutput,
            onDisconnect = manager::disconnect,
            onApprovePairing = manager::approvePairing,
            onRejectPairing = manager::rejectPairing,
            onClose = onDismissRequest,
            permissionRequired = !permissionGranted && requiredPermission != null,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceConnectSheet(onDismissRequest: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val manager = AndroidDeviceConnect.manager
    val state by manager.state.collectAsState()
    val playbackState by manager.playbackSync.state.collectAsState()
    val scope = rememberCoroutineScope()
    val requiredPermission = AndroidDeviceConnect.requiredLocalNetworkPermission()
    val configuredEnabled = Settings.shared.deviceConnectEnabled
    val enableToggleDescription =
        stringResource(if (state.enabled) R.string.disable else R.string.device_connect_enable)

    var logFilter by remember { mutableStateOf(LogFilter.ALL) }
    var forgetTarget by remember { mutableStateOf<DeviceConnectManager.PairedDevice?>(null) }

    val approvalRequest = state.pairingRequests.firstOrNull { it.requiresApproval }
    val pairedIds = state.pairedDevices.mapTo(mutableSetOf()) { it.deviceId }
    val visiblePeerIds = state.peers.mapTo(mutableSetOf()) { it.id }
    val offlinePairedDevices = state.pairedDevices.filterNot { it.deviceId in visiblePeerIds }

    LaunchedEffect(Unit) {
        manager.refreshPairingState()
    }

    val visibleLog =
        when (logFilter) {
            LogFilter.EVENTS -> state.log.filter { it.level != LogLevel.DEBUG }
            LogFilter.FRAMES -> state.log.filter { it.level == LogLevel.DEBUG }
            LogFilter.ALL -> state.log
        }

    var deviceName by remember { mutableStateOf(Settings.shared.deviceConnectDeviceName) }
    val focusManager = LocalFocusManager.current
    val commitDeviceName = {
        focusManager.clearFocus()
        val trimmed = deviceName.trim()
        if (trimmed != Settings.shared.deviceConnectDeviceName) {
            manager.updateDeviceName(trimmed)
        }
    }

    var permissionGranted by remember { mutableStateOf(AndroidDeviceConnect.canUseLocalNetwork(context)) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            permissionGranted = granted
            if (granted && !state.enabled) scope.launch { manager.enable(context.applicationContext) }
        }

    AdaptiveModalBottomSheet(
        onDismissRequest = {
            commitDeviceName()
            onDismissRequest()
        },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
        ) {
            Text(stringResource(R.string.device_connect_title), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.device_connect_beta),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.device_connect_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))

            DeviceConnectPlaybackStatus(playbackState)
            DeviceConnectAudioOutputs(playbackState, state, manager.playbackSync::setAudioOutput, manager::disconnect)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (state.enabled) R.string.disable else R.string.device_connect_enable),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.weight(1f))
                Switch(
                    checked = configuredEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            if (permissionGranted) {
                                scope.launch { manager.enable(context.applicationContext) }
                            } else {
                                requiredPermission?.let { launcher.launch(it) }
                            }
                        } else {
                            manager.disable()
                        }
                    },
                    modifier = Modifier.semantics { contentDescription = enableToggleDescription },
                )
            }

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = deviceName,
                onValueChange = { deviceName = it },
                label = { Text(stringResource(R.string.device_connect_name_label)) },
                placeholder = { Text(stringResource(R.string.device_connect_name_placeholder)) },
                supportingText = { Text(stringResource(R.string.device_connect_name_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commitDeviceName() }),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focusState ->
                            if (!focusState.isFocused) commitDeviceName()
                        },
            )

            Spacer(Modifier.height(8.dp))

            if (state.anonymous) {
                Text(
                    stringResource(R.string.device_connect_signed_out_pairing),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            if (state.serverRunning) {
                Text(
                    stringResource(
                        R.string.device_connect_running,
                        state.serverPort,
                        state.localAddress.ifBlank { stringResource(R.string.unknown) },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            if (state.enabled && state.localDeviceName.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DeviceConnectDeviceTypeIcon(
                        state.localDeviceType,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.device_connect_this_device_label),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            deviceConnectDeviceMetadata(state.localDeviceType, getDeviceModelString()),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (!permissionGranted && requiredPermission != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.device_connect_permission_needed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(4.dp))
                Button(onClick = { launcher.launch(requiredPermission) }) {
                    Text(stringResource(R.string.device_connect_grant_permission))
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.device_connect_devices), style = MaterialTheme.typography.titleMedium)

            if (state.peers.isEmpty() && offlinePairedDevices.isEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.device_connect_no_devices),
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

            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = { manager.rescan() }, enabled = state.serverRunning) {
                    Text(stringResource(R.string.device_connect_rescan))
                }
                OutlinedButton(
                    onClick = {
                        val logText = visibleLog.joinToString("\n") { it.formatted }
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(
                            ClipData.newPlainText(resources.getString(R.string.device_connect_logs_clip_label), logText),
                        )
                        Toast.makeText(context, R.string.device_connect_logs_copied, Toast.LENGTH_SHORT).show()
                    },
                    enabled = visibleLog.isNotEmpty(),
                ) {
                    Text(stringResource(R.string.copy_logs))
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.device_connect_log),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = logFilter == LogFilter.EVENTS,
                    onClick = { logFilter = LogFilter.EVENTS },
                    label = { Text(stringResource(R.string.device_connect_log_events)) },
                )
                FilterChip(
                    selected = logFilter == LogFilter.FRAMES,
                    onClick = { logFilter = LogFilter.FRAMES },
                    label = { Text(stringResource(R.string.device_connect_log_frames)) },
                )
                FilterChip(
                    selected = logFilter == LogFilter.ALL,
                    onClick = { logFilter = LogFilter.ALL },
                    label = { Text(stringResource(R.string.device_connect_log_all)) },
                )
            }
            Spacer(Modifier.height(8.dp))
            visibleLog.forEach { entry ->
                Text(entry.formatted, style = MaterialTheme.typography.bodySmall)
            }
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
                            R.string.device_connect_forget_title,
                            target.deviceName.ifBlank { target.deviceId },
                        ),
                    )
                },
                text = { Text(stringResource(R.string.device_connect_forget_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            scope.launch { manager.forget(target.deviceId) }
                            forgetTarget = null
                        },
                    ) {
                        Text(stringResource(R.string.device_connect_forget))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { forgetTarget = null }) {
                        Text(stringResource(R.string.cancel))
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
    val offline = peer.state == DeviceConnectManager.PeerState.DISCONNECTED
    val error =
        peer.state == DeviceConnectManager.PeerState.ACCOUNT_MISMATCH ||
            peer.state == DeviceConnectManager.PeerState.ERROR
    val connected = isGroupMember && !offline && !error
    val blocked = peer.state == DeviceConnectManager.PeerState.ACCOUNT_MISMATCH
    val stateText =
        deviceConnectPeerStatus(
            peer = peer,
            isPaired = isPaired,
            pairingRequest = pairingRequest,
            showConnected = connected,
            showAvailable = !offline,
        )
    val containerColor =
        when {
            connected -> MaterialTheme.colorScheme.primaryContainer
            error -> MaterialTheme.colorScheme.errorContainer
            offline -> MaterialTheme.colorScheme.surfaceContainerLow
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        }
    val contentColor =
        when {
            connected -> MaterialTheme.colorScheme.onPrimaryContainer
            error -> MaterialTheme.colorScheme.onErrorContainer
            offline -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
            else -> MaterialTheme.colorScheme.onSurface
        }
    val supportingColor =
        when {
            connected -> MaterialTheme.colorScheme.onPrimaryContainer
            error -> MaterialTheme.colorScheme.onErrorContainer
            offline -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    val iconContainerColor =
        when {
            connected -> MaterialTheme.colorScheme.primary
            error -> MaterialTheme.colorScheme.error
            offline -> MaterialTheme.colorScheme.surfaceContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHighest
        }
    val iconTint =
        when {
            connected -> MaterialTheme.colorScheme.onPrimary
            error -> MaterialTheme.colorScheme.onError
            else -> supportingColor
        }
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .semantics { stateDescription = stateText },
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DeviceConnectDeviceTypeIcon(
                    peer.deviceType,
                    tint = iconTint,
                    containerColor = iconContainerColor,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        peer.name.ifBlank { peer.id },
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor,
                    )
                    Text(
                        deviceConnectDeviceMetadata(peer.deviceType, peer.model),
                        style = MaterialTheme.typography.labelSmall,
                        color = supportingColor,
                    )
                }
                if (error) {
                    Icon(
                        imageVector = MetrolistIcons.Filled.Warning,
                        contentDescription = null,
                        tint = supportingColor,
                    )
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when {
                    connected -> {
                        OutlinedButton(onClick = onDisconnect) {
                            Text(stringResource(R.string.device_connect_disconnect))
                        }
                    }

                    pairingRequest != null -> {
                        OutlinedButton(onClick = onDisconnect) {
                            Text(stringResource(R.string.device_connect_disconnect))
                        }
                    }

                    offline -> {
                        Button(onClick = onConnect, enabled = false) {
                            Text(
                                stringResource(
                                    if (isPaired) R.string.connect else R.string.device_connect_pair,
                                ),
                            )
                        }
                    }

                    peer.state != DeviceConnectManager.PeerState.CONNECTING &&
                        peer.state != DeviceConnectManager.PeerState.HANDSHAKING -> {
                        Button(onClick = onConnect, enabled = !blocked) {
                            Text(
                                stringResource(
                                    if (isPaired) R.string.connect else R.string.device_connect_pair,
                                ),
                            )
                        }
                    }
                }
                if (isPaired) {
                    TextButton(onClick = onForget) {
                        Text(stringResource(R.string.device_connect_forget))
                    }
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
    val unavailableColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    val offlineDescription = stringResource(R.string.device_connect_offline)
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .semantics { stateDescription = offlineDescription },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = unavailableColor,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DeviceConnectDeviceTypeIcon(
                    pairedDevice.deviceType,
                    tint = unavailableColor,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        pairedDevice.deviceName.ifBlank { pairedDevice.deviceId },
                        style = MaterialTheme.typography.bodyMedium,
                        color = unavailableColor,
                    )
                    Text(
                        deviceConnectDeviceMetadata(pairedDevice.deviceType, pairedDevice.model),
                        style = MaterialTheme.typography.labelSmall,
                        color = unavailableColor,
                    )
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = onForget) {
                    Text(stringResource(R.string.device_connect_forget))
                }
            }
        }
    }
}
