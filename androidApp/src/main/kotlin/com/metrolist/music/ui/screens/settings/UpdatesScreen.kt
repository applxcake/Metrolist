package com.metrolist.music.ui.screens.settings

import androidx.compose.runtime.Composable

@Composable
fun UpdatesScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(title = "Updates", onNavigateBack = onNavigateBack)
}
