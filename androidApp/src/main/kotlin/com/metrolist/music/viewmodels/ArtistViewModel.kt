package com.metrolist.music.viewmodels

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.launch

class ArtistViewModel(
    val artistId: String? = null,
) : ViewModel() {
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
                val artistPage = GlobalYouTubeRepository.instance.getArtist(artistId!!)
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

    fun subscribe(
        channelId: String,
        subscribe: Boolean,
    ) {
        viewModelScope.launch {
            when {
                subscribe -> GlobalYouTubeRepository.instance.subscribeChannel(channelId, true)
                !subscribe -> GlobalYouTubeRepository.instance.subscribeChannel(channelId, false)
            }
        }
    }

    fun refresh(onComplete: () -> Unit) {
        try {
            loadArtist()
        } finally {
            onComplete()
        }
    }
}
