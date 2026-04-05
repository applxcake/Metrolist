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
fun StorageSettingsScreen(onNavigateBack: () -> Unit) {
    // Stubbed state variables for demonstration
    var enableSongCache by remember { mutableStateOf(true) }
    var enableImageCache by remember { mutableStateOf(true) }
    var enableOfflineMode by remember { mutableStateOf(false) }
    var enableAutoCleanup by remember { mutableStateOf(true) }
    var selectedCacheSize by remember { mutableStateOf("1 GB") }

    LegacySettingsSubScreen(
        title = "Storage",
        onNavigateBack = onNavigateBack,
    ) {
        Material3SettingsGroup(
            title = "Cache Management",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Enable song cache") },
                        description = { Text("Cache songs locally for faster playback") },
                        trailingContent = {
                            Switch(
                                checked = enableSongCache,
                                onCheckedChange = { enableSongCache = it },
                            )
                        },
                        onClick = { enableSongCache = !enableSongCache },
                    ),
                    Material3SettingsItem(
                        title = { Text("Cache size limit") },
                        description = { Text("Maximum storage: $selectedCacheSize") },
                        onClick = { /* TODO: Show size selection */ },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Offline Features",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Offline mode") },
                        description = { Text("Download songs for offline playback") },
                        trailingContent = {
                            Switch(
                                checked = enableOfflineMode,
                                onCheckedChange = { enableOfflineMode = it },
                            )
                        },
                        onClick = { enableOfflineMode = !enableOfflineMode },
                    ),
                    Material3SettingsItem(
                        title = { Text("Image caching") },
                        description = { Text("Cache album artwork and images") },
                        trailingContent = {
                            Switch(
                                checked = enableImageCache,
                                onCheckedChange = { enableImageCache = it },
                            )
                        },
                        onClick = { enableImageCache = !enableImageCache },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Maintenance",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Automatic cleanup") },
                        description = { Text("Remove old cached files automatically") },
                        trailingContent = {
                            Switch(
                                checked = enableAutoCleanup,
                                onCheckedChange = { enableAutoCleanup = it },
                            )
                        },
                        onClick = { enableAutoCleanup = !enableAutoCleanup },
                    ),
                ),
        )
    }
}
