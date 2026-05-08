/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:Suppress("UNUSED_VARIABLE", "NAME_SHADOWING", "UNUSED_PARAMETER")

package com.metrolist.composeApp.state

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.metrolist.composeApp.constants.DefaultThemeColor
import com.metrolist.composeApp.constants.PlayerBackgroundStyle
import com.metrolist.composeApp.constants.RepeatMode
import com.metrolist.composeApp.constants.SliderStyle
import com.metrolist.composeApp.listentogether.ListenTogetherClient
import com.metrolist.composeApp.listentogether.ListenTogetherManager
import com.metrolist.composeApp.ui.screens.LibraryViewType
import com.metrolist.composeApp.utils.DiscordRPCManager
import com.metrolist.composeApp.utils.DownloadManager
import com.metrolist.composeApp.utils.DownloadedFile
import com.metrolist.composeApp.utils.HistoryEntry
import com.metrolist.composeApp.utils.HistoryRepository
import com.metrolist.composeApp.utils.HistoryStat
import com.metrolist.composeApp.utils.ScrobbleManager
import com.metrolist.composeApp.utils.SongCacheManager
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.AlbumPage
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistPhoto
import com.metrolist.shared.model.ArtistSource
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.HomePageData
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SearchResultPage
import com.metrolist.shared.model.SearchSummaryPage
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.playback.MusicPlayer
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.youtube.extraction.models.toContentHints
import io.ktor.client.request.get
import io.ktor.client.request.header
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.net.HttpURLConnection
import java.net.URI


object AppState {
    val client get() = GlobalInnerTube.client
    internal val scope = CoroutineScope(Dispatchers.Main + Job())

    fun setLibraryViewType(type: LibraryViewType) {
        LibraryState.setLibraryViewType(type)
    }

    val libraryViewType: LibraryViewType
        get() = LibraryState.libraryViewType


    val listenTogetherManager = ListenTogetherManager(ListenTogetherClient())

    // Download manager state
    var downloadStates by mutableStateOf(DownloadManager.downloadStates.value)
    var downloadProgress by mutableStateOf(DownloadManager.downloadProgress.value)
    var downloadedFiles by mutableStateOf<List<DownloadedFile>>(emptyList())
    var isDownloadManagerLoaded by mutableStateOf(false)


    // Scroll state cache for HomeScreen sections to prevent reset on scroll
    private val homeLazyListStates = mutableMapOf<String, LazyListState>()
    private val homeLazyGridStates = mutableMapOf<String, LazyGridState>()

    fun getLazyListState(key: String): LazyListState = homeLazyListStates.getOrPut(key) { LazyListState() }

    fun getLazyGridState(key: String): LazyGridState = homeLazyGridStates.getOrPut(key) { LazyGridState() }

    val selectedPlaylistId get() = PlaylistAlbumState.selectedPlaylistId
    var selectedPlaylistIdSetter: String?
        get() = PlaylistAlbumState.selectedPlaylistId
        set(value) { PlaylistAlbumState.selectedPlaylistId = value }

    val playlistData get() = PlaylistAlbumState.playlistData
    val isPlaylistLoading get() = PlaylistAlbumState.isPlaylistLoading
    val pendingPlaylistThumbnail get() = PlaylistAlbumState.pendingPlaylistThumbnail

    val selectedAlbumId get() = PlaylistAlbumState.selectedAlbumId
    var selectedAlbumIdSetter: String?
        get() = PlaylistAlbumState.selectedAlbumId
        set(value) { PlaylistAlbumState.selectedAlbumId = value }

    val albumPageData get() = PlaylistAlbumState.albumPageData
    val isAlbumLoading get() = PlaylistAlbumState.isAlbumLoading

    var isHomeLoading by mutableStateOf(false)

    var isSignedIn by mutableStateOf(false)
    var profilePicUrl by mutableStateOf<String?>(null)

    // New Home Data Structure
    val homePageData get() = HomeState.homePageData
    val selectedChip get() = HomeState.selectedChip

    val librarySections get() = HomeState.librarySections

    var isFloatingPlayer by SettingsState::isFloatingPlayer
    var sliderStyleState by SettingsState::sliderStyleState
    var useRoundedRectPlayButton by SettingsState::useRoundedRectPlayButton

    fun toggleSongCache(enabled: Boolean) {
        SettingsState.toggleSongCache(enabled)
    }

    var songCacheEnabled by SettingsState::songCacheEnabled

    // --- Material 3 Expressive Layout ---
    var appLayout by SettingsState::appLayout

    fun updateAppLayout(layout: AppLayout) {
        SettingsState.updateAppLayout(layout)
    }

    /** Animated album-color gradient layer (Compose) - disabled for now. */
    val useAnimatedAlbumGradient: Boolean = false

    /** Frosted / translucent chrome on sidebars & panels - disabled for now. */
    val useFrostedGlassChrome: Boolean = false

    /** Root shell [Surface] alpha - always solid without backdrop. */
    fun mainShellContentAlpha(): Float = 1f

    // Persistent side drawer toggle
    var persistentSideDrawer by SettingsState::persistentSideDrawer

    fun togglePersistentSideDrawer(enabled: Boolean) {
        SettingsState.togglePersistentSideDrawer(enabled)
    }

    val currentLyrics get() = LyricsState.currentLyrics
    val isLyricsLoading get() = LyricsState.isLyricsLoading
    val currentLyricsProvider get() = LyricsState.currentLyricsProvider
    val lyricsProviderOrder get() = LyricsState.lyricsProviderOrder
    val lyricsEnabledProviders get() = LyricsState.lyricsEnabledProviders





    // Sidebar Navigation items
    val sidebarNavItems get() = LibraryState.sidebarNavItems
    var isEditingSidebar
        get() = LibraryState.isEditingSidebar
        set(value) { LibraryState.isEditingSidebar = value }
    val hiddenPlaylistIds get() = LibraryState.hiddenPlaylistIds

    // Search Results
    val searchSummaryPage get() = SearchState.searchSummaryPage
    var searchSummaryPageSetter: SearchSummaryPage?
        get() = SearchState.searchSummaryPage
        set(value) { SearchState.searchSummaryPage = value }

    val searchResultPage get() = SearchState.searchResultPage
    var searchResultPageSetter: SearchResultPage?
        get() = SearchState.searchResultPage
        set(value) { SearchState.searchResultPage = value }
    val selectedSearchFilter get() = SearchState.selectedSearchFilter
    val isSearchLoading get() = SearchState.isSearchLoading
    val searchHistory get() = SearchState.searchHistory

    // Miniplayer state

    // Like / Queue / Playlist - Enhanced liked songs system


    // Sleep timer

    // Playback time tracking for YouTube sync

    init {
        // Apply initial PlayerState.volume to PlayerState.player
        PlayerState.player.setVolume((PlayerState.volume * 100).toInt())

        // Initialize Listen Together manager
        listenTogetherManager.initialize()

        // Sync UI state with shared PlayerState.player state
        scope.launch {
            PlayerState.player.isPlaying.collectLatest {
                PlayerState.isPlaying = it
                if (it) {
                    PlayerState.isCurrentlyPlaying = true
                    PlayerState.playbackStartTimeMs = System.currentTimeMillis()
                    startYouTubeSyncMonitor()
                } else {
                    if (PlayerState.isCurrentlyPlaying) {
                        val elapsed = System.currentTimeMillis() - PlayerState.playbackStartTimeMs
                        PlayerState.accumulatedPlayTimeMs += elapsed.coerceAtLeast(0L)
                        PlayerState.isCurrentlyPlaying = false
                        stopYouTubeSyncMonitor()
                    }
                }
                DiscordRpcState.updateDiscordRpc()
            }
        }

        // Listen Together PlayerState.queue sync with debouncing
        scope.launch {
            PlayerState.queue.items.collectLatest { queueItems ->
                // Only sync if we're the host
                if (listenTogetherManager.isHost.value && listenTogetherManager.isInRoom.value) {
                    // Debounce: wait 500ms for rapid PlayerState.queue changes to settle
                    delay(500)
                    listenTogetherManager.sendQueueSync(queueItems)
                }
            }
        }

        scope.launch {
            PlayerState.player.currentSong.collectLatest { song ->
                PlayerState.currentTrack = song
                listenTogetherManager.onPlayerStateChanged()
                if (song != null) {
                    // Reset cached icon then try to resolve it
                    DiscordRpcState.cachedArtistIcon = null
                    val firstArtist = song.artists.firstOrNull()
                    if (firstArtist != null) {
                        val existingThumb = firstArtist.thumbnail

                        // Icon Resolution Priority: Source Preference -> Explicit Selection -> Default Thumbnail
                        scope.launch {
                            val artistId = firstArtist.id
                            val cacheKey = artistId ?: firstArtist.name

                            val icon =
                                when (ArtistState.artistIconSource) {
                                    ArtistSource.YOUTUBE -> {
                                        existingThumb
                                            ?: (
                                                if (!artistId.isNullOrEmpty()) {
                                                    GlobalYouTubeRepository.instance.fetchArtistThumbnail(
                                                        artistId,
                                                    )
                                                } else {
                                                    null
                                                }
                                            )
                                    }

                                    ArtistSource.LASTFM -> {
                                        ArtistState.fetchLastFmIcon(firstArtist.name)
                                    }

                                    // Fallback to Last.fm only, not YouTube
                                    ArtistSource.CUSTOM -> {
                                        ArtistState.getCustomArtistBanner(artistId ?: firstArtist.name)
                                            ?: ArtistState.fetchLastFmIcon(firstArtist.name)
                                    } // Fallback to Last.fm if no custom banner set

                                    else -> null
                                }

                            DiscordRpcState.cachedArtistIcon = icon ?: when (ArtistState.artistIconSource) {
                                ArtistSource.YOUTUBE -> existingThumb

                                // Only fallback to YouTube thumbnail if YouTube is the selected source
                                else -> null // For non-YouTube sources, don't fallback to YouTube thumbnail
                            }
                            DiscordRpcState.updateDiscordRpc()
                        }
                    }
                    LyricsState.fetchLyrics(song)
                    // If the song has no album (common for homepage/artist page carousels),
                    // fetch it in the background via /next and patch PlayerState.currentTrack.
                    if (song.album == null) {
                        scope.launch {
                            val album = GlobalYouTubeRepository.instance.getSongAlbum(song.id)
                            if (album != null && PlayerState.currentTrack?.id == song.id) {
                                PlayerState.currentTrack = PlayerState.currentTrack?.copy(album = album)
                                DiscordRpcState.updateDiscordRpc()
                            }
                        }
                    }
                    // Record play in persistent history
                    if (!pauseListenHistory) {
                        withContext(Dispatchers.IO) { HistoryRepository.recordPlay(song) }
                    }
                    refreshHistory()
                    resetPlaybackTracking(song.id)
                } else {
                    LyricsState.currentLyrics = null
                    LyricsState.currentLyricsProvider = null
                    DiscordRpcState.cachedArtistIcon = null
                }
                DiscordRpcState.updateDiscordRpc()
            }
        }
        scope.launch {
            PlayerState.player.currentPosition.collectLatest {
                DiscordRpcState.updateDiscordRpc()
            }
        }
        scope.launch {
            combine(PlayerState.player.isPlaying, PlayerState.player.currentSong) { playing, song ->
                playing to song
            }.collectLatest { (playing, song) ->
                PlayerState.scrobbleManager.onPlayerStateChanged(playing, song)
                listenTogetherManager.onPlayerStateChanged()
            }
        }
        scope.launch {
            combine(PlayerState.player.currentPosition, PlayerState.player.duration) { pos, dur ->
                if (dur > 0) pos.toFloat() / dur.toFloat() else 0f
            }.collectLatest {
                PlayerState.progress = it
            }
        }

        // Auto-play next song
        scope.launch {
            PlayerState.player.onEOF.collect {
                skipNext(fromEOF = true)
            }
        }

        // Crossfade: detect when track is near end and trigger fade-out
        scope.launch {
            combine(PlayerState.player.currentPosition, PlayerState.player.duration) { pos, dur -> pos to dur }
                .collectLatest { (pos, dur) ->
                    if (!PlayerState.crossfadeEnabled || dur <= 0L) return@collectLatest
                    val remaining = dur - pos
                    val threshold = (PlayerState.crossfadeDuration * 1000f).toLong()
                    if (remaining in 1L..threshold && !PlayerState.crossfadeOutTriggered) {
                        PlayerState.crossfadeOutTriggered = true
                        PlayerState.triggerCrossfadeOut(remaining)
                    }
                }
        }

        // Periodic Discord RPC update for when nothing is playing (keep Paused state alive)
        scope.launch {
            while (true) {
                delay(30000)
                if (!PlayerState.isPlaying || PlayerState.currentTrack == null) DiscordRpcState.updateDiscordRpc()
            }
        }

        // Check for a newer release on GitHub
        scope.launch(Dispatchers.IO) {
            try {
                val conn =
                    URI("https://api.github.com/repos/LampDelivery/Metrolist-Desktop/releases/latest")
                        .toURL()
                        .openConnection() as HttpURLConnection
                conn.setRequestProperty("User-Agent", "Metrolist-Desktop/${BuildConfig.APP_VERSION}")
                conn.setRequestProperty("Accept", "application/vnd.github.v3+json")
                conn.connectTimeout = 10_000
                conn.readTimeout = 10_000
                conn.connect()
                val body = conn.inputStream.bufferedReader().readText()
                conn.disconnect()
                val tag =
                    Json
                        .parseToJsonElement(body)
                        .jsonObject["tag_name"]
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?.trimStart('v') ?: return@launch
                if (isNewerVersion(tag, BuildConfig.APP_VERSION)) UiState.availableUpdate = tag
            } catch (_: Exception) {
            }
        }

        // Load play history on startup
        refreshHistory()

        // Collect DownloadManager states
        scope.launch {
            DownloadManager.downloadStates.collectLatest { states ->
                downloadStates = states
            }
        }
        scope.launch {
            DownloadManager.downloadProgress.collectLatest { progress ->
                downloadProgress = progress
            }
        }
        scope.launch {
            downloadedFiles = DownloadManager.getDownloadedFiles()
            isDownloadManagerLoaded = true
        }
    }


    private fun isNewerVersion(
        latest: String,
        current: String,
    ): Boolean {
        val l = latest.split(".").mapNotNull { it.toIntOrNull() }
        val c = current.split(".").mapNotNull { it.toIntOrNull() }
        for (i in 0 until maxOf(l.size, c.size)) {
            val lv = l.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (lv > cv) return true
            if (lv < cv) return false
        }
        return false
    }


    fun addSearchQuery(query: String) {
        SearchState.addSearchQuery(query)
    }

    fun removeSearchQuery(query: String) {
        SearchState.removeSearchQuery(query)
    }

    fun search(query: String) {
        SearchState.search(query)
    }

    fun updateSearchFilter(filter: SearchFilter?) {
        SearchState.updateSearchFilter(filter)
    }

    fun clearSearchHistory() {
        SearchState.clearSearchHistory()
    }


    fun saveSidebarNavItems(items: List<NavItem>) {
        LibraryState.saveSidebarNavItems(items)
    }

    fun savePlaylistOrder(ids: List<String>) {
        LibraryState.savePlaylistOrder(ids)
    }

    fun togglePlaylistVisibility(playlistId: String) {
        LibraryState.togglePlaylistVisibility(playlistId)
    }

    fun getOrderedPlaylists(playlists: List<PlaylistItem>): List<PlaylistItem> {
        return LibraryState.getOrderedPlaylists(playlists)
    }

    // Theme Settings
    var pureBlack by SettingsState::pureBlack
    var autoNightMode by SettingsState::autoNightMode

    // Modern theme system (replaces pure black with proper dark/light/auto modes)
    var themeMode by SettingsState::themeMode

    var dynamicTheme by SettingsState::dynamicTheme
    var selectedThemeColor by SettingsState::selectedThemeColor

    // Appearance Settings
    var enableHighRefreshRate by SettingsState::enableHighRefreshRate
    var newMiniPlayerDesign by SettingsState::newMiniPlayerDesign
    var newPlayerDesign by SettingsState::newPlayerDesign
    var hidePlayerThumbnail by SettingsState::hidePlayerThumbnail
    var cropAlbumArt by SettingsState::cropAlbumArt
    var playerBackgroundStyle by SettingsState::playerBackgroundStyle
    var useLoginForBrowse by SettingsState::useLoginForBrowse
    var ytmSync by SettingsState::ytmSync

    // Content Settings
    var hideExplicit by SettingsState::hideExplicit
    var hideVideoSongs by SettingsState::hideVideoSongs
    var showArtistPhotos by SettingsState::showArtistPhotos

    // Library playlist visibility settings
    var showLikedPlaylist by SettingsState::showLikedPlaylist
    var showDownloadedPlaylist by SettingsState::showDownloadedPlaylist
    var showTopPlaylist by SettingsState::showTopPlaylist
    var showUploadedPlaylist by SettingsState::showUploadedPlaylist
    var showCachedPlaylist by SettingsState::showCachedPlaylist

    // Home section configuration
    var homeSectionOrder by SettingsState::homeSectionOrder

    var homeSectionVisibility by SettingsState::homeSectionVisibility
    var showMixedForYou by SettingsState::showMixedForYou
    var showListenAgain by SettingsState::showListenAgain
    var showRecentlyPlayed by SettingsState::showRecentlyPlayed
    var showQuickPicks by SettingsState::showQuickPicks
    var showCharts by SettingsState::showCharts
    var showNewReleases by SettingsState::showNewReleases
    var showMadeForYou by SettingsState::showMadeForYou
    var showSimilarTo by SettingsState::showSimilarTo
    var showTrendingMusic by SettingsState::showTrendingMusic

    // Function to check if a home section should be shown based on its title
    fun shouldShowHomeSection(section: HomeSection): Boolean {
        return SettingsState.shouldShowHomeSection(section)
    }

    // Function to toggle section visibility dynamically
    fun toggleHomeSectionVisibility(
        sectionTitle: String,
        visible: Boolean,
    ) {
        SettingsState.toggleHomeSectionVisibility(sectionTitle, visible)
    }

    // Content and language settings
    var contentLanguage by SettingsState::contentLanguage
    var contentCountry by SettingsState::contentCountry
    var appLanguage by SettingsState::appLanguage

    // Artist page display settings
    var showArtistDescription by SettingsState::showArtistDescription
    var showArtistSubscriberCount by SettingsState::showArtistSubscriberCount
    var showMonthlyListeners by SettingsState::showMonthlyListeners

    // Proxy settings
    var proxyEnabled by SettingsState::proxyEnabled
    var proxyUrl by SettingsState::proxyUrl
    var proxyType by SettingsState::proxyType
    var proxyUsername by SettingsState::proxyUsername
    var proxyPassword by SettingsState::proxyPassword

    // Home page settings
    var randomizeHomeOrder by SettingsState::randomizeHomeOrder
    var topListLength by SettingsState::topListLength
    var quickPicksMode by SettingsState::quickPicksMode

    // Player Settings
    var audioQuality by SettingsState::audioQuality
    var audioOffload by SettingsState::audioOffload
    var seekExtraSeconds by SettingsState::seekExtraSeconds
    var pauseOnMute by SettingsState::pauseOnMute
    var resumeOnBluetoothConnect by SettingsState::resumeOnBluetoothConnect
    var keepScreenOn by SettingsState::keepScreenOn

    // Appearance Settings
    var miniPlayerOutline by SettingsState::miniPlayerOutline
    var squigglySlider by SettingsState::squigglySlider
    var sliderStyle by SettingsState::sliderStyle

    // Developer & Updates
    var developerMode by SettingsState::developerMode
    var checkForUpdates by SettingsState::checkForUpdates

    // UI Navigation States

    // Player Behavior Settings
    var persistentQueue by SettingsState::persistentQueue
    var persistentShuffleAcrossQueues by SettingsState::persistentShuffleAcrossQueues
    var rememberShuffleAndRepeat by SettingsState::rememberShuffleAndRepeat
    var swipeToSong by SettingsState::swipeToSong
    var swipeToRemoveSong by SettingsState::swipeToRemoveSong
    var showLyrics by SettingsState::showLyrics

    // Lyrics Animation Settings (matching Android app)
    var lyricsAnimationStyle by SettingsState::lyricsAnimationStyle
    var lyricsGlowEffect by SettingsState::lyricsGlowEffect
    var lyricsTextSize by SettingsState::lyricsTextSize
    var lyricsLineSpacing by SettingsState::lyricsLineSpacing
    var lyricsClickToSeek by SettingsState::lyricsClickToSeek

    fun updateLyricsAnimationStyle(style: String) {
        SettingsState.updateLyricsAnimationStyle(style)
    }

    fun updateLyricsGlowEffect(enabled: Boolean) {
        SettingsState.updateLyricsGlowEffect(enabled)
    }

    fun updateLyricsTextSize(size: Float) {
        SettingsState.updateLyricsTextSize(size)
    }

    fun updateLyricsLineSpacing(spacing: Float) {
        SettingsState.updateLyricsLineSpacing(spacing)
    }

    // Integration Settings
    var lastFmUsername by SettingsState::lastFmUsername

    // Privacy Settings
    var pauseListenHistory by SettingsState::pauseListenHistory
    var pauseSearchHistory by SettingsState::pauseSearchHistory
    var syncHistoryToYouTube by SettingsState::syncHistoryToYouTube
    var historyDuration by SettingsState::historyDuration

    // Default open tab (nav item ID)
    var defaultOpenTab by SettingsState::defaultOpenTab

    // Local playlist nav ("top50", "downloaded", "cached", "uploaded")
    var selectedLocalPlaylist: String? by mutableStateOf(null)

    /**
     * Check if user is a guest in a Listen Together room (not the host).
     * Guests should not be able to control playback via UI, but sync operations should work.
     */
    internal fun isListenTogetherGuest(): Boolean =
        listenTogetherManager.isInRoom.value && !listenTogetherManager.isHost.value && !listenTogetherManager.isSyncing

    fun playTrack(
        track: SongItem,
        list: List<SongItem>? = null,
    ) {
        // Guests in Listen Together cannot control playback (except during sync)
        if (isListenTogetherGuest()) return

        playTrackInternal(track, list)
    }

    internal suspend fun fetchPlaybackResource(song: SongItem): com.metrolist.shared.youtube.playback.PlaybackResource? =
        fetchPlaybackResource(song.id, song.toContentHints())

    internal suspend fun fetchPlaybackResource(videoId: String): com.metrolist.shared.youtube.playback.PlaybackResource? {
        val queuedSong = PlayerState.queue.items.value.firstOrNull { it.id == videoId }
        val hints =
            queuedSong?.toContentHints() ?: com.metrolist.shared.youtube.extraction.models
                .ContentHints()
        return fetchPlaybackResource(videoId, hints)
    }

    internal suspend fun fetchPlaybackResource(
        videoId: String,
        hints: com.metrolist.shared.youtube.extraction.models.ContentHints,
    ): com.metrolist.shared.youtube.playback.PlaybackResource? =
        try {
            val resolver = com.metrolist.shared.state.GlobalYouTubeRepository.streamResolver
            if (resolver != null) {
                val quality =
                    try {
                        com.metrolist.shared.youtube.playback.AudioQuality
                            .valueOf(audioQuality)
                    } catch (e: Exception) {
                        com.metrolist.shared.youtube.playback.AudioQuality.AUTO
                    }
                resolver.resolve(videoId, hints, quality)
            } else {
                val url = GlobalYouTubeRepository.instance.getStreamUrl(videoId)
                url?.let {
                    com.metrolist.shared.youtube.playback.PlaybackResource(
                        videoId = videoId,
                        url = it,
                        headers = emptyMap(),
                        loudnessDb = null,
                        expiresAt = null,
                    )
                }
            }
        } catch (_: Exception) {
            null
        }

    /**
     * Internal method to play a track without guest checks.
     * Used by ListenTogetherManager for sync operations.
     */
    internal fun playTrackInternal(
        track: SongItem,
        list: List<SongItem>? = null,
    ) {
        scope.launch {
            // Set up PlayerState.queue if list is provided (like Android app)
            if (list != null && list.isNotEmpty()) {
                val startIndex = list.indexOfFirst { it.id == track.id }.takeIf { it >= 0 } ?: 0
                PlayerState.queue.setQueue(list, startIndex)
                PlayerState.queuedSongIds.clear()
                PlayerState.queuedSongIds.addAll(list.map { it.id })
                PlayerState.recommendationPool = emptyList()
                PlayerState.recommendationCursor = 0
                println("[AppState] Set up PlayerState.queue with ${list.size} songs, starting at index $startIndex")
            } else if (list == null) {
                // Playing a single song - set up a PlayerState.queue with just that song
                PlayerState.queue.setQueue(listOf(track), 0)
                PlayerState.queuedSongIds.clear()
                PlayerState.queuedSongIds.add(track.id)
                PlayerState.recommendationPool = emptyList()
                PlayerState.recommendationCursor = 0
                println("[AppState] Set up single-song PlayerState.queue for: ${track.title}")
            }

            val localPath = DownloadManager.getLocalAudioPath(track.id)
            val cachedPath = SongCacheManager.getCachedFilePath(track.id)
            if (localPath != null) {
                PlayerState.player.play(track, localPath)
                println("[AppState] Started playing local file: ${track.title}")
            } else if (cachedPath != null) {
                PlayerState.player.play(track, cachedPath)
                println("[AppState] Started playing cached file: ${track.title}")
            } else {
                val resource = fetchPlaybackResource(track)
                if (resource != null) {
                    PlayerState.player.play(track, resource)
                    println("[AppState] Started playing: ${track.title}")

                    if (songCacheEnabled) {
                        SongCacheManager.cacheSong(track)
                    }
                }
            }
        }
    }

    /**
     * Suspend version of playTrackInternal for sync operations.
     * Fetches URL on IO dispatcher, then plays on Main.
     * Blocks until the PlayerState.player has actually started playing.
     */
    internal suspend fun playTrackInternalSuspend(
        track: SongItem,
        list: List<SongItem>? = null,
    ) {
        withContext(Dispatchers.IO) {
            // Set up PlayerState.queue if list is provided (like Android app)
            if (list != null && list.isNotEmpty()) {
                val startIndex = list.indexOfFirst { it.id == track.id }.takeIf { it >= 0 } ?: 0
                withContext(Dispatchers.Main) {
                    PlayerState.queue.setQueue(list, startIndex)
                    PlayerState.queuedSongIds.clear()
                    PlayerState.queuedSongIds.addAll(list.map { it.id })
                    PlayerState.recommendationPool = emptyList()
                    PlayerState.recommendationCursor = 0
                    println("[AppState] Set up PlayerState.queue with ${list.size} songs, starting at index $startIndex (suspend)")
                }
            } else if (list == null) {
                // Playing a single song - set up a PlayerState.queue with just that song
                withContext(Dispatchers.Main) {
                    PlayerState.queue.setQueue(listOf(track), 0)
                    PlayerState.queuedSongIds.clear()
                    PlayerState.queuedSongIds.add(track.id)
                    PlayerState.recommendationPool = emptyList()
                    PlayerState.recommendationCursor = 0
                    println("[AppState] Set up single-song PlayerState.queue for: ${track.title} (suspend)")
                }
            }

            val localPath = DownloadManager.getLocalAudioPath(track.id)
            val cachedPath = SongCacheManager.getCachedFilePath(track.id)
            if (localPath != null) {
                withContext(Dispatchers.Main) {
                    PlayerState.player.play(track, localPath)
                    println("[AppState] Started playing local file: ${track.title} (suspend)")
                }
            } else if (cachedPath != null) {
                withContext(Dispatchers.Main) {
                    PlayerState.player.play(track, cachedPath)
                    println("[AppState] Started playing cached file: ${track.title} (suspend)")
                }
            } else {
                val resource = fetchPlaybackResource(track)
                if (resource != null) {
                    withContext(Dispatchers.Main) {
                        PlayerState.player.play(track, resource)
                        println("[AppState] Started playing: ${track.title} (suspend)")

                        if (songCacheEnabled) {
                            SongCacheManager.cacheSong(track)
                        }
                    }
                }
            }

            // Wait for the PlayerState.player to actually report the track as current
            var waited = 0L
            while (PlayerState.currentTrack?.id != track.id && waited < 5000L) {
                delay(50)
                waited += 50
            }
        }
    }

    fun skipNext(fromEOF: Boolean = false) {
        // Guests in Listen Together cannot control playback
        if (!fromEOF && isListenTogetherGuest()) return

        // Sleep timer: stop after current song ends
        if (PlayerState.sleepTimerStopAfterCurrentSong) {
            PlayerState.player.pause()
            clearSleepTimer()
            return
        }
        // On manual skip, cancel crossfade and restore full PlayerState.volume immediately
        if (!fromEOF) {
            PlayerState.crossfadeOutJob?.cancel()
            PlayerState.crossfadeInJob?.cancel()
            PlayerState.crossfadeOutTriggered = false
            PlayerState.player.setVolume((PlayerState.volume * 100).toInt())
        }
        scope.launch {
            PlayerState.crossfadeOutTriggered = false // reset for incoming track

            // Prefetch recommendations if PlayerState.queue is running low
            if (fromEOF && PlayerState.repeatMode != RepeatMode.ALL) {
                val remainingInQueue = PlayerState.queue.items.value.size - (PlayerState.queue.currentIndex.value + 1)
                if (remainingInQueue < 1) {
                    tryLoadAndQueueRecommendationsAsync()
                }
            }

            // Handle repeat one mode: replay current song when it ends naturally
            if (PlayerState.repeatMode == RepeatMode.ONE && fromEOF && PlayerState.currentTrack != null) {
                val resource = fetchPlaybackResource(PlayerState.currentTrack!!)
                if (resource != null) {
                    if (PlayerState.crossfadeEnabled) PlayerState.player.setVolume(0)
                    PlayerState.player.play(PlayerState.currentTrack!!, resource)
                    if (PlayerState.crossfadeEnabled) PlayerState.triggerCrossfadeIn()
                }
                return@launch
            }

            val next = PlayerState.queue.getNext()
            if (next != null) {
                val resource = fetchPlaybackResource(next)
                if (resource != null) {
                    if (PlayerState.crossfadeEnabled && fromEOF) PlayerState.player.setVolume(0)
                    PlayerState.player.play(next, resource)
                    if (PlayerState.crossfadeEnabled && fromEOF) PlayerState.triggerCrossfadeIn()
                }
            } else if (PlayerState.repeatMode == RepeatMode.ALL && PlayerState.queue.items.value.isNotEmpty()) {
                PlayerState.queue.setQueue(PlayerState.queue.items.value, 0)
                val first = PlayerState.queue.currentItem()
                if (first != null) {
                    val resource = fetchPlaybackResource(first)
                    if (resource != null) {
                        if (PlayerState.crossfadeEnabled && fromEOF) PlayerState.player.setVolume(0)
                        PlayerState.player.play(first, resource)
                        if (PlayerState.crossfadeEnabled && fromEOF) PlayerState.triggerCrossfadeIn()
                    }
                }
            } else if (fromEOF) {
                tryLoadAndQueueRecommendations()
            }
        }
    }

    private suspend fun tryLoadAndQueueRecommendations() {
        val seedSong = PlayerState.currentTrack ?: return
        if (seedSong.id.isBlank()) return

        try {
            val radioSongs = GlobalYouTubeRepository.instance.startRadio(seedSong.id)
            val candidates =
                radioSongs
                    .asSequence()
                    .filter { it.id.isNotBlank() }
                    .filterNot { PlayerState.queuedSongIds.contains(it.id) }
                    .distinctBy { it.id }
                    .take(4)
                    .toList()

            if (candidates.isEmpty()) return

            for (song in candidates) {
                val resource = fetchPlaybackResource(song)
                if (resource != null) {
                    PlayerState.queue.addToQueue(song)
                    PlayerState.queuedSongIds.add(song.id)
                }
            }

            val firstRecommended = PlayerState.queue.getNext()
            if (firstRecommended != null) {
                val resource = fetchPlaybackResource(firstRecommended)
                if (resource != null) {
                    if (PlayerState.crossfadeEnabled) PlayerState.player.setVolume(0)
                    PlayerState.player.play(firstRecommended, resource)
                    if (PlayerState.crossfadeEnabled) PlayerState.triggerCrossfadeIn()
                }
            }
        } catch (e: Exception) {
            println("[AppState] Failed to load recommendations: ${e.message}")
        }
    }

    private fun tryLoadAndQueueRecommendationsAsync() {
        scope.launch {
            val seedSong = PlayerState.currentTrack ?: return@launch
            if (seedSong.id.isBlank()) return@launch

            try {
                val radioSongs = GlobalYouTubeRepository.instance.startRadio(seedSong.id)
                val candidates =
                    radioSongs
                        .asSequence()
                        .filter { it.id.isNotBlank() }
                        .filterNot { PlayerState.queuedSongIds.contains(it.id) }
                        .distinctBy { it.id }
                        .take(6)
                        .toList()

                if (candidates.isEmpty()) return@launch

                for (song in candidates) {
                    val resource = fetchPlaybackResource(song)
                    if (resource != null) {
                        PlayerState.queue.addToQueue(song)
                        PlayerState.queuedSongIds.add(song.id)
                    }
                }
            } catch (e: Exception) {
                println("[AppState] Failed to prefetch recommendations: ${e.message}")
            }
        }
    }

    fun skipPrevious() {
        // Guests in Listen Together cannot control playback
        if (isListenTogetherGuest()) return

        PlayerState.crossfadeOutJob?.cancel()
        PlayerState.crossfadeInJob?.cancel()
        PlayerState.crossfadeOutTriggered = false
        PlayerState.player.setVolume((PlayerState.volume * 100).toInt())
        scope.launch {
            val currentPos = PlayerState.player.currentPosition.value
            if (currentPos > 3000) {
                PlayerState.player.seekTo(0)
            } else {
                val prev = PlayerState.queue.getPrevious()
                if (prev != null) {
                    val resource = fetchPlaybackResource(prev)
                    if (resource != null) {
                        PlayerState.player.play(prev, resource)
                    }
                } else {
                    PlayerState.player.seekTo(0)
                }
            }
        }
    }

    fun addToQueue(songs: List<SongItem>) {
        // Guests in Listen Together cannot modify PlayerState.queue
        if (isListenTogetherGuest()) return

        PlayerState.queue.addToQueue(songs)
        // Update tracked song IDs to prevent duplicates in recommendation fetching
        for (song in songs) {
            if (song.id.isNotBlank()) {
                PlayerState.queuedSongIds.add(song.id)
            }
        }
    }

    fun addToQueue(song: SongItem) = addToQueue(listOf(song))

    fun startSleepTimer(
        minutes: Int,
        stopAfterCurrentSong: Boolean,
        fadeOut: Boolean,
    ) {
        PlayerState.sleepTimerJob?.cancel()
        PlayerState.sleepTimerStopAfterCurrentSong = stopAfterCurrentSong
        PlayerState.sleepTimerEnabled = true
        if (stopAfterCurrentSong) {
            PlayerState.sleepTimerTimeLeftMs = 0L
            return
        }
        PlayerState.preSleepVolume = PlayerState.volume
        val totalMs = minutes * 60 * 1000L
        PlayerState.sleepTimerTimeLeftMs = totalMs
        PlayerState.sleepTimerJob =
            scope.launch {
                while (PlayerState.sleepTimerTimeLeftMs > 0) {
                    delay(500L)
                    PlayerState.sleepTimerTimeLeftMs = (PlayerState.sleepTimerTimeLeftMs - 500L).coerceAtLeast(0L)
                    // Fade out in last 60 seconds
                    if (fadeOut && PlayerState.sleepTimerTimeLeftMs in 1L..60_000L) {
                        val fadeFraction = PlayerState.sleepTimerTimeLeftMs.toFloat() / 60_000f
                        PlayerState.player.setVolume((PlayerState.preSleepVolume * 100f * fadeFraction).toInt().coerceAtLeast(0))
                    }
                }
                PlayerState.player.pause()
                if (fadeOut) PlayerState.player.setVolume((PlayerState.preSleepVolume * 100f).toInt())
                clearSleepTimer()
            }
    }

    fun clearSleepTimer() {
        PlayerState.sleepTimerJob?.cancel()
        PlayerState.sleepTimerJob = null
        PlayerState.sleepTimerEnabled = false
        PlayerState.sleepTimerTimeLeftMs = 0L
        PlayerState.sleepTimerStopAfterCurrentSong = false
        PlayerState.player.setVolume((PlayerState.volume * 100f).toInt())
    }

    fun refreshHistory() {
        scope.launch(Dispatchers.IO) {
            val recent = HistoryRepository.getRecentHistory(50)
            val top = HistoryRepository.getMostPlayed(50)
            withContext(Dispatchers.Main) {
                PlayerState.historyEntries = recent
                PlayerState.topSongs = top
            }
        }
    }

    fun fetchRelated(videoId: String) {
        if (PlayerState.isRelatedLoading || PlayerState.lastRelatedFetchId == videoId) return
        PlayerState.isRelatedLoading = true
        PlayerState.lastRelatedFetchId = videoId
        scope.launch {
            try {
                val songs = GlobalYouTubeRepository.instance.startRadio(videoId)
                PlayerState.relatedSongs = songs.drop(1).take(25) // skip current song itself
            } catch (_: Exception) {
                PlayerState.relatedSongs = emptyList()
            } finally {
                PlayerState.isRelatedLoading = false
            }
        }
    }

    fun playNext(songs: List<SongItem>) {
        // Guests in Listen Together cannot modify PlayerState.queue
        if (isListenTogetherGuest()) return

        PlayerState.queue.playNext(songs)
    }

    fun playNext(song: SongItem) = playNext(listOf(song))

    fun toggleLike(song: SongItem) {
        scope.launch {
            var addToken = song.libraryAddToken
            var removeToken = song.libraryRemoveToken

            // If tokens are missing (common for songs not fetched from library context),
            // fetch them dynamically from the /next endpoint.
            if (addToken == null && removeToken == null && isSignedIn) {
                val tokens = GlobalYouTubeRepository.instance.getSongLibraryTokens(song.id)
                addToken = tokens.first
                removeToken = tokens.second
            }

            val isCurrentlyLiked = PlayerState.isLiked(song.id)
            val token = if (isCurrentlyLiked) removeToken else addToken
            if (token != null) {
                GlobalYouTubeRepository.instance.sendFeedback(listOf(token))
            }

            // Update local liked songs list
            val newLikedSongs = PlayerState.likedSongs.toMutableList()
            if (isCurrentlyLiked) {
                newLikedSongs.removeAll { it.id == song.id }
            } else {
                // Add the song with complete metadata
                newLikedSongs.add(song)
            }
            PlayerState.likedSongs = newLikedSongs

            // Persist the updated list
            PlayerState.saveLikedSongs()
        }
    }

    fun startRadio(song: SongItem) {
        // Guests in Listen Together cannot start radio
        if (isListenTogetherGuest()) return

        scope.launch {
            val radioSongs = GlobalYouTubeRepository.instance.startRadio(song.id)
            if (radioSongs.isNotEmpty()) {
                PlayerState.queue.setQueue(radioSongs, 0)
                val resource = fetchPlaybackResource(radioSongs[0])
                if (resource != null) PlayerState.player.play(radioSongs[0], resource)
            }
        }
    }

    fun playFromId(videoId: String) {
        scope.launch {
            try {
                val songs = GlobalYouTubeRepository.instance.startRadio(videoId)
                if (songs.isNotEmpty()) {
                    PlayerState.queue.setQueue(songs, 0)
                    val resource = fetchPlaybackResource(songs[0])
                    if (resource != null) PlayerState.player.play(songs[0], resource)
                }
            } catch (_: Exception) {
            }
        }
    }

    fun fetchUserPlaylists() {
        scope.launch {
            PlayerState.userPlaylists = GlobalYouTubeRepository.instance.getUserPlaylists()
        }
    }

    fun addToPlaylist(
        playlistId: String,
        song: SongItem,
    ) {
        scope.launch {
            GlobalYouTubeRepository.instance.addToPlaylist(playlistId, song.id)
        }
    }

    fun updateLyricsProviderOrder(order: List<LyricsProvider>) {
        LyricsState.updateLyricsProviderOrder(order)
    }

    fun toggleLyricsProvider(
        provider: LyricsProvider,
        enabled: Boolean,
    ) {
        LyricsState.toggleLyricsProvider(provider, enabled)
    }

    fun copyToClipboard(text: String) {
        try {
            val sel = StringSelection(text)
            Toolkit.getDefaultToolkit().systemClipboard.setContents(sel, sel)
        } catch (_: Exception) {
        }
    }

    fun togglePlay() {
        // Guests in Listen Together cannot control playback
        if (isListenTogetherGuest()) return

        if (PlayerState.isPlaying) PlayerState.player.pause() else PlayerState.player.resume()
    }

    internal fun togglePlayInternal() {
        if (PlayerState.isPlaying) PlayerState.player.pause() else PlayerState.player.resume()
    }

    fun seekTo(fraction: Float) {
        // Guests in Listen Together cannot control playback (except during sync)
        if (isListenTogetherGuest()) return

        val dur = PlayerState.player.duration.value
        if (dur > 0) {
            val positionMs = (fraction * dur).toLong()
            // Send seek to guests if we're the host
            listenTogetherManager.sendSeek(positionMs)
        }
        seekToInternal(fraction)
    }

    /**
     * Internal method to seek without guest checks.
     * Used by ListenTogetherManager for sync operations.
     */
    internal fun seekToInternal(fraction: Float) {
        val dur = PlayerState.player.duration.value
        if (dur > 0) {
            PlayerState.player.seekTo((fraction * dur).toLong())
        }
    }


    fun updateFloatingPlayerMode(enabled: Boolean) {
        SettingsState.updateFloatingPlayerMode(enabled)
    }

    fun updateSliderStyle(style: SliderStyle) {
        SettingsState.updateSliderStyle(style)
    }

    fun toggleRoundedRectPlayButton(enabled: Boolean) {
        SettingsState.toggleRoundedRectPlayButton(enabled)
    }

    fun togglePureBlack(enabled: Boolean) {
        SettingsState.togglePureBlack(enabled)
    }

    fun toggleAutoNightMode(enabled: Boolean) {
        SettingsState.toggleAutoNightMode(enabled)
    }

    /** Called after each track's album art is decoded; no-op when autoNightMode is off. */
    fun applyAutoNightMode(isBright: Boolean) {
        SettingsState.applyAutoNightMode(isBright)
    }

    // Modern theme system functions

    fun toggleDynamicTheme(enabled: Boolean) {
        SettingsState.toggleDynamicTheme(enabled)
    }

    // Appearance Settings Functions
    fun toggleHighRefreshRate(enabled: Boolean) {
        SettingsState.toggleHighRefreshRate(enabled)
    }

    fun toggleNewMiniPlayerDesign(enabled: Boolean) {
        SettingsState.toggleNewMiniPlayerDesign(enabled)
    }

    fun toggleNewPlayerDesign(enabled: Boolean) {
        SettingsState.toggleNewPlayerDesign(enabled)
    }

    fun toggleHidePlayerThumbnail(enabled: Boolean) {
        SettingsState.toggleHidePlayerThumbnail(enabled)
    }

    fun toggleCropAlbumArt(enabled: Boolean) {
        SettingsState.toggleCropAlbumArt(enabled)
    }

    fun toggleUseLoginForBrowse(enabled: Boolean) {
        SettingsState.toggleUseLoginForBrowse(enabled)
    }

    fun toggleYtmSync(enabled: Boolean) {
        SettingsState.toggleYtmSync(enabled)
    }

    fun setSelectedThemeColor(color: ULong) {
        SettingsState.setSelectedThemeColor(color)
    }

    fun updateThemeMode(mode: ThemeMode) {
        SettingsState.updateThemeMode(mode)
    }

    fun updateThemeColor(color: Long) {
        SettingsState.updateThemeColor(color)
    }

    fun getCurrentThemeIsDark(): Boolean {
        return SettingsState.getCurrentThemeIsDark()
    }

    fun toggleHideExplicit(enabled: Boolean) {
        SettingsState.toggleHideExplicit(enabled)
    }

    fun toggleHideVideoSongs(enabled: Boolean) {
        SettingsState.toggleHideVideoSongs(enabled)
    }

    fun toggleShowArtistPhotos(enabled: Boolean) {
        SettingsState.toggleShowArtistPhotos(enabled)
    }

    // Content and language settings functions
    fun updateContentLanguage(language: String) {
        SettingsState.updateContentLanguage(language)
    }

    fun updateContentCountry(country: String) {
        SettingsState.updateContentCountry(country)
    }

    fun updateAppLanguage(language: String) {
        SettingsState.updateAppLanguage(language)
    }

    // Artist page display settings functions
    fun toggleShowArtistDescription(enabled: Boolean) {
        SettingsState.toggleShowArtistDescription(enabled)
    }

    fun toggleShowArtistSubscriberCount(enabled: Boolean) {
        SettingsState.toggleShowArtistSubscriberCount(enabled)
    }

    fun toggleShowMonthlyListeners(enabled: Boolean) {
        SettingsState.toggleShowMonthlyListeners(enabled)
    }

    // Home page settings functions
    fun toggleRandomizeHomeOrder(enabled: Boolean) {
        SettingsState.toggleRandomizeHomeOrder(enabled)
    }

    fun updateTopListLength(size: Float) {
        SettingsState.updateTopListLength(size)
    }

    fun updateQuickPicksMode(mode: String) {
        SettingsState.updateQuickPicksMode(mode)
    }

    fun togglePauseListenHistory(enabled: Boolean) {
        SettingsState.togglePauseListenHistory(enabled)
    }

    fun togglePauseSearchHistory(enabled: Boolean) {
        SettingsState.togglePauseSearchHistory(enabled)
    }

    fun toggleSyncHistoryToYouTube(enabled: Boolean) {
        SettingsState.toggleSyncHistoryToYouTube(enabled)
    }

    fun updateHistoryDuration(duration: Float) {
        SettingsState.updateHistoryDuration(duration)
    }

    fun resetPlaybackTracking(songId: String) {
        PlayerState.currentPlaybackSongId = songId
        PlayerState.playbackStartTimeMs = 0L
        PlayerState.accumulatedPlayTimeMs = 0L
        PlayerState.isCurrentlyPlaying = false
        PlayerState.hasSyncedCurrentSongToYouTube = false
        stopYouTubeSyncMonitor()
    }

    fun startYouTubeSyncMonitor() {
        if (PlayerState.youtubeSyncJob?.isActive == true) return
        PlayerState.youtubeSyncJob =
            scope.launch {
                while (isActive) {
                    if (PlayerState.isCurrentlyPlaying && !PlayerState.hasSyncedCurrentSongToYouTube) {
                        trySyncCurrentSongToYouTube()
                    }
                    delay(PlayerState.YOUTUBE_SYNC_INTERVAL_MS)
                }
            }
    }

    fun stopYouTubeSyncMonitor() {
        PlayerState.youtubeSyncJob?.cancel()
        PlayerState.youtubeSyncJob = null
    }

    fun trySyncCurrentSongToYouTube() {
        val songId = PlayerState.currentPlaybackSongId ?: return
        val minDurationMs = (historyDuration * 1000).toLong()

        var totalPlayTime = PlayerState.accumulatedPlayTimeMs
        if (PlayerState.isCurrentlyPlaying) {
            val elapsed = System.currentTimeMillis() - PlayerState.playbackStartTimeMs
            totalPlayTime += elapsed.coerceAtLeast(0L)
        }
        if (totalPlayTime < minDurationMs) return
        if (!syncHistoryToYouTube) return

        scope.launch {
            try {
                val trackingUrl =
                    PlayerState.player.currentPlaybackResource?.playbackTrackingUrl
                        ?: GlobalYouTubeRepository.instance.getPlaybackTrackingUrl(songId)
                if (!trackingUrl.isNullOrBlank()) {
                    GlobalYouTubeRepository.instance.registerPlayback(trackingUrl)
                }
            } catch (_: Exception) {
            }
        }
        PlayerState.hasSyncedCurrentSongToYouTube = true
    }

    // Player Settings Functions
    fun updateAudioQuality(quality: String) {
        SettingsState.updateAudioQuality(quality)
    }

    fun toggleAudioOffload(enabled: Boolean) {
        SettingsState.toggleAudioOffload(enabled)
    }

    fun togglePersistentQueue(enabled: Boolean) {
        SettingsState.togglePersistentQueue(enabled)
    }

    fun togglePersistentShuffleAcrossQueues(enabled: Boolean) {
        SettingsState.togglePersistentShuffleAcrossQueues(enabled)
    }

    fun toggleRememberShuffleAndRepeat(enabled: Boolean) {
        SettingsState.toggleRememberShuffleAndRepeat(enabled)
    }

    fun toggleSwipeToSong(enabled: Boolean) {
        SettingsState.toggleSwipeToSong(enabled)
    }

    fun toggleSwipeToRemoveSong(enabled: Boolean) {
        SettingsState.toggleSwipeToRemoveSong(enabled)
    }

    fun toggleShowLyrics(enabled: Boolean) {
        SettingsState.toggleShowLyrics(enabled)
    }

    fun toggleSeekExtraSeconds(enabled: Boolean) {
        SettingsState.toggleSeekExtraSeconds(enabled)
    }

    fun togglePauseOnMute(enabled: Boolean) {
        SettingsState.togglePauseOnMute(enabled)
    }

    fun toggleResumeOnBluetoothConnect(enabled: Boolean) {
        SettingsState.toggleResumeOnBluetoothConnect(enabled)
    }

    fun toggleKeepScreenOn(enabled: Boolean) {
        SettingsState.toggleKeepScreenOn(enabled)
    }

    // Appearance Settings Functions
    fun toggleMiniPlayerOutline(enabled: Boolean) {
        SettingsState.toggleMiniPlayerOutline(enabled)
    }

    fun toggleSquigglySlider(enabled: Boolean) {
        SettingsState.toggleSquigglySlider(enabled)
    }

    // Privacy Settings Functions
    fun toggleDeveloperMode(enabled: Boolean) {
        SettingsState.toggleDeveloperMode(enabled)
    }

    // Integration Settings Functions
    fun toggleCheckForUpdates(enabled: Boolean) {
        SettingsState.toggleCheckForUpdates(enabled)
    }

    fun openUpdatePage() {
        try {
            Desktop.getDesktop().browse(URI("https://github.com/LampDelivery/Metrolist-Desktop/releases/latest"))
        } catch (_: Exception) {
        }
    }

    fun clearListenHistory() {
        scope.launch(Dispatchers.IO) {
            HistoryRepository.clearHistory()
            withContext(Dispatchers.Main) {
                PlayerState.historyEntries = emptyList()
                PlayerState.topSongs = emptyList()
            }
        }
    }


    fun updateDefaultOpenTab(tabId: String) {
        SettingsState.updateDefaultOpenTab(tabId)
    }

    fun toggleMiniplayerFocusMode() {
        SettingsState.updateMiniplayerFocusMode(!SettingsState.miniplayerFocusMode)
    }

    fun updateAuth(
        cookie: String,
        visitorData: String,
        dataSyncId: String,
    ) {
        AppSettings.settings.putString("COOKIES", cookie)
        AppSettings.settings.putString("VISITOR_DATA", visitorData)
        AppSettings.settings.putString("DATASYNC_ID", dataSyncId)

        GlobalYouTubeRepository.instance.setCookie(cookie)
        GlobalInnerTube.instance.visitorData = visitorData
        GlobalInnerTube.instance.dataSyncId = dataSyncId

        isSignedIn = true
        UiState.showSignIn = false
        fetchAccountInfo()
        fetchHomeData()
        fetchLibraryData()
    }

    fun loadSession() {
        val cookies = AppSettings.settings.getStringOrNull("COOKIES")
        val visitorData = AppSettings.settings.getStringOrNull("VISITOR_DATA")
        val dataSyncId = AppSettings.settings.getStringOrNull("DATASYNC_ID")

        GlobalInnerTube.instance.visitorData = visitorData
        GlobalInnerTube.instance.dataSyncId = dataSyncId

        if (cookies != null) {
            GlobalYouTubeRepository.instance.setCookie(cookies)
            isSignedIn = true
            profilePicUrl = AppSettings.settings.getStringOrNull("PFP_URL")
            fetchAccountInfo()
            fetchLibraryData()
        }

        // Always try to fetch home data (will use visitorData if not signed in)
        fetchHomeData()
    }

    fun fetchAccountInfo() {
        scope.launch {
            try {
                val info = GlobalYouTubeRepository.instance.getAccountInfo()
                if (info != null) {
                    profilePicUrl = info.thumbnailUrl
                    AppSettings.settings.putString("PFP_URL", info.thumbnailUrl ?: "")
                }
            } catch (_: Exception) {
            }
        }
    }

    fun fetchHomeData(params: String? = null) {
        HomeState.fetchHomeData(params)
    }

    fun toggleChip(chip: Chip?) {
        HomeState.toggleChip(chip)
    }


    fun fetchLibraryData() {
        HomeState.fetchLibraryData()
    }


    fun fetchPlaylistData(
        id: String,
        thumbnailHint: String? = null,
    ) {
        PlaylistAlbumState.fetchPlaylistData(id, thumbnailHint)
    }

    fun fetchAlbumData(id: String) {
        PlaylistAlbumState.fetchAlbumData(id)
    }

    fun signOut() {
        AppSettings.settings.remove("COOKIES")
        AppSettings.settings.remove("VISITOR_DATA")
        AppSettings.settings.remove("DATASYNC_ID")
        AppSettings.settings.remove("PFP_URL")
        isSignedIn = false
        GlobalYouTubeRepository.instance.setCookie(null)
        GlobalInnerTube.instance.visitorData = null
        GlobalInnerTube.instance.dataSyncId = null
        profilePicUrl = null
        HomeState.homePageData = HomePageData()
        HomeState.librarySections = emptyMap()
        HomeState.fetchHomeData() // Refresh home for guest
    }

    // Album playback method
    fun playAlbum(albumId: String) {
        PlaylistAlbumState.playAlbum(albumId)
    }

    // Home section configuration methods
    fun updateHomeSectionOrder(order: List<Int>) {
        SettingsState.updateHomeSectionOrder(order)
    }

    // Home section toggle methods
    fun toggleShowMixedForYou(enabled: Boolean) {
        SettingsState.toggleShowMixedForYou(enabled)
    }

    fun toggleShowListenAgain(enabled: Boolean) {
        SettingsState.toggleShowListenAgain(enabled)
    }

    fun toggleShowRecentlyPlayed(enabled: Boolean) {
        SettingsState.toggleShowRecentlyPlayed(enabled)
    }

    fun toggleShowQuickPicks(enabled: Boolean) {
        SettingsState.toggleShowQuickPicks(enabled)
    }

    fun toggleShowCharts(enabled: Boolean) {
        SettingsState.toggleShowCharts(enabled)
    }

    fun toggleShowNewReleases(enabled: Boolean) {
        SettingsState.toggleShowNewReleases(enabled)
    }

    fun toggleShowMadeForYou(enabled: Boolean) {
        SettingsState.toggleShowMadeForYou(enabled)
    }

    fun toggleShowSimilarTo(enabled: Boolean) {
        SettingsState.toggleShowSimilarTo(enabled)
    }

    fun toggleShowTrendingMusic(enabled: Boolean) {
        SettingsState.toggleShowTrendingMusic(enabled)
    }

    // Playlist visibility toggle methods (for future library customization)
    fun toggleShowLikedPlaylist(enabled: Boolean) {
        SettingsState.toggleShowLikedPlaylist(enabled)
    }

    fun toggleShowDownloadedPlaylist(enabled: Boolean) {
        SettingsState.toggleShowDownloadedPlaylist(enabled)
    }

    fun toggleShowTopPlaylist(enabled: Boolean) {
        SettingsState.toggleShowTopPlaylist(enabled)
    }

    fun toggleShowUploadedPlaylist(enabled: Boolean) {
        SettingsState.toggleShowUploadedPlaylist(enabled)
    }

    fun toggleShowCachedPlaylist(enabled: Boolean) {
        SettingsState.toggleShowCachedPlaylist(enabled)
    }

    // Album like functionality
    val likedAlbumsCache get() = PlaylistAlbumState.likedAlbumsCache

    fun isAlbumLiked(albumId: String): Boolean = PlaylistAlbumState.isAlbumLiked(albumId)

    fun toggleAlbumLike(album: AlbumItem) {
        PlaylistAlbumState.toggleAlbumLike(album)
    }

    fun getLikedAlbums(): List<AlbumItem> {
        return PlaylistAlbumState.getLikedAlbums()
    }
}
