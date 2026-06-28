package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

class AlbumViewModel(
    val albumId: String? = null,
) : ViewModel() {
    private val sharedViewModel = com.metrolist.shared.viewmodels.AlbumViewModel(albumId, viewModelScope)
    
    val albumPage = sharedViewModel.albumPage
    val albumInfo = sharedViewModel.albumInfo
    val songs = sharedViewModel.songs
    val isLoading = sharedViewModel.isLoading
    val errorMessage = sharedViewModel.errorMessage

    fun loadAlbum() = sharedViewModel.loadAlbum()
    fun loadAlbum(albumId: String) = sharedViewModel.loadAlbum(albumId)
    fun refresh() = sharedViewModel.refresh()
}
