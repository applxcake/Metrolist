/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.android.ui.screens.HistoryItem
import com.metrolist.android.ui.screens.HistoryUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Calendar

class HistoryViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    // Mock data - In production this would come from a database/repository
    private val mockHistory =
        mutableListOf(
            HistoryItem(
                id = "1",
                title = "Shape of You",
                artist = "Ed Sheeran",
                playedAt = System.currentTimeMillis() - 1000 * 60 * 15, // 15 minutes ago
                playCount = 3,
            ),
            HistoryItem(
                id = "2",
                title = "Blinding Lights",
                artist = "The Weeknd",
                playedAt = System.currentTimeMillis() - 1000 * 60 * 60 * 2, // 2 hours ago
                playCount = 1,
            ),
            HistoryItem(
                id = "3",
                title = "As It Was",
                artist = "Harry Styles",
                playedAt = System.currentTimeMillis() - 1000 * 60 * 60 * 24, // 1 day ago
                playCount = 2,
            ),
            HistoryItem(
                id = "4",
                title = "Anti-Hero",
                artist = "Taylor Swift",
                playedAt = System.currentTimeMillis() - 1000 * 60 * 60 * 24 * 3, // 3 days ago
                playCount = 4,
            ),
            HistoryItem(
                id = "5",
                title = "Flowers",
                artist = "Miley Cyrus",
                playedAt = System.currentTimeMillis() - 1000 * 60 * 60 * 24 * 7, // 1 week ago
                playCount = 1,
            ),
        )

    init {
        loadHistory()
    }

    private fun loadHistory() {
        viewModelScope.launch {
            val allHistory = mockHistory.sortedByDescending { it.playedAt }

            val now = Calendar.getInstance()
            val todayStart =
                Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
            val yesterdayStart =
                Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, -1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
            val weekStart =
                Calendar.getInstance().apply {
                    add(Calendar.WEEK_OF_YEAR, -1)
                }
            val monthStart =
                Calendar.getInstance().apply {
                    add(Calendar.MONTH, -1)
                }

            val todayHistory = allHistory.filter { it.playedAt >= todayStart.timeInMillis }
            val yesterdayHistory =
                allHistory.filter {
                    it.playedAt >= yesterdayStart.timeInMillis && it.playedAt < todayStart.timeInMillis
                }
            val thisWeekHistory =
                allHistory.filter {
                    it.playedAt >= weekStart.timeInMillis
                }
            val thisMonthHistory =
                allHistory.filter {
                    it.playedAt >= monthStart.timeInMillis
                }

            val totalPlays = allHistory.sumOf { it.playCount }
            val todayPlays = todayHistory.sumOf { it.playCount }
            val weekPlays = thisWeekHistory.sumOf { it.playCount }

            _uiState.value =
                HistoryUiState(
                    history = allHistory,
                    todayHistory = todayHistory,
                    yesterdayHistory = yesterdayHistory,
                    thisWeekHistory = thisWeekHistory,
                    thisMonthHistory = thisMonthHistory,
                    totalPlays = totalPlays,
                    todayPlays = todayPlays,
                    weekPlays = weekPlays,
                )
        }
    }

    fun playFromHistory(historyItem: HistoryItem) {
        viewModelScope.launch {
            // TODO: Implement play from history
            // This would typically:
            // 1. Create a media item from the history item
            // 2. Start playback using PlayerConnection
            // 3. Update play count and timestamp

            // For now, just update the play count
            updatePlayCount(historyItem.id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            mockHistory.clear()
            _uiState.value = HistoryUiState()
        }
    }

    fun addToHistory(
        songId: String,
        title: String,
        artist: String,
    ) {
        viewModelScope.launch {
            val existingItem = mockHistory.find { it.id == songId }
            if (existingItem != null) {
                // Update existing item
                val index = mockHistory.indexOf(existingItem)
                mockHistory[index] =
                    existingItem.copy(
                        playedAt = System.currentTimeMillis(),
                        playCount = existingItem.playCount + 1,
                    )
            } else {
                // Add new item
                mockHistory.add(
                    HistoryItem(
                        id = songId,
                        title = title,
                        artist = artist,
                        playedAt = System.currentTimeMillis(),
                        playCount = 1,
                    ),
                )
            }
            loadHistory() // Refresh the UI state
        }
    }

    private fun updatePlayCount(historyItemId: String) {
        val existingItem = mockHistory.find { it.id == historyItemId }
        if (existingItem != null) {
            val index = mockHistory.indexOf(existingItem)
            mockHistory[index] =
                existingItem.copy(
                    playedAt = System.currentTimeMillis(),
                    playCount = existingItem.playCount + 1,
                )
            loadHistory()
        }
    }

    fun searchHistory(query: String): List<HistoryItem> =
        _uiState.value.history.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true)
        }

    fun getMostPlayedSongs(limit: Int = 10): List<HistoryItem> =
        _uiState.value.history
            .sortedByDescending { it.playCount }
            .take(limit)

    fun getRecentlyPlayed(limit: Int = 20): List<HistoryItem> = _uiState.value.history.take(limit)
}
