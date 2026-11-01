/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Device Connect controls and paired devices.
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.android.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.metrolist.android.deviceconnect.AndroidDeviceConnect
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.component.Material3SettingsGroup
import com.metrolist.android.ui.component.Material3SettingsItem
import com.metrolist.shared.cast.CastState
import com.metrolist.shared.deviceconnect.DeviceConnectDeviceTypeIcon
import com.metrolist.shared.deviceconnect.DeviceConnectDirectConnection
import com.metrolist.shared.deviceconnect.DeviceConnectManager
import com.metrolist.shared.deviceconnect.DeviceConnectPlaybackStatus
import com.metrolist.shared.deviceconnect.deviceConnectDeviceMetadata
import com.metrolist.shared.deviceconnect.deviceConnectPeerStatus
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.device_connect_beta
import com.metrolist.shared.generated.resources.device_connect_devices
import com.metrolist.shared.generated.resources.device_connect_discovery_failed
import com.metrolist.shared.generated.resources.device_connect_edit_name
import com.metrolist.shared.generated.resources.device_connect_enable
import com.metrolist.shared.generated.resources.device_connect_forget
import com.metrolist.shared.generated.resources.device_connect_forget_message
import com.metrolist.shared.generated.resources.device_connect_forget_title
import com.metrolist.shared.generated.resources.device_connect_grant_permission
import com.metrolist.shared.generated.resources.device_connect_name_hint
import com.metrolist.shared.generated.resources.device_connect_name_label
import com.metrolist.shared.generated.resources.device_connect_no_devices
import com.metrolist.shared.generated.resources.device_connect_offline
import com.metrolist.shared.generated.resources.device_connect_pair
import com.metrolist.shared.generated.resources.device_connect_permission_needed
import com.metrolist.shared.generated.resources.device_connect_rescan
import com.metrolist.shared.generated.resources.device_connect_server_failed
import com.metrolist.shared.generated.resources.device_connect_signed_out_pairing
import com.metrolist.shared.generated.resources.device_connect_summary
import com.metrolist.shared.generated.resources.device_connect_this_device_label
import com.metrolist.shared.generated.resources.device_connect_title
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.AlertDialog
import com.metrolist.shared.ui.components.ConnectedDevicesContent
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import com.metrolist.shared.ui.components.rememberModalSheetState as rememberBottomSheetState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerDeviceConnectSheet(
    onDismissRequest: () -> Unit,
    onNavigateToIntegrations: () -> Unit,
) {
    val playerConnection = LocalPlayerConnection.current
    val castState = playerConnection?.castState?.collectAsState()?.value ?: CastState()
    val castDevices =
        playerConnection
            ?.castDevices
            ?.collectAsState()
            ?.value
            .orEmpty()
    LifecycleStartEffect(playerConnection, Settings.shared.castEnabled) {
        if (Settings.shared.castEnabled) playerConnection?.startCastDiscovery()
        onStopOrDispose { playerConnection?.stopCastDiscovery() }
    }
    val context = LocalContext.current
    val manager = AndroidDeviceConnect.manager
    val state by manager.state.collectAsState()
    val playbackState by manager.remote.state.collectAsState()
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

    AdaptiveModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
    ) {
        ConnectedDevicesContent(
            devices = castDevices,
            castState = castState,
            onDeviceClick = { playerConnection?.castTo(it) },
            onDisconnectCast = { playerConnection?.disconnectCast() },
            deviceState = state,
            syncState = playbackState,
            onEnableDeviceConnect = {
                if (permissionGranted || requiredPermission == null) {
                    scope.launch { manager.enable(context.applicationContext) }
                } else {
                    launcher.launch(requiredPermission)
                }
            },
            onTransferTo = manager.remote::transferTo,
            onClose = onDismissRequest,
            permissionRequired = !permissionGranted && requiredPermission != null,
            onOpenIntegrations = onNavigateToIntegrations,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceConnectSheet(onDismissRequest: () -> Unit) {
    val context = LocalContext.current
    val manager = AndroidDeviceConnect.manager
    val state by manager.state.collectAsState()
    val playbackState by manager.remote.state.collectAsState()
    val scope = rememberCoroutineScope()
    val requiredPermission = AndroidDeviceConnect.requiredLocalNetworkPermission()
    val configuredEnabled = Settings.shared.deviceConnectEnabled
    val enableToggleDescription = stringResource(Res.string.device_connect_enable)

    var forgetTarget by remember { mutableStateOf<DeviceConnectManager.PairedDevice?>(null) }

    val pairedIds = state.pairedDevices.mapTo(mutableSetOf()) { it.deviceId }
    val visiblePeerIds = state.peers.mapTo(mutableSetOf()) { it.id }
    val offlinePairedDevices = state.pairedDevices.filterNot { it.deviceId in visiblePeerIds }

    LaunchedEffect(Unit) {
        manager.refreshPairingState()
    }

    var deviceName by remember { mutableStateOf(Settings.shared.deviceConnectDeviceName) }
    var editingName by remember { mutableStateOf(false) }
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
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(Res.string.device_connect_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    stringResource(Res.string.device_connect_beta),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = {
                    commitDeviceName()
                    onDismissRequest()
                },
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(MetrolistIcons.Outlined.Close, contentDescription = stringResource(Res.string.close))
            }
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Material3SettingsGroup(
                horizontalPadding = 0.dp,
                items =
                    listOf(
                        Material3SettingsItem(
                            title = { Text(enableToggleDescription) },
                            checked = configuredEnabled,
                            trailingContent = { Switch(checked = configuredEnabled, onCheckedChange = null) },
                            onClick = {
                                if (configuredEnabled) {
                                    manager.disable()
                                } else if (permissionGranted || requiredPermission == null) {
                                    scope.launch { manager.enable(context.applicationContext) }
                                } else {
                                    launcher.launch(requiredPermission)
                                }
                            },
                        ),
                        Material3SettingsItem(
                            title = { Text(deviceName.ifBlank { state.localDeviceName }) },
                            description = { Text(stringResource(Res.string.device_connect_this_device_label)) },
                            leadingContent = { DeviceConnectDeviceTypeIcon(state.localDeviceType) },
                            trailingContent = { Icon(MetrolistIcons.Outlined.Edit, contentDescription = null) },
                            onClickLabel = stringResource(Res.string.device_connect_edit_name),
                            onClick = { editingName = true },
                        ),
                    ),
            )
            Spacer(Modifier.height(16.dp))

            if (state.anonymous) {
                Text(
                    stringResource(Res.string.device_connect_signed_out_pairing),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            if (!permissionGranted && requiredPermission != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(Res.string.device_connect_permission_needed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(4.dp))
                Button(onClick = { launcher.launch(requiredPermission) }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.device_connect_grant_permission))
                }
            }

            Spacer(Modifier.height(8.dp))
            if (state.serverFailed) {
                Text(stringResource(Res.string.device_connect_server_failed), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { scope.launch { manager.enable(context.applicationContext) } }, shapes = ButtonDefaults.shapes()) {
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
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f).padding(start = 16.dp),
                )
                TextButton(onClick = manager::rescan, enabled = state.serverRunning, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.device_connect_rescan))
                }
            }

            if (state.peers.isEmpty() && offlinePairedDevices.isEmpty() && !state.serverFailed && !state.discoveryFailed) {
                Text(
                    stringResource(Res.string.device_connect_no_devices),
                    modifier = Modifier.padding(vertical = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val deviceCount = state.peers.size + offlinePairedDevices.size
                state.peers.forEachIndexed { index, peer ->
                    val pairingRequest = state.pairingRequests.firstOrNull { it.deviceId == peer.id }
                    DeviceConnectPeerRow(
                        peer = peer,
                        shape = deviceConnectGroupShape(index, deviceCount),
                        isPaired = peer.id in pairedIds,
                        pairingRequest = pairingRequest,
                        onPair = { manager.pair(peer.id) },
                        onCancelPairing = { pairingRequest?.let { manager.rejectPairing(it.requestId) } },
                        onForget = {
                            forgetTarget = state.pairedDevices.firstOrNull { it.deviceId == peer.id }
                        },
                    )
                }
                offlinePairedDevices.forEachIndexed { index, pairedDevice ->
                    DeviceConnectOfflinePairedRow(
                        pairedDevice = pairedDevice,
                        shape = deviceConnectGroupShape(state.peers.size + index, deviceCount),
                        onForget = { forgetTarget = pairedDevice },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(Res.string.device_connect_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (editingName) {
        AlertDialog(
            onDismissRequest = {
                deviceName = Settings.shared.deviceConnectDeviceName
                editingName = false
            },
            title = { Text(stringResource(Res.string.device_connect_name_label)) },
            text = {
                OutlinedTextField(
                    value = deviceName,
                    onValueChange = { deviceName = it },
                    supportingText = { Text(stringResource(Res.string.device_connect_name_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions =
                        KeyboardActions(onDone = {
                            commitDeviceName()
                            editingName = false
                        }),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        commitDeviceName()
                        editingName = false
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.save)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        deviceName = Settings.shared.deviceConnectDeviceName
                        editingName = false
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.cancel)) }
            },
        )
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
    shape: Shape,
    isPaired: Boolean,
    pairingRequest: DeviceConnectManager.PairingRequest?,
    onPair: () -> Unit,
    onCancelPairing: () -> Unit,
    onForget: () -> Unit,
) {
    val offline = peer.state == DeviceConnectManager.PeerState.DISCONNECTED
    val error =
        peer.state == DeviceConnectManager.PeerState.ACCOUNT_MISMATCH ||
            peer.state == DeviceConnectManager.PeerState.ACCOUNT_UNRESOLVED ||
            peer.state == DeviceConnectManager.PeerState.ERROR
    val connected = peer.state == DeviceConnectManager.PeerState.CONNECTED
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
            offline -> MaterialTheme.colorScheme.onSurfaceVariant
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
            offline -> MaterialTheme.colorScheme.surfaceContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHighest
        }
    val iconTint =
        when {
            connected -> MaterialTheme.colorScheme.onPrimary
            error -> MaterialTheme.colorScheme.onError
            else -> supportingColor
        }
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .semantics { stateDescription = stateText },
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor, contentColor = contentColor),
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
                    Text(stateText, style = MaterialTheme.typography.bodySmall, color = supportingColor)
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
                    pairingRequest != null -> {
                        OutlinedButton(onClick = onCancelPairing, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(Res.string.cancel))
                        }
                    }

                    // Paired devices connect on their own; only a new device needs an explicit pairing.
                    !isPaired && !connected && !offline && peer.state != DeviceConnectManager.PeerState.CONNECTING &&
                        peer.state != DeviceConnectManager.PeerState.HANDSHAKING -> {
                        Button(onClick = onPair, enabled = !blocked, shapes = ButtonDefaults.shapes()) {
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
}

private fun deviceConnectGroupShape(
    index: Int,
    count: Int,
): Shape =
    RoundedCornerShape(
        topStart = if (index == 0) 20.dp else 5.dp,
        topEnd = if (index == 0) 20.dp else 5.dp,
        bottomStart = if (index == count - 1) 20.dp else 5.dp,
        bottomEnd = if (index == count - 1) 20.dp else 5.dp,
    )

@Composable
private fun DeviceConnectOfflinePairedRow(
    pairedDevice: DeviceConnectManager.PairedDevice,
    shape: Shape,
    onForget: () -> Unit,
) {
    val unavailableColor = MaterialTheme.colorScheme.onSurfaceVariant
    val offlineDescription = stringResource(Res.string.device_connect_offline)
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .semantics { stateDescription = offlineDescription },
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        ListItem(
            supportingContent = { Text(offlineDescription) },
            leadingContent = {
                DeviceConnectDeviceTypeIcon(pairedDevice.deviceType, tint = unavailableColor)
            },
            trailingContent = {
                TextButton(onClick = onForget, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.device_connect_forget))
                }
            },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Text(pairedDevice.deviceName.ifBlank { pairedDevice.deviceId })
        }
    }
}
