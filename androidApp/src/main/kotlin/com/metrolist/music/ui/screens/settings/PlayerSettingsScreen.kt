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
fun PlayerSettingsScreen(onNavigateBack: () -> Unit) {
    // Stubbed state variables for demonstration
    var enableSkipSilence by remember { mutableStateOf(false) }
    var enableAudioNormalization by remember { mutableStateOf(true) }
    var enablePersistentQueue by remember { mutableStateOf(true) }
    var enableAutoPlay by remember { mutableStateOf(false) }
    var enableGaplessPlayback by remember { mutableStateOf(true) }

    LegacySettingsSubScreen(
        title = "Player Settings",
        onNavigateBack = onNavigateBack,
    ) {
        Material3SettingsGroup(
            title = "Playback",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Audio normalization") },
                        description = { Text("Normalize volume across tracks") },
                        trailingContent = {
                            Switch(
                                checked = enableAudioNormalization,
                                onCheckedChange = { enableAudioNormalization = it },
                            )
                        },
                        onClick = { enableAudioNormalization = !enableAudioNormalization },
                    ),
                    Material3SettingsItem(
                        title = { Text("Gapless playback") },
                        description = { Text("Seamless transitions between tracks") },
                        trailingContent = {
                            Switch(
                                checked = enableGaplessPlayback,
                                onCheckedChange = { enableGaplessPlayback = it },
                            )
                        },
                        onClick = { enableGaplessPlayback = !enableGaplessPlayback },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Queue",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Persistent queue") },
                        description = { Text("Remember queue between app restarts") },
                        trailingContent = {
                            Switch(
                                checked = enablePersistentQueue,
                                onCheckedChange = { enablePersistentQueue = it },
                            )
                        },
                        onClick = { enablePersistentQueue = !enablePersistentQueue },
                    ),
                    Material3SettingsItem(
                        title = { Text("Skip silence") },
                        description = { Text("Skip silent parts in tracks") },
                        trailingContent = {
                            Switch(
                                checked = enableSkipSilence,
                                onCheckedChange = { enableSkipSilence = it },
                            )
                        },
                        onClick = { enableSkipSilence = !enableSkipSilence },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Controls",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Auto play") },
                        description = { Text("Automatically play similar songs when queue ends") },
                        trailingContent = {
                            Switch(
                                checked = enableAutoPlay,
                                onCheckedChange = { enableAutoPlay = it },
                            )
                        },
                        onClick = { enableAutoPlay = !enableAutoPlay },
                    ),
                ),
        )
    }
}
