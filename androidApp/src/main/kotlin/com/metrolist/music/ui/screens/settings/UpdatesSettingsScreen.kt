/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem

@Composable
fun UpdatesSettingsScreen(onNavigateBack: () -> Unit) {
    // Stubbed state variables for demonstration
    var enableAutoUpdates by remember { mutableStateOf(true) }
    var enableBetaUpdates by remember { mutableStateOf(false) }
    var enableNotifications by remember { mutableStateOf(true) }
    var enableWiFiOnly by remember { mutableStateOf(true) }
    var selectedUpdateChannel by remember { mutableStateOf("Stable") }

    LegacySettingsSubScreen(
        title = "Updates",
        onNavigateBack = onNavigateBack,
    ) {
        Material3SettingsGroup(
            title = "Automatic Updates",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Enable auto-updates") },
                        description = { Text("Automatically download and install updates") },
                        trailingContent = {
                            Switch(
                                checked = enableAutoUpdates,
                                onCheckedChange = { enableAutoUpdates = it },
                            )
                        },
                        onClick = { enableAutoUpdates = !enableAutoUpdates },
                    ),
                    Material3SettingsItem(
                        title = { Text("WiFi only") },
                        description = { Text("Download updates only on WiFi") },
                        trailingContent = {
                            Switch(
                                checked = enableWiFiOnly,
                                onCheckedChange = { enableWiFiOnly = it },
                            )
                        },
                        onClick = { enableWiFiOnly = !enableWiFiOnly },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Update Channel",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Release channel") },
                        description = { Text("Current: $selectedUpdateChannel releases") },
                        onClick = { /* TODO: Show channel selection */ },
                    ),
                    Material3SettingsItem(
                        title = { Text("Beta updates") },
                        description = { Text("Receive beta and preview releases") },
                        trailingContent = {
                            Switch(
                                checked = enableBetaUpdates,
                                onCheckedChange = { enableBetaUpdates = it },
                            )
                        },
                        onClick = { enableBetaUpdates = !enableBetaUpdates },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Notifications",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Update notifications") },
                        description = { Text("Notify when updates are available") },
                        trailingContent = {
                            Switch(
                                checked = enableNotifications,
                                onCheckedChange = { enableNotifications = it },
                            )
                        },
                        onClick = { enableNotifications = !enableNotifications },
                    ),
                ),
        )
    }
}
