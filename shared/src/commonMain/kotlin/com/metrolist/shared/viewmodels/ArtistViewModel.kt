package com.metrolist.shared.viewmodels

import com.metrolist.shared.api.artistSectionsWithLatestRelease
import com.metrolist.shared.api.artwork.AnimatedArtworkService
import com.metrolist.shared.api.artwork.ArtistArtworkFetchResult
import com.metrolist.shared.api.lastfm.LASTFM_PLACEHOLDER_HASH
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.api.lastfm.toFullResolution
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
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
    return artistSectionsWithLatestRelease(BlockedContent.filterItemSections(sections)).toMutableMap().apply {
        artistInfo?.let { put("header", listOf(it)) }
    }
}

class ArtistViewModel(
    private val artistId: String?,
    private val scope: CoroutineScope,
    private val animatedArtworkService: AnimatedArtworkService,
) {
    private val _uiState = MutableStateFlow(ArtistUiState())
    private var loadGeneration = 0L
    private val requestedMetadata = mutableSetOf<String>()
    private val metadataRequests = Semaphore(2)
    private val sectionTokens = mutableMapOf<String, MutableSet<String>>()
    private var appleMusicArtworkRequestKey: String? = null
    private var appleMusicArtworkJob: Job? = null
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

        val generation = ++loadGeneration
        sectionTokens.clear()
        val metadataToReload = requestedMetadata.toSet()
        requestedMetadata.clear()
        scope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, loadingSections = emptySet(), failedSections = emptySet()) }
            try {
                val artistPage = withContext(Dispatchers.Default) { GlobalYouTubeRepository.instance.getArtist(artistId) }
                if (generation != loadGeneration) return@launch
                val filteredSections = visibleArtistSections(artistPage.sections, artistId)
                val artistInfo = filteredSections["header"]?.filterIsInstance<ArtistItem>()?.firstOrNull()
                _uiState.update { state ->
                    state.copy(
                        unfilteredSections = artistPage.sections,
                        sections = filteredSections,
                        sectionBrowseIds = artistPage.sectionBrowseIds,
                        sectionContinuations = emptyMap(),
                        artistInfo = artistInfo,
                        isLoading = false,
                    )
                }
                loadItemMetadata(filteredSections.values.flatten().filter { it.id in metadataToReload })
                val artistName = artistInfo?.title
                if (artistName != null) {
                    fetchLastFmMetadata(artistName)
                    fetchAppleMusicArtwork(artistName)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                if (generation == loadGeneration) _uiState.update { it.copy(errorMessage = t.message, isLoading = false) }
            } finally {
                onComplete()
            }
        }
    }

    fun loadSection(title: String) {
        val state = _uiState.value
        if (state.isLoading || title in state.loadingSections || title !in state.loadableSections) return
        val (browseId, params) = state.sectionBrowseIds[title] ?: return
        if (browseId == null) return
        val generation = loadGeneration
        val continuation = state.sectionContinuations[title]
        _uiState.update { it.copy(loadingSections = it.loadingSections + title, failedSections = it.failedSections - title) }
        scope.launch {
            try {
                val (sections, next) =
                    withContext(Dispatchers.Default) {
                        if (continuation == null) {
                            GlobalYouTubeRepository.instance
                                .getBrowsePageData(
                                    browseId,
                                    params,
                                    title,
                                ).let { it.sections to it.continuation }
                        } else {
                            GlobalYouTubeRepository.instance.getHomeSectionsContinuation(continuation, isPersonal = true)
                        }
                    }
                if (generation != loadGeneration) return@launch
                val seen = sectionTokens.getOrPut(title) { mutableSetOf() }
                if (continuation != null) seen += continuation
                val additions = sections.flatMap { it.items }.filterIsInstance<SongItem>()
                _uiState.update { current ->
                    val unfiltered =
                        current.unfilteredSections +
                            (title to (current.unfilteredSections[title].orEmpty() + additions).distinctBy { it.id })
                    current.copy(
                        unfilteredSections = unfiltered,
                        sections = visibleArtistSections(unfiltered, artistId),
                        sectionContinuations = current.sectionContinuations + (title to next?.takeUnless { it in seen }),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (generation == loadGeneration) _uiState.update { it.copy(failedSections = it.failedSections + title) }
            } finally {
                if (generation == loadGeneration) _uiState.update { it.copy(loadingSections = it.loadingSections - title) }
            }
        }
    }

    fun loadItemMetadata(items: List<YTItem>) {
        val pending =
            items.filter { item ->
                when (item) {
                    is SongItem -> item.duration == null
                    is AlbumItem -> item.songCount == null
                    else -> false
                } && requestedMetadata.add(item.id)
            }
        if (pending.isEmpty()) return
        val generation = loadGeneration
        scope.launch {
            val updates =
                withContext(Dispatchers.Default) {
                    metadataRequests.withPermit {
                        val repository = GlobalYouTubeRepository.instance
                        val durations =
                            repository
                                .getSongsMetadata(
                                    pending.filterIsInstance<SongItem>().map { it.id },
                                ).associateBy { it.id }
                        pending
                            .map { item ->
                                when (item) {
                                    is SongItem -> {
                                        item.copy(duration = durations[item.id]?.duration ?: item.duration)
                                    }

                                    is AlbumItem -> {
                                        val page = repository.getAlbum(item.id, loadAllPages = false)
                                        item.copy(
                                            songCount =
                                                page?.album?.songCount
                                                    ?: page
                                                        ?.playlistPage
                                                        ?.takeUnless { it.hasMore }
                                                        ?.songs
                                                        ?.size,
                                        )
                                    }

                                    else -> {
                                        item
                                    }
                                }
                            }.associateBy { it.id }
                    }
                }
            if (generation != loadGeneration) return@launch
            _uiState.update { state ->
                val sections =
                    state.unfilteredSections.mapValues { (_, entries) ->
                        entries.map { item ->
                            when (item) {
                                is SongItem -> item.copy(duration = (updates[item.id] as? SongItem)?.duration ?: item.duration)
                                is AlbumItem -> item.copy(songCount = (updates[item.id] as? AlbumItem)?.songCount ?: item.songCount)
                                else -> item
                            }
                        }
                    }
                state.copy(unfilteredSections = sections, sections = visibleArtistSections(sections, artistId))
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

    fun refreshAppleMusicArtwork() {
        _uiState.value.artistInfo
            ?.title
            ?.let(::fetchAppleMusicArtwork)
    }

    private fun applyBlockedContentFilter() {
        _uiState.update { state ->
            val sections = visibleArtistSections(state.unfilteredSections, artistId)
            state.copy(
                sections = sections,
                artistInfo = sections["header"]?.filterIsInstance<ArtistItem>()?.firstOrNull(),
            )
        }
    }

    private fun fetchAppleMusicArtwork(artistName: String) {
        val requestKey =
            listOf(
                artistId,
                artistName,
                Settings.shared.enableAppleMusicArtistImages,
                Settings.shared.enableAppleMusicArtistVideos,
                Settings.shared.appleMusicArtistVideoResolution,
                Settings.shared.lastResolvedContentCountry,
                Settings.shared.lastResolvedContentLanguage,
            ).joinToString("|")
        if (appleMusicArtworkRequestKey == requestKey) return
        appleMusicArtworkRequestKey = requestKey
        appleMusicArtworkJob?.cancel()
        val includeImage = Settings.shared.enableAppleMusicArtistImages
        _uiState.update {
            it.copy(
                appleMusicArtworkUrl = it.appleMusicArtworkUrl.takeIf { includeImage },
                appleMusicVideoUrl = null,
                isAppleMusicImageLookupComplete = !includeImage || it.appleMusicArtworkUrl != null,
            )
        }
        appleMusicArtworkJob =
            scope.launch {
                when (val result = animatedArtworkService.fetchArtistArtwork(artistName)) {
                    is ArtistArtworkFetchResult.Found -> {
                        if (appleMusicArtworkRequestKey != requestKey) return@launch
                        _uiState.update {
                            it.copy(
                                appleMusicArtworkUrl = result.artwork.imageUrl,
                                appleMusicVideoUrl = result.artwork.videoUrl,
                                isAppleMusicImageLookupComplete = true,
                            )
                        }
                    }

                    ArtistArtworkFetchResult.Missing -> {
                        if (appleMusicArtworkRequestKey != requestKey) return@launch
                        _uiState.update {
                            it.copy(
                                appleMusicArtworkUrl = null,
                                appleMusicVideoUrl = null,
                                isAppleMusicImageLookupComplete = true,
                            )
                        }
                    }

                    ArtistArtworkFetchResult.Unavailable -> {
                        if (appleMusicArtworkRequestKey == requestKey) {
                            appleMusicArtworkRequestKey = null
                            _uiState.update { it.copy(isAppleMusicImageLookupComplete = true) }
                        }
                    }
                }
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
        val sectionContinuations: Map<String, String?> = emptyMap(),
        val loadingSections: Set<String> = emptySet(),
        val failedSections: Set<String> = emptySet(),
        val isLoading: Boolean = false,
        val errorMessage: String? = null,
        val lastFmPhotoUrl: String? = null,
        val lastFmBio: String? = null,
        val lastFmTags: List<String> = emptyList(),
        val lastFmListeners: String? = null,
        val appleMusicArtworkUrl: String? = null,
        val appleMusicVideoUrl: String? = null,
        val isAppleMusicImageLookupComplete: Boolean = false,
    ) {
        val loadableSections: Set<String> get() =
            sectionBrowseIds.keys.filterTo(mutableSetOf()) { title ->
                sectionBrowseIds[title]?.first != null && (title !in sectionContinuations || sectionContinuations[title] != null)
            }
    }

    private companion object {
        const val TAG = "ArtistViewModel"
    }
}
