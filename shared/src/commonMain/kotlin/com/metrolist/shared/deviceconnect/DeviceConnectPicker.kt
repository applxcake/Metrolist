package com.metrolist.shared.deviceconnect

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.approve
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.device_connect_account_mismatch
import com.metrolist.shared.generated.resources.device_connect_available
import com.metrolist.shared.generated.resources.device_connect_devices
import com.metrolist.shared.generated.resources.device_connect_discovered
import com.metrolist.shared.generated.resources.device_connect_enable
import com.metrolist.shared.generated.resources.device_connect_grant_permission
import com.metrolist.shared.generated.resources.device_connect_offline
import com.metrolist.shared.generated.resources.device_connect_pair_code_accessibility
import com.metrolist.shared.generated.resources.device_connect_pair_code_message
import com.metrolist.shared.generated.resources.device_connect_pair_same_account_message
import com.metrolist.shared.generated.resources.device_connect_pair_title
import com.metrolist.shared.generated.resources.device_connect_paired
import com.metrolist.shared.generated.resources.device_connect_pairing
import com.metrolist.shared.generated.resources.device_connect_permission_needed
import com.metrolist.shared.generated.resources.device_connect_picker_title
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
    onConnect: (String) -> Unit,
    onSetAudioOutput: (String, Boolean) -> Unit,
    onDisconnect: (String) -> Unit,
    onApprovePairing: (String) -> Unit,
    onRejectPairing: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    permissionRequired: Boolean = false,
    centerTitle: Boolean = true,
    closeButtonModifier: Modifier = Modifier,
) {
    val hasRemoteMembers = syncState.members.any { it != state.localDeviceId }
    val positionSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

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

        DeviceConnectPlaybackStatus(syncState, showActive = false)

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
            AnimatedContent(
                targetState = state to syncState,
                modifier = Modifier.fillMaxWidth(),
                transitionSpec = {
                    val groupsDevices =
                        targetState.second.members.any { it != targetState.first.localDeviceId }
                    val direction = if (groupsDevices) SlideDirection.Up else SlideDirection.Down

                    (
                        slideIntoContainer(
                            towards = direction,
                            animationSpec = positionSpec,
                            initialOffset = { it / 6 },
                        ) + fadeIn(animationSpec = effectsSpec)
                    ).togetherWith(
                        slideOutOfContainer(
                            towards = direction,
                            animationSpec = positionSpec,
                            targetOffset = { it / 6 },
                        ) + fadeOut(animationSpec = effectsSpec),
                    ).using(
                        SizeTransform(
                            clip = true,
                            sizeAnimationSpec = { _, _ -> spatialSpec },
                        ),
                    )
                },
                contentAlignment = Alignment.TopStart,
                contentKey = { (deviceState, playbackState) ->
                    playbackState.members.any { it != deviceState.localDeviceId }
                },
                label = "Device Connect members",
            ) { (animatedState, animatedSyncState) ->
                val animatedHasRemoteMembers =
                    animatedSyncState.members.any { it != animatedState.localDeviceId }
                val pairedIds = animatedState.pairedDevices.mapTo(mutableSetOf()) { it.deviceId }
                val visiblePeerIds = animatedState.peers.mapTo(mutableSetOf()) { it.id }
                val peers = animatedState.peers.filterNot { it.id in animatedSyncState.members }
                val offlinePeers =
                    animatedState.pairedDevices.filterNot {
                        it.deviceId in visiblePeerIds || it.deviceId in animatedSyncState.members
                    }

                Column(
                    modifier =
                        if (animatedHasRemoteMembers == hasRemoteMembers) {
                            Modifier.fillMaxWidth()
                        } else {
                            Modifier.fillMaxWidth().clearAndSetSemantics {}
                        },
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (animatedHasRemoteMembers) {
                        DeviceConnectAudioOutputs(animatedSyncState, animatedState, onSetAudioOutput, onDisconnect)
                    } else {
                        DeviceConnectLocalRow(animatedState)
                    }

                    if (peers.isNotEmpty() || offlinePeers.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(Res.string.device_connect_devices),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.semantics { heading() },
                            )
                            val rowCount = peers.size + offlinePeers.size
                            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                                peers.forEachIndexed { index, peer ->
                                    val request = animatedState.pairingRequests.firstOrNull { it.deviceId == peer.id }
                                    val inPlaybackGroup = peer.id in animatedSyncState.members
                                    val transient =
                                        request != null ||
                                            peer.state == DeviceConnectManager.PeerState.CONNECTING ||
                                            peer.state == DeviceConnectManager.PeerState.HANDSHAKING
                                    val unavailable =
                                        peer.state == DeviceConnectManager.PeerState.DISCONNECTED
                                    val failed =
                                        peer.state == DeviceConnectManager.PeerState.ACCOUNT_MISMATCH ||
                                            peer.state == DeviceConnectManager.PeerState.ERROR
                                    val blocked = peer.state == DeviceConnectManager.PeerState.ACCOUNT_MISMATCH
                                    val status =
                                        deviceConnectPeerStatus(
                                            peer = peer,
                                            isPaired = peer.id in pairedIds,
                                            pairingRequest = request,
                                            showConnected = inPlaybackGroup,
                                            showAvailable = !unavailable,
                                        )
                                    val canConnect = !transient && !unavailable && !blocked
                                    SegmentedListItem(
                                        onClick = { onConnect(peer.id) },
                                        enabled = canConnect,
                                        shapes = deviceConnectSegmentedShapes(index, rowCount),
                                        colors =
                                            deviceConnectSegmentedColors(
                                                connected = inPlaybackGroup,
                                                offline = transient || unavailable,
                                                error = failed,
                                            ),
                                        verticalAlignment = Alignment.CenterVertically,
                                        leadingContent = {
                                            DeviceConnectPickerIcon(
                                                peer.deviceType,
                                                connected = inPlaybackGroup,
                                                offline = transient || unavailable,
                                                error = failed,
                                            )
                                        },
                                        supportingContent = {
                                            Text(deviceConnectDeviceMetadata(peer.deviceType, peer.model))
                                        },
                                        trailingContent =
                                            when {
                                                failed -> {
                                                    {
                                                        Icon(
                                                            imageVector = MetrolistIcons.Filled.Warning,
                                                            contentDescription = null,
                                                        )
                                                    }
                                                }

                                                transient || unavailable -> {
                                                    {
                                                        Icon(
                                                            imageVector =
                                                                if (unavailable) {
                                                                    MetrolistIcons.Outlined.Block
                                                                } else {
                                                                    MetrolistIcons.Outlined.Sync
                                                                },
                                                            contentDescription = null,
                                                        )
                                                    }
                                                }

                                                inPlaybackGroup -> {
                                                    {
                                                        Icon(
                                                            imageVector = MetrolistIcons.Filled.Check,
                                                            contentDescription = null,
                                                        )
                                                    }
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
                                        Text(peer.name.ifBlank { peer.id })
                                    }
                                }
                                offlinePeers.forEachIndexed { index, peer ->
                                    val shapes = deviceConnectSegmentedShapes(peers.size + index, rowCount)
                                    val offline = stringResource(Res.string.device_connect_offline)
                                    SegmentedListItem(
                                        onClick = {},
                                        enabled = false,
                                        shapes = shapes,
                                        leadingContent = { DeviceConnectPickerIcon(peer.deviceType, offline = true) },
                                        supportingContent = {
                                            Text(deviceConnectDeviceMetadata(peer.deviceType, peer.model))
                                        },
                                        trailingContent = {
                                            Icon(
                                                imageVector = MetrolistIcons.Outlined.Block,
                                                contentDescription = null,
                                            )
                                        },
                                        colors = deviceConnectSegmentedColors(offline = true),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .semantics {
                                                    role = Role.Button
                                                    stateDescription = offline
                                                },
                                    ) {
                                        Text(peer.deviceName.ifBlank { peer.deviceId })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.size(4.dp))
    }

    state.pairingRequests.firstOrNull { it.requiresApproval }?.let { request ->
        DeviceConnectPairingDialog(
            request = request,
            onApprove = { onApprovePairing(request.requestId) },
            onReject = { onRejectPairing(request.requestId) },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DeviceConnectLocalRow(state: DeviceConnectManager.State) {
    ListItem(
        headlineContent = {
            Text(stringResource(Res.string.device_connect_this_device_label))
        },
        leadingContent = { DeviceConnectPickerIcon(state.localDeviceType) },
        supportingContent = {
            Text(deviceConnectDeviceMetadata(state.localDeviceType, getDeviceModelString()))
        },
        colors = deviceConnectSegmentedColors(),
        modifier = Modifier.fillMaxWidth().clip(deviceConnectSegmentedShapes(0, 1).shape),
    )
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
