package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.viewmodels.HomeViewModel
import com.metrolist.shared.viewmodels.HomeViewModel.HomeUiState

class HomeViewModel(
    database: MusicDatabase,
    likedSongsName: String,
) : ViewModel() {
    val sharedViewModel =
        HomeViewModel(database, viewModelScope, likedSongsName = likedSongsName)
    val uiState = sharedViewModel.uiState

    fun setLikedSongsName(name: String) {
        sharedViewModel.likedSongsName = name
    }

    fun loadMoreSections() = sharedViewModel.loadMoreSections()

    fun refresh(onComplete: () -> Unit) = sharedViewModel.refresh(onComplete)

    fun toggleChip(chip: Chip?) = sharedViewModel.toggleChip(chip)

    fun setFilter(filter: String?) = sharedViewModel.setFilter(filter)

    fun pinSpeedDialItem(item: YTItem) = sharedViewModel.pinSpeedDialItem(item)

    fun unpinSpeedDialItem(id: String) = sharedViewModel.unpinSpeedDialItem(id)

    fun moveSpeedDialItemEarlier(id: String) = sharedViewModel.moveSpeedDialItemEarlier(id)

    fun moveSpeedDialItemLater(id: String) = sharedViewModel.moveSpeedDialItemLater(id)

    fun setSpeedDialSurprisePinned(pinned: Boolean) = sharedViewModel.setSpeedDialSurprisePinned(pinned)

    fun updateSongMetadata(song: SongItem) = sharedViewModel.updateSongMetadata(song)

    // Type aliases for easier access if needed
    typealias HomeUiState = HomeViewModel.HomeUiState
}
