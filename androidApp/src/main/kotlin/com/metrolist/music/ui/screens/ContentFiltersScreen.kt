package com.metrolist.music.ui.screens

import androidx.compose.runtime.Composable

@Composable
fun ContentFiltersScreen(onNavigateBack: () -> Unit) {
    SettingsSubScreen(title = "Content & Filters", onNavigateBack = onNavigateBack)
}
