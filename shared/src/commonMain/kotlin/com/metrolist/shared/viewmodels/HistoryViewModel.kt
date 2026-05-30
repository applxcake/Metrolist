package com.metrolist.shared.viewmodels

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.metrolist.shared.utils.PlatformUtils

class HistoryViewModel(
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob()),
) {
    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    private val mockHistory = mutableListOf<HistoryItem>()

    init {
        generateMockHistory()
        loadHistory()
    }

    private fun generateMockHistory() {
        val now = PlatformUtils.currentTimeMillis()
        mockHistory.addAll(listOf(
            HistoryItem("1", "Shape of You", "Ed Sheeran", now - 1000 * 60 * 15, 3),
            HistoryItem("2", "Blinding Lights", "The Weeknd", now - 1000 * 60 * 60 * 2, 1),
            HistoryItem("3", "As It Was", "Harry Styles", now - 1000 * 60 * 60 * 24, 2),
            HistoryItem("4", "Anti-Hero", "Taylor Swift", now - 1000 * 60 * 60 * 24 * 3, 4),
            HistoryItem("5", "Flowers", "Miley Cyrus", now - 1000 * 60 * 60 * 24 * 7, 1)
        ))
    }

    private fun loadHistory() {
        scope.launch {
            val allHistory = mockHistory.sortedByDescending { it.playedAt }
            val now = PlatformUtils.currentTimeMillis()
            val dayMillis = 24 * 60 * 60 * 1000L
            
            // Simplified grouping for common code
            val todayHistory = allHistory.filter { it.playedAt >= now - (now % dayMillis) }
            val yesterdayHistory = allHistory.filter { 
                it.playedAt >= now - (now % dayMillis) - dayMillis && 
                it.playedAt < now - (now % dayMillis) 
            }

            _uiState.value = HistoryUiState(
                history = allHistory,
                todayHistory = todayHistory,
                yesterdayHistory = yesterdayHistory,
                totalPlays = allHistory.sumOf { it.playCount },
                todayPlays = todayHistory.sumOf { it.playCount }
            )
        }
    }

    fun clearHistory() {
        scope.launch {
            mockHistory.clear()
            _uiState.value = HistoryUiState()
        }
    }

    data class HistoryItem(
        val id: String,
        val title: String,
        val artist: String,
        val playedAt: Long,
        val playCount: Int,
    )

    data class HistoryUiState(
        val history: List<HistoryItem> = emptyList(),
        val todayHistory: List<HistoryItem> = emptyList(),
        val yesterdayHistory: List<HistoryItem> = emptyList(),
        val thisWeekHistory: List<HistoryItem> = emptyList(),
        val thisMonthHistory: List<HistoryItem> = emptyList(),
        val totalPlays: Int = 0,
        val todayPlays: Int = 0,
        val weekPlays: Int = 0,
    )
}
