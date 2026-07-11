/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.model.AlbumPage
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.NavigationState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object PlaylistAlbumState {
    private var playlistLoadJob: Job? = null
    private var albumLoadJob: Job? = null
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

    init {
        AppState.scope.launch {
            BlockedContent.version.drop(1).collect {
                applyBlockedContentFilter()
            }
        }
    }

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
        playlistLoadJob?.cancel()
        playlistLoadJob = AppState.scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    GlobalYouTubeRepository.instance.getPlaylist(id).withoutBlockedContent()
                }
                if (selectedPlaylistId == id) playlistData = result
            } catch (_: Exception) {
            } finally {
                if (selectedPlaylistId == id) isPlaylistLoading = false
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
        albumLoadJob?.cancel()
        albumLoadJob = AppState.scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    GlobalYouTubeRepository.instance.getAlbum(id)?.let(BlockedContent::filterAlbumPage)
                }
                if (selectedAlbumId == id) albumPageData = result
            } catch (_: Exception) {
            } finally {
                if (selectedAlbumId == id) isAlbumLoading = false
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

    private fun applyBlockedContentFilter() {
        playlistData = playlistData.withoutBlockedContent()
        albumPageData = albumPageData?.let(BlockedContent::filterAlbumPage)
    }

    private fun Map<String, List<YTItem>>.withoutBlockedContent(): Map<String, List<YTItem>> =
        mapValues { (title, items) -> if (title == "header") items else BlockedContent.filterItems(items) }
}
