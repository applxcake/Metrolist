/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.desktop.state.content.LibraryContentState
import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.model.AlbumPage
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.navigation.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.core.context.GlobalContext
import kotlin.time.Clock

object PlaylistAlbumState {
    private val database: MusicDatabase by lazy { GlobalContext.get().get() }
    private var playlistLoadJob: Job? = null
    private var albumLoadJob: Job? = null

    // Playlist state
    var selectedPlaylistId by mutableStateOf<String?>(null)
    var playlistData by mutableStateOf<Map<String, List<YTItem>>>(emptyMap())
    private var unfilteredPlaylistData: Map<String, List<YTItem>> = emptyMap()
    var playlistTrackCount by mutableStateOf(0)
        private set
    var isPlaylistBookmarked by mutableStateOf(false)
        private set
    var isPlaylistLoading by mutableStateOf(false)
    var pendingPlaylistThumbnail by mutableStateOf<String?>(null)
    var selectedPlaylistIdSetter: String? = null

    // Local playlist nav ("top50", "downloaded", "cached", "uploaded")
    var selectedLocalPlaylist: String? by mutableStateOf(null)

    // Album state
    var selectedAlbumId by mutableStateOf<String?>(null)
    var albumPageData by mutableStateOf<AlbumPage?>(null)
    private var unfilteredAlbumPageData: AlbumPage? = null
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
        addToHistory: Boolean = true,
    ) {
        PodcastState.clear()
        if (addToHistory) DesktopNavigation.navigate(Screen.Playlist(id, thumbnailHint = thumbnailHint))
        PlayerState.exitExpanded()
        selectedPlaylistId = id
        playlistData = emptyMap()
        unfilteredPlaylistData = emptyMap()
        selectedLocalPlaylist = null
        ArtistState.selectedArtistId = null
        selectedAlbumId = null
        pendingPlaylistThumbnail = thumbnailHint
        isPlaylistBookmarked = false
        isPlaylistLoading = true
        playlistLoadJob?.cancel()
        playlistLoadJob =
            AppState.scope.launch {
                try {
                    val unfilteredResult =
                        withContext(Dispatchers.IO) {
                            GlobalYouTubeRepository.instance.getPlaylist(id)
                        }
                    val playlist = unfilteredResult["header"]?.firstOrNull() as? PlaylistItem
                    val isBookmarked =
                        if (playlist == null) {
                            false
                        } else {
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    val entity = database.dao().findPlaylistEntity(id)
                                    entity?.let {
                                        database.dao().update(
                                            it.copy(
                                                name = playlist.title,
                                                description = playlist.description,
                                                thumbnailUrl = playlist.thumbnail ?: it.thumbnailUrl,
                                                isEditable = playlist.isEditable,
                                            ),
                                        )
                                    }
                                    entity?.bookmarkedAt != null
                                }
                            }.getOrDefault(false)
                        }
                    if (selectedPlaylistId == id) {
                        playlistTrackCount = unfilteredResult.playlistSongs().size
                        isPlaylistBookmarked = isBookmarked
                        unfilteredPlaylistData = unfilteredResult
                        playlistData = unfilteredPlaylistData.withoutBlockedContent()
                    }
                } catch (_: Exception) {
                } finally {
                    if (selectedPlaylistId == id) isPlaylistLoading = false
                }
            }
    }

    fun toggleSelectedPlaylistBookmark() {
        val id = selectedPlaylistId ?: return
        val playlist = playlistData["header"]?.firstOrNull() as? PlaylistItem ?: return
        val bookmarked = !isPlaylistBookmarked
        isPlaylistBookmarked = bookmarked
        AppState.scope.launch {
            val succeeded =
                withContext(Dispatchers.IO) {
                    runCatching {
                        val dao = database.dao()
                        val existing = dao.findPlaylistEntity(id)
                        val bookmarkedAt =
                            if (bookmarked) Clock.System.now().toLocalDateTime(TimeZone.UTC) else null
                        dao.upsert(
                            existing?.copy(
                                name = playlist.title,
                                browseId = existing.browseId ?: id.removePrefix("VL"),
                                thumbnailUrl = playlist.thumbnail ?: existing.thumbnailUrl,
                                remoteSongCount = playlistTrackCount,
                                playEndpointParams = playlist.playEndpointParams,
                                radioEndpointParams = playlist.radioEndpointParams,
                                isEditable = playlist.isEditable,
                                description = playlist.description,
                                bookmarkedAt = bookmarkedAt,
                            ) ?: PlaylistEntity(
                                name = playlist.title,
                                browseId = id.removePrefix("VL"),
                                isEditable = playlist.isEditable,
                                bookmarkedAt = bookmarkedAt,
                                remoteSongCount = playlistTrackCount,
                                playEndpointParams = playlist.playEndpointParams,
                                thumbnailUrl = playlist.thumbnail,
                                radioEndpointParams = playlist.radioEndpointParams,
                                isAutoSync = true,
                                description = playlist.description,
                            ),
                        )
                    }.isSuccess
                }
            if (!succeeded && selectedPlaylistId == id) {
                isPlaylistBookmarked = !bookmarked
            }
            if (succeeded && selectedPlaylistId == id) {
                LibraryContentState.fetchLibraryData()
            }
        }
    }

    fun fetchAlbumData(
        id: String,
        addToHistory: Boolean = true,
    ) {
        PodcastState.clear()
        if (addToHistory) DesktopNavigation.navigate(Screen.Album(id))
        PlayerState.exitExpanded()
        selectedAlbumId = id
        albumPageData = null
        unfilteredAlbumPageData = null
        selectedLocalPlaylist = null
        ArtistState.selectedArtistId = null
        selectedPlaylistId = null
        isAlbumLoading = true
        albumLoadJob?.cancel()
        albumLoadJob =
            AppState.scope.launch {
                try {
                    val result =
                        withContext(Dispatchers.IO) {
                            GlobalYouTubeRepository.instance.getAlbum(id)
                        }
                    if (selectedAlbumId == id) {
                        unfilteredAlbumPageData = result
                        albumPageData = result?.let(BlockedContent::filterAlbumPage)
                    }
                } catch (_: Exception) {
                } finally {
                    if (selectedAlbumId == id) isAlbumLoading = false
                }
            }
    }

    fun renameSelectedPlaylist(
        name: String,
        onResult: (Result<Unit>) -> Unit,
    ) {
        val id =
            selectedPlaylistId
                ?: return onResult(Result.failure(IllegalStateException("Playlist is unavailable")))
        AppState.scope.launch {
            val result =
                withContext(Dispatchers.IO) {
                    GlobalYouTubeRepository.instance.renamePlaylist(id, name)
                }
            if (result.isSuccess) {
                val thumbnail = pendingPlaylistThumbnail
                fetchPlaylistData(id, thumbnail)
                LibraryContentState.fetchLibraryData()
            }
            onResult(result)
        }
    }

    fun updateSelectedPlaylist(
        name: String,
        description: String,
        onResult: (Result<Unit>) -> Unit,
    ) {
        val id =
            selectedPlaylistId
                ?: return onResult(Result.failure(IllegalStateException("Playlist is unavailable")))
        val playlist =
            playlistData["header"]?.firstOrNull() as? PlaylistItem
                ?: return onResult(Result.failure(IllegalStateException("Playlist metadata is unavailable")))
        AppState.scope.launch {
            val (result, refreshNeeded) =
                withContext(Dispatchers.IO) {
                    val normalizedName = name.trim()
                    val normalizedDescription = description.trim()
                    if (normalizedName.isEmpty()) {
                        return@withContext Result.failure<Unit>(IllegalArgumentException("Playlist name cannot be empty")) to false
                    }

                    var titleUpdated = false
                    if (normalizedName != playlist.title) {
                        val renameResult = GlobalYouTubeRepository.instance.renamePlaylist(id, normalizedName)
                        if (renameResult.isFailure) return@withContext renameResult to false
                        titleUpdated = true
                        try {
                            database.dao().findPlaylistEntity(id)?.let { entity ->
                                database.dao().update(entity.copy(name = normalizedName))
                            }
                        } catch (_: Exception) {
                        }
                    }

                    if (normalizedDescription != playlist.description.orEmpty()) {
                        val descriptionResult = GlobalYouTubeRepository.instance.setPlaylistDescription(id, normalizedDescription)
                        if (descriptionResult.isFailure) {
                            val cause = descriptionResult.exceptionOrNull()
                            val message =
                                if (titleUpdated) {
                                    "Playlist title was updated, but the description update failed: ${cause?.message ?: "Unknown error"}"
                                } else {
                                    cause?.message ?: "Playlist description update failed"
                                }
                            return@withContext Result.failure<Unit>(IllegalStateException(message, cause)) to titleUpdated
                        }
                        try {
                            database.dao().findPlaylistEntity(id)?.let { entity ->
                                database.dao().update(entity.copy(description = normalizedDescription.ifEmpty { null }))
                            }
                        } catch (_: Exception) {
                        }
                    }
                    Result.success(Unit) to (titleUpdated || normalizedDescription != playlist.description.orEmpty())
                }
            if (refreshNeeded) {
                val thumbnail = pendingPlaylistThumbnail
                fetchPlaylistData(id, thumbnail, addToHistory = false)
                LibraryContentState.fetchLibraryData()
            }
            onResult(result)
        }
    }

    fun deleteSelectedPlaylist(onResult: (Result<Unit>) -> Unit) {
        val id =
            selectedPlaylistId
                ?: return onResult(Result.failure(IllegalStateException("Playlist is unavailable")))
        AppState.scope.launch {
            val result =
                withContext(Dispatchers.IO) {
                    GlobalYouTubeRepository.instance.deletePlaylist(id)
                }
            if (result.isSuccess) {
                selectedPlaylistId = null
                unfilteredPlaylistData = emptyMap()
                playlistData = emptyMap()
                LibraryContentState.fetchLibraryData()
            }
            onResult(result)
        }
    }

    fun removeSong(song: SongItem) = removeSongs(listOf(song))

    fun removeSongs(songs: List<SongItem>) {
        val playlistId = selectedPlaylistId ?: return
        val removals = songs.mapNotNull { song -> song.playlistSetVideoId?.let { it to song.id } }
        if (removals.size != songs.size) return
        AppState.scope.launch {
            val result =
                withContext(Dispatchers.IO) {
                    GlobalYouTubeRepository.instance.removePlaylistSongs(playlistId, removals)
                }
            if (result.isSuccess) {
                playlistTrackCount = (playlistTrackCount - removals.size).coerceAtLeast(0)
                val removedSetVideoIds = removals.mapTo(mutableSetOf()) { it.first }
                unfilteredPlaylistData =
                    unfilteredPlaylistData.mapValues { (_, items) ->
                        items.filterNot { it is SongItem && it.playlistSetVideoId in removedSetVideoIds }
                    }
                playlistData = unfilteredPlaylistData.withoutBlockedContent()
            }
        }
    }

    fun moveSong(
        song: SongItem,
        offset: Int,
    ) {
        val playlistId = selectedPlaylistId ?: return
        val songs = playlistData.playlistSongs()
        val from =
            songs.indexOfFirst {
                if (song.playlistSetVideoId != null) it.playlistSetVideoId == song.playlistSetVideoId else it.id == song.id
            }
        val to = (from + offset).coerceIn(0, songs.lastIndex)
        if (from < 0 || from == to) return
        val setVideoId = song.playlistSetVideoId ?: return
        val targetSetVideoId = songs[to].playlistSetVideoId ?: return
        val rawSongs = unfilteredPlaylistData.playlistSongs()
        val rawFrom = rawSongs.indexOfFirst { it.playlistSetVideoId == setVideoId }
        val rawTarget = rawSongs.indexOfFirst { it.playlistSetVideoId == targetSetVideoId }
        if (rawFrom < 0 || rawTarget < 0) return
        val reorderedRaw = rawSongs.toMutableList()
        val moving = reorderedRaw.removeAt(rawFrom)
        val adjustedTarget = reorderedRaw.indexOfFirst { it.playlistSetVideoId == targetSetVideoId }
        val insertionIndex = if (offset < 0) adjustedTarget else adjustedTarget + 1
        reorderedRaw.add(insertionIndex.coerceIn(0, reorderedRaw.size), moving)
        val successor = reorderedRaw.getOrNull(reorderedRaw.indexOf(moving) + 1)?.playlistSetVideoId
        AppState.scope.launch {
            val result =
                withContext(Dispatchers.IO) {
                    GlobalYouTubeRepository.instance.movePlaylistSong(playlistId, setVideoId, successor)
                }
            if (result.isSuccess && selectedPlaylistId == playlistId) {
                fetchPlaylistData(playlistId, pendingPlaylistThumbnail, addToHistory = false)
            }
        }
    }

    fun addSong(
        song: SongItem,
        onResult: (Result<Unit>) -> Unit,
    ) {
        val playlistId =
            selectedPlaylistId
                ?: return onResult(Result.failure(IllegalStateException("Playlist is unavailable")))
        AppState.scope.launch {
            val result =
                withContext(Dispatchers.IO) {
                    GlobalYouTubeRepository.instance.addToPlaylist(playlistId, song.id)
                }
            if (result.isSuccess) {
                fetchPlaylistData(playlistId, pendingPlaylistThumbnail, addToHistory = false)
            }
            onResult(result)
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
        playlistData = unfilteredPlaylistData.withoutBlockedContent()
        albumPageData = unfilteredAlbumPageData?.let(BlockedContent::filterAlbumPage)
    }

    private fun Map<String, List<YTItem>>.withoutBlockedContent(): Map<String, List<YTItem>> =
        mapValues { (title, items) -> if (title == "header") items else BlockedContent.filterItems(items) }
}
