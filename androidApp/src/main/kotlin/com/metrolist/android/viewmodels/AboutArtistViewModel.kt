package com.metrolist.android.viewmodels

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.viewmodels.AboutArtistViewModel as SharedAboutArtistViewModel
import com.metrolist.shared.viewmodels.LastFmArtistData
import kotlinx.coroutines.launch

class AboutArtistViewModel(
    artistId: String,
    artistName: String,
) : ViewModel() {
    private val sharedViewModel = SharedAboutArtistViewModel(artistId, artistName, viewModelScope)

    private val _lastFmData = mutableStateOf<LastFmArtistData?>(null)
    val lastFmData: State<LastFmArtistData?> = _lastFmData

    private val _isLoading = mutableStateOf(false)
    val isLoading: State<Boolean> = _isLoading

    private val _errorMessage = mutableStateOf<String?>(null)
    val errorMessage: State<String?> = _errorMessage

    init {
        viewModelScope.launch {
            sharedViewModel.uiState.collect { state ->
                _lastFmData.value = state.lastFmData
                _isLoading.value = state.isLoading
                _errorMessage.value = state.errorMessage
            }
        }
    }
}
