package com.metrolist.desktop.state.playback

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.desktop.history.HistoryEntry
import com.metrolist.desktop.history.HistoryRepository
import com.metrolist.desktop.history.HistoryStat
import com.metrolist.desktop.state.content.PlaylistAlbumState
import com.metrolist.shared.api.PlaylistSongAlreadyPresentException
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.db.preserveKnownPlaylistEditability
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playlist.addSongToStoredPlaylist
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** Playback-adjacent library actions, separate from the stream and queue lifecycle. */
internal class DesktopPlaybackLibrary(
    private val scope: CoroutineScope,
    database: () -> MusicDatabase,
    private val loadPlaylists: suspend (Boolean, (List<PlaylistItem>) -> Unit) -> List<PlaylistItem> = { signedIn, publishLocal ->
        val local =
            database()
                .dao()
                .allPlaylists()
                .first()
                .filter {
                    it.isEditable && (it.isLocal || it.browseId == null) && it.id !in
                        setOf(
                            PlaylistEntity.LIKED_PLAYLIST_ID,
                            PlaylistEntity.DOWNLOADED_PLAYLIST_ID,
                            PlaylistEntity.WEEKLY_MOST_PLAYLIST_ID,
                            PlaylistEntity.MONTHLY_MOST_PLAYLIST_ID,
                        )
                }.map { PlaylistItem(it.id, it.name, it.thumbnailUrl, isEditable = true, isLocal = true) }
        publishLocal(local)
        if (!signedIn) {
            local
        } else {
            val result = GlobalYouTubeRepository.instance.getUserPlaylistsResult()
            local +
                database()
                    .preserveKnownPlaylistEditability(result.items, result.unresolvedPlaylistEditabilityIds)
                    .filterIsInstance<PlaylistItem>()
                    .filter(PlaylistItem::isEditable)
        }
    },
    private val containsSong: suspend (String, String) -> Boolean = { playlistId, songId ->
        if (playlistId.startsWith("LP")) {
            database().dao().checkInPlaylist(playlistId, songId) > 0
        } else {
            GlobalYouTubeRepository.instance.playlistContainsSong(playlistId, songId)
        }
    },
    private val addSong: suspend (String, SongItem, Boolean) -> Result<Unit> = { playlistId, song, local ->
        if (local) {
            addSongToStoredPlaylist(database(), GlobalYouTubeRepository.instance, playlistId, song)
        } else {
            GlobalYouTubeRepository.instance.addToPlaylist(playlistId, song.id, allowDuplicate = false)
        }
    },
) {
    var userPlaylists by mutableStateOf<List<PlaylistItem>>(emptyList())
        private set
    var userPlaylistMembership by mutableStateOf<Set<String>>(emptySet())
        private set
    var isUserPlaylistsLoading by mutableStateOf(false)
        private set
    var showAddToPlaylistSongs by mutableStateOf<List<SongItem>>(emptyList())
    var showAddToPlaylistSong: SongItem?
        get() = showAddToPlaylistSongs.firstOrNull()
        set(value) {
            showAddToPlaylistSongs = listOfNotNull(value)
        }
    var historyEntries by mutableStateOf<List<HistoryEntry>>(emptyList())
        private set
    var topSongs by mutableStateOf<List<HistoryStat>>(emptyList())
        private set

    fun refreshHistory() {
        scope.launch(Dispatchers.IO) {
            HistoryRepository.syncFromYouTubeHistory()
            val recent = HistoryRepository.getRecentHistory(50)
            val top = HistoryRepository.getMostPlayed(100)
            withContext(Dispatchers.Main) {
                historyEntries = recent
                topSongs = top
            }
        }
    }

    private var fetchUserPlaylistsJob: Job? = null
    private var playlistRequestGeneration = 0L

    fun dismissAddToPlaylist() {
        playlistRequestGeneration++
        fetchUserPlaylistsJob?.cancel()
        showAddToPlaylistSong = null
        isUserPlaylistsLoading = false
    }

    fun fetchUserPlaylists(
        song: SongItem,
        signedIn: Boolean,
    ) = fetchUserPlaylists(listOf(song), signedIn)

    fun fetchUserPlaylists(
        songs: List<SongItem>,
        signedIn: Boolean,
    ) {
        val generation = ++playlistRequestGeneration
        fetchUserPlaylistsJob?.cancel()
        isUserPlaylistsLoading = true
        userPlaylistMembership = emptySet()

        fun isCurrent() = generation == playlistRequestGeneration && showAddToPlaylistSongs == songs
        fetchUserPlaylistsJob =
            scope.launch {
                try {
                    // Local playlists are usable right away; the remote account list can take a long time to load.
                    val playlists =
                        withTimeoutOrNull(PLAYLIST_LOAD_TIMEOUT) {
                            loadPlaylists(signedIn) { local ->
                                if (isCurrent()) {
                                    userPlaylists = local
                                    isUserPlaylistsLoading = false
                                }
                            }
                        } ?: userPlaylists
                    if (!isCurrent()) return@launch
                    userPlaylists = playlists
                    isUserPlaylistsLoading = false
                    val membership =
                        playlists
                            .map { playlist ->
                                async {
                                    val contains =
                                        try {
                                            songs.all { containsSong(playlist.id, it.id) }
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (_: Exception) {
                                            false
                                        }
                                    if (contains) playlist.id.removePrefix("VL") else null
                                }
                            }.awaitAll()
                            .filterNotNull()
                            .toSet()
                    if (isCurrent()) userPlaylistMembership = membership
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (isCurrent()) {
                        userPlaylists = emptyList()
                        userPlaylistMembership = emptySet()
                    }
                } finally {
                    if (isCurrent()) isUserPlaylistsLoading = false
                }
            }
    }

    fun addToPlaylist(
        playlistId: String,
        song: SongItem,
        onResult: (Result<Unit>) -> Unit,
    ) = addToPlaylist(playlistId, listOf(song), onResult)

    fun addToPlaylist(
        playlistId: String,
        songs: List<SongItem>,
        onResult: (Result<Unit>) -> Unit,
    ) {
        scope.launch {
            val result =
                try {
                    require(songs.isNotEmpty())
                    val local = playlistId.startsWith("LP") || userPlaylists.any { it.id == playlistId && it.isLocal }
                    withTimeoutOrNull(PLAYLIST_ADD_TIMEOUT) {
                        for (song in songs) {
                            val addition = addSong(playlistId, song, local)
                            if (addition.exceptionOrNull() is PlaylistSongAlreadyPresentException) continue
                            addition.getOrThrow()
                        }
                        Result.success(Unit)
                    } ?: Result.failure(IllegalStateException("Adding to the playlist timed out"))
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Result.failure(error)
                }
            if (result.isSuccess && PlaylistAlbumState.selectedPlaylistId == playlistId) {
                PlaylistAlbumState.fetchPlaylistData(playlistId, addToHistory = false)
            }
            onResult(result)
        }
    }
}

private val PLAYLIST_LOAD_TIMEOUT = 20.seconds
private val PLAYLIST_ADD_TIMEOUT = 60.seconds
