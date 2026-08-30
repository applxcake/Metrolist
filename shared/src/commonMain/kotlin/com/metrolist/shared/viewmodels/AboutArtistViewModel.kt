package com.metrolist.shared.viewmodels

import com.metrolist.shared.api.lastfm.LASTFM_PLACEHOLDER_HASH
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.api.lastfm.toFullResolution
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class LastFmArtistData(
    val photos: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val summary: String? = null,
    val listeners: String? = null,
)

internal fun mergeLastFmArtistPhotos(vararg sources: List<String>): List<String> =
    sources
        .asSequence()
        .flatten()
        .filter { it.isNotBlank() && !it.contains(LASTFM_PLACEHOLDER_HASH) }
        .distinct()
        .toList()

class AboutArtistViewModel(
    private val artistId: String,
    private val artistName: String,
    private val scope: CoroutineScope,
) {
    private val _uiState = MutableStateFlow(AboutArtistUiState())
    val uiState: StateFlow<AboutArtistUiState> = _uiState.asStateFlow()

    init {
        loadLastFmData()
    }

    private fun loadLastFmData() {
        scope.launch {
            Logger.d(TAG, "load start artistId=$artistId")
            _uiState.update { it.copy(isLoading = true) }
            try {
                val client = GlobalInnerTube.client
                val info = LastFM.getArtistInfo(client, artistName)
                val galleryPhotos = LastFM.getArtistPhotos(client, artistName)

                if (info == null) {
                    Logger.d(TAG, "API unavailable; scraping artistId=$artistId")
                    val scraped = LastFM.scrapeArtistPage(client, artistName)
                    val photos = mergeLastFmArtistPhotos(galleryPhotos, scraped.galleryPhotos)
                    _uiState.update {
                        it.copy(
                            lastFmData =
                                LastFmArtistData(
                                    photos = photos,
                                    tags = scraped.tags,
                                    summary = scraped.bio,
                                    listeners = scraped.listeners,
                                ),
                            isLoading = false,
                        )
                    }
                    Logger.d(
                        TAG,
                        "load complete artistId=$artistId source=scrape photos=${photos.size} tags=${scraped.tags.size}",
                    )
                    return@launch
                }

                val lastFmData = parseLastFmResponse(info, galleryPhotos)

                _uiState.update {
                    it.copy(
                        lastFmData = lastFmData,
                        isLoading = false,
                    )
                }
                Logger.d(
                    TAG,
                    "load complete artistId=$artistId source=api photos=${lastFmData.photos.size} tags=${lastFmData.tags.size}",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, hasError = true) }
                Logger.w(TAG, "load failed artistId=$artistId type=${e::class.simpleName ?: "unknown"}", e)
            }
        }
    }

    private fun parseLastFmResponse(
        info: JsonObject,
        scrapedPhotos: List<String>,
    ): LastFmArtistData {
        val tags =
            info["tags"]?.jsonObject?.get("tag")?.jsonArray?.mapNotNull { tagElement ->
                tagElement.jsonObject["name"]?.jsonPrimitive?.contentOrNull
            } ?: emptyList()

        val rawSummary =
            info["bio"]
                ?.jsonObject
                ?.get("summary")
                ?.jsonPrimitive
                ?.contentOrNull
        val summary =
            rawSummary
                ?.replace(Regex("<[^>]+>"), "")
                ?.replace(Regex("\\s*Read more on Last\\.fm\\s*$"), "")
                ?.trim()
                ?.ifBlank { null }
        val listeners =
            info["stats"]
                ?.jsonObject
                ?.get("listeners")
                ?.jsonPrimitive
                ?.contentOrNull
        val apiPhotos =
            info["image"]
                ?.jsonArray
                ?.mapNotNull { imageElement ->
                    imageElement.jsonObject["#text"]?.jsonPrimitive?.contentOrNull
                }?.filter { url ->
                    url.isNotBlank() && !url.contains(LASTFM_PLACEHOLDER_HASH)
                }?.lastOrNull()
                ?.let { listOf(toFullResolution(it)) }
                ?: emptyList()

        val allPhotos = mergeLastFmArtistPhotos(scrapedPhotos, apiPhotos)

        return LastFmArtistData(
            photos = allPhotos,
            tags = tags,
            summary = summary,
            listeners = listeners,
        )
    }

    data class AboutArtistUiState(
        val lastFmData: LastFmArtistData? = null,
        val isLoading: Boolean = false,
        val hasError: Boolean = false,
    )

    private companion object {
        const val TAG = "AboutArtistViewModel"
    }
}
