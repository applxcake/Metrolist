package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.android.data.HistoryEntry
import com.metrolist.android.data.PlayHistoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HistoryUiState(
    val entries: List<HistoryEntry> = emptyList(),
    val isLoading: Boolean = true,
)

class HistoryViewModel(
    private val repository: PlayHistoryRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    init {
        loadHistory()
    }

    fun loadHistory() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val entries = withContext(Dispatchers.IO) { repository.getRecentHistory(500) }
            _uiState.value = HistoryUiState(entries = entries, isLoading = false)
        }
    }

    fun deleteEntry(id: Long) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.deleteHistoryEntry(id) }
            loadHistory()
        }
    }

    fun updateEntry(id: Long, title: String, artists: String, album: String?) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.updateHistoryEntry(id, title, artists, album) }
            loadHistory()
        }
    }
}
