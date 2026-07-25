package com.metrolist.shared.viewmodels

import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.state.GlobalInnerTube
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class LastFmArtistData(
    val photos: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val summary: String? = null,
    val listeners: String? = null,
    val playcount: String? = null,
    val similarArtists: List<String> = emptyList(),
)

class AboutArtistViewModel(
    private val artistId: String,
    private val artistName: String,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob()),
) {
    private val _uiState = MutableStateFlow(AboutArtistUiState())
    val uiState: StateFlow<AboutArtistUiState> = _uiState.asStateFlow()

    init {
        loadLastFmData()
    }

    private fun loadLastFmData() {
        scope.launch {
            _uiState.update { it.copy(isLoading = true) }
            println("AboutArtistVM-LastFm: loading data for '$artistName'")
            try {
                val client = GlobalInnerTube.client
                // Fetch API info and scraped photos
                println("AboutArtistVM-LastFm: calling getArtistInfo...")
                val info = LastFM.getArtistInfo(client, artistName)
                println("AboutArtistVM-LastFm: getArtistInfo returned ${if (info != null) "data (keys: ${info.keys})" else "null"}")

                // If API returned null (no key, rate limited), fall back to scraping the artist page
                if (info == null) {
                    println("AboutArtistVM-LastFm: API unavailable, falling back to page scraping")
                    val scraped = LastFM.scrapeArtistPage(client, artistName)
                    println("AboutArtistVM-LastFm: scraped page - bio=${scraped.bio?.length}, tags=${scraped.tags}, listeners=${scraped.listeners}, gallery=${scraped.galleryPhotos.size}")
                    _uiState.update {
                        it.copy(
                            lastFmData = LastFmArtistData(
                                photos = scraped.galleryPhotos,
                                tags = scraped.tags,
                                summary = scraped.bio,
                                listeners = scraped.listeners,
                                playcount = scraped.scrobbles,
                            ),
                            isLoading = false,
                        )
                    }
                    return@launch
                }

                println("AboutArtistVM-LastFm: calling getArtistPhotos...")
                val scrapedPhotos = try {
                    val photos = LastFM.getArtistPhotos(client, artistName)
                    println("AboutArtistVM-LastFm: getArtistPhotos returned ${photos.size} photos: $photos")
                    photos
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                    println("AboutArtistVM-LastFm: getArtistPhotos failed: ${e.message}")
                    emptyList()
                }

                val lastFmData = parseLastFmResponse(info, scrapedPhotos)
                println("AboutArtistVM-LastFm: parsed data - photos=${lastFmData.photos.size}, tags=${lastFmData.tags}, listeners=${lastFmData.listeners}")

                _uiState.update {
                    it.copy(
                        lastFmData = lastFmData,
                        isLoading = false,
                    )
                }
            } catch (e: Exception) {
                println("AboutArtistVM-LastFm: error: ${e.message}")
                val error = when {
                    e.message?.contains("timeout", true) == true -> "network_timeout"
                    e.message?.contains("resolve", true) == true -> "network_unavailable"
                    e.message?.contains("rate", true) == true -> "rate_limited"
                    else -> "unknown_error"
                }
                _uiState.update { it.copy(isLoading = false, errorMessage = error) }
            }
        }
    }

    private fun parseLastFmResponse(
        info: kotlinx.serialization.json.JsonObject?,
        scrapedPhotos: List<String>,
    ): LastFmArtistData {
        if (info == null) return LastFmArtistData(photos = scrapedPhotos)

        val tags =
            info["tags"]?.jsonObject?.get("tag")?.jsonArray?.mapNotNull { tagElement ->
                tagElement.jsonObject["name"]?.jsonPrimitive?.contentOrNull
            } ?: emptyList()

        val rawSummary = info["bio"]?.jsonObject?.get("summary")?.jsonPrimitive?.contentOrNull
        val summary = rawSummary
            ?.replace(Regex("<[^>]+>"), "")
            ?.replace(Regex("\\s*Read more on Last\\.fm\\s*$"), "")
            ?.trim()
            ?.ifBlank { null }
        val listeners = info["stats"]?.jsonObject?.get("listeners")?.jsonPrimitive?.contentOrNull
        val playcount = info["stats"]?.jsonObject?.get("playcount")?.jsonPrimitive?.contentOrNull

        val similarArtists =
            info["similar"]?.jsonObject?.get("artist")?.jsonArray?.mapNotNull { artistElement ->
                artistElement.jsonObject["name"]?.jsonPrimitive?.contentOrNull
            } ?: emptyList()

        // Extract the largest image from the API response, filter placeholder, convert to full-res
        val apiPhotos =
            info["image"]?.jsonArray?.mapNotNull { imageElement ->
                imageElement.jsonObject["#text"]?.jsonPrimitive?.contentOrNull
            }?.filter { url ->
                url.isNotBlank() && !url.contains(ArtistViewModel.LASTFM_PLACEHOLDER_HASH)
            }?.lastOrNull()
                ?.let { listOf(ArtistViewModel.toFullResolution(it)) }
                ?: emptyList()

        // Combine scraped photos (already full-res from scraping) with API photos
        val allPhotos = (scrapedPhotos + apiPhotos)
            .filter { it.isNotBlank() && !it.contains(ArtistViewModel.LASTFM_PLACEHOLDER_HASH) }
            .distinct()

        return LastFmArtistData(
            photos = allPhotos,
            tags = tags,
            summary = summary,
            listeners = listeners,
            playcount = playcount,
            similarArtists = similarArtists,
        )
    }

    data class AboutArtistUiState(
        val lastFmData: LastFmArtistData? = null,
        val isLoading: Boolean = false,
        val errorMessage: String? = null,
    ) {
        val isEmpty: Boolean get() = !isLoading && lastFmData == null && errorMessage == null
    }
}
