package com.metrolist.desktop.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.ui.screens.settings.ListenTogetherSettingsContent
import com.metrolist.shared.listentogether.ListenTogetherManager
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.listentogether.ListenTogetherScreen as SharedListenTogetherScreen

@Composable
fun ListenTogetherScreen(manager: ListenTogetherManager) {
    val navigator = LocalNavigator.current
    var showSettings by remember { mutableStateOf(false) }

    if (showSettings) {
        ListenTogetherSettingsContent(
            manager = manager,
            onNavigateBack = { showSettings = false },
        )
    } else {
        SharedListenTogetherScreen(
            manager = manager,
            onNavigateBack = navigator::goBack,
            onNavigateToSettings = { showSettings = true },
            onCopyText = { _, text -> AppState.copyToClipboard(text) },
        )
    }
}
