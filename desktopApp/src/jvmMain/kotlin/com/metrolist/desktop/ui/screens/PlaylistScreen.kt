/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.ui.components.PlaylistContextMenu
import com.metrolist.desktop.ui.components.SongContextMenu
import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.api.playlistSuggestions
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.album
import com.metrolist.shared.generated.resources.artist
import com.metrolist.shared.generated.resources.done
import com.metrolist.shared.generated.resources.duration
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.playlist_direction_ascending
import com.metrolist.shared.generated.resources.playlist_direction_descending
import com.metrolist.shared.generated.resources.playlist_reorder
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.songs
import com.metrolist.shared.generated.resources.sort_by_create_date
import com.metrolist.shared.generated.resources.sort_by_year
import com.metrolist.shared.generated.resources.sort_options
import com.metrolist.shared.generated.resources.suggestions
import com.metrolist.shared.generated.resources.title
import com.metrolist.shared.generated.resources.unknown_track
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PlaylistSongSort
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.playlistOccurrenceKey
import com.metrolist.shared.model.sortedForPlaylist
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.PlaylistOrderControls
import com.metrolist.shared.ui.components.PlaylistOrderControlsText
import com.metrolist.shared.ui.menu.cursorContextMenu
import com.metrolist.shared.ui.menu.rememberCursorContextMenuState
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.screens.PlaylistContent
import com.metrolist.shared.ui.screens.PlaylistContentText
import org.jetbrains.compose.resources.stringResource

@Composable
fun PlaylistScreen(colorScheme: ColorScheme) {
    val navigator = LocalNavigator.current
    if (PlaylistAlbumState.isPlaylistLoading) {
        LoadingScreen()
        return
    }

    val playlistInfo = PlaylistAlbumState.playlistData["header"]?.firstOrNull() as? PlaylistItem
    val songs = PlaylistAlbumState.playlistData.playlistSongs()
    val suggestions = PlaylistAlbumState.playlistData.playlistSuggestions()
    var sortMode by remember { mutableStateOf(Settings.shared.playlistSongSort) }
    var sortDirection by remember { mutableStateOf(Settings.shared.playlistSongSortDirection) }
    var reorderMode by remember(playlistInfo?.id) { mutableStateOf(false) }
    var selectionMode by remember(playlistInfo?.id) { mutableStateOf(false) }
    var selectedKeys by remember(playlistInfo?.id) { mutableStateOf(emptySet<String>()) }
    val displayedSongs =
        remember(songs, sortMode, sortDirection, reorderMode) {
            if (reorderMode) songs else songs.sortedForPlaylist(sortMode, sortDirection)
        }

    fun occurrenceKey(song: SongItem): String = song.playlistOccurrenceKey(songs.indexOfFirst { it === song }.coerceAtLeast(0))
    val selectedSongs = displayedSongs.filter { occurrenceKey(it) in selectedKeys }

    val listState = HomeState.rememberListState("playlist_${playlistInfo?.id ?: "unknown"}")
    val playlistMenu = rememberCursorContextMenuState()
    var menuSong by remember { mutableStateOf<SongItem?>(null) }

    Box(Modifier.fillMaxSize().cursorContextMenu(playlistMenu, openOnSecondaryClick = false)) {
        PlaylistContent(
            playlist = playlistInfo,
            songs = displayedSongs,
            text =
                PlaylistContentText(
                    play = stringResource(Res.string.play),
                    shuffle = stringResource(Res.string.shuffle),
                    songs = stringResource(Res.string.songs),
                    suggestions = stringResource(Res.string.suggestions),
                    unknownTrack = stringResource(Res.string.unknown_track),
                ),
            onPlayAll = { if (songs.isNotEmpty()) PlayerState.playTrack(songs[0], songs) },
            onShuffle = {
                if (songs.isNotEmpty()) {
                    val shuffled = songs.shuffled()
                    PlayerState.playTrack(shuffled[0], shuffled)
                }
            },
            onTrackClick = { song, index ->
                if (selectionMode) {
                    val key = occurrenceKey(song)
                    selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key
                } else {
                    PlayerState.playTrack(song, displayedSongs)
                }
            },
            onTrackMenuClick = {
                menuSong = it
                playlistMenu.open()
            },
            onBackClick = { navigator.goBack() },
            listState = listState,
            currentSongId = PlayerState.currentTrack?.id,
            isPlaying = PlayerState.isPlaying,
            suggestions = suggestions,
            onArtistClick = { /* TODO */ },
            orderControls = {
                PlaylistOrderControls(
                    text =
                        PlaylistOrderControlsText(
                            sortLabels =
                                mapOf(
                                    PlaylistSongSort.DATE_ADDED to stringResource(Res.string.sort_by_create_date),
                                    PlaylistSongSort.TITLE to stringResource(Res.string.title),
                                    PlaylistSongSort.ARTIST to stringResource(Res.string.artist),
                                    PlaylistSongSort.ALBUM to stringResource(Res.string.album),
                                    PlaylistSongSort.DURATION to stringResource(Res.string.duration),
                                    PlaylistSongSort.YEAR to stringResource(Res.string.sort_by_year),
                                ),
                            sortOptions = stringResource(Res.string.sort_options),
                            ascending = stringResource(Res.string.playlist_direction_ascending),
                            descending = stringResource(Res.string.playlist_direction_descending),
                            reorder = stringResource(Res.string.playlist_reorder),
                        ),
                    sort = sortMode,
                    sortDirection = sortDirection,
                    reorderMode = reorderMode,
                    canReorder = playlistInfo.isUserCreatedPlaylist(),
                    onSortChange = {
                        sortMode = it
                        Settings.shared.playlistSongSort = it
                    },
                    onSortDirectionChange = {
                        sortDirection = it
                        Settings.shared.playlistSongSortDirection = it
                    },
                    onReorderModeChange = {
                        selectionMode = false
                        selectedKeys = emptySet()
                        reorderMode = it
                    },
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            },
            selectionControls = {
                if (selectionMode) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 24.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = {
                            selectionMode = false
                            selectedKeys = emptySet()
                        }) { Text(stringResource(Res.string.done)) }
                        // ... more selection buttons
                    }
                }
            },
        )

        menuSong?.let { song ->
            SongContextMenu(
                song = song,
                expanded = playlistMenu.expanded,
                offset = playlistMenu.offset,
                onDismiss = playlistMenu::dismiss,
            )
        }
    }
}

private fun PlaylistItem?.isUserCreatedPlaylist(): Boolean =
    this?.isEditable == true &&
        id !in setOf("liked", "downloaded", "LP_LIKED", "LP_DOWNLOADED")
