/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.metrolist.music.ui.screens.settings.LegacySettingsSubScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntegrationsScreen(onNavigateBack: () -> Unit) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    LegacySettingsSubScreen(title = "Integrations", onNavigateBack = onNavigateBack)
}
