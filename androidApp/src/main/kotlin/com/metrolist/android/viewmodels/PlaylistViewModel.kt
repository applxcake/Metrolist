package com.metrolist.android.viewmodels

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.viewmodels.toSongItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PlaylistViewModel(
    playlistId: String? = null,
    private val database: MusicDatabase,
) : ViewModel() {
    private val _playlistId = mutableStateOf(playlistId)

    private val _playlistInfo = mutableStateOf<PlaylistItem?>(null)
    val playlistInfo: State<PlaylistItem?> = _playlistInfo

    private val _songs = mutableStateOf<List<SongItem>>(emptyList())
    val songs: State<List<SongItem>> = _songs

    private val _libraryPlaylists = mutableStateOf<List<PlaylistItem>>(emptyList())
    val libraryPlaylists: State<List<PlaylistItem>> = _libraryPlaylists

    private val _isLoading = mutableStateOf(false)
    val isLoading: State<Boolean> = _isLoading

    private val _errorMessage = mutableStateOf<String?>(null)
    val errorMessage: State<String?> = _errorMessage

    init {
        loadPlaylist()
        loadLibraryPlaylistsAsync()
    }

    fun loadPlaylist(playlistId: String? = _playlistId.value) {
        _playlistId.value = playlistId
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val id = playlistId ?: return@launch

                if (id.startsWith("LP")) {
                    if (loadLocalPlaylist(id)) return@launch
                }
                
                if (id == "liked") {
                    _playlistInfo.value = PlaylistItem(
                        id = "liked",
                        title = "Liked Songs",
                        author = "You",
                        thumbnail = SongLikeState.likedSongs.firstOrNull()?.thumbnail
                    )
                    _songs.value = SongLikeState.likedSongs
                    _isLoading.value = false
                    return@launch
                }

                println("PlaylistViewModel: Loading playlist $id")
                val data = GlobalYouTubeRepository.instance.getPlaylist(id)
                println("PlaylistViewModel: Data received, keys: ${data.keys}")

                // Extract playlist info from header
                _playlistInfo.value =
                    data["header"]
                        ?.filterIsInstance<PlaylistItem>()
                        ?.firstOrNull()
                println("PlaylistViewModel: Playlist info: ${_playlistInfo.value?.title}")

                // Extract songs from Tracks section or any section containing songs
                val allItems = data.values.flatten()
                val songs = allItems.filterIsInstance<SongItem>()
                _songs.value = songs
                println("PlaylistViewModel: Found ${songs.size} songs")
            } catch (t: Throwable) {
                if (playlistId == null || !loadLocalPlaylist(playlistId)) {
                    println("PlaylistViewModel: Error loading playlist: ${t.message}")
                    t.printStackTrace()
                    _errorMessage.value = t.message ?: "Unknown error"
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    private suspend fun loadLocalPlaylist(id: String): Boolean {
        val playlist = database.dao().playlist(id).first() ?: return false
        val playlistSongs = database.dao().playlistSongs(id).first()
        _playlistInfo.value = PlaylistItem(
            id = playlist.id,
            title = playlist.title,
            thumbnail = playlist.thumbnailUrl,
            author = "You",
            songCount = playlist.songCount.toString(),
        )
        _songs.value = playlistSongs.map { it.song.toSongItem() }
        return true
    }

    fun removeLocalSongAt(index: Int) {
        val playlistId = _playlistId.value ?: return
        if (!playlistId.startsWith("LP")) return

        viewModelScope.launch {
            val playlistSongs = database.dao().playlistSongs(playlistId).first()
            val map = playlistSongs.getOrNull(index)?.map ?: return@launch
            database.dao().delete(map)
            database.dao().decrementPositionsAfter(playlistId, map.position)
            loadLocalPlaylist(playlistId)
        }
    }

    private fun loadLibraryPlaylistsAsync() {
        viewModelScope.launch {
            loadLibraryPlaylists()
        }
    }

    private suspend fun loadLibraryPlaylists() {
        val localPlaylists = database.dao().bookmarkedPlaylists().first().map { playlist ->
            PlaylistItem(
                id = playlist.id,
                title = playlist.name,
                thumbnail = playlist.thumbnailUrl,
                author = "You",
                songCount = playlist.remoteSongCount?.toString(),
            )
        }
        runCatching {
            localPlaylists + GlobalYouTubeRepository.instance.getLibrary().items
                .filterIsInstance<PlaylistItem>()
                .filterNot { it.isHiddenLibraryPlaylist() }
        }.onSuccess { playlists ->
            _libraryPlaylists.value = playlists.distinctBy { it.id }
        }.onFailure {
            _libraryPlaylists.value = localPlaylists
        }
    }

    private fun PlaylistItem.isHiddenLibraryPlaylist(): Boolean =
        id.equals("LM", ignoreCase = true) ||
            id.equals("VLLM", ignoreCase = true) ||
            id.startsWith("LM:") ||
            id.equals("RDPN", ignoreCase = true) ||
            id.equals("VLRDPN", ignoreCase = true) ||
            id.equals("SE", ignoreCase = true) ||
            id.equals("VLSE", ignoreCase = true) ||
            title.equals("Liked Music", ignoreCase = true) ||
            title.equals("New Episodes", ignoreCase = true) ||
            title.equals("Episodes for Later", ignoreCase = true)
}
