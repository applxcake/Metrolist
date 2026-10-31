@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.deviceconnect.DesktopDeviceConnect
import com.metrolist.shared.deviceconnect.DeviceConnectDeviceTypeIcon
import com.metrolist.shared.deviceconnect.DeviceConnectDirectConnection
import com.metrolist.shared.deviceconnect.DeviceConnectManager
import com.metrolist.shared.deviceconnect.DeviceConnectPlaybackStatus
import com.metrolist.shared.deviceconnect.deviceConnectDeviceMetadata
import com.metrolist.shared.deviceconnect.deviceConnectPeerStatus
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.connect
import com.metrolist.shared.generated.resources.device_connect_beta
import com.metrolist.shared.generated.resources.device_connect_devices
import com.metrolist.shared.generated.resources.device_connect_discovery_failed
import com.metrolist.shared.generated.resources.device_connect_enable
import com.metrolist.shared.generated.resources.device_connect_forget
import com.metrolist.shared.generated.resources.device_connect_forget_message
import com.metrolist.shared.generated.resources.device_connect_forget_title
import com.metrolist.shared.generated.resources.device_connect_name_hint
import com.metrolist.shared.generated.resources.device_connect_name_label
import com.metrolist.shared.generated.resources.device_connect_name_placeholder
import com.metrolist.shared.generated.resources.device_connect_no_devices
import com.metrolist.shared.generated.resources.device_connect_offline
import com.metrolist.shared.generated.resources.device_connect_pair
import com.metrolist.shared.generated.resources.device_connect_rescan
import com.metrolist.shared.generated.resources.device_connect_server_failed
import com.metrolist.shared.generated.resources.device_connect_signed_out_pairing
import com.metrolist.shared.generated.resources.device_connect_summary
import com.metrolist.shared.generated.resources.device_connect_this_device_label
import com.metrolist.shared.generated.resources.device_connect_title
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DeviceConnectSettingsScreen(onNavigateBack: () -> Unit) {
    val manager = DesktopDeviceConnect.manager
    val state by manager.state.collectAsState()
    val playbackState by manager.remote.state.collectAsState()
    val scope = rememberCoroutineScope()
    val enableToggleDescription = stringResource(Res.string.device_connect_enable)
    val focusManager = LocalFocusManager.current
    var deviceName by remember { mutableStateOf(Settings.shared.deviceConnectDeviceName) }
    var forgetTarget by remember { mutableStateOf<DeviceConnectManager.PairedDevice?>(null) }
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

    Column(modifier = Modifier.fillMaxWidth()) {
        TopAppBar(
            title = { Text(stringResource(Res.string.device_connect_title)) },
            navigationIcon = {
                IconButton(
                    onClick = {
                        commitDeviceName()
                        onNavigateBack()
                    },
                    shapes = IconButtonDefaults.shapes(),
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
                    .verticalScrollWithDrag(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    stringResource(Res.string.device_connect_beta),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            Text(
                stringResource(Res.string.device_connect_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        enableToggleDescription,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = Settings.shared.deviceConnectEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) scope.launch { manager.enable(Unit) } else manager.disable()
                        },
                        modifier = Modifier.semantics { contentDescription = enableToggleDescription },
                    )
                }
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DeviceConnectDeviceTypeIcon(
                        state.localDeviceType,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(Res.string.device_connect_this_device_label),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            deviceConnectDeviceMetadata(state.localDeviceType),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (state.anonymous) {
                Text(
                    stringResource(Res.string.device_connect_signed_out_pairing),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider()
            if (state.serverFailed) {
                Text(stringResource(Res.string.device_connect_server_failed), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { scope.launch { manager.enable(Unit) } }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.retry))
                }
            }
            if (state.discoveryFailed) {
                Text(stringResource(Res.string.device_connect_discovery_failed), color = MaterialTheme.colorScheme.error)
            }
            DeviceConnectDirectConnection(state, manager::connectDirect)
            DeviceConnectPlaybackStatus(playbackState)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(Res.string.device_connect_devices),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = manager::rescan, enabled = state.serverRunning, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.device_connect_rescan))
                }
            }
            if (state.peers.isEmpty() && offlinePairedDevices.isEmpty() && !state.serverFailed && !state.discoveryFailed) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Text(
                        stringResource(Res.string.device_connect_no_devices),
                        modifier = Modifier.padding(24.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                state.peers.forEach { peer ->
                    val pairingRequest = state.pairingRequests.firstOrNull { it.deviceId == peer.id }
                    DeviceConnectPeerRow(
                        peer = peer,
                        isPaired = peer.id in pairedIds,
                        pairingRequest = pairingRequest,
                        onPair = { manager.pair(peer.id) },
                        onCancelPairing = { pairingRequest?.let { manager.rejectPairing(it.requestId) } },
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

            Spacer(Modifier.height(4.dp))
        }
    }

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
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(Res.string.device_connect_forget))
                }
            },
            dismissButton = {
                TextButton(onClick = { forgetTarget = null }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun DeviceConnectPeerRow(
    peer: DeviceConnectManager.PeerDevice,
    isPaired: Boolean,
    pairingRequest: DeviceConnectManager.PairingRequest?,
    onPair: () -> Unit,
    onCancelPairing: () -> Unit,
    onForget: () -> Unit,
) {
    val transient =
        pairingRequest != null ||
            peer.state == DeviceConnectManager.PeerState.CONNECTING ||
            peer.state == DeviceConnectManager.PeerState.HANDSHAKING
    val offline = peer.state == DeviceConnectManager.PeerState.DISCONNECTED
    val error =
        peer.state == DeviceConnectManager.PeerState.ACCOUNT_MISMATCH ||
            peer.state == DeviceConnectManager.PeerState.ACCOUNT_UNRESOLVED ||
            peer.state == DeviceConnectManager.PeerState.ERROR
    val connected = peer.state == DeviceConnectManager.PeerState.CONNECTED && !transient
    val stateText =
        deviceConnectPeerStatus(
            peer = peer,
            isPaired = isPaired,
            pairingRequest = pairingRequest,
            showConnected = connected,
            showAvailable = false,
        )
    val containerColor =
        when {
            connected -> MaterialTheme.colorScheme.primaryContainer
            error -> MaterialTheme.colorScheme.errorContainer
            transient || offline -> MaterialTheme.colorScheme.surfaceContainerLow
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        }
    val contentColor =
        when {
            connected -> MaterialTheme.colorScheme.onPrimaryContainer
            error -> MaterialTheme.colorScheme.onErrorContainer
            transient || offline -> MaterialTheme.colorScheme.onSurfaceVariant
            else -> MaterialTheme.colorScheme.onSurface
        }
    val supportingColor =
        when {
            connected -> MaterialTheme.colorScheme.onPrimaryContainer
            error -> MaterialTheme.colorScheme.onErrorContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    val iconContainerColor =
        when {
            connected -> MaterialTheme.colorScheme.primary
            error -> MaterialTheme.colorScheme.error
            transient || offline -> MaterialTheme.colorScheme.surfaceContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHighest
        }
    val iconTint =
        when {
            connected -> MaterialTheme.colorScheme.onPrimary
            error -> MaterialTheme.colorScheme.onError
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
    ) {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { stateDescription = stateText },
            shape = RoundedCornerShape(16.dp),
            color = containerColor,
            contentColor = contentColor,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DeviceConnectDeviceTypeIcon(
                    peer.deviceType,
                    tint = iconTint,
                    containerColor = iconContainerColor,
                )
                Column(modifier = Modifier.weight(1f)) {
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
                    if (stateText.isNotBlank()) {
                        Text(stateText, style = MaterialTheme.typography.bodySmall, color = supportingColor)
                    }
                }
                when {
                    error -> Icon(MetrolistIcons.Filled.Warning, contentDescription = null, tint = supportingColor)
                    transient -> Icon(MetrolistIcons.Outlined.Sync, contentDescription = null, tint = supportingColor)
                    offline -> Icon(MetrolistIcons.Outlined.Block, contentDescription = null, tint = supportingColor)
                    connected -> Icon(MetrolistIcons.Filled.Check, contentDescription = null, tint = supportingColor)
                }
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                pairingRequest != null -> {
                    OutlinedButton(onClick = onCancelPairing, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(Res.string.cancel))
                    }
                }

                // Paired devices connect on their own; only a new device needs an explicit pairing.
                !isPaired && !transient && !offline && !connected && peer.state != DeviceConnectManager.PeerState.ACCOUNT_MISMATCH -> {
                    Button(onClick = onPair, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(Res.string.device_connect_pair))
                    }
                }
            }
            if (isPaired) {
                TextButton(onClick = onForget, shapes = ButtonDefaults.shapes()) {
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
    val offlineColor = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DeviceConnectDeviceTypeIcon(
                pairedDevice.deviceType,
                tint = offlineColor,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    pairedDevice.deviceName.ifBlank { pairedDevice.deviceId },
                    style = MaterialTheme.typography.bodyMedium,
                    color = offlineColor,
                )
                Text(
                    deviceConnectDeviceMetadata(pairedDevice.deviceType, pairedDevice.model),
                    style = MaterialTheme.typography.labelSmall,
                    color = offlineColor,
                )
                Text(
                    stringResource(Res.string.device_connect_offline),
                    style = MaterialTheme.typography.bodySmall,
                    color = offlineColor,
                )
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextButton(onClick = onForget, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.device_connect_forget))
            }
        }
    }
}
