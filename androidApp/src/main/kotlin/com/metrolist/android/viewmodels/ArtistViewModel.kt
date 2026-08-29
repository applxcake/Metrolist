package com.metrolist.android.viewmodels

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.YTItem
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import com.metrolist.shared.viewmodels.ArtistViewModel as SharedArtistViewModel

class ArtistViewModel(
    val artistId: String? = null,
) : ViewModel() {
    private val sharedViewModel = SharedArtistViewModel(artistId, viewModelScope)

    private val _artistInfo = mutableStateOf<ArtistItem?>(null)
    val artistInfo: State<ArtistItem?> = _artistInfo

    private val _sections = mutableStateOf<Map<String, List<YTItem>>>(emptyMap())
    val sections: State<Map<String, List<YTItem>>> = _sections

    private val _sectionBrowseIds = mutableStateOf<Map<String, Pair<String?, String?>>>(emptyMap())
    val sectionBrowseIds: State<Map<String, Pair<String?, String?>>> = _sectionBrowseIds

    private val _isLoading = mutableStateOf(false)
    val isLoading: State<Boolean> = _isLoading

    private val _errorMessage = mutableStateOf<String?>(null)
    val errorMessage: State<String?> = _errorMessage

    private val _lastFmPhotoUrl = mutableStateOf<String?>(null)
    val lastFmPhotoUrl: State<String?> = _lastFmPhotoUrl

    private val _lastFmBio = mutableStateOf<String?>(null)
    val lastFmBio: State<String?> = _lastFmBio

    private val _lastFmTags = mutableStateOf<List<String>>(emptyList())
    val lastFmTags: State<List<String>> = _lastFmTags

    private val _lastFmListeners = mutableStateOf<String?>(null)
    val lastFmListeners: State<String?> = _lastFmListeners

    init {
        viewModelScope.launch {
            sharedViewModel.uiState.collectLatest { state ->
                _artistInfo.value = state.artistInfo
                _sections.value = state.sections
                _sectionBrowseIds.value = state.sectionBrowseIds
                _isLoading.value = state.isLoading
                _errorMessage.value = state.errorMessage
                _lastFmPhotoUrl.value = state.lastFmPhotoUrl
                _lastFmBio.value = state.lastFmBio
                _lastFmTags.value = state.lastFmTags
                _lastFmListeners.value = state.lastFmListeners
            }
        }
    }

    fun loadArtist() {
        sharedViewModel.loadArtist()
    }

    fun subscribe(
        channelId: String,
        subscribe: Boolean,
    ) {
        sharedViewModel.subscribe(channelId, subscribe)
    }

    fun refresh(onComplete: () -> Unit) {
        sharedViewModel.refresh(onComplete)
    }
}
