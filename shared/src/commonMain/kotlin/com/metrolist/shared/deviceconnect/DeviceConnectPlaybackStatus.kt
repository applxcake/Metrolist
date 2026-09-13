package com.metrolist.shared.deviceconnect

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.device_connect_audio_outputs_title
import com.metrolist.shared.generated.resources.device_connect_device_type_and_model
import com.metrolist.shared.generated.resources.device_connect_device_type_android_auto
import com.metrolist.shared.generated.resources.device_connect_device_type_android_phone
import com.metrolist.shared.generated.resources.device_connect_device_type_desktop
import com.metrolist.shared.generated.resources.device_connect_device_type_ios
import com.metrolist.shared.generated.resources.device_connect_device_type_unknown
import com.metrolist.shared.generated.resources.device_connect_device_type_wear_os
import com.metrolist.shared.generated.resources.device_connect_disconnect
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
import com.metrolist.shared.generated.resources.more_options_for
import com.metrolist.shared.generated.resources.unavailable
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun DeviceConnectDeviceTypeIcon(
    deviceType: DeviceConnectDeviceType,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    val icon =
        when (deviceType) {
            DeviceConnectDeviceType.ANDROID_PHONE -> MetrolistIcons.Outlined.PhoneAndroid
            DeviceConnectDeviceType.DESKTOP -> MetrolistIcons.Outlined.Computer
            DeviceConnectDeviceType.ANDROID_AUTO -> MetrolistIcons.Outlined.DirectionsCar
            DeviceConnectDeviceType.WEAR_OS -> MetrolistIcons.Outlined.Watch
            DeviceConnectDeviceType.IOS -> MetrolistIcons.Outlined.PhoneIphone
            DeviceConnectDeviceType.UNKNOWN -> MetrolistIcons.Outlined.DeviceUnknown
        }
    Surface(
        modifier = modifier.size(40.dp),
        shape = CircleShape,
        color = containerColor,
        contentColor = tint,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = tint,
            )
        }
    }
}

@Composable
fun deviceConnectDeviceMetadata(
    deviceType: DeviceConnectDeviceType,
    model: String = "",
): String {
    val type =
        stringResource(
            when (deviceType) {
                DeviceConnectDeviceType.ANDROID_PHONE -> Res.string.device_connect_device_type_android_phone
                DeviceConnectDeviceType.DESKTOP -> Res.string.device_connect_device_type_desktop
                DeviceConnectDeviceType.ANDROID_AUTO -> Res.string.device_connect_device_type_android_auto
                DeviceConnectDeviceType.WEAR_OS -> Res.string.device_connect_device_type_wear_os
                DeviceConnectDeviceType.IOS -> Res.string.device_connect_device_type_ios
                DeviceConnectDeviceType.UNKNOWN -> Res.string.device_connect_device_type_unknown
            },
        )
    return if (
        model.isBlank() ||
        deviceType == DeviceConnectDeviceType.DESKTOP ||
        model.equals(type, ignoreCase = true)
    ) {
        type
    } else {
        stringResource(Res.string.device_connect_device_type_and_model, type, model)
    }
}

@Composable
fun DeviceConnectPlaybackStatus(
    state: DcSyncState,
    showActive: Boolean = true,
) {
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
                    !showActive -> return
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
internal fun deviceConnectSegmentedShapes(
    index: Int,
    count: Int,
): ListItemShapes {
    val shapes = ListItemDefaults.segmentedShapes(index, count)
    val groupedShape = if (count == 1) shapes.selectedShape else shapes.shape
    return shapes.copy(
        shape = groupedShape,
        selectedShape = groupedShape,
        pressedShape = groupedShape,
        focusedShape = groupedShape,
        hoveredShape = groupedShape,
        draggedShape = groupedShape,
    )
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun deviceConnectSegmentedColors(
    connected: Boolean = false,
    offline: Boolean = false,
    error: Boolean = false,
): ListItemColors {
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
    val supportingContentColor =
        when {
            connected -> MaterialTheme.colorScheme.onPrimaryContainer
            error -> MaterialTheme.colorScheme.onErrorContainer
            offline -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    val disabledContentColor =
        if (offline) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f) else contentColor
    return ListItemDefaults.segmentedColors(
        containerColor = containerColor,
        contentColor = contentColor,
        leadingContentColor = supportingContentColor,
        trailingContentColor = supportingContentColor,
        supportingContentColor = supportingContentColor,
        disabledContainerColor = containerColor,
        disabledContentColor = disabledContentColor,
        disabledLeadingContentColor = supportingContentColor,
        disabledTrailingContentColor = supportingContentColor,
        disabledSupportingContentColor = supportingContentColor,
        selectedContainerColor = containerColor,
        selectedContentColor = contentColor,
        selectedLeadingContentColor = supportingContentColor,
        selectedTrailingContentColor = supportingContentColor,
        selectedSupportingContentColor = supportingContentColor,
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
fun DeviceConnectAudioOutputs(
    syncState: DcSyncState,
    deviceState: DeviceConnectManager.State,
    onCheckedChange: (String, Boolean) -> Unit,
    onDisconnect: (String) -> Unit,
) {
    if (syncState.sessionId == null || syncState.members.isEmpty()) return
    val localId = deviceState.localDeviceId
    val names =
        buildMap {
            deviceState.peers.forEach { put(it.id, it.name) }
            deviceState.pairedDevices.forEach {
                if (it.deviceId !in this) put(it.deviceId, it.deviceName)
            }
        }
    val deviceTypes =
        buildMap {
            put(localId, deviceState.localDeviceType)
            deviceState.peers.forEach { put(it.id, it.deviceType) }
            deviceState.pairedDevices.forEach {
                if (it.deviceId !in this) put(it.deviceId, it.deviceType)
            }
        }
    val models =
        buildMap {
            put(localId, getDeviceModelString())
            deviceState.peers.forEach { put(it.id, it.model) }
            deviceState.pairedDevices.forEach {
                if (it.deviceId !in this) put(it.deviceId, it.model)
            }
        }
    val members =
        syncState.members.sortedWith(
            compareBy<String> { it != localId }.thenBy { names[it].orEmpty() }.thenBy { it },
        )
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(Res.string.device_connect_audio_outputs_title),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() },
        )
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            members.forEachIndexed { index, deviceId ->
                key(deviceId) {
                    val checked = deviceId in syncState.audioOutputIds
                    val isLocal = deviceId == localId
                    val unavailable =
                        !isLocal &&
                            (
                                deviceId in syncState.reconnectingMembers ||
                                    deviceState.peers.none {
                                        it.id == deviceId && it.state == DeviceConnectManager.PeerState.CONNECTED
                                    }
                            )
                    val canToggle = !unavailable && (!checked || syncState.audioOutputIds.size > 1)
                    val deviceType = deviceTypes[deviceId] ?: DeviceConnectDeviceType.UNKNOWN
                    val model = models[deviceId].orEmpty()
                    val deviceName =
                        if (isLocal) {
                            stringResource(Res.string.device_connect_this_device_label)
                        } else {
                            names[deviceId].orEmpty().ifBlank { deviceId }
                        }
                    val shapes = deviceConnectSegmentedShapes(index, members.size)
                    var showMenu by remember { mutableStateOf(false) }
                    val menuLabel = stringResource(Res.string.more_options_for, deviceName)
                    val finalOutputRequired =
                        if (checked && !canToggle && !unavailable) {
                            stringResource(Res.string.device_connect_final_output_required)
                        } else {
                            null
                        }
                    SegmentedListItem(
                        checked = checked,
                        onCheckedChange = { enabled ->
                            if (canToggle) onCheckedChange(deviceId, enabled)
                        },
                        enabled = !unavailable,
                        shapes = shapes,
                        colors =
                            deviceConnectSegmentedColors(
                                connected = !unavailable,
                                offline = unavailable,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        content = {
                            Text(deviceName)
                        },
                        supportingContent = {
                            Text(deviceConnectDeviceMetadata(deviceType, model))
                        },
                        leadingContent = {
                            DeviceConnectPickerIcon(
                                deviceType,
                                connected = !unavailable,
                                offline = unavailable,
                            )
                        },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = null,
                                    enabled = canToggle,
                                )
                                Box {
                                    TooltipBox(
                                        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
                                        tooltip = { PlainTooltip { Text(menuLabel) } },
                                        state = rememberTooltipState(),
                                    ) {
                                        IconButton(onClick = { showMenu = true }, modifier = Modifier.size(48.dp)) {
                                            Icon(MetrolistIcons.Outlined.MoreVert, contentDescription = menuLabel)
                                        }
                                    }
                                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(Res.string.device_connect_disconnect)) },
                                            onClick = {
                                                showMenu = false
                                                onDisconnect(deviceId)
                                            },
                                        )
                                    }
                                }
                            }
                        },
                        modifier =
                            Modifier.semantics {
                                finalOutputRequired?.let { stateDescription = it }
                            },
                    )
                }
            }
        }
    }
}
