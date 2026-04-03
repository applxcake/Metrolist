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
class ArtistViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle
) : ViewModel() {
    private val artistId: String = checkNotNull(savedStateHandle["artistId"])

    private val _artistInfo = mutableStateOf<ArtistItem?>(null)
    val artistInfo: State<ArtistItem?> = _artistInfo

    private val _songs = mutableStateOf<List<SongItem>>(emptyList())
    val songs: State<List<SongItem>> = _songs

    private val _albums = mutableStateOf<List<AlbumItem>>(emptyList())
    val albums: State<List<AlbumItem>> = _albums

    private val _isLoading = mutableStateOf(false)
    val isLoading: State<Boolean> = _isLoading

    private val _errorMessage = mutableStateOf<String?>(null)
    val errorMessage: State<String?> = _errorMessage

    init {
        loadArtist()
    }

    fun loadArtist() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val artistPage = GlobalYouTubeRepository.instance.getArtist(artistId)
                // Extract artist info from sections
                val allItems = artistPage.sections.values.flatten()
                _artistInfo.value = allItems.filterIsInstance<ArtistItem>().firstOrNull()
                _songs.value = allItems.filterIsInstance<SongItem>()
                _albums.value = allItems.filterIsInstance<AlbumItem>()
            } catch (t: Throwable) {
                _errorMessage.value = t.message ?: "Unknown error"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun refresh() { loadArtist() }
}
