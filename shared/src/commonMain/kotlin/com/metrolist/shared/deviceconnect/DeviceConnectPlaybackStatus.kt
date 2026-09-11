package com.metrolist.shared.deviceconnect

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.device_connect_audio_outputs_title
import com.metrolist.shared.generated.resources.device_connect_final_output_required
import com.metrolist.shared.generated.resources.device_connect_handoff_failed
import com.metrolist.shared.generated.resources.device_connect_handoff_pending
import com.metrolist.shared.generated.resources.device_connect_reconnecting
import com.metrolist.shared.generated.resources.device_connect_split_conflict
import com.metrolist.shared.generated.resources.device_connect_sync_active
import com.metrolist.shared.generated.resources.device_connect_sync_conflict
import com.metrolist.shared.generated.resources.device_connect_sync_stale_queue
import com.metrolist.shared.generated.resources.device_connect_sync_too_large
import com.metrolist.shared.generated.resources.device_connect_this_device_label
import com.metrolist.shared.generated.resources.device_connect_unshareable_queue
import com.metrolist.shared.generated.resources.listen_together_blocked_by_host
import com.metrolist.shared.generated.resources.listen_together_error
import com.metrolist.shared.generated.resources.unavailable
import org.jetbrains.compose.resources.stringResource

@Composable
fun DeviceConnectPlaybackStatus(state: DcSyncState) {
    val resource =
        when (state.error) {
            DcSyncError.CONFLICT, DcSyncError.ROOM_ACTIVE -> {
                Res.string.device_connect_sync_conflict
            }

            DcSyncError.SPLIT_CONFLICT -> {
                Res.string.device_connect_split_conflict
            }

            DcSyncError.UNSHAREABLE_QUEUE -> {
                Res.string.device_connect_unshareable_queue
            }

            DcSyncError.NOT_ALLOWED -> {
                Res.string.listen_together_blocked_by_host
            }

            DcSyncError.FINAL_OUTPUT_REQUIRED -> {
                Res.string.device_connect_final_output_required
            }

            DcSyncError.STALE_QUEUE -> {
                Res.string.device_connect_sync_stale_queue
            }

            DcSyncError.TOO_LARGE -> {
                Res.string.device_connect_sync_too_large
            }

            DcSyncError.UNAVAILABLE -> {
                if (state.handoffFailed) Res.string.device_connect_handoff_failed else Res.string.unavailable
            }

            DcSyncError.INVALID_MESSAGE -> {
                Res.string.listen_together_error
            }

            null -> {
                when {
                    state.handoffPending -> Res.string.device_connect_handoff_pending
                    state.handoffFailed -> Res.string.device_connect_handoff_failed
                    state.reconnectingMembers.isNotEmpty() -> Res.string.device_connect_reconnecting
                    state.sessionId == null -> return
                    !state.playbackAvailable -> Res.string.unavailable
                    else -> Res.string.device_connect_sync_active
                }
            }
        }
    Text(
        text = stringResource(resource),
        style = MaterialTheme.typography.bodySmall,
        color = if (state.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun DeviceConnectAudioOutputs(
    syncState: DcSyncState,
    deviceState: DeviceConnectManager.State,
    onCheckedChange: (String, Boolean) -> Unit,
) {
    if (syncState.sessionId == null || syncState.members.isEmpty()) return
    val localId = deviceState.localDeviceId
    val names =
        buildMap {
            deviceState.peers.forEach { put(it.id, it.name) }
            deviceState.pairedDevices.forEach { putIfAbsent(it.deviceId, it.deviceName) }
        }
    val members =
        syncState.members.sortedWith(
            compareBy<String> { it != localId }.thenBy { names[it].orEmpty() }.thenBy { it },
        )
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(Res.string.device_connect_audio_outputs_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        members.forEach { deviceId ->
            val checked = deviceId in syncState.audioOutputIds
            val canChange = !checked || syncState.audioOutputIds.size > 1
            val isLocal = deviceId == localId
            ListItem(
                checked = checked,
                onCheckedChange = { onCheckedChange(deviceId, it) },
                enabled = canChange,
                content = {
                    Text(
                        if (isLocal) {
                            stringResource(Res.string.device_connect_this_device_label)
                        } else {
                            names[deviceId].orEmpty().ifBlank { deviceId }
                        },
                    )
                },
                supportingContent =
                    if (checked && !canChange) {
                        { Text(stringResource(Res.string.device_connect_final_output_required)) }
                    } else if (isLocal && deviceState.localDeviceName.isNotBlank()) {
                        { Text(deviceState.localDeviceName) }
                    } else {
                        null
                    },
                trailingContent = {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = null,
                        enabled = canChange,
                    )
                },
                modifier =
                    Modifier
                        .fillMaxWidth(),
            )
        }
    }
}
