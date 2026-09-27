package com.metrolist.desktop.state.playback

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.desktop.history.HistoryEntry
import com.metrolist.desktop.history.HistoryRepository
import com.metrolist.desktop.history.HistoryStat
import com.metrolist.desktop.state.content.PlaylistAlbumState
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.preserveKnownPlaylistEditability
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Playback-adjacent library actions, separate from the stream and queue lifecycle. */
internal class DesktopPlaybackLibrary(
    private val scope: CoroutineScope,
    database: () -> MusicDatabase,
    private val loadPlaylists: suspend () -> List<PlaylistItem> = {
        val result = GlobalYouTubeRepository.instance.getUserPlaylistsResult()
        database()
            .preserveKnownPlaylistEditability(result.items, result.unresolvedPlaylistEditabilityIds)
            .filterIsInstance<PlaylistItem>()
            .filter(PlaylistItem::isEditable)
    },
    private val containsSong: suspend (String, String) -> Boolean = { playlistId, songId ->
        GlobalYouTubeRepository.instance.playlistContainsSong(playlistId, songId)
    },
) {
    var userPlaylists by mutableStateOf<List<PlaylistItem>>(emptyList())
        private set
    var userPlaylistMembership by mutableStateOf<Set<String>>(emptySet())
        private set
    var isUserPlaylistsLoading by mutableStateOf(false)
        private set
    var showAddToPlaylistSong by mutableStateOf<SongItem?>(null)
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

    fun fetchUserPlaylists(song: SongItem) {
        val generation = ++playlistRequestGeneration
        fetchUserPlaylistsJob?.cancel()
        isUserPlaylistsLoading = true
        userPlaylistMembership = emptySet()

        fun isCurrent() = generation == playlistRequestGeneration && showAddToPlaylistSong?.id == song.id
        fetchUserPlaylistsJob =
            scope.launch {
                try {
                    val playlists = loadPlaylists()
                    if (isCurrent()) userPlaylists = playlists
                    val membership =
                        playlists
                            .map { playlist ->
                                async {
                                    val contains =
                                        try {
                                            containsSong(playlist.id, song.id)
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
    ) {
        scope.launch {
            val result = GlobalYouTubeRepository.instance.addToPlaylist(playlistId, song.id)
            if (result.isSuccess && PlaylistAlbumState.selectedPlaylistId == playlistId) {
                PlaylistAlbumState.fetchPlaylistData(playlistId, addToHistory = false)
            }
            onResult(result)
        }
    }
}
