package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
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
                val repository = GlobalYouTubeRepository.instance
                val items = (repository.getLibrary().items + repository.getLibraryPodcasts())
                    .distinctBy(::libraryItemKey)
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

    private fun libraryItemKey(item: YTItem): String =
        when (item) {
            is AlbumItem -> "album:${item.id}"
            is ArtistItem -> "artist:${item.id}"
            is BrowseItem -> "browse:${item.id}"
            is EpisodeItem -> "episode:${item.id}"
            is PlaylistItem -> "playlist:${item.id}"
            is PodcastItem -> "podcast:${item.id}"
            is SongItem -> "song:${item.id}"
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
