package com.metrolist.music.ui.screens

import androidx.compose.runtime.Composable

@Composable
fun BackupRestoreScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(title = "Backup & Restore", onNavigateBack = onNavigateBack)
}
