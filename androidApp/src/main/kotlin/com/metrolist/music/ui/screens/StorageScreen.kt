/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.metrolist.music.R
import com.metrolist.music.constants.*
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem
import com.metrolist.music.utils.rememberPreference

@Composable
fun StorageScreen(onNavigateBack: () -> Unit) {
    var enableSongCache by rememberPreference(EnableSongCacheKey, true)
    var maxSongCacheSize by rememberPreference(MaxSongCacheSizeKey, 1024)
    var maxImageCacheSize by rememberPreference(MaxImageCacheSizeKey, 512)

    SettingsSubScreen(
        title = "Storage",
        onNavigateBack = onNavigateBack
    ) {
        Material3SettingsGroup(
            title = "Cache Management",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.storage),
                    title = { Text("Enable song cache") },
                    description = { Text("Cache songs locally for faster playback and offline use") },
                    trailingContent = {
                        Switch(
                            checked = enableSongCache,
                            onCheckedChange = { enableSongCache = it }
                        )
                    },
                    onClick = { enableSongCache = !enableSongCache }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.time_auto),
                    title = { Text("Max song cache size") },
                    description = { Text("Current limit: $maxSongCacheSize MB") },
                    onClick = { /* TODO: Show dialog */ }
                ),
                Material3SettingsItem(
                    icon = painterResource(R.drawable.insert_photo),
                    title = { Text("Max image cache size") },
                    description = { Text("Current limit: $maxImageCacheSize MB") },
                    onClick = { /* TODO: Show dialog */ }
                )
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Advanced",
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.delete),
                    title = { Text("Clear all cache") },
                    description = { Text("Wipe all locally cached data including songs and images") },
                    onClick = { /* TODO: Show confirmation dialog */ }
                )
            )
        )
    }
}
