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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.metrolist.android.R
import com.metrolist.android.utils.SentryManager
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.HiddenLibraryItemType
import com.metrolist.shared.settings.HiddenLibraryItems
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.icons.MetrolistIcons

@Composable
fun PrivacySettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToHiddenPlaylists: () -> Unit,
    onNavigateToBlockedSongs: () -> Unit,
    onNavigateToBlockedArtists: () -> Unit,
) {
    val hiddenPlaylistCount = HiddenLibraryItems.all().size
    val blockedSongCount = BlockedContent.songs().size
    val blockedArtistCount = BlockedContent.artists().size
    SettingsSubScreen(
        title = stringResource(R.string.privacy_settings_title),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.privacy_history),
            items =
                listOfNotNull(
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
                    if (!Settings.shared.pauseListenHistory) {
                        ListChooserSettingsItem(
                            title = stringResource(R.string.history_duration),
                            description = stringResource(R.string.history_duration_desc),
                            options = listOf(5f, 10f, 15f, 30f, 60f),
                            selectedOption = Settings.shared.historyDuration,
                            optionToString = {
                                pluralStringResource(R.plurals.seconds, it.toInt(), it.toInt())
                            },
                            onOptionSelected = { Settings.shared.historyDuration = it },
                        )
                    } else {
                        null
                    },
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
        SettingsSubScreenGroup(
            title = stringResource(R.string.privacy_diagnostics),
            items =
                listOf(
                    SwitchSettingsItem(
                        title = stringResource(R.string.sentry_error_reporting),
                        description = stringResource(R.string.sentry_error_reporting_desc),
                        checked = Settings.shared.sentryEnabled,
                        onCheckedChange = SentryManager::setEnabled,
                    ),
                ),
        )
        SettingsSubScreenGroup(
            title = stringResource(R.string.privacy_blocklists),
            items =
                listOf(
                    NavigationSettingsItem(
                        title = stringResource(R.string.blocked_songs),
                        description = stringResource(R.string.blocked_songs_desc),
                        currentValue = pluralStringResource(R.plurals.blocked_songs_count, blockedSongCount, blockedSongCount),
                        onClick = onNavigateToBlockedSongs,
                    ),
                    NavigationSettingsItem(
                        title = stringResource(R.string.blocked_artists),
                        description = stringResource(R.string.blocked_artists_desc),
                        currentValue = pluralStringResource(R.plurals.blocked_artists_count, blockedArtistCount, blockedArtistCount),
                        onClick = onNavigateToBlockedArtists,
                    ),
                ),
        )
    }
}

@Composable
fun HiddenPlaylistsSettingsScreen(onNavigateBack: () -> Unit) {
    var version by remember { mutableStateOf(0) }
    val hiddenPlaylists = remember(version) { HiddenLibraryItems.all() }

    SettingsSubScreen(
        title = stringResource(R.string.hidden_playlists),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.hidden_playlists),
            items =
                if (hiddenPlaylists.isEmpty()) {
                    listOf(
                        SettingsSubScreenItem(
                            title = stringResource(R.string.hidden_playlists_empty),
                            description = stringResource(R.string.hidden_playlists_empty_desc),
                            enabled = false,
                        ),
                    )
                } else {
                    hiddenPlaylists.map { item ->
                        SettingsSubScreenItem(
                            title = item.title,
                            description =
                                item.author ?: item.subtitle ?: stringResource(
                                    R.string.hidden_item_fallback,
                                    stringResource(item.type.labelRes),
                                    item.id,
                                ),
                            trailingContent = {
                                Icon(
                                    imageVector = MetrolistIcons.Filled.Visibility,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                HiddenLibraryItems.restore(item.key)
                                version++
                            },
                        )
                    }
                },
        )
    }
}

private val HiddenLibraryItemType.labelRes: Int
    get() =
        when (this) {
            HiddenLibraryItemType.AUTO -> R.string.hidden_item_type_auto
            HiddenLibraryItemType.PLAYLIST -> R.string.hidden_item_type_playlist
            HiddenLibraryItemType.ALBUM -> R.string.hidden_item_type_album
            HiddenLibraryItemType.ARTIST -> R.string.hidden_item_type_artist
            HiddenLibraryItemType.PODCAST -> R.string.hidden_item_type_podcast
            HiddenLibraryItemType.OTHER -> R.string.hidden_item_type_other
        }

@Composable
fun BlockedSongsSettingsScreen(onNavigateBack: () -> Unit) {
    var version by remember { mutableStateOf(0) }
    val songs =
        remember(version, Settings.shared.blockedSongsJson, Settings.shared.blockedSongIds, Settings.shared.dislikedSongIds) {
            BlockedContent.songs()
        }

    SettingsSubScreen(
        title = stringResource(R.string.blocked_songs),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.blocked_songs),
            items =
                if (songs.isEmpty()) {
                    listOf(
                        SettingsSubScreenItem(
                            title = stringResource(R.string.blocked_songs_empty),
                            description = stringResource(R.string.blocked_songs_empty_desc),
                            enabled = false,
                        ),
                    )
                } else {
                    songs.map { song ->
                        SettingsSubScreenItem(
                            title = song.title,
                            description = song.artistNames.joinToString(", ").ifBlank { song.id },
                            trailingContent = {
                                Icon(
                                    imageVector = MetrolistIcons.Filled.Remove,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                if (!SongLikeState.removeDislike(song.id)) {
                                    BlockedContent.unblockSong(song.id)
                                }
                                version++
                            },
                        )
                    }
                },
        )
    }
}

@Composable
fun BlockedArtistsSettingsScreen(onNavigateBack: () -> Unit) {
    var version by remember { mutableStateOf(0) }
    val artists =
        remember(version, Settings.shared.blockedArtistsJson, Settings.shared.blockedArtistIds) {
            BlockedContent.artists()
        }

    SettingsSubScreen(
        title = stringResource(R.string.blocked_artists),
        onNavigateBack = onNavigateBack,
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.blocked_artists),
            items =
                if (artists.isEmpty()) {
                    listOf(
                        SettingsSubScreenItem(
                            title = stringResource(R.string.blocked_artists_empty),
                            description = stringResource(R.string.blocked_artists_empty_desc),
                            enabled = false,
                        ),
                    )
                } else {
                    artists.map { artist ->
                        SettingsSubScreenItem(
                            title = artist.name,
                            description = artist.id,
                            trailingContent = {
                                Icon(
                                    imageVector = MetrolistIcons.Filled.Remove,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                BlockedContent.unblockArtist(artist.id)
                                version++
                            },
                        )
                    }
                },
        )
    }
}
