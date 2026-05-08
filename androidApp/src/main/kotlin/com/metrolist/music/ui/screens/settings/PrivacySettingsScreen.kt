/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.metrolist.music.R
import com.metrolist.music.constants.getPreferences

@Composable
fun PrivacySettingsScreen(onNavigateBack: () -> Unit) {
    val prefs = getPreferences()

    SettingsSubScreen(
        title = stringResource(R.string.privacy_settings_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.privacy_history),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.pause_listen_history),
                        checked = prefs.pauseListenHistory.value,
                        onCheckedChange = { prefs.pauseListenHistory.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.sync_history_to_youtube),
                        description = stringResource(R.string.sync_history_to_youtube_desc),
                        checked = prefs.syncHistoryToYouTube.value,
                        onCheckedChange = { prefs.syncHistoryToYouTube.value = it },
                    ),
                    ListChooserSettingsItem(
                        title = stringResource(R.string.history_duration),
                        description = stringResource(R.string.history_duration_desc),
                        options = listOf(5f, 10f, 15f, 30f, 60f),
                        selectedOption = prefs.historyDuration.value,
                        optionToString = { "${it.toInt()} seconds" },
                        onOptionSelected = { prefs.historyDuration.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.pause_search_history),
                        checked = prefs.pauseSearchHistory.value,
                        onCheckedChange = { prefs.pauseSearchHistory.value = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.disable_screenshot),
                        checked = prefs.disableScreenshot.value,
                        onCheckedChange = { prefs.disableScreenshot.value = it },
                    ),
                ),
        )
    }
}
