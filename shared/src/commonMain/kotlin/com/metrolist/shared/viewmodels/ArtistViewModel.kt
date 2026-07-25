package com.metrolist.shared.viewmodels

import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalInnerTube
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
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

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
                        isLoading = false,
                    )
                }
                val artistName = filteredSections["header"]?.filterIsInstance<ArtistItem>()?.firstOrNull()?.title
                if (artistName != null) {
                    fetchLastFmPhoto(artistName)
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

    private fun fetchLastFmPhoto(artistName: String) {
        scope.launch(Dispatchers.Default) {
            try {
                println("ArtistVM-LastFm: fetching photo for '$artistName'")
                val info = LastFM.getArtistInfo(GlobalInnerTube.client, artistName)
                println("ArtistVM-LastFm: getArtistInfo returned ${if (info != null) "data" else "null"}")
                val images = info?.get("image")?.jsonArray
                println("ArtistVM-LastFm: found ${images?.size ?: 0} images")
                val rawUrls = images
                    ?.mapNotNull { element ->
                        element.jsonObject["#text"]?.jsonPrimitive?.contentOrNull
                    } ?: emptyList()
                println("ArtistVM-LastFm: raw URLs: $rawUrls")
                val largeImage = rawUrls
                    .filter { url ->
                        url.isNotBlank() && !url.contains(LASTFM_PLACEHOLDER_HASH)
                    }
                    .lastOrNull()
                    ?.let { toFullResolution(it) }
                println("ArtistVM-LastFm: resolved photo: $largeImage")
                if (!largeImage.isNullOrBlank()) {
                    _uiState.update { it.copy(lastFmPhotoUrl = largeImage) }
                }
            } catch (e: Exception) {
                println("ArtistVM-LastFm: error: ${e.message}")
            }
        }
    }

    data class ArtistUiState(
        val artistInfo: ArtistItem? = null,
        val unfilteredSections: Map<String, List<YTItem>> = emptyMap(),
        val sections: Map<String, List<YTItem>> = emptyMap(),
        val sectionBrowseIds: Map<String, Pair<String?, String?>> = emptyMap(),
        val isLoading: Boolean = false,
        val errorMessage: String? = null,
        val lastFmPhotoUrl: String? = null,
    )

    companion object {
        /** Last.fm's default "no image" placeholder hash. */
        const val LASTFM_PLACEHOLDER_HASH = "2a96cbd8b46e442fc41c2b86b821562f"

        /**
         * Converts a Last.fm image URL to its full-resolution variant
         * by replacing the size segment with `ar0`.
         */
        fun toFullResolution(url: String): String =
            url.replace(Regex("i/u/[a-zA-Z0-9]+/"), "i/u/ar0/")
    }
}
