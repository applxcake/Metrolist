package com.metrolist.desktop.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.shared.ui.components.CastDeviceDialog

@Composable
fun DesktopCastDialog(onDismiss: () -> Unit) {
    val devices by PlayerState.castManager.devices.collectAsState()
    val state by PlayerState.castManager.state.collectAsState()
    CastDeviceDialog(
        devices = devices,
        state = state,
        onDismiss = onDismiss,
        onStartDiscovery = PlayerState::startCastDiscovery,
        onStopDiscovery = PlayerState::stopCastDiscovery,
        onDeviceClick = PlayerState::castTo,
        onDisconnect = PlayerState::disconnectCast,
    )
}
