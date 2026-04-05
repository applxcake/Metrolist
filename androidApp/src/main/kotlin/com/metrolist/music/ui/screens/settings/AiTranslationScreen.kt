/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.metrolist.music.ui.component.Material3SettingsGroup
import com.metrolist.music.ui.component.Material3SettingsItem

@Composable
fun AiTranslationScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(
        title = "AI & Translation",
        onNavigateBack = onNavigateBack
    ) {
        Material3SettingsGroup(
            title = "AI Translation",
            items = listOf(
                Material3SettingsItem(
                    title = { Text("AI-powered lyrics translation") },
                    description = { Text("AI translation features will be available in a future update") },
                    onClick = { /* Coming Soon */ }
                )
            )
        )
    }
}
