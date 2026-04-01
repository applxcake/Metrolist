package com.metrolist.music.ui.screens

import androidx.compose.runtime.Composable

@Composable
fun AppearanceScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(title = "Appearance", onNavigateBack = onNavigateBack)
}
