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
import com.metrolist.shared.db.distinctPlaylistItems
import com.metrolist.shared.db.localPlaylists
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
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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
                .localPlaylists()
                .map {
                    PlaylistItem(
                        it.id,
                        it.name,
                        it.customThumbnailUrl ?: it.thumbnailUrl,
                        isEditable = true,
                        isLocal = true,
                        customThumbnail = it.customThumbnailUrl,
                    )
                }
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
    private val playlistSongIds: suspend (String) -> Set<String> = { playlistId ->
        if (playlistId.startsWith("LP")) {
            database()
                .dao()
                .playlistSongs(playlistId)
                .first()
                .mapTo(mutableSetOf()) { it.song.id }
        } else {
            GlobalYouTubeRepository.instance.playlistSongIds(playlistId)
        }
    },
    private val addSong: suspend (String, SongItem, Boolean) -> Result<Unit> = { playlistId, song, local ->
        if (local) {
            addSongToStoredPlaylist(database(), GlobalYouTubeRepository.instance, playlistId, song)
        } else {
            GlobalYouTubeRepository.instance.addToPlaylist(playlistId, song.id, allowDuplicate = true)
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
                    userPlaylists = playlists.distinctPlaylistItems()
                    isUserPlaylistsLoading = false
                    val permits = Semaphore(4)
                    val selectedIds = songs.mapTo(mutableSetOf(), SongItem::id)
                    val membership =
                        userPlaylists
                            .map { playlist ->
                                async {
                                    val contains =
                                        try {
                                            permits.withPermit { playlistSongIds(playlist.id).containsAll(selectedIds) }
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

    var playlistAddCompleted by mutableStateOf(0)
        private set
    var playlistAddTotal by mutableStateOf(0)
        private set
    private var cancelAddition = false

    fun cancelPlaylistAddition() {
        cancelAddition = true
    }

    fun addToPlaylist(
        playlistId: String,
        songs: List<SongItem>,
        onResult: (Result<Unit>) -> Unit,
    ) {
        if (playlistAddTotal != 0) return onResult(Result.failure(IllegalStateException()))
        playlistAddCompleted = 0
        playlistAddTotal = songs.size
        cancelAddition = false
        scope.launch {
            var uncertain = false
            val result =
                try {
                    require(songs.isNotEmpty())
                    val local = playlistId.startsWith("LP") || userPlaylists.any { it.id == playlistId && it.isLocal }
                    val existingIds =
                        if (local) {
                            null
                        } else {
                            withTimeoutOrNull(PLAYLIST_ADD_TIMEOUT) { playlistSongIds(playlistId).toMutableSet() }
                                ?: throw PlaylistAdditionStopped(0, songs.size, false)
                        }
                    for (song in songs) {
                        if (cancelAddition) throw PlaylistAdditionStopped(playlistAddCompleted, songs.size, false)
                        if (existingIds?.contains(song.id) == true) {
                            playlistAddCompleted++
                            continue
                        }
                        uncertain = true
                        val addition =
                            withTimeoutOrNull(PLAYLIST_ADD_TIMEOUT) { addSong(playlistId, song, local) }
                                ?: throw PlaylistAdditionStopped(playlistAddCompleted, songs.size, true)
                        if (addition.exceptionOrNull() !is PlaylistSongAlreadyPresentException) addition.getOrThrow()
                        uncertain = false
                        existingIds?.add(song.id)
                        playlistAddCompleted++
                    }
                    Result.success(Unit)
                } catch (error: CancellationException) {
                    if (!currentCoroutineContext().isActive) throw error
                    Result.failure(PlaylistAdditionStopped(playlistAddCompleted, songs.size, uncertain, error))
                } catch (error: Exception) {
                    Result.failure(
                        error as? PlaylistAdditionStopped ?: PlaylistAdditionStopped(playlistAddCompleted, songs.size, uncertain, error),
                    )
                } finally {
                    playlistAddTotal = 0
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

internal class PlaylistAdditionStopped(
    val completed: Int,
    val total: Int,
    val uncertain: Boolean,
    cause: Throwable? = null,
) : Exception(cause)
