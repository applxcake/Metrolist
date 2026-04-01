package com.metrolist.music.ui.screens

import androidx.compose.runtime.Composable

@Composable
fun AboutScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(title = "About Metrolist", onNavigateBack = onNavigateBack)
}
