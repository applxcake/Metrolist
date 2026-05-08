/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.AlbumPage
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object PlaylistAlbumState {
    var selectedPlaylistId by mutableStateOf<String?>(null)
    var playlistData by mutableStateOf<Map<String, List<YTItem>>>(emptyMap())
    var isPlaylistLoading by mutableStateOf(false)
    var pendingPlaylistThumbnail by mutableStateOf<String?>(null)

    var selectedAlbumId by mutableStateOf<String?>(null)
    var albumPageData by mutableStateOf<AlbumPage?>(null)
    var isAlbumLoading by mutableStateOf(false)

    // Album like functionality
    private var likedAlbumIds by mutableStateOf<Set<String>>(
        AppSettings.settings.getString("LIKED_ALBUMS", "")
            .split(",")
            .filter { it.isNotBlank() }
            .toSet(),
    )

    // Cache for liked album data
    var likedAlbumsCache by mutableStateOf<List<AlbumItem>>(emptyList())
        private set

    fun isAlbumLiked(albumId: String): Boolean = albumId in likedAlbumIds

    fun toggleAlbumLike(album: AlbumItem) {
        val albumId = album.id
        likedAlbumIds =
            if (albumId in likedAlbumIds) {
                // Remove from cache when unliked
                likedAlbumsCache = likedAlbumsCache.filter { it.id != albumId }
                likedAlbumIds - albumId
            } else {
                // Add to cache when liked
                likedAlbumsCache = listOf(album) + likedAlbumsCache.filter { it.id != albumId }
                likedAlbumIds + albumId
            }

        // Persist to preferences
        AppSettings.settings.putString("LIKED_ALBUMS", likedAlbumIds.joinToString(","))
    }

    fun getLikedAlbums(): List<AlbumItem> {
        // Refresh cache if needed
        if (likedAlbumIds.isNotEmpty() && likedAlbumsCache.isEmpty()) {
            refreshLikedAlbumsCache()
        }
        return likedAlbumsCache
    }

    // Fetch album data for liked albums that aren't cached
    private fun refreshLikedAlbumsCache() {
        AppState.scope.launch {
            val missingIds =
                likedAlbumIds.filter { id ->
                    likedAlbumsCache.none { it.id == id }
                }

            val fetchedAlbums = mutableListOf<AlbumItem>()
            for (albumId in missingIds) {
                try {
                    val albumPage = GlobalYouTubeRepository.instance.getAlbum(albumId)
                    albumPage?.let { fetchedAlbums.add(it.album) }
                } catch (_: Exception) {
                    // Remove from liked list if album no longer exists
                    likedAlbumIds = likedAlbumIds - albumId
                }
            }

            if (fetchedAlbums.isNotEmpty()) {
                likedAlbumsCache =
                    (likedAlbumsCache + fetchedAlbums)
                        .distinctBy { it.id }
                        .sortedBy { album ->
                            // Keep order based on when they were liked (not perfect but reasonable)
                            likedAlbumIds.indexOf(album.id)
                        }
            }

            // Persist any changes to liked IDs
            AppSettings.settings.putString("LIKED_ALBUMS", likedAlbumIds.joinToString(","))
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
        AppState.scope.launch {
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
        AppState.scope.launch {
            try {
                albumPageData = GlobalYouTubeRepository.instance.getAlbum(id)
            } catch (_: Exception) {
            } finally {
                isAlbumLoading = false
            }
        }
    }

    // Album playback method
    fun playAlbum(albumId: String) {
        AppState.scope.launch(Dispatchers.IO) {
            try {
                val albumPage = GlobalYouTubeRepository.instance.getAlbum(albumId)
                val songs = albumPage?.songs ?: emptyList()
                if (songs.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        AppState.playTrack(songs.first(), songs)
                    }
                }
            } catch (e: Exception) {
                // Failed to play album - silently continue
            }
        }
    }
}
