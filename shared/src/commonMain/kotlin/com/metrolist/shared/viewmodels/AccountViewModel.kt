package com.metrolist.shared.viewmodels

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AccountViewModel(
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob()),
) {
    private val _uiState = MutableStateFlow(AccountUiState())
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    init {
        loadAccountStats()
    }

    private fun loadAccountStats() {
        scope.launch {
            _uiState.update { it.copy(topArtists = emptyList(), topSongs = emptyList()) }
        }
    }

    fun clearLocalData() {
        scope.launch {
            try {
                _uiState.update { it.copy(isClearing = true) }
                delay(1000)
                _uiState.value = AccountUiState()
            } catch (e: Exception) {
                _uiState.update { it.copy(isClearing = false) }
            }
        }
    }

    fun exportAccountData() {
        scope.launch {
            try {
                _uiState.update { it.copy(isExporting = true) }
                delay(2000)
            } catch (e: Exception) {
                // handle error
            } finally {
                _uiState.update { it.copy(isExporting = false) }
            }
        }
    }

    fun refreshStats() {
        loadAccountStats()
    }

    data class AccountUiState(
        val totalSongs: Int = 0,
        val totalPlaylists: Int = 0,
        val totalHours: Int = 0,
        val topArtists: List<ArtistStat> = emptyList(),
        val topSongs: List<SongStat> = emptyList(),
        val isExporting: Boolean = false,
        val isClearing: Boolean = false,
    )

    data class ArtistStat(val name: String, val playCount: Int)
    data class SongStat(val title: String, val artist: String, val playCount: Int)
}
