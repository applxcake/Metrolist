package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.api.artwork.AnimatedArtworkService
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.viewmodels.ArtistViewModel as SharedArtistViewModel

class ArtistViewModel(
    val artistId: String? = null,
    animatedArtworkService: AnimatedArtworkService,
) : ViewModel() {
    private val sharedViewModel = SharedArtistViewModel(artistId, viewModelScope, animatedArtworkService)
    val uiState = sharedViewModel.uiState

    fun loadSection(title: String) = sharedViewModel.loadSection(title)

    fun loadItemMetadata(items: List<YTItem>) = sharedViewModel.loadItemMetadata(items)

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

    fun refreshAppleMusicArtwork() = sharedViewModel.refreshAppleMusicArtwork()
}
