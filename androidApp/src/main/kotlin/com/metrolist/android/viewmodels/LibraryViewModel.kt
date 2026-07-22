package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

class LibraryViewModel(
    private val database: MusicDatabase,
) : ViewModel() {
    private val sharedViewModel =
        com.metrolist.shared.viewmodels
            .LibraryViewModel(viewModelScope, database)
    val uiState = sharedViewModel.uiState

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
            val result = GlobalYouTubeRepository.instance.renamePlaylist(playlist.id, name)
            result.onSuccess {
                database.dao().findPlaylistEntity(playlist.id)?.let { entity ->
                    database.dao().update(
                        entity.copy(
                            name = name.trim(),
                            lastUpdateTime = Clock.System.now().toLocalDateTime(TimeZone.UTC),
                        ),
                    )
                }
                refresh()
            }
            onResult(result)
        }
    }

    fun deletePlaylist(
        playlist: PlaylistItem,
        onResult: (Result<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = GlobalYouTubeRepository.instance.deletePlaylist(playlist.id)
            result.onSuccess {
                database.dao().findPlaylistEntity(playlist.id)?.let { database.dao().delete(it) }
                refresh()
            }
            onResult(result)
        }
    }
}
