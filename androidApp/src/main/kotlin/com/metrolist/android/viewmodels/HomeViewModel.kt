package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.db.MusicDatabase

class HomeViewModel(
    database: MusicDatabase,
) : ViewModel() {
    val sharedViewModel = com.metrolist.shared.viewmodels.HomeViewModel(database, viewModelScope)
    val uiState = sharedViewModel.uiState

    fun loadMoreSections() = sharedViewModel.loadMoreSections()
    fun refresh(onComplete: () -> Unit) = sharedViewModel.refresh(onComplete)
    fun toggleChip(chip: com.metrolist.shared.model.Chip?) = sharedViewModel.toggleChip(chip)
    fun setFilter(filter: String?) = sharedViewModel.setFilter(filter)

    // Type aliases for easier access if needed
    typealias HomeUiState = com.metrolist.shared.viewmodels.HomeViewModel.HomeUiState
}
