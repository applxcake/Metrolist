/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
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
                        title = stringResource(R.string.queue_youtube_history_when_offline),
                        description = stringResource(R.string.queue_youtube_history_when_offline_desc),
                        checked = Settings.shared.queueYouTubeHistoryWhenOffline,
                        onCheckedChange = { Settings.shared.queueYouTubeHistoryWhenOffline = it },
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
                        title = stringResource(R.string.block_screenshots),
                        description = stringResource(R.string.block_screenshots_desc),
                        checked = Settings.shared.blockScreenshots,
                        onCheckedChange = { Settings.shared.blockScreenshots = it },
                    ),
                ),
        )
    }
}
