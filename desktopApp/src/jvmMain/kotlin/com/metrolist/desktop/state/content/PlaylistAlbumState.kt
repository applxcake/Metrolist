/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state.content

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.desktop.state.app.AppState
import com.metrolist.desktop.state.app.DesktopNavigation
import com.metrolist.desktop.state.content.LibraryContentState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.cacheRemotePlaylist
import com.metrolist.shared.db.entities.AlbumEntity
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.db.upsertHistorySong
import com.metrolist.shared.db.withDatabaseTransaction
import com.metrolist.shared.model.AlbumPage
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.playlist.deleteStoredPlaylist
import com.metrolist.shared.playlist.removeSongsFromStoredPlaylist
import com.metrolist.shared.playlist.updateStoredPlaylist
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.navigation.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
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

    // Local playlist nav ("top100", "downloaded", "cached", "uploaded")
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
                    val localPlaylist =
                        withContext(Dispatchers.IO) {
                            database.dao().playlist(id).first()
                                ?: database.dao().playlistByBrowseId(id.removePrefix("VL")).first()
                                ?: database.dao().playlistByBrowseId(id).first()
                        }
                    if (localPlaylist != null && (localPlaylist.playlist.isLocal || localPlaylist.playlist.browseId == null)) {
                        val localSongs =
                            withContext(Dispatchers.IO) {
                                database.dao().playlistSongs(localPlaylist.id).first()
                            }
                        val headerItem =
                            PlaylistItem(
                                id = localPlaylist.playlist.browseId ?: localPlaylist.id,
                                title = localPlaylist.title,
                                thumbnail = thumbnailHint ?: localPlaylist.thumbnailUrl,
                                author = null,
                                songCount = localSongs.size.toString(),
                                isEditable = localPlaylist.playlist.isEditable,
                                description = localPlaylist.playlist.description,
                                isLocal = true,
                            )
                        val songItems =
                            localSongs.map {
                                it.song.toSongItem().copy(playlistSetVideoId = it.map.setVideoId)
                            }
                        if (selectedPlaylistId == id) {
                            playlistTrackCount = songItems.size
                            isPlaylistBookmarked = localPlaylist.playlist.bookmarkedAt != null
                            unfilteredPlaylistData = mapOf("header" to listOf(headerItem), "songs" to songItems)
                            playlistData = unfilteredPlaylistData.withoutBlockedContent()
                        }
                        return@launch
                    }

                    val targetFetchId = localPlaylist?.playlist?.browseId ?: id
                    val unfilteredResult =
                        withContext(Dispatchers.IO) {
                            GlobalYouTubeRepository.instance.getPlaylist(targetFetchId, applyContentFilters = false).also { data ->
                                (data["header"]?.firstOrNull() as? PlaylistItem)?.let { header ->
                                    database.cacheRemotePlaylist(targetFetchId, header, data.playlistSongs())
                                }
                            }
                        }
                    val playlist = unfilteredResult["header"]?.firstOrNull() as? PlaylistItem
                    val isBookmarked =
                        if (playlist == null) {
                            false
                        } else {
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    val entity =
                                        localPlaylist?.playlist
                                            ?: database.dao().findPlaylistEntity(id)
                                            ?: database.dao().findPlaylistEntity(id.removePrefix("VL"))
                                    entity?.let {
                                        database.dao().update(
                                            it.copy(
                                                name = playlist.title,
                                                description = playlist.description,
                                                thumbnailUrl = playlist.thumbnail ?: it.thumbnailUrl,
                                                isEditable = playlist.isEditable || it.isEditable,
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
                            if (bookmarked) {
                                Clock.System.now().toLocalDateTime(TimeZone.UTC)
                            } else {
                                null
                            }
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
                            GlobalYouTubeRepository.instance.getAlbum(id)?.also { page ->
                                database.withDatabaseTransaction {
                                    val dao = database.dao()
                                    val existing = dao.album(id).first()?.album
                                    dao.upsert(
                                        (
                                            existing ?: AlbumEntity(
                                                id = id,
                                                title = page.album.title,
                                                songCount = page.songs.size,
                                                duration =
                                                    page.songs
                                                        .sumOf { it.duration ?: 0L }
                                                        .coerceAtMost(
                                                            Int.MAX_VALUE.toLong(),
                                                        ).toInt(),
                                                thumbnailUrl = page.album.thumbnail,
                                                playlistId = page.album.playlistId,
                                                year = page.album.year?.toIntOrNull(),
                                                explicit = page.album.isExplicit,
                                                bookmarkedAt = null,
                                            )
                                        ).copy(songCount = page.songs.size),
                                    )
                                    page.songs.forEach { dao.upsertHistorySong(it) }
                                }
                            }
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
            val normalizedName = name.trim()
            val normalizedDescription = description.trim()
            if (normalizedName.isEmpty()) {
                onResult(Result.failure(IllegalArgumentException()))
                return@launch
            }
            val result =
                withContext(Dispatchers.IO) {
                    updateStoredPlaylist(
                        database = database,
                        repository = GlobalYouTubeRepository.instance,
                        id = id,
                        currentName = playlist.title,
                        currentDescription = playlist.description,
                        name = normalizedName,
                        description = normalizedDescription,
                    )
                }
            if (result.isSuccess) {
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
                    deleteStoredPlaylist(database, GlobalYouTubeRepository.instance, id)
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
        if (songs.isEmpty()) return
        AppState.scope.launch {
            val result =
                withContext(Dispatchers.IO) {
                    removeSongsFromStoredPlaylist(
                        database = database,
                        repository = GlobalYouTubeRepository.instance,
                        playlistId = playlistId,
                        songs = songs,
                    )
                }
            if (result.isSuccess && selectedPlaylistId == playlistId) {
                val remainingToRemove = songs.toMutableList()
                playlistTrackCount = (playlistTrackCount - songs.size).coerceAtLeast(0)
                unfilteredPlaylistData =
                    unfilteredPlaylistData.mapValues { (_, items) ->
                        val resultList = mutableListOf<YTItem>()
                        for (item in items) {
                            if (item is SongItem) {
                                val matchIndex =
                                    remainingToRemove.indexOfFirst { toRemove ->
                                        if (item.playlistSetVideoId != null && toRemove.playlistSetVideoId != null) {
                                            item.playlistSetVideoId == toRemove.playlistSetVideoId
                                        } else {
                                            item.id == toRemove.id
                                        }
                                    }
                                if (matchIndex >= 0) {
                                    remainingToRemove.removeAt(matchIndex)
                                    continue
                                }
                            }
                            resultList.add(item)
                        }
                        resultList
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
        val insertionIndex =
            if (offset < 0) {
                adjustedTarget
            } else {
                adjustedTarget + 1
            }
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
