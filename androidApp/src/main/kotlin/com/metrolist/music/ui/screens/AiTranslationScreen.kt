package com.metrolist.music.ui.screens

import androidx.compose.runtime.Composable

@Composable
fun AiTranslationScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(title = "AI & Translation", onNavigateBack = onNavigateBack)
}
