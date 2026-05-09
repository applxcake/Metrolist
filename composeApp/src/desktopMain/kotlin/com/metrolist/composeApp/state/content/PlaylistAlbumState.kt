/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.composeApp.utils.DiscordRPCManager
import com.metrolist.shared.model.AlbumPage
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.NavigationState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object PlaylistAlbumState {
    // Playlist state
    var selectedPlaylistId by mutableStateOf<String?>(null)
    var playlistData by mutableStateOf<Map<String, List<YTItem>>>(emptyMap())
    var isPlaylistLoading by mutableStateOf(false)
    var pendingPlaylistThumbnail by mutableStateOf<String?>(null)
    var selectedPlaylistIdSetter: String? = null

    // Local playlist nav ("top50", "downloaded", "cached", "uploaded")
    var selectedLocalPlaylist: String? by mutableStateOf(null)

    // Album state
    var selectedAlbumId by mutableStateOf<String?>(null)
    var albumPageData by mutableStateOf<AlbumPage?>(null)
    var isAlbumLoading by mutableStateOf(false)
    var selectedAlbumIdSetter: String? = null

    fun fetchPlaylistData(
        id: String,
        thumbnailHint: String? = null,
    ) {
        NavigationState.navigateTo(playlistId = id)
        PlayerState.isExpanded = false
        selectedPlaylistId = id
        ArtistState.selectedArtistId = null
        selectedAlbumId = null
        pendingPlaylistThumbnail = thumbnailHint
        isPlaylistLoading = true
        AppState.scope.launch(Dispatchers.IO) {
            try {
                playlistData = GlobalYouTubeRepository.instance.getPlaylist(id)
            } catch (_: Exception) {
            } finally {
                isPlaylistLoading = false
            }
        }
    }

    fun fetchAlbumData(id: String) {
        NavigationState.navigateTo(albumId = id)
        PlayerState.isExpanded = false
        selectedAlbumId = id
        ArtistState.selectedArtistId = null
        selectedPlaylistId = null
        isAlbumLoading = true
        AppState.scope.launch(Dispatchers.IO) {
            try {
                albumPageData = GlobalYouTubeRepository.instance.getAlbum(id)
            } catch (_: Exception) {
            } finally {
                isAlbumLoading = false
            }
        }
    }

    fun playAlbum(albumId: String) {
        AppState.scope.launch(Dispatchers.IO) {
            try {
                val albumPage = GlobalYouTubeRepository.instance.getAlbum(albumId)
                val songs = albumPage?.songs ?: emptyList()
                if (songs.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        PlayerState.playTrack(songs.first(), songs)
                    }
                }
            } catch (e: Exception) {
                // Failed to play album - silently continue
            }
        }
    }
}