/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.viewmodels.AccountViewModel as SharedAccountViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class AccountViewModel : ViewModel() {
    private val sharedViewModel = SharedAccountViewModel(viewModelScope)

    private val _uiState = MutableStateFlow(AccountUiState())
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sharedViewModel.uiState.collectLatest { state ->
                _uiState.value = AccountUiState(
                    totalSongs = state.totalSongs,
                    totalPlaylists = state.totalPlaylists,
                    totalHours = state.totalHours,
                    topArtists = state.topArtists,
                    topSongs = state.topSongs,
                    isExporting = state.isExporting,
                    isClearing = state.isClearing
                )
            }
        }
    }

    fun clearLocalData() {
        sharedViewModel.clearLocalData()
    }

    fun exportAccountData() {
        sharedViewModel.exportAccountData()
    }

    fun refreshStats() {
        sharedViewModel.refreshStats()
    }

    data class AccountUiState(
        val totalSongs: Int = 0,
        val totalPlaylists: Int = 0,
        val totalHours: Int = 0,
        val topArtists: List<SharedAccountViewModel.ArtistStat> = emptyList(),
        val topSongs: List<SharedAccountViewModel.SongStat> = emptyList(),
        val isExporting: Boolean = false,
        val isClearing: Boolean = false,
    )
}
