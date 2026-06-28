package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class LibraryViewModel(
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob()),
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private var hasRefreshedAfterHomeLoaded = false

    init {
        val restored = loadLastLibrary()
        if (restored != null) {
            _uiState.value = LibraryUiState(items = restored.items)
        }
    }

    fun refresh() {
        scope.launch {
            _uiState.update { it.copy(isLoading = it.items.isEmpty(), isRefreshing = it.items.isNotEmpty(), error = null) }
            try {
                val items = GlobalYouTubeRepository.instance.getLibrary().items
                _uiState.value = LibraryUiState(items = items)
                saveLastLibrary(items)
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, isRefreshing = false, error = e.message) }
            }
        }
    }

    fun refreshAfterHomeLoaded() {
        if (!hasRefreshedAfterHomeLoaded) {
            hasRefreshedAfterHomeLoaded = true
            refresh()
        }
    }

    private fun loadLastLibrary(): PersistedLibrary? {
        val saved = Settings.shared.lastLibraryItemsJson
        if (saved.isBlank()) return null
        return try {
            json.decodeFromString<PersistedLibrary>(saved)
        } catch (_: Exception) {
            null
        }
    }

    private fun saveLastLibrary(items: List<YTItem>) {
        if (items.isEmpty()) return
        try {
            Settings.shared.lastLibraryItemsJson = json.encodeToString(PersistedLibrary(items))
        } catch (_: Exception) {
        }
    }

    @Serializable
    private data class PersistedLibrary(
        val items: List<YTItem>,
    )

    data class LibraryUiState(
        val items: List<YTItem> = emptyList(),
        val isLoading: Boolean = false,
        val isRefreshing: Boolean = false,
        val error: String? = null,
    )
}
