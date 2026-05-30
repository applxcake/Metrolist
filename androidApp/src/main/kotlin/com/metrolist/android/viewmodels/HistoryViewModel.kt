package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.viewmodels.HistoryViewModel as SharedHistoryViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class HistoryViewModel : ViewModel() {
    private val sharedViewModel = SharedHistoryViewModel(viewModelScope)

    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sharedViewModel.uiState.collectLatest { state ->
                _uiState.value = HistoryUiState(
                    history = state.history.map { it.toAndroid() },
                    todayHistory = state.todayHistory.map { it.toAndroid() },
                    yesterdayHistory = state.yesterdayHistory.map { it.toAndroid() },
                    totalPlays = state.totalPlays,
                    todayPlays = state.todayPlays
                )
            }
        }
    }

    fun clearHistory() {
        sharedViewModel.clearHistory()
    }

    private fun SharedHistoryViewModel.HistoryItem.toAndroid() = HistoryItem(
        id = id,
        title = title,
        artist = artist,
        playedAt = playedAt,
        playCount = playCount
    )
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
