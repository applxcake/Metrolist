package com.metrolist.music.ui.screens

import androidx.compose.runtime.Composable

@Composable
fun PlayerAudioScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(title = "Player & Audio", onNavigateBack = onNavigateBack)
}
