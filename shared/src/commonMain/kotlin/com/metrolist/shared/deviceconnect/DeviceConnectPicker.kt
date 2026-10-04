package com.metrolist.shared.deviceconnect

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.approve
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.device_connect_account_mismatch
import com.metrolist.shared.generated.resources.device_connect_available
import com.metrolist.shared.generated.resources.device_connect_discovered
import com.metrolist.shared.generated.resources.device_connect_enable
import com.metrolist.shared.generated.resources.device_connect_grant_permission
import com.metrolist.shared.generated.resources.device_connect_offline
import com.metrolist.shared.generated.resources.device_connect_pair_code_accessibility
import com.metrolist.shared.generated.resources.device_connect_pair_code_message
import com.metrolist.shared.generated.resources.device_connect_pair_hint
import com.metrolist.shared.generated.resources.device_connect_pair_same_account_message
import com.metrolist.shared.generated.resources.device_connect_pair_title
import com.metrolist.shared.generated.resources.device_connect_paired
import com.metrolist.shared.generated.resources.device_connect_pairing
import com.metrolist.shared.generated.resources.device_connect_permission_needed
import com.metrolist.shared.generated.resources.device_connect_picker_title
import com.metrolist.shared.generated.resources.device_connect_play_on
import com.metrolist.shared.generated.resources.device_connect_summary
import com.metrolist.shared.generated.resources.device_connect_this_device_label
import com.metrolist.shared.generated.resources.device_connect_waiting_approval
import com.metrolist.shared.generated.resources.device_connect_waiting_peer
import com.metrolist.shared.generated.resources.error_title
import com.metrolist.shared.generated.resources.listen_together_connected
import com.metrolist.shared.generated.resources.listen_together_disconnected
import com.metrolist.shared.generated.resources.reject
import com.metrolist.shared.generated.resources.scrobble_connecting
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DeviceConnectPicker(
    state: DeviceConnectManager.State,
    syncState: DcSyncState,
    onEnable: () -> Unit,
    onTransferTo: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    permissionRequired: Boolean = false,
    centerTitle: Boolean = true,
    closeButtonModifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(Res.string.device_connect_picker_title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = if (centerTitle) TextAlign.Center else TextAlign.Start,
                modifier =
                    Modifier
                        .align(if (centerTitle) Alignment.Center else Alignment.CenterStart)
                        .padding(
                            start = if (centerTitle) 48.dp else 0.dp,
                            end = 48.dp,
                        ).semantics { heading() },
            )
            IconButton(
                onClick = onClose,
                modifier = closeButtonModifier.align(Alignment.CenterEnd),
            ) {
                Icon(
                    imageVector = MetrolistIcons.Outlined.Close,
                    contentDescription = stringResource(Res.string.close),
                )
            }
        }

        DeviceConnectPlaybackStatus(syncState)

        if (!state.enabled) {
            Text(
                text =
                    stringResource(
                        if (permissionRequired) {
                            Res.string.device_connect_permission_needed
                        } else {
                            Res.string.device_connect_summary
                        },
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onEnable, modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(
                        if (permissionRequired) {
                            Res.string.device_connect_grant_permission
                        } else {
                            Res.string.device_connect_enable
                        },
                    ),
                )
            }
        } else {
            val controlling = syncState.targetId != null && syncState.targetId != state.localDeviceId
            val peersById = state.peers.associateBy { it.id }
            val rowCount = state.pairedDevices.size + 1
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(Res.string.device_connect_play_on),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.semantics { heading() },
                )
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    SegmentedListItem(
                        onClick = { onTransferTo(state.localDeviceId) },
                        enabled = controlling,
                        shapes = deviceConnectSegmentedShapes(0, rowCount),
                        colors = deviceConnectSegmentedColors(connected = !controlling),
                        verticalAlignment = Alignment.CenterVertically,
                        leadingContent = { DeviceConnectPickerIcon(state.localDeviceType, connected = !controlling) },
                        supportingContent = {
                            Text(deviceConnectDeviceMetadata(state.localDeviceType, getDeviceModelString()))
                        },
                        trailingContent =
                            if (controlling) {
                                null
                            } else {
                                { Icon(imageVector = MetrolistIcons.Filled.Check, contentDescription = null) }
                            },
                        modifier = Modifier.semantics { role = Role.Button },
                    ) {
                        Text(stringResource(Res.string.device_connect_this_device_label))
                    }
                    state.pairedDevices.forEachIndexed { index, device ->
                        val peer = peersById[device.deviceId]
                        val connected = peer?.state == DeviceConnectManager.PeerState.CONNECTED
                        val connecting =
                            peer?.state == DeviceConnectManager.PeerState.CONNECTING ||
                                peer?.state == DeviceConnectManager.PeerState.HANDSHAKING
                        val selected = connected && syncState.targetId == device.deviceId
                        val unavailable = !connected && !connecting
                        val status =
                            stringResource(
                                when {
                                    selected -> Res.string.listen_together_connected
                                    connected -> Res.string.device_connect_available
                                    connecting -> Res.string.scrobble_connecting
                                    else -> Res.string.device_connect_offline
                                },
                            )
                        SegmentedListItem(
                            onClick = { onTransferTo(device.deviceId) },
                            enabled = connected && !selected,
                            shapes = deviceConnectSegmentedShapes(index + 1, rowCount),
                            colors = deviceConnectSegmentedColors(connected = selected, offline = !connected),
                            verticalAlignment = Alignment.CenterVertically,
                            leadingContent = {
                                DeviceConnectPickerIcon(device.deviceType, connected = selected, offline = !connected)
                            },
                            supportingContent = {
                                Text(deviceConnectDeviceMetadata(device.deviceType, device.model))
                            },
                            trailingContent =
                                when {
                                    selected -> {
                                        { Icon(imageVector = MetrolistIcons.Filled.Check, contentDescription = null) }
                                    }

                                    connecting -> {
                                        { Icon(imageVector = MetrolistIcons.Outlined.Sync, contentDescription = null) }
                                    }

                                    unavailable -> {
                                        { Icon(imageVector = MetrolistIcons.Outlined.Block, contentDescription = null) }
                                    }

                                    else -> {
                                        null
                                    }
                                },
                            modifier =
                                Modifier.semantics {
                                    role = Role.Button
                                    stateDescription = status
                                },
                        ) {
                            Text(device.deviceName.ifBlank { device.deviceId })
                        }
                    }
                }
            }
            Text(
                text = stringResource(Res.string.device_connect_pair_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.size(4.dp))
    }
}

/** Shows incoming pairing approvals wherever the user currently is, since the other device starts them. */
@Composable
fun DeviceConnectPairingHost(
    state: DeviceConnectManager.State,
    onApprovePairing: (String) -> Unit,
    onRejectPairing: (String) -> Unit,
) {
    state.pairingRequests.firstOrNull { it.requiresApproval }?.let { request ->
        DeviceConnectPairingDialog(
            request = request,
            onApprove = { onApprovePairing(request.requestId) },
            onReject = { onRejectPairing(request.requestId) },
        )
    }
}

@Composable
internal fun DeviceConnectPickerIcon(
    deviceType: DeviceConnectDeviceType,
    connected: Boolean = false,
    offline: Boolean = false,
    error: Boolean = false,
) {
    DeviceConnectDeviceTypeIcon(
        deviceType = deviceType,
        tint =
            when {
                connected -> MaterialTheme.colorScheme.onPrimary
                error -> MaterialTheme.colorScheme.onErrorContainer
                offline -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
        containerColor =
            when {
                connected -> MaterialTheme.colorScheme.primary
                error -> MaterialTheme.colorScheme.errorContainer
                offline -> MaterialTheme.colorScheme.surfaceContainer
                else -> MaterialTheme.colorScheme.surfaceContainerHighest
            },
    )
}

@Composable
fun deviceConnectPeerStatus(
    peer: DeviceConnectManager.PeerDevice,
    isPaired: Boolean,
    pairingRequest: DeviceConnectManager.PairingRequest?,
    showConnected: Boolean,
    showAvailable: Boolean,
): String =
    stringResource(
        when {
            pairingRequest?.requiresApproval == true -> {
                Res.string.device_connect_waiting_approval
            }

            pairingRequest != null -> {
                Res.string.device_connect_waiting_peer
            }

            peer.state == DeviceConnectManager.PeerState.CONNECTED && showConnected -> {
                Res.string.listen_together_connected
            }

            peer.state == DeviceConnectManager.PeerState.CONNECTING -> {
                Res.string.scrobble_connecting
            }

            peer.state == DeviceConnectManager.PeerState.HANDSHAKING -> {
                Res.string.device_connect_pairing
            }

            peer.state == DeviceConnectManager.PeerState.ACCOUNT_MISMATCH -> {
                Res.string.device_connect_account_mismatch
            }

            peer.state == DeviceConnectManager.PeerState.ERROR -> {
                Res.string.error_title
            }

            peer.state == DeviceConnectManager.PeerState.DISCONNECTED && !showAvailable -> {
                Res.string.listen_together_disconnected
            }

            showAvailable -> {
                Res.string.device_connect_available
            }

            peer.state == DeviceConnectManager.PeerState.CONNECTED || isPaired -> {
                Res.string.device_connect_paired
            }

            peer.state == DeviceConnectManager.PeerState.DISCONNECTED -> {
                Res.string.listen_together_disconnected
            }

            else -> {
                Res.string.device_connect_discovered
            }
        },
    )

@Composable
fun DeviceConnectPairingDialog(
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
                    val codeDescription = stringResource(Res.string.device_connect_pair_code_accessibility, spokenCode)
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
