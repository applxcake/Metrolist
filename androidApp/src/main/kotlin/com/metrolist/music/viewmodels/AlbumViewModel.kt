package com.metrolist.music.viewmodels

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AlbumViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle
) : ViewModel() {
    private val albumId: String = checkNotNull(savedStateHandle["albumId"])

    private val _albumInfo = mutableStateOf<AlbumItem?>(null)
    val albumInfo: State<AlbumItem?> = _albumInfo

    private val _songs = mutableStateOf<List<SongItem>>(emptyList())
    val songs: State<List<SongItem>> = _songs

    private val _isLoading = mutableStateOf(false)
    val isLoading: State<Boolean> = _isLoading

    private val _errorMessage = mutableStateOf<String?>(null)
    val errorMessage: State<String?> = _errorMessage

    init {
        loadAlbum()
    }

    fun loadAlbum() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val albumPage = GlobalYouTubeRepository.instance.getAlbum(albumId)
                _albumInfo.value = albumPage?.album
                _songs.value = albumPage?.songs ?: emptyList()
            } catch (t: Throwable) {
                _errorMessage.value = t.message ?: "Unknown error"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun refresh() { loadAlbum() }
}
