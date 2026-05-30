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
            _uiState.update {
                it.copy(
                    totalSongs = generateMockStat(50, 500),
                    totalPlaylists = generateMockStat(5, 25),
                    totalHours = generateMockStat(20, 200),
                    topArtists = listOf(
                        ArtistStat("Radiohead", 152),
                        ArtistStat("Daft Punk", 124),
                        ArtistStat("Tame Impala", 98),
                        ArtistStat("Pink Floyd", 87),
                        ArtistStat("Gorillaz", 76)
                    ),
                    topSongs = listOf(
                        SongStat("Starboy", "The Weeknd", 45),
                        SongStat("Instant Crush", "Daft Punk", 42),
                        SongStat("The Less I Know The Better", "Tame Impala", 38),
                        SongStat("Creep", "Radiohead", 35),
                        SongStat("Feel Good Inc.", "Gorillaz", 32)
                    )
                )
            }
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

    private fun generateMockStat(min: Int, max: Int): Int = (min..max).random()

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
