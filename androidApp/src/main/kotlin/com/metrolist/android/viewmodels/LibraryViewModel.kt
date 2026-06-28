package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

class LibraryViewModel : ViewModel() {
    private val sharedViewModel = com.metrolist.shared.viewmodels.LibraryViewModel(viewModelScope)
    val uiState = sharedViewModel.uiState

    fun refresh() = sharedViewModel.refresh()
    fun refreshAfterHomeLoaded() = sharedViewModel.refreshAfterHomeLoaded()
}
