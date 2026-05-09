/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.metrolist.music.R
import com.metrolist.shared.settings.Settings

@Composable
fun PrivacySettingsScreen(onNavigateBack: () -> Unit) {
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
                        checked = Settings.shared.pauseListenHistory,
                        onCheckedChange = { Settings.shared.pauseListenHistory = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.sync_history_to_youtube),
                        description = stringResource(R.string.sync_history_to_youtube_desc),
                        checked = Settings.shared.syncHistoryToYouTube,
                        onCheckedChange = { Settings.shared.syncHistoryToYouTube = it },
                    ),
                    ListChooserSettingsItem(
                        title = stringResource(R.string.history_duration),
                        description = stringResource(R.string.history_duration_desc),
                        options = listOf(5f, 10f, 15f, 30f, 60f),
                        selectedOption = Settings.shared.historyDuration,
                        optionToString = { "${it.toInt()} seconds" },
                        onOptionSelected = { Settings.shared.historyDuration = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.pause_search_history),
                        checked = Settings.shared.pauseSearchHistory,
                        onCheckedChange = { Settings.shared.pauseSearchHistory = it },
                    ),
                    SwitchSettingsItem(
                        title = stringResource(R.string.disable_screenshot),
                        checked = Settings.shared.disableScreenshot,
                        onCheckedChange = { Settings.shared.disableScreenshot = it },
                    ),
                ),
        )
    }
}
