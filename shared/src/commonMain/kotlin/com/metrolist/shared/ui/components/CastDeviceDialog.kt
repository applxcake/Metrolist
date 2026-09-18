package com.metrolist.shared.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.cast.CastConnectionStatus
import com.metrolist.shared.cast.CastDevice
import com.metrolist.shared.cast.CastError
import com.metrolist.shared.cast.CastProtocol
import com.metrolist.shared.cast.CastState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cast_connection_failed
import com.metrolist.shared.generated.resources.cast_no_media
import com.metrolist.shared.generated.resources.cast_playback_failed
import com.metrolist.shared.generated.resources.cast_to_device
import com.metrolist.shared.generated.resources.cast_unsupported_stream
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.connected_to_cast_device
import com.metrolist.shared.generated.resources.device_connect_title
import com.metrolist.shared.generated.resources.disconnect_cast
import com.metrolist.shared.generated.resources.dlna
import com.metrolist.shared.generated.resources.fcast
import com.metrolist.shared.generated.resources.google_cast
import com.metrolist.shared.generated.resources.no_cast_devices_found
import com.metrolist.shared.generated.resources.searching_for_cast_devices
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun CastDeviceDialog(
    devices: List<CastDevice>,
    state: CastState,
    onDismiss: () -> Unit,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onDeviceClick: (CastDevice) -> Unit,
    onDisconnect: () -> Unit,
    onDeviceConnectClick: (() -> Unit)? = null,
    isDeviceConnectActive: Boolean = false,
) {
    DisposableEffect(Unit) {
        onStartDiscovery()
        onDispose(onStopDiscovery)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.cast_to_device)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                onDeviceConnectClick?.let { onClick ->
                    ListItem(
                        headlineContent = { Text(stringResource(Res.string.device_connect_title)) },
                        leadingContent = {
                            Icon(
                                if (isDeviceConnectActive) MetrolistIcons.Filled.Devices else MetrolistIcons.Outlined.Devices,
                                contentDescription = null,
                            )
                        },
                        modifier = Modifier.clickable(onClick = onClick),
                    )
                    HorizontalDivider()
                }
                state.device?.takeIf { state.status != CastConnectionStatus.DISCONNECTED }?.let { device ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(Res.string.connected_to_cast_device, device.name),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(protocolName(device.protocol), style = MaterialTheme.typography.bodySmall)
                        if (state.status == CastConnectionStatus.CONNECTED) {
                            TextButton(onClick = onDisconnect) { Text(stringResource(Res.string.disconnect_cast)) }
                        } else {
                            CircularProgressIndicator()
                        }
                    }
                    HorizontalDivider()
                }
                state.error?.let { error ->
                    Text(
                        stringResource(error.stringResource),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (devices.isEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator()
                        Text(stringResource(Res.string.searching_for_cast_devices))
                    }
                    Text(stringResource(Res.string.no_cast_devices_found), style = MaterialTheme.typography.bodySmall)
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                        items(devices, key = CastDevice::id) { device ->
                            ListItem(
                                headlineContent = { Text(device.name) },
                                supportingContent = { Text(protocolName(device.protocol)) },
                                leadingContent = { Icon(MetrolistIcons.Default.Cast, contentDescription = null) },
                                modifier =
                                    Modifier.clickable(enabled = state.status != CastConnectionStatus.CONNECTING) {
                                        onDeviceClick(device)
                                    },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.close)) } },
    )
}

@Composable
private fun protocolName(protocol: CastProtocol): String =
    stringResource(
        when (protocol) {
            CastProtocol.FCAST -> Res.string.fcast
            CastProtocol.GOOGLE_CAST -> Res.string.google_cast
            CastProtocol.DLNA -> Res.string.dlna
        },
    )

private val CastError.stringResource: StringResource
    get() =
        when (this) {
            CastError.NO_MEDIA -> Res.string.cast_no_media
            CastError.UNSUPPORTED_STREAM -> Res.string.cast_unsupported_stream
            CastError.CONNECTION_FAILED -> Res.string.cast_connection_failed
            CastError.PLAYBACK_FAILED -> Res.string.cast_playback_failed
        }
