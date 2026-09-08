package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.playlist.deleteStoredPlaylist
import com.metrolist.shared.playlist.renameStoredPlaylist
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.viewmodels.LibraryViewModel
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

class LibraryViewModel(
    private val database: MusicDatabase,
) : ViewModel() {
    private val sharedViewModel =
        LibraryViewModel(viewModelScope, database)
    val uiState = sharedViewModel.uiState
    val contentMatchedSongs = sharedViewModel.contentMatchedSongs

    fun setSearchQuery(query: String) = sharedViewModel.setSearchQuery(query)

    fun refresh(force: Boolean = true) = sharedViewModel.refresh(force)

    fun refreshAfterHomeLoaded() = sharedViewModel.refreshAfterHomeLoaded()

    val canManagePlaylists: Boolean
        get() = GlobalYouTubeRepository.instance.canManagePlaylists()

    fun createPlaylist(
        name: String,
        onResult: (Result<String>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = GlobalYouTubeRepository.instance.createPlaylist(name)
            result.onSuccess { playlistId ->
                val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
                database.dao().insert(
                    PlaylistEntity(
                        name = name.trim(),
                        browseId = playlistId.removePrefix("VL"),
                        createdAt = now,
                        lastUpdateTime = now,
                        bookmarkedAt = now,
                        isEditable = true,
                        isAutoSync = true,
                    ),
                )
                refresh()
            }
            onResult(result)
        }
    }

    fun renamePlaylist(
        playlist: PlaylistItem,
        name: String,
        onResult: (Result<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = renameStoredPlaylist(database, GlobalYouTubeRepository.instance, playlist.id, name)
            if (result.isSuccess) refresh()
            onResult(result)
        }
    }

    fun deletePlaylist(
        playlist: PlaylistItem,
        onResult: (Result<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = deleteStoredPlaylist(database, GlobalYouTubeRepository.instance, playlist.id)
            if (result.isSuccess) {
                sharedViewModel.onItemDeleted(playlist)
                refresh(force = true)
            }
            onResult(result)
        }
    }
}
