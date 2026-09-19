package com.metrolist.shared.viewmodels

import com.metrolist.shared.api.lastfm.LASTFM_PLACEHOLDER_HASH
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.api.lastfm.toFullResolution
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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

internal fun visibleArtistSections(
    sections: Map<String, List<YTItem>>,
    artistId: String?,
): Map<String, List<YTItem>> {
    val artistInfo =
        sections["header"]?.filterIsInstance<ArtistItem>()?.firstOrNull()?.copy(
            isBlocked = BlockedContent.isArtistBlocked(artistId),
        )
    return BlockedContent.filterItemSections(sections).toMutableMap().apply {
        artistInfo?.let { put("header", listOf(it)) }
    }
}

class ArtistViewModel(
    private val artistId: String?,
    private val scope: CoroutineScope,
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

    fun loadArtist(onComplete: () -> Unit = {}) {
        if (artistId == null) {
            onComplete()
            return
        }

        scope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val artistPage = GlobalYouTubeRepository.instance.getArtist(artistId)
                val filteredSections = visibleArtistSections(artistPage.sections, artistId)
                val artistInfo = filteredSections["header"]?.filterIsInstance<ArtistItem>()?.firstOrNull()
                _uiState.update { state ->
                    state.copy(
                        unfilteredSections = artistPage.sections,
                        sections = filteredSections,
                        sectionBrowseIds = artistPage.sectionBrowseIds,
                        artistInfo = artistInfo,
                        isLoading = false,
                    )
                }
                val artistName = artistInfo?.title
                if (artistName != null) fetchLastFmMetadata(artistName)
            } catch (t: Throwable) {
                _uiState.update { it.copy(errorMessage = t.message, isLoading = false) }
            } finally {
                onComplete()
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

    fun refresh(onComplete: () -> Unit) = loadArtist(onComplete)

    private fun applyBlockedContentFilter() {
        _uiState.update { state ->
            val sections = visibleArtistSections(state.unfilteredSections, artistId)
            state.copy(
                sections = sections,
                artistInfo = sections["header"]?.filterIsInstance<ArtistItem>()?.firstOrNull(),
            )
        }
    }

    private fun fetchLastFmMetadata(artistName: String) {
        scope.launch(Dispatchers.Default) {
            Logger.d(TAG, "metadata load start artistId=$artistId")
            try {
                val info = LastFM.getArtistInfo(GlobalInnerTube.client, artistName)
                val rawUrls =
                    info
                        ?.get("image")
                        ?.jsonArray
                        ?.mapNotNull { it.jsonObject["#text"]?.jsonPrimitive?.contentOrNull }
                        .orEmpty()
                val largeImage =
                    rawUrls
                        .filter { it.isNotBlank() && !it.contains(LASTFM_PLACEHOLDER_HASH) }
                        .lastOrNull()
                        ?.let(::toFullResolution)
                val bio =
                    info
                        ?.get("bio")
                        ?.jsonObject
                        ?.get("summary")
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?.replace(Regex("<[^>]+>"), "")
                        ?.replace(Regex("\\s*Read more on Last\\.fm\\s*$"), "")
                        ?.trim()
                        ?.ifBlank { null }
                val scraped =
                    if (largeImage == null || bio == null) {
                        runCatching { LastFM.scrapeArtistPage(GlobalInnerTube.client, artistName) }.getOrNull()
                    } else {
                        null
                    }
                val audience = LastFM.parseArtistAudience(info, scraped)
                _uiState.update {
                    it.copy(
                        lastFmPhotoUrl = largeImage ?: scraped?.galleryPhotos?.firstOrNull() ?: it.lastFmPhotoUrl,
                        lastFmBio = bio ?: scraped?.bio ?: it.lastFmBio,
                        lastFmTags = audience.genres,
                        lastFmListeners = audience.listeners ?: it.lastFmListeners,
                    )
                }
                Logger.d(
                    TAG,
                    "metadata load complete artistId=$artistId hasBio=${bio != null || scraped?.bio != null} genres=${audience.genres.size}",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(TAG, "metadata load failed artistId=$artistId type=${e::class.simpleName ?: "unknown"}", e)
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
        val lastFmBio: String? = null,
        val lastFmTags: List<String> = emptyList(),
        val lastFmListeners: String? = null,
    )

    private companion object {
        const val TAG = "ArtistViewModel"
    }
}
