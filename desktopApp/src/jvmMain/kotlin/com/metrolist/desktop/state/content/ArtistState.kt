/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.api.artwork.ArtistArtworkFetchResult
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistPhoto
import com.metrolist.shared.model.ArtistSource
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.navigation.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.Duration.Companion.milliseconds

object ArtistState {
    private const val MAX_ARTIST_PHOTO_CACHE_ENTRIES = 50
    private const val MAX_PHOTOS_PER_ARTIST = 20

    private var artistLoadJob: Job? = null
    private var artistPhotosLoadJob: Job? = null
    private var artistArtworkLoadJob: Job? = null
    private var artistArtworkRequestKey: String? = null
    private var artistSubscriptionJob: Job? = null

    // Custom banner storage — backed by Settings so it survives restarts
    private val customBanners: MutableMap<String, String> =
        run {
            val raw = Settings.shared.artistCustomBannersJson
            runCatching {
                kotlinx.serialization.json.Json
                    .decodeFromString<Map<String, String>>(raw)
            }.getOrDefault(emptyMap()).toMutableMap()
        }

    fun setCustomArtistBanner(
        artistId: String,
        imageUrl: String,
    ) {
        customBanners[artistId] = imageUrl
        Settings.shared.artistCustomBannersJson =
            kotlinx.serialization.json.Json
                .encodeToString(customBanners as Map<String, String>)
        artistBannerCache[artistId] = imageUrl
    }

    fun removeCustomArtistBanner(artistId: String) {
        customBanners.remove(artistId)
        Settings.shared.artistCustomBannersJson =
            kotlinx.serialization.json.Json
                .encodeToString(customBanners as Map<String, String>)
        artistBannerCache.remove(artistId)
    }

    fun getCustomArtistBanner(artistId: String): String? = customBanners[artistId]

    // Banner cache to prevent YouTube banner flash when using Last.fm
    val artistBannerCache = mutableStateMapOf<String, String>()

    // Core artist selection state
    var selectedArtistId by mutableStateOf<String?>(null)
    var artistData by mutableStateOf<Map<String, List<YTItem>>>(emptyMap())
    private var unfilteredArtistData: Map<String, List<YTItem>> = emptyMap()
    var artistSectionBrowseIds by mutableStateOf<Map<String, Pair<String?, String?>>>(emptyMap())
    var isArtistLoading by mutableStateOf(false)
    var artistIsSubscribed by mutableStateOf(false)
    var topBarScrollOffset by mutableStateOf(Int.MAX_VALUE)

    // Artist photos and source preference
    var artistPhotos by mutableStateOf<List<ArtistPhoto>>(emptyList())
    var artistGenres by mutableStateOf<List<String>>(emptyList())
    var artistLastFmListeners by mutableStateOf<String?>(null)
    var appleMusicArtworkUrl by mutableStateOf<String?>(null)
    var appleMusicVideoUrl by mutableStateOf<String?>(null)
    var isAppleMusicImageLookupComplete by mutableStateOf(false)
    var isArtistPhotosLoading by mutableStateOf(false)

    // Persisted artist source preferences
    var artistBannerSource by mutableStateOf(
        runCatching {
            ArtistSource.valueOf(Settings.shared.artistBannerSource)
        }.getOrDefault(ArtistSource.YOUTUBE),
    )
    var artistIconSource by mutableStateOf(
        runCatching {
            ArtistSource.valueOf(Settings.shared.artistIconSource)
        }.getOrDefault(ArtistSource.YOUTUBE),
    )

    // Per-artist Last.fm photo selection — artistId -> URL
    private val artistLastFmPhotos: MutableMap<String, String> =
        run {
            val raw = Settings.shared.artistLastFmPhotosJson
            runCatching {
                kotlinx.serialization.json.Json
                    .decodeFromString<Map<String, String>>(raw)
            }.getOrDefault(emptyMap()).toMutableMap()
        }

    // Currently displayed Last.fm photo URL (for the current artist, session only)
    var selectedLastFmPhotoUrl by mutableStateOf<String?>(null)
    var lastFmPhotoAutoCycle by mutableStateOf(Settings.shared.lastFmPhotoAutoCycle)
    var lastFmPhotoCycleInterval by mutableStateOf(Settings.shared.lastFmPhotoCycleInterval)
    private var autoCycleJob: Job? = null

    // Checkmark display control: show briefly when manually selected, hide during auto-cycle
    var recentlySelectedPhotoUrl by mutableStateOf<String?>(null)
    private var checkmarkHideJob: Job? = null

    init {
        AppState.scope.launch {
            BlockedContent.version.drop(1).collect {
                applyBlockedContentFilter()
            }
        }
    }

    private fun applyBlockedContentFilter() {
        artistData = markedBlockedHeader(BlockedContent.filterItemSections(unfilteredArtistData))
    }

    private fun markedBlockedHeader(data: Map<String, List<YTItem>>): Map<String, List<YTItem>> =
        data.mapValues { (title, items) ->
            if (title == "header") {
                items.map { item ->
                    (item as? ArtistItem)?.copy(isBlocked = BlockedContent.isArtistBlocked(item.id)) ?: item
                }
            } else {
                items
            }
        }

    fun fetchArtistData(
        id: String,
        addToHistory: Boolean = true,
    ) {
        PlayerState.exitExpanded()
        if (addToHistory && selectedArtistId == id && DesktopNavigation.navigator.state.currentRoute == Screen.Artist(id)) return
        PodcastState.clear()
        if (addToHistory) DesktopNavigation.navigate(Screen.Artist(id))
        val artistChanged = selectedArtistId != id
        selectedArtistId = id
        PlaylistAlbumState.selectedPlaylistId = null
        PlaylistAlbumState.selectedAlbumId = null
        isArtistLoading = true
        if (artistChanged) {
            artistData = emptyMap()
            unfilteredArtistData = emptyMap()
            artistSectionBrowseIds = emptyMap()
            appleMusicArtworkUrl = null
            appleMusicVideoUrl = null
            isAppleMusicImageLookupComplete = false
        }
        if (artistChanged) artistIsSubscribed = false
        artistPhotos = emptyList()
        artistGenres = emptyList()
        artistLastFmListeners = null
        // Restore persisted Last.fm photo for this artist (don't reset to null)
        selectedLastFmPhotoUrl = artistLastFmPhotos[id]
        // Immediately warm banner cache so the correct image shows before network finishes
        selectedLastFmPhotoUrl?.let { url ->
            if (artistBannerSource == ArtistSource.LASTFM) artistBannerCache[id] = url
        }
        recentlySelectedPhotoUrl = null
        autoCycleJob?.cancel()
        checkmarkHideJob?.cancel()
        artistLoadJob?.cancel()
        artistPhotosLoadJob?.cancel()
        artistArtworkLoadJob?.cancel()
        artistArtworkRequestKey = null
        if (artistChanged) artistSubscriptionJob?.cancel()
        artistLoadJob =
            AppState.scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) { GlobalYouTubeRepository.instance.getArtist(id) }
                    if (selectedArtistId != id) return@launch
                    unfilteredArtistData = result.sections
                    artistData = markedBlockedHeader(BlockedContent.filterItemSections(unfilteredArtistData))
                    artistSectionBrowseIds = result.sectionBrowseIds
                    val header = (artistData["header"]?.firstOrNull() as? ArtistItem)
                    artistIsSubscribed = header?.isSubscribed ?: false

                    header?.title?.let { name ->
                        fetchArtistPhotos(name, header.id)
                        loadAppleMusicArtwork(id, name)
                    }
                } catch (_: Exception) {
                } finally {
                    if (selectedArtistId == id) isArtistLoading = false
                }
            }
    }

    fun refreshAppleMusicArtwork() {
        val artistId = selectedArtistId ?: return
        val artistName = (artistData["header"]?.firstOrNull() as? ArtistItem)?.title ?: return
        loadAppleMusicArtwork(artistId, artistName)
    }

    private fun loadAppleMusicArtwork(
        artistId: String,
        artistName: String,
    ) {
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
        if (artistArtworkRequestKey == requestKey) return
        artistArtworkRequestKey = requestKey
        artistArtworkLoadJob?.cancel()
        val includeImage = Settings.shared.enableAppleMusicArtistImages
        appleMusicArtworkUrl = appleMusicArtworkUrl.takeIf { includeImage }
        appleMusicVideoUrl = null
        isAppleMusicImageLookupComplete = !includeImage || appleMusicArtworkUrl != null
        updateAppleMusicBannerCache(artistId)
        artistArtworkLoadJob =
            AppState.scope.launch {
                when (val result = AppState.animatedArtworkService.fetchArtistArtwork(artistName)) {
                    is ArtistArtworkFetchResult.Found -> {
                        if (selectedArtistId != artistId || artistArtworkRequestKey != requestKey) return@launch
                        appleMusicArtworkUrl = result.artwork.imageUrl
                        appleMusicVideoUrl = result.artwork.videoUrl
                        isAppleMusicImageLookupComplete = true
                        updateAppleMusicBannerCache(artistId)
                    }

                    ArtistArtworkFetchResult.Missing -> {
                        if (selectedArtistId != artistId || artistArtworkRequestKey != requestKey) return@launch
                        appleMusicArtworkUrl = null
                        appleMusicVideoUrl = null
                        isAppleMusicImageLookupComplete = true
                        updateAppleMusicBannerCache(artistId)
                    }

                    ArtistArtworkFetchResult.Unavailable -> {
                        if (selectedArtistId == artistId && artistArtworkRequestKey == requestKey) {
                            isAppleMusicImageLookupComplete = true
                            artistArtworkRequestKey = null
                            updateAppleMusicBannerCache(artistId)
                        }
                    }
                }
            }
    }

    private fun updateAppleMusicBannerCache(artistId: String) {
        if (selectedArtistId != artistId || artistBannerSource != ArtistSource.ITUNES) return
        appleMusicArtworkUrl?.let { artistBannerCache[artistId] = it } ?: artistBannerCache.remove(artistId)
    }

    private val artistPhotosMemoryCache =
        object : LinkedHashMap<String, List<ArtistPhoto>>(MAX_ARTIST_PHOTO_CACHE_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<ArtistPhoto>>?): Boolean =
                size > MAX_ARTIST_PHOTO_CACHE_ENTRIES
        }

    fun fetchArtistPhotos(
        name: String,
        artistId: String? = null,
    ) {
        val loadPhotos = Settings.shared.showArtistPhotos
        val cacheKey = artistId ?: name
        val cached = artistPhotosMemoryCache[cacheKey].takeIf { loadPhotos }
        if (!cached.isNullOrEmpty()) {
            artistPhotos = cached
            isArtistPhotosLoading = false
            if (artistBannerSource == ArtistSource.LASTFM && selectedLastFmPhotoUrl == null) {
                selectedLastFmPhotoUrl = cached.firstOrNull { it.source == "Last.fm" }?.url
            }
        } else {
            isArtistPhotosLoading = loadPhotos
        }

        artistPhotosLoadJob?.cancel()
        artistPhotosLoadJob =
            AppState.scope.launch(Dispatchers.IO) {
                try {
                    val photos = mutableListOf<ArtistPhoto>()
                    val info = LastFM.getArtistInfo(GlobalInnerTube.client, name)
                    val scraped = if (info == null) LastFM.scrapeArtistPage(GlobalInnerTube.client, name) else null
                    val audience = LastFM.parseArtistAudience(info, scraped)

                    // Fetch from Last.fm — deduplicate by URL to prevent the same image appearing twice
                    val lastfmPhotos = if (loadPhotos) LastFM.getArtistPhotos(GlobalInnerTube.client, name) else emptyList()
                    lastfmPhotos.filter { it.isNotBlank() }.distinct().take(MAX_PHOTOS_PER_ARTIST).forEach {
                        photos.add(ArtistPhoto(it, "Last.fm"))
                    }

                    withContext(Dispatchers.Main) {
                        if (artistId != null && selectedArtistId != artistId) return@withContext
                        if (photos.isNotEmpty()) {
                            artistPhotosMemoryCache[cacheKey] = photos
                        }
                        artistPhotos = photos
                        artistGenres = audience.genres
                        artistLastFmListeners = audience.listeners
                        // Auto-select the first Last.fm photo when the banner source is LASTFM.
                        if (artistBannerSource == ArtistSource.LASTFM && selectedLastFmPhotoUrl == null) {
                            selectedLastFmPhotoUrl = photos.firstOrNull { it.source == "Last.fm" }?.url
                        }
                        // Populate icon cache for the current artist based on icon source preference
                        if (artistId != null && artistIconSource != ArtistSource.YOUTUBE) {
                            val iconUrl =
                                when (artistIconSource) {
                                    ArtistSource.ITUNES -> appleMusicArtworkUrl
                                    ArtistSource.LASTFM -> photos.firstOrNull { it.source == "Last.fm" }?.url
                                    ArtistSource.CUSTOM -> getCustomArtistBanner(artistId)
                                    else -> null
                                }
                            iconUrl?.let { DiscordRpcState.artistIconCache[artistId] = it }
                        }
                        // Populate banner cache to prevent YouTube banner flash
                        if (artistId != null) {
                            val bannerUrl =
                                when (artistBannerSource) {
                                    ArtistSource.ITUNES -> {
                                        appleMusicArtworkUrl
                                    }

                                    ArtistSource.LASTFM -> {
                                        selectedLastFmPhotoUrl
                                            ?: photos.firstOrNull { it.source == "Last.fm" }?.url
                                    }

                                    ArtistSource.CUSTOM -> {
                                        getCustomArtistBanner(artistId)
                                    }

                                    else -> {
                                        null
                                    }
                                }
                            bannerUrl?.let { artistBannerCache[artistId] = it }
                        }
                        // Start auto-cycle if enabled and we have multiple Last.fm photos
                        if (lastFmPhotoAutoCycle && photos.filter { it.source == "Last.fm" }.size > 1) {
                            startLastFmAutoCycle()
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    withContext(Dispatchers.Main) {
                        if (artistId == null || selectedArtistId == artistId) isArtistPhotosLoading = false
                    }
                }
            }
    }

    fun updateArtistBannerSource(source: ArtistSource) {
        artistBannerSource = source
        Settings.shared.artistBannerSource = source.name
        // Update banner cache for current artist
        selectedArtistId?.let { artistId ->
            val bannerUrl =
                when (source) {
                    ArtistSource.ITUNES -> appleMusicArtworkUrl
                    ArtistSource.LASTFM -> selectedLastFmPhotoUrl ?: artistPhotos.find { it.source == "Last.fm" }?.url
                    ArtistSource.CUSTOM -> getCustomArtistBanner(artistId)
                    else -> null
                }
            if (bannerUrl != null) {
                artistBannerCache[artistId] = bannerUrl
            } else {
                artistBannerCache.remove(artistId)
            }
        }

        // Show checkmark briefly for manual selection (not during auto-cycle)
        if (!lastFmPhotoAutoCycle) {
            val selectedPhotoUrl =
                when (source) {
                    ArtistSource.ITUNES -> null
                    ArtistSource.LASTFM -> selectedLastFmPhotoUrl
                    ArtistSource.CUSTOM -> selectedArtistId?.let { getCustomArtistBanner(it) }
                    else -> null
                }
            if (selectedPhotoUrl != null) {
                recentlySelectedPhotoUrl = selectedPhotoUrl
                checkmarkHideJob?.cancel()
                checkmarkHideJob =
                    AppState.scope.launch {
                        delay(2000.milliseconds) // Show checkmark for 2 seconds
                        recentlySelectedPhotoUrl = null
                    }
            }
        }

        // When switching to LASTFM and photos are already loaded, auto-select the first one.
        if (source == ArtistSource.LASTFM && selectedLastFmPhotoUrl == null) {
            selectedLastFmPhotoUrl = artistPhotos.firstOrNull { it.source == "Last.fm" }?.url
        }
    }

    fun updateArtistIconSource(source: ArtistSource) {
        artistIconSource = source
        Settings.shared.artistIconSource = source.name
    }

    fun selectLastFmPhoto(url: String) {
        selectedLastFmPhotoUrl = url
        // Persist per-artist so it survives app restarts and artist switches
        selectedArtistId?.let { id ->
            artistLastFmPhotos[id] = url
            Settings.shared.artistLastFmPhotosJson =
                kotlinx.serialization.json.Json
                    .encodeToString(artistLastFmPhotos as Map<String, String>)
        }
        if (artistBannerSource == ArtistSource.LASTFM) {
            selectedArtistId?.let { artistId ->
                artistBannerCache[artistId] = url
            }
        }
        // Show checkmark briefly for manual selection
        if (!lastFmPhotoAutoCycle) {
            recentlySelectedPhotoUrl = url
            checkmarkHideJob?.cancel()
            checkmarkHideJob =
                AppState.scope.launch {
                    delay(2000.milliseconds) // Show checkmark for 2 seconds
                    recentlySelectedPhotoUrl = null
                }
        }
        if (artistBannerSource != ArtistSource.LASTFM) {
            artistBannerSource = ArtistSource.LASTFM
            Settings.shared.artistBannerSource = ArtistSource.LASTFM.name
        }
    }

    fun toggleLastFmAutoCycle() {
        lastFmPhotoAutoCycle = !lastFmPhotoAutoCycle
        Settings.shared.lastFmPhotoAutoCycle = lastFmPhotoAutoCycle
        if (lastFmPhotoAutoCycle) {
            // Clear checkmarks when entering auto-cycle mode
            recentlySelectedPhotoUrl = null
            checkmarkHideJob?.cancel()

            val lastFmPhotos = artistPhotos.filter { it.source == "Last.fm" }
            if (lastFmPhotos.isNotEmpty()) {
                // Switch to LASTFM source if we have Last.fm photos
                if (artistBannerSource != ArtistSource.LASTFM) {
                    artistBannerSource = ArtistSource.LASTFM
                    Settings.shared.artistBannerSource = ArtistSource.LASTFM.name
                }
                // Auto-select first Last.fm photo if none selected yet
                if (selectedLastFmPhotoUrl == null) {
                    selectedLastFmPhotoUrl = lastFmPhotos.firstOrNull()?.url
                }
                // Start auto-cycle if we have multiple Last.fm photos
                if (lastFmPhotos.size > 1) {
                    startLastFmAutoCycle()
                }
            }
        } else {
            autoCycleJob?.cancel()
        }
    }

    fun updateLastFmPhotoCycleInterval(seconds: Float) {
        lastFmPhotoCycleInterval = seconds
        Settings.shared.lastFmPhotoCycleInterval = seconds
        // Restart auto-cycle with new interval if it's currently running
        if (lastFmPhotoAutoCycle && artistPhotos.filter { it.source == "Last.fm" }.size > 1) {
            startLastFmAutoCycle()
        }
    }

    private fun startLastFmAutoCycle() {
        autoCycleJob?.cancel()
        autoCycleJob =
            AppState.scope.launch {
                while (true) {
                    delay((lastFmPhotoCycleInterval * 1000).toLong().milliseconds)
                    val photos = artistPhotos.filter { it.source == "Last.fm" }
                    if (photos.size > 1) {
                        val currentIdx = photos.indexOfFirst { it.url == selectedLastFmPhotoUrl }
                        val nextIdx = (currentIdx + 1) % photos.size
                        selectedLastFmPhotoUrl = photos[nextIdx].url
                        if (artistBannerSource != ArtistSource.LASTFM) {
                            artistBannerSource = ArtistSource.LASTFM
                        }
                        // Update banner cache with new auto-cycled photo
                        selectedArtistId?.let { artistId ->
                            artistBannerCache[artistId] = photos[nextIdx].url
                        }
                    }
                }
            }
    }

    fun toggleArtistSubscription() {
        if (artistSubscriptionJob?.isActive == true) return
        val artistInfo = artistData["header"]?.firstOrNull() as? ArtistItem ?: return
        val newState = !artistIsSubscribed
        artistIsSubscribed = newState
        artistSubscriptionJob =
            AppState.scope.launch {
                val succeeded = GlobalYouTubeRepository.instance.subscribeChannel(artistInfo.id, newState)
                if (selectedArtistId == artistInfo.id && !succeeded) artistIsSubscribed = !newState
            }
    }

    fun startArtistRadio() {
        val artistInfo = artistData["header"]?.firstOrNull() as? ArtistItem ?: return
        AppState.scope.launch {
            try {
                val radioSongs = withContext(Dispatchers.IO) { GlobalYouTubeRepository.instance.startArtistRadio(artistInfo.id) }
                if (radioSongs.isNotEmpty()) {
                    PlayerState.playTrack(radioSongs[0], radioSongs)
                }
            } catch (_: Exception) {
            }
        }
    }

    fun shuffleArtistSongs() {
        // Guests in Listen Together cannot control playback
        if (PlayerState.isListenTogetherGuest()) return

        val songs =
            artistData.entries
                .filter { it.key != "header" }
                .flatMap { it.value }
                .filterIsInstance<SongItem>()
        if (songs.isEmpty()) return
        val shuffled = songs.shuffled()
        PlayerState.playTrack(shuffled[0], shuffled)
    }

    fun fetchArtistIconOnDemand(
        artistId: String,
        artistName: String,
        source: ArtistSource,
    ) {
        AppState.scope.launch(Dispatchers.IO) {
            try {
                val photoUrl =
                    when (source) {
                        ArtistSource.ITUNES -> {
                            fetchAppleMusicArtistImage(artistName)
                        }

                        ArtistSource.LASTFM -> {
                            fetchLastFmIcon(artistName)
                        }

                        ArtistSource.CUSTOM -> {
                            getCustomArtistBanner(artistId) ?: fetchLastFmIcon(artistName)
                        }

                        else -> {
                            null
                        }
                    }
                if (photoUrl != null) {
                    withContext(Dispatchers.Main) {
                        DiscordRpcState.artistIconCache[artistId] = photoUrl
                    }
                }
            } catch (e: Exception) {
                // Failed to fetch artist icon on demand - silently continue
            }
        }
    }

    suspend fun fetchArtistBannerOnDemand(
        artistId: String,
        artistName: String,
        source: ArtistSource,
    ): String? =
        try {
            when (source) {
                ArtistSource.ITUNES -> {
                    fetchAppleMusicArtistImage(artistName)
                }

                ArtistSource.LASTFM -> {
                    fetchLastFmIcon(artistName)
                }

                ArtistSource.CUSTOM -> {
                    getCustomArtistBanner(artistId) ?: fetchLastFmIcon(artistName)
                }

                else -> {
                    null
                }
            }
        } catch (e: Exception) {
            null
        }

    private suspend fun fetchAppleMusicArtistImage(name: String): String? =
        (AppState.animatedArtworkService.fetchArtistArtwork(name) as? ArtistArtworkFetchResult.Found)?.artwork?.imageUrl

    internal suspend fun fetchLastFmIcon(name: String): String? {
        return try {
            // Use Last.fm API to get the highest quality artist image
            val artistInfo = LastFM.getArtistInfo(GlobalInnerTube.client, name)

            val images = artistInfo?.get("image")?.jsonArray

            // Last.fm returns images in multiple sizes, get the largest one
            val largeImage =
                images
                    ?.lastOrNull()
                    ?.jsonObject
                    ?.get("#text")
                    ?.jsonPrimitive
                    ?.contentOrNull
            if (largeImage?.isNotBlank() == true) {
                return largeImage
            }

            // Fallback to any available image if large is missing
            images?.forEach { imageElement ->
                val url = imageElement.jsonObject["#text"]?.jsonPrimitive?.contentOrNull
                if (url?.isNotBlank() == true &&
                    url != "https://lastfm.freetls.fastly.net/i/u/300x300/2a96cbd8b46e442fc41c2b86b821562f.png"
                ) {
                    return url
                }
            }

            null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
