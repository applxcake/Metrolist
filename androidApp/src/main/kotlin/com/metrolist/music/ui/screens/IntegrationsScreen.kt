package com.metrolist.music.ui.screens

import androidx.compose.runtime.Composable

@Composable
fun IntegrationsScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(title = "Integrations", onNavigateBack = onNavigateBack)
}
