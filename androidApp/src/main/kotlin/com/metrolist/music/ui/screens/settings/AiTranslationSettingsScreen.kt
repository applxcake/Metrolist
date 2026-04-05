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
fun AiTranslationSettingsScreen(onNavigateBack: () -> Unit) {
    // Stubbed state variables for demonstration
    var enableAiTranslation by remember { mutableStateOf(true) }
    var enableAutoTranslation by remember { mutableStateOf(false) }
    var enableLyricsTranslation by remember { mutableStateOf(true) }
    var enableOfflineTranslation by remember { mutableStateOf(false) }
    var selectedTranslationProvider by remember { mutableStateOf("Google Translate") }

    LegacySettingsSubScreen(
        title = "AI & Translation",
        onNavigateBack = onNavigateBack,
    ) {
        Material3SettingsGroup(
            title = "AI Features",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Enable AI translation") },
                        description = { Text("Translate song titles and lyrics using AI") },
                        trailingContent = {
                            Switch(
                                checked = enableAiTranslation,
                                onCheckedChange = { enableAiTranslation = it },
                            )
                        },
                        onClick = { enableAiTranslation = !enableAiTranslation },
                    ),
                    Material3SettingsItem(
                        title = { Text("Translation provider") },
                        description = { Text("Current: $selectedTranslationProvider") },
                        onClick = { /* TODO: Show provider selection */ },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Translation Settings",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Auto-translate") },
                        description = { Text("Automatically translate non-native content") },
                        trailingContent = {
                            Switch(
                                checked = enableAutoTranslation,
                                onCheckedChange = { enableAutoTranslation = it },
                            )
                        },
                        onClick = { enableAutoTranslation = !enableAutoTranslation },
                    ),
                    Material3SettingsItem(
                        title = { Text("Lyrics translation") },
                        description = { Text("Translate song lyrics in real-time") },
                        trailingContent = {
                            Switch(
                                checked = enableLyricsTranslation,
                                onCheckedChange = { enableLyricsTranslation = it },
                            )
                        },
                        onClick = { enableLyricsTranslation = !enableLyricsTranslation },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Material3SettingsGroup(
            title = "Offline",
            items =
                listOf(
                    Material3SettingsItem(
                        title = { Text("Offline translation") },
                        description = { Text("Download translation models for offline use") },
                        trailingContent = {
                            Switch(
                                checked = enableOfflineTranslation,
                                onCheckedChange = { enableOfflineTranslation = it },
                            )
                        },
                        onClick = { enableOfflineTranslation = !enableOfflineTranslation },
                    ),
                ),
        )
    }
}
