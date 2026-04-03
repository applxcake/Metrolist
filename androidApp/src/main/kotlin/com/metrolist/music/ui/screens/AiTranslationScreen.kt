/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.metrolist.music.R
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
                    icon = Icons.Outlined.Translate,
                    title = { Text("AI-powered lyrics translation") },
                    description = { Text("AI translation features will be available in a future update") },
                    onClick = { /* Coming Soon */ }
                )
            )
        )
    }
}
