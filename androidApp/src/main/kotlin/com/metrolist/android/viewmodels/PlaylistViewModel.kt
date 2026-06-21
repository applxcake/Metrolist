package com.metrolist.android.viewmodels

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import kotlinx.coroutines.launch

class PlaylistViewModel(
    val playlistId: String? = null,
) : ViewModel() {
    private val _playlistInfo = mutableStateOf<PlaylistItem?>(null)
    val playlistInfo: State<PlaylistItem?> = _playlistInfo

    private val _songs = mutableStateOf<List<SongItem>>(emptyList())
    val songs: State<List<SongItem>> = _songs

    private val _isLoading = mutableStateOf(false)
    val isLoading: State<Boolean> = _isLoading

    private val _errorMessage = mutableStateOf<String?>(null)
    val errorMessage: State<String?> = _errorMessage

    init {
        loadPlaylist()
    }

    fun loadPlaylist() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val id = playlistId ?: return@launch
                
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
                println("PlaylistViewModel: Error loading playlist: ${t.message}")
                t.printStackTrace()
                _errorMessage.value = t.message ?: "Unknown error"
            } finally {
                _isLoading.value = false
            }
        }
    }
}
