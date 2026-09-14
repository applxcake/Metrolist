/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Debug bottom sheet for DeviceConnect (Phase 1). Lets you enable the local server,
 * discover same-account devices on the LAN, run a loopback self-test, and watch the
 * encrypted handshake / connection states + a live log.
 */

@file:Suppress("FunctionName")

package com.metrolist.android.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.metrolist.android.R
import com.metrolist.android.deviceconnect.AndroidDeviceConnect
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.shared.deviceconnect.DeviceConnectManager
import com.metrolist.shared.deviceconnect.LogLevel
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.launch

/** Log view filters for the Device Connect debug sheet. */
private enum class LogFilter { EVENTS, FRAMES, ALL }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceConnectSheet(onDismissRequest: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val manager = AndroidDeviceConnect.manager
    val state by manager.state.collectAsState()
    val scope = rememberCoroutineScope()

    var logFilter by remember { mutableStateOf(LogFilter.ALL) }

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

    var permissionGranted by remember { mutableStateOf(true) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            permissionGranted = granted
            if (granted && !state.enabled) scope.launch { manager.enable(context.applicationContext) }
        }

    LaunchedEffect(Unit) {
        permissionGranted =
            if (Build.VERSION.SDK_INT >= 33) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.NEARBY_WIFI_DEVICES,
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
    }

    AdaptiveModalBottomSheet(onDismissRequest = onDismissRequest) {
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

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (state.enabled) R.string.disable else R.string.device_connect_enable),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.weight(1f))
                Switch(
                    checked = state.enabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            if (permissionGranted || Build.VERSION.SDK_INT < 33) {
                                scope.launch { manager.enable(context.applicationContext) }
                            } else {
                                launcher.launch(Manifest.permission.NEARBY_WIFI_DEVICES)
                            }
                        } else {
                            manager.disable()
                        }
                    },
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
                    stringResource(R.string.device_connect_open_mode),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else if (state.enabled) {
                Text(
                    stringResource(R.string.device_connect_running, state.serverPort, state.localAddress.ifBlank { "?" }),
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            if (state.enabled && state.localDeviceName.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.device_connect_this_device, state.localDeviceName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (!permissionGranted && Build.VERSION.SDK_INT >= 33) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.device_connect_permission_needed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(4.dp))
                Button(onClick = { launcher.launch(Manifest.permission.NEARBY_WIFI_DEVICES) }) {
                    Text(stringResource(R.string.device_connect_grant_permission))
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.device_connect_devices), style = MaterialTheme.typography.titleMedium)

            if (state.peers.isEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.device_connect_no_devices),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.peers.forEach { peer ->
                    DeviceConnectPeerRow(
                        peer = peer,
                        onConnect = { manager.connectToDiscovered(peer.id) },
                        onApprove = { manager.approve(peer) },
                        onDisconnect = { manager.disconnect(peer.id) },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { manager.loopbackTest() }) {
                    Text(stringResource(R.string.device_connect_loopback))
                }
                OutlinedButton(onClick = { manager.rescan() }) {
                    Text(stringResource(R.string.device_connect_rescan))
                }
                OutlinedButton(onClick = {
                    val logText = visibleLog.joinToString("\n") { it.formatted }
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText(resources.getString(R.string.device_connect_logs_clip_label), logText))
                    Toast.makeText(context, R.string.device_connect_logs_copied, Toast.LENGTH_SHORT).show()
                }) {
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
}

@Composable
private fun DeviceConnectPeerRow(
    peer: DeviceConnectManager.PeerDevice,
    onConnect: () -> Unit,
    onApprove: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val stateText =
        when (peer.state) {
            DeviceConnectManager.PeerState.CONNECTED -> stringResource(R.string.listen_together_connected)
            DeviceConnectManager.PeerState.CONNECTING -> stringResource(R.string.scrobble_connecting)
            DeviceConnectManager.PeerState.HANDSHAKING -> stringResource(R.string.device_connect_handshaking)
            DeviceConnectManager.PeerState.APPROVAL_REQUIRED -> stringResource(R.string.device_connect_confirm_pairing)
            DeviceConnectManager.PeerState.ACCOUNT_MISMATCH -> stringResource(R.string.device_connect_account_mismatch)
            DeviceConnectManager.PeerState.ERROR -> stringResource(R.string.error_title)
            DeviceConnectManager.PeerState.DISCONNECTED -> stringResource(R.string.listen_together_disconnected)
            else -> stringResource(R.string.device_connect_discovered)
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(peer.name.ifBlank { peer.id }, style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.device_connect_peer_status, peer.host, peer.port, stateText),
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
            if (peer.state == DeviceConnectManager.PeerState.APPROVAL_REQUIRED) {
                Text(
                    stringResource(R.string.device_connect_pairing_code, peer.pairingCode),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        if (peer.state == DeviceConnectManager.PeerState.CONNECTED) {
            Button(onClick = onDisconnect) { Text(stringResource(R.string.device_connect_disconnect)) }
        } else if (peer.state == DeviceConnectManager.PeerState.APPROVAL_REQUIRED) {
            Button(onClick = onApprove) { Text(stringResource(R.string.device_connect_confirm)) }
        } else if (peer.state == DeviceConnectManager.PeerState.ACCOUNT_MISMATCH) {
            Text(
                stringResource(R.string.device_connect_account_mismatch),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        } else if (peer.state != DeviceConnectManager.PeerState.CONNECTING &&
            peer.state != DeviceConnectManager.PeerState.HANDSHAKING
        ) {
            Button(onClick = onConnect) { Text(stringResource(R.string.connect)) }
        }
    }
}
