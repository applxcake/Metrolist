/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
import com.metrolist.shared.settings.HiddenLibraryPlaylists
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons

@Composable
fun PrivacySettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToHiddenPlaylists: () -> Unit,
) {
    val hiddenPlaylistCount = HiddenLibraryPlaylists.all().size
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
                    NavigationSettingsItem(
                        title = stringResource(R.string.hidden_playlists),
                        description = stringResource(R.string.hidden_playlists_desc),
                        currentValue = stringResource(R.string.hidden_playlists_count, hiddenPlaylistCount),
                        onClick = onNavigateToHiddenPlaylists,
                    ),
                ),
        )
    }
}

@Composable
fun HiddenPlaylistsSettingsScreen(onNavigateBack: () -> Unit) {
    var version by remember { mutableStateOf(0) }
    val hiddenPlaylists = remember(version) { HiddenLibraryPlaylists.all() }

    SettingsSubScreen(
        title = stringResource(R.string.hidden_playlists),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.hidden_playlists),
            items = if (hiddenPlaylists.isEmpty()) {
                listOf(
                    SettingsSubScreenItem(
                        title = stringResource(R.string.hidden_playlists_empty),
                        description = stringResource(R.string.hidden_playlists_empty_desc),
                        enabled = false,
                    ),
                )
            } else {
                hiddenPlaylists.map { playlist ->
                    SettingsSubScreenItem(
                        title = playlist.title,
                        description = playlist.author ?: playlist.id,
                        trailingContent = {
                            Icon(
                                imageVector = MetrolistIcons.Filled.Visibility,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            HiddenLibraryPlaylists.restore(playlist.id)
                            version++
                        },
                    )
                }
            },
        )
    }
}
