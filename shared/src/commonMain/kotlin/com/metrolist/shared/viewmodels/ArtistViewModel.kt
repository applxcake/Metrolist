package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ArtistViewModel(
    private val artistId: String?,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob()),
) {
    private val _uiState = MutableStateFlow(ArtistUiState())
    val uiState: StateFlow<ArtistUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            BlockedContent.version.drop(1).collect {
                applyBlockedContentFilter()
            }
        }
        loadArtist()
    }

    fun loadArtist() {
        if (artistId == null) return
        
        scope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val artistPage = GlobalYouTubeRepository.instance.getArtist(artistId)
                val filteredSections = BlockedContent.filterItemSections(artistPage.sections)
                _uiState.update { state ->
                    state.copy(
                        unfilteredSections = artistPage.sections,
                        sections = filteredSections,
                        sectionBrowseIds = artistPage.sectionBrowseIds,
                        artistInfo = filteredSections["header"]?.filterIsInstance<ArtistItem>()?.firstOrNull(),
                        isLoading = false
                    )
                }
            } catch (t: Throwable) {
                _uiState.update { it.copy(errorMessage = t.message ?: "Unknown error", isLoading = false) }
            }
        }
    }

    fun subscribe(
        channelId: String,
        subscribe: Boolean,
    ) {
        scope.launch {
            if (subscribe) {
                GlobalYouTubeRepository.instance.subscribeChannel(channelId, true)
            } else {
                GlobalYouTubeRepository.instance.subscribeChannel(channelId, false)
            }
        }
    }

    fun refresh(onComplete: () -> Unit) {
        try {
            loadArtist()
        } finally {
            onComplete()
        }
    }

    private fun applyBlockedContentFilter() {
        _uiState.update { state ->
            val sections = BlockedContent.filterItemSections(state.unfilteredSections)
            state.copy(
                sections = sections,
                artistInfo = sections["header"]?.filterIsInstance<ArtistItem>()?.firstOrNull(),
            )
        }
    }

    data class ArtistUiState(
        val artistInfo: ArtistItem? = null,
        val unfilteredSections: Map<String, List<YTItem>> = emptyMap(),
        val sections: Map<String, List<YTItem>> = emptyMap(),
        val sectionBrowseIds: Map<String, Pair<String?, String?>> = emptyMap(),
        val isLoading: Boolean = false,
        val errorMessage: String? = null
    )
}
