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
fun BackupRestoreSettingsScreen(onNavigateBack: () -> Unit) {
    // Stubbed state variables for demonstration
    var enableAutoBackup by remember { mutableStateOf(true) }
    var enableCloudSync by remember { mutableStateOf(false) }
    var enablePlaylistBackup by remember { mutableStateOf(true) }
    var enableSettingsBackup by remember { mutableStateOf(true) }
    var selectedBackupFrequency by remember { mutableStateOf("Weekly") }

    LegacySettingsSubScreen(
        title = "Backup & Restore",
        onNavigateBack = onNavigateBack,
    ) {
        Material3SettingsGroup(
            title = "Backup",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Automatic backup") },
                        description = { Text("Automatically backup your data") },
                        trailingContent = {
                            Switch(
                                checked = enableAutoBackup,
                                onCheckedChange = { enableAutoBackup = it },
                            )
                        },
                        onClick = { enableAutoBackup = !enableAutoBackup },
                    ),
                    Material3SettingsItem(
                        title = { Text("Backup frequency") },
                        description = { Text("How often to backup: $selectedBackupFrequency") },
                        onClick = { /* TODO: Show frequency selection */ },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Cloud Sync",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Cloud synchronization") },
                        description = { Text("Sync data across multiple devices") },
                        trailingContent = {
                            Switch(
                                checked = enableCloudSync,
                                onCheckedChange = { enableCloudSync = it },
                            )
                        },
                        onClick = { enableCloudSync = !enableCloudSync },
                    ),
                    Material3SettingsItem(
                        title = { Text("Playlist backup") },
                        description = { Text("Include playlists in backups") },
                        trailingContent = {
                            Switch(
                                checked = enablePlaylistBackup,
                                onCheckedChange = { enablePlaylistBackup = it },
                            )
                        },
                        onClick = { enablePlaylistBackup = !enablePlaylistBackup },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Data",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Settings backup") },
                        description = { Text("Include app settings in backups") },
                        trailingContent = {
                            Switch(
                                checked = enableSettingsBackup,
                                onCheckedChange = { enableSettingsBackup = it },
                            )
                        },
                        onClick = { enableSettingsBackup = !enableSettingsBackup },
                    ),
                ),
        )
    }
}
