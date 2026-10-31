/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@file:Suppress("FunctionName", "ktlint:standard:no-wildcard-imports")

package com.metrolist.shared.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.*
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.HiddenLibraryItemType
import com.metrolist.shared.settings.HiddenLibraryItems
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun SettingsUiRegistryBuilder.registerPrivacySettings(host: SharedSettingsHost) {
    val settings = Settings.shared
    val historyChoices =
        listOf(5f, 10f, 15f, 30f, 60f).map { seconds ->
            SettingsChoice(seconds.toInt().toString(), stringResource(Res.string.settings_seconds_value, seconds.toInt()))
        }
    page(
        id = SettingsPageId.PRIVACY,
        title = stringResource(Res.string.privacy_settings_title),
        subtitle = stringResource(Res.string.settings_privacy_description),
        icon = MetrolistIcons.Outlined.Security,
        tone = SettingsTone.CYAN,
    ) {
        group("history", stringResource(Res.string.history)) {
            switch("pauseListenHistory", stringResource(Res.string.pause_listen_history), checked = settings.pauseListenHistory) {
                settings.pauseListenHistory = it
            }
            switch(
                id = "historyPlaylists",
                title = stringResource(Res.string.settings_history_playlists),
                description = stringResource(Res.string.settings_history_playlists_desc),
                checked = settings.historyPlaylistsEnabled,
            ) { settings.historyPlaylistsEnabled = it }
            switch(
                id = "queueOfflineHistory",
                title = stringResource(Res.string.queue_youtube_history_when_offline),
                description =
                    stringResource(
                        if (settings.pauseListenHistory) {
                            Res.string.queue_youtube_history_paused_desc
                        } else {
                            Res.string.queue_youtube_history_when_offline_desc
                        },
                    ),
                enabled = !settings.pauseListenHistory,
                checked = settings.queueYouTubeHistoryWhenOffline,
            ) { settings.queueYouTubeHistoryWhenOffline = it }
            if (!settings.pauseListenHistory) {
                choice(
                    id = "historyDuration",
                    title = stringResource(Res.string.history_duration),
                    description = stringResource(Res.string.history_duration_desc),
                    valueLabel = stringResource(Res.string.settings_seconds_value, settings.historyDuration.roundToInt()),
                    choices = historyChoices,
                    selectedChoiceId = settings.historyDuration.roundToInt().toString(),
                ) { settings.historyDuration = it.toFloat() }
            }
            switch("pauseSearchHistory", stringResource(Res.string.pause_search_history), checked = settings.pauseSearchHistory) {
                settings.pauseSearchHistory = it
            }
            switch(
                id = "hideRecentSearches",
                title = stringResource(Res.string.hide_recent_searches),
                checked = settings.hideRecentSearches,
            ) { settings.hideRecentSearches = it }
            host.onClearSearchHistory?.let { clearSearchHistory ->
                action(
                    id = "clearSearchHistory",
                    title = stringResource(Res.string.clear_search_history),
                    description = stringResource(Res.string.settings_clear_search_history_description),
                    confirmationMessage = stringResource(Res.string.settings_clear_search_history_confirm_message),
                    onClick = clearSearchHistory,
                )
            }
            if (host.platform != SettingsPlatform.DESKTOP) {
                switch(
                    id = "blockScreenshots",
                    title =
                        stringResource(
                            if (host.platform ==
                                SettingsPlatform.IOS
                            ) {
                                Res.string.ios_screen_privacy
                            } else {
                                Res.string.block_screenshots
                            },
                        ),
                    description =
                        stringResource(
                            if (host.platform ==
                                SettingsPlatform.IOS
                            ) {
                                Res.string.ios_screen_privacy_description
                            } else {
                                Res.string.block_screenshots_desc
                            },
                        ),
                    checked = settings.blockScreenshots,
                ) { settings.blockScreenshots = it }
            }
            if (SettingsPageId.HIDDEN_LIBRARY_ITEMS in host.availablePages) {
                navigation(
                    id = "hiddenItems",
                    title = stringResource(Res.string.hidden_playlists),
                    destination = SettingsPageId.HIDDEN_LIBRARY_ITEMS,
                    description = stringResource(Res.string.hidden_playlists_desc),
                )
            }
        }
        group("diagnostics", stringResource(Res.string.privacy_diagnostics)) {
            switch(
                id = "sentry",
                title = stringResource(Res.string.sentry_error_reporting),
                description = stringResource(Res.string.sentry_error_reporting_desc),
                checked = settings.sentryEnabled,
            ) {
                host.onSettingChanged(SettingsChangeEffect.SENTRY, it)
            }
            if (host.platform != SettingsPlatform.ANDROID) {
                switch(
                    id = "diagnosticLogging",
                    title = stringResource(Res.string.settings_diagnostic_logging),
                    description = stringResource(Res.string.settings_diagnostic_logging_description),
                    checked = settings.enableLogging,
                ) {
                    settings.enableLogging = it
                    host.onSettingChanged(SettingsChangeEffect.LOGGING, it)
                }
            }
            host.privacyDiagnosticActions.forEach { item ->
                action(item.id, item.title, item.description, enabled = item.enabled, onClick = item.onClick)
            }
        }
        group("blocklists", stringResource(Res.string.privacy_blocklists)) {
            if (SettingsPageId.BLOCKED_SONGS in host.availablePages) {
                navigation(
                    id = "blockedSongs",
                    title = stringResource(Res.string.blocked_songs),
                    destination = SettingsPageId.BLOCKED_SONGS,
                    description = stringResource(Res.string.blocked_songs_desc),
                )
            }
            if (SettingsPageId.BLOCKED_ARTISTS in host.availablePages) {
                navigation(
                    id = "blockedArtists",
                    title = stringResource(Res.string.blocked_artists),
                    destination = SettingsPageId.BLOCKED_ARTISTS,
                    description = stringResource(Res.string.blocked_artists_desc),
                )
            }
        }
    }

    if (SettingsPageId.HIDDEN_LIBRARY_ITEMS in host.availablePages) {
        val hiddenItems = remember(settings.hiddenLibraryPlaylistsJson) { HiddenLibraryItems.all() }
        page(
            id = SettingsPageId.HIDDEN_LIBRARY_ITEMS,
            title = stringResource(Res.string.hidden_playlists),
            subtitle = stringResource(Res.string.hidden_playlists_desc),
            icon = MetrolistIcons.Filled.Visibility,
            tone = SettingsTone.CYAN,
        ) {
            group("hiddenItems", stringResource(Res.string.hidden_playlists)) {
                if (hiddenItems.isEmpty()) {
                    action(
                        id = "empty",
                        title = stringResource(Res.string.hidden_playlists_empty),
                        description = stringResource(Res.string.hidden_playlists_empty_desc),
                        enabled = false,
                        onClick = {},
                    )
                } else {
                    hiddenItems.forEach { item ->
                        val typeLabel =
                            when (item.type) {
                                HiddenLibraryItemType.AUTO -> stringResource(Res.string.hidden_item_type_auto)
                                HiddenLibraryItemType.PLAYLIST -> stringResource(Res.string.playlist)
                                HiddenLibraryItemType.ALBUM -> stringResource(Res.string.album)
                                HiddenLibraryItemType.ARTIST -> stringResource(Res.string.artist)
                                HiddenLibraryItemType.PODCAST -> stringResource(Res.string.podcast)
                                HiddenLibraryItemType.OTHER -> stringResource(Res.string.hidden_item_type_other)
                            }
                        action(
                            id = "hidden:${item.type}:${item.id}",
                            title = item.title,
                            description =
                                item.author ?: item.subtitle ?: stringResource(
                                    Res.string.hidden_item_fallback,
                                    typeLabel,
                                    item.id,
                                ),
                        ) { HiddenLibraryItems.restore(item.key) }
                    }
                }
            }
        }
    }

    if (SettingsPageId.BLOCKED_SONGS in host.availablePages) {
        val blockedSongs = BlockedContent.songs()
        page(
            id = SettingsPageId.BLOCKED_SONGS,
            title = stringResource(Res.string.blocked_songs),
            subtitle = stringResource(Res.string.blocked_songs_desc),
            icon = MetrolistIcons.Outlined.Block,
            tone = SettingsTone.CYAN,
        ) {
            group("blockedSongs", stringResource(Res.string.blocked_songs)) {
                if (blockedSongs.isEmpty()) {
                    action(
                        id = "empty",
                        title = stringResource(Res.string.blocked_songs_empty),
                        description = stringResource(Res.string.blocked_songs_empty_desc),
                        enabled = false,
                        onClick = {},
                    )
                } else {
                    items(
                        remember(blockedSongs) {
                            blockedSongs.map { song ->
                                SettingsItemRegistration(
                                    id = "blockedSong:${song.id}",
                                    title = song.title,
                                    description = song.artistNames.joinToString(", ").ifBlank { song.id },
                                    control = SettingsControl.ACTION,
                                    onClick = {
                                        if (!SongLikeState.removeDislike(song.id)) BlockedContent.unblockSong(song.id)
                                    },
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    if (SettingsPageId.BLOCKED_ARTISTS in host.availablePages) {
        val blockedArtists = BlockedContent.artists()
        page(
            id = SettingsPageId.BLOCKED_ARTISTS,
            title = stringResource(Res.string.blocked_artists),
            subtitle = stringResource(Res.string.blocked_artists_desc),
            icon = MetrolistIcons.Outlined.Block,
            tone = SettingsTone.CYAN,
        ) {
            group("blockedArtists", stringResource(Res.string.blocked_artists)) {
                if (blockedArtists.isEmpty()) {
                    action(
                        id = "empty",
                        title = stringResource(Res.string.blocked_artists_empty),
                        description = stringResource(Res.string.blocked_artists_empty_desc),
                        enabled = false,
                        onClick = {},
                    )
                } else {
                    items(
                        remember(blockedArtists, host.onOpenArtist) {
                            blockedArtists.map { artist ->
                                SettingsItemRegistration(
                                    id = "blockedArtist:${artist.id}",
                                    title = artist.name,
                                    control = SettingsControl.CUSTOM,
                                    customContent = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = artist.name,
                                                modifier = Modifier.weight(1f).clickable { host.onOpenArtist(artist.id) },
                                                style = MaterialTheme.typography.bodyLarge,
                                            )
                                            IconButton(
                                                onClick = { BlockedContent.unblockArtist(artist.id) },
                                                shapes = IconButtonDefaults.shapes(),
                                            ) {
                                                Icon(MetrolistIcons.Filled.Remove, stringResource(Res.string.unblock))
                                            }
                                        }
                                    },
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}
