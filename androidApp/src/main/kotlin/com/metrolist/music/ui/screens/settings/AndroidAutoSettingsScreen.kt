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
fun AndroidAutoSettingsScreen(onNavigateBack: () -> Unit) {
    // Stubbed state variables for demonstration
    var enableAndroidAuto by remember { mutableStateOf(true) }
    var enableVoiceCommands by remember { mutableStateOf(true) }
    var enableSmartReply by remember { mutableStateOf(false) }
    var enableCarModeLauncher by remember { mutableStateOf(true) }
    var selectedAudioQuality by remember { mutableStateOf("High") }

    LegacySettingsSubScreen(
        title = "Android Auto",
        onNavigateBack = onNavigateBack,
    ) {
        Material3SettingsGroup(
            title = "Integration",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Enable Android Auto") },
                        description = { Text("Allow Metrolist to work with Android Auto") },
                        trailingContent = {
                            Switch(
                                checked = enableAndroidAuto,
                                onCheckedChange = { enableAndroidAuto = it },
                            )
                        },
                        onClick = { enableAndroidAuto = !enableAndroidAuto },
                    ),
                    Material3SettingsItem(
                        title = { Text("Car mode launcher") },
                        description = { Text("Automatically launch when connected to car") },
                        trailingContent = {
                            Switch(
                                checked = enableCarModeLauncher,
                                onCheckedChange = { enableCarModeLauncher = it },
                            )
                        },
                        onClick = { enableCarModeLauncher = !enableCarModeLauncher },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Voice Control",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Voice commands") },
                        description = { Text("Control playback using voice commands") },
                        trailingContent = {
                            Switch(
                                checked = enableVoiceCommands,
                                onCheckedChange = { enableVoiceCommands = it },
                            )
                        },
                        onClick = { enableVoiceCommands = !enableVoiceCommands },
                    ),
                    Material3SettingsItem(
                        title = { Text("Smart reply") },
                        description = { Text("AI-powered voice command responses") },
                        trailingContent = {
                            Switch(
                                checked = enableSmartReply,
                                onCheckedChange = { enableSmartReply = it },
                            )
                        },
                        onClick = { enableSmartReply = !enableSmartReply },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Audio",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Audio quality") },
                        description = { Text("Playback quality for car audio: $selectedAudioQuality") },
                        onClick = { /* TODO: Show quality selection */ },
                    ),
                ),
        )
    }
}
