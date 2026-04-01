package com.metrolist.music.ui.screens

import androidx.compose.runtime.Composable

@Composable
fun StorageScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(title = "Storage", onNavigateBack = onNavigateBack)
}
