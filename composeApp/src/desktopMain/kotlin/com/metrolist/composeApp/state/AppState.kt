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

    var isFloatingPlayer by mutableStateOf(AppSettings.settings.getBoolean("FLOATING_PLAYER", false))
    var sliderStyleState by mutableStateOf(
        runCatching {
            SliderStyle.valueOf(AppSettings.settings.getString("SLIDER_STYLE", SliderStyle.DEFAULT.name))
        }.getOrDefault(SliderStyle.DEFAULT),
    )
    var useRoundedRectPlayButton by mutableStateOf(AppSettings.settings.getBoolean("ROUNDED_RECT_PLAY_BUTTON", false))


    fun toggleSongCache(enabled: Boolean) {
        songCacheEnabled = enabled
        AppSettings.settings.putBoolean("SONG_CACHE_ENABLED", enabled)
    }


    var songCacheEnabled by mutableStateOf(AppSettings.settings.getBoolean("SONG_CACHE_ENABLED", true))

    // --- Material 3 Expressive Layout ---
    var appLayout by mutableStateOf(
        when (AppSettings.settings.getString("APP_LAYOUT", "EXPRESS")) {
            "COMFORTABLE" -> AppLayout.COMFORTABLE
            "FOCUSED" -> AppLayout.FOCUSED
            "DYNAMIC" -> AppLayout.DYNAMIC
            else -> AppLayout.EXPRESS
        },
    )

    fun updateAppLayout(layout: AppLayout) {
        appLayout = layout
        AppSettings.settings.putString("APP_LAYOUT", layout.name)
    }

    /** Animated album-color gradient layer (Compose) - disabled for now. */
    val useAnimatedAlbumGradient: Boolean = false

    /** Frosted / translucent chrome on sidebars & panels - disabled for now. */
    val useFrostedGlassChrome: Boolean = false

    /** Root shell [Surface] alpha - always solid without backdrop. */
    fun mainShellContentAlpha(): Float = 1f

    // Persistent side drawer toggle
    var persistentSideDrawer by mutableStateOf(AppSettings.settings.getBoolean("PERSISTENT_SIDE_DRAWER", false))

    fun togglePersistentSideDrawer(enabled: Boolean) {
        persistentSideDrawer = enabled
        AppSettings.settings.putBoolean("PERSISTENT_SIDE_DRAWER", enabled)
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
    var pureBlack by mutableStateOf(AppSettings.settings.getBoolean("PURE_BLACK", false))
    var autoNightMode by mutableStateOf(AppSettings.settings.getBoolean("AUTO_NIGHT_MODE", false))

    // Modern theme system (replaces pure black with proper dark/light/auto modes)
    private var _themeMode by mutableStateOf(
        when (AppSettings.settings.getString("THEME_MODE", "AUTO")) {
            "LIGHT" -> ThemeMode.LIGHT
            "DARK" -> ThemeMode.DARK
            "PURE_BLACK" -> ThemeMode.DARK
            else -> ThemeMode.AUTO
        },
    )

    // Set pureBlack based on saved theme mode
    init {
        if (AppSettings.settings.getString("THEME_MODE", "AUTO") == "PURE_BLACK") {
            pureBlack = true
        }
    }

    var themeMode: ThemeMode
        get() = _themeMode
        set(value) {
            _themeMode = value
            AppSettings.settings.putString("THEME_MODE", value.name)
            // Update pureBlack based on theme mode
            if (value == ThemeMode.PURE_BLACK) {
                pureBlack = true
            } else if (value == ThemeMode.DARK) {
                pureBlack = false
            }
        }
    var dynamicTheme by mutableStateOf(AppSettings.settings.getBoolean("DYNAMIC_THEME", true))
    var selectedThemeColor by mutableStateOf(
        AppSettings.settings.getLong("SELECTED_THEME_COLOR", DefaultThemeColor.value.toLong()),
    )

    // Appearance Settings
    var enableHighRefreshRate by mutableStateOf(AppSettings.settings.getBoolean("ENABLE_HIGH_REFRESH_RATE", true))
    var newMiniPlayerDesign by mutableStateOf(AppSettings.settings.getBoolean("NEW_MINI_PLAYER_DESIGN", true))
    var newPlayerDesign by mutableStateOf(AppSettings.settings.getBoolean("NEW_PLAYER_DESIGN", true))
    var hidePlayerThumbnail by mutableStateOf(AppSettings.settings.getBoolean("HIDE_PLAYER_THUMBNAIL", false))
    var cropAlbumArt by mutableStateOf(AppSettings.settings.getBoolean("CROP_ALBUM_ART", false))
    var playerBackgroundStyle: PlayerBackgroundStyle
        get() =
            PlayerBackgroundStyle.entries.getOrNull(AppSettings.settings.getInt("PLAYER_BACKGROUND_STYLE", 0))
                ?: PlayerBackgroundStyle.BLURRED_ARTWORK
        set(value) {
            AppSettings.settings.putInt("PLAYER_BACKGROUND_STYLE", value.ordinal)
        }
    var useLoginForBrowse by mutableStateOf(AppSettings.settings.getBoolean("USE_LOGIN_FOR_BROWSE", true))
    var ytmSync by mutableStateOf(AppSettings.settings.getBoolean("YTM_SYNC", true))

    // Content Settings
    var hideExplicit by mutableStateOf(AppSettings.settings.getBoolean("HIDE_EXPLICIT", false))
    var hideVideoSongs by mutableStateOf(AppSettings.settings.getBoolean("HIDE_VIDEO_SONGS", false))
    var showArtistPhotos by mutableStateOf(AppSettings.settings.getBoolean("SHOW_ARTIST_PHOTOS", true))

    // Library playlist visibility settings
    var showLikedPlaylist by mutableStateOf(AppSettings.settings.getBoolean("SHOW_LIKED_PLAYLIST", true))
    var showDownloadedPlaylist by mutableStateOf(AppSettings.settings.getBoolean("SHOW_DOWNLOADED_PLAYLIST", true))
    var showTopPlaylist by mutableStateOf(AppSettings.settings.getBoolean("SHOW_TOP_PLAYLIST", true))
    var showUploadedPlaylist by mutableStateOf(AppSettings.settings.getBoolean("SHOW_UPLOADED_PLAYLIST", true))
    var showCachedPlaylist by mutableStateOf(AppSettings.settings.getBoolean("SHOW_CACHED_PLAYLIST", true))

    // Home section configuration
    var homeSectionOrder by mutableStateOf(
        AppSettings.settings.getString("HOME_SECTION_ORDER", "")
            .split(",")
            .filter { it.isNotEmpty() }
            .map { it.toIntOrNull() ?: 0 },
    )

    // Dynamic section visibility - stores visibility by section title
    private val sectionVisibilityPrefs: Map<String, Boolean> =
        AppSettings.settings.getString("HOME_SECTION_VISIBILITY", "")
            .split(",")
            .filter { it.contains(":") }
            .associate<String, String, Boolean> { entry ->
                val parts = entry.split(":", limit = 2)
                parts[0] to (parts.getOrNull(1) == "true")
            }

    var homeSectionVisibility by mutableStateOf<MutableMap<String, Boolean>>(sectionVisibilityPrefs.toMutableMap())
    var showMixedForYou by mutableStateOf(AppSettings.settings.getBoolean("SHOW_MIXED_FOR_YOU", true))
    var showListenAgain by mutableStateOf(AppSettings.settings.getBoolean("SHOW_LISTEN_AGAIN", true))
    var showRecentlyPlayed by mutableStateOf(AppSettings.settings.getBoolean("SHOW_RECENTLY_PLAYED", true))
    var showQuickPicks by mutableStateOf(AppSettings.settings.getBoolean("SHOW_QUICK_PICKS", true))
    var showCharts by mutableStateOf(AppSettings.settings.getBoolean("SHOW_CHARTS", true))
    var showNewReleases by mutableStateOf(AppSettings.settings.getBoolean("SHOW_NEW_RELEASES", true))
    var showMadeForYou by mutableStateOf(AppSettings.settings.getBoolean("SHOW_MADE_FOR_YOU", true))
    var showSimilarTo by mutableStateOf(AppSettings.settings.getBoolean("SHOW_SIMILAR_TO", true))
    var showTrendingMusic by mutableStateOf(AppSettings.settings.getBoolean("SHOW_TRENDING_MUSIC", true))

    // Function to check if a home section should be shown based on its title
    fun shouldShowHomeSection(section: HomeSection): Boolean {
        // Use dynamic visibility settings, default to true for new sections
        return homeSectionVisibility.getOrDefault(section.title, true)
    }

    // Function to toggle section visibility dynamically
    fun toggleHomeSectionVisibility(
        sectionTitle: String,
        visible: Boolean,
    ) {
        homeSectionVisibility =
            homeSectionVisibility.toMutableMap().apply {
                this[sectionTitle] = visible
            }
        // Save to preferences
        val serialized = homeSectionVisibility.map { "${it.key}:${it.value}" }.joinToString(",")
        AppSettings.settings.putString("HOME_SECTION_VISIBILITY", serialized)
    }

    // Content and language settings
    var contentLanguage by mutableStateOf(AppSettings.settings.getString("CONTENT_LANGUAGE", "SYSTEM_DEFAULT"))
    var contentCountry by mutableStateOf(AppSettings.settings.getString("CONTENT_COUNTRY", "SYSTEM_DEFAULT"))
    var appLanguage by mutableStateOf(AppSettings.settings.getString("APP_LANGUAGE", "SYSTEM_DEFAULT"))

    // Artist page display settings
    var showArtistDescription by mutableStateOf(AppSettings.settings.getBoolean("SHOW_ARTIST_DESCRIPTION", true))
    var showArtistSubscriberCount by mutableStateOf(AppSettings.settings.getBoolean("SHOW_ARTIST_SUBSCRIBER_COUNT", true))
    var showMonthlyListeners by mutableStateOf(AppSettings.settings.getBoolean("SHOW_MONTHLY_LISTENERS", true))

    // Proxy settings
    var proxyEnabled by mutableStateOf(AppSettings.settings.getBoolean("PROXY_ENABLED", false))
    var proxyUrl by mutableStateOf(AppSettings.settings.getString("PROXY_URL", "host:port"))
    var proxyType by mutableStateOf(AppSettings.settings.getString("PROXY_TYPE", "HTTP"))
    var proxyUsername by mutableStateOf(AppSettings.settings.getString("PROXY_USERNAME", "username"))
    var proxyPassword by mutableStateOf(AppSettings.settings.getString("PROXY_PASSWORD", "password"))

    // Home page settings
    var randomizeHomeOrder by mutableStateOf(AppSettings.settings.getBoolean("RANDOMIZE_HOME_ORDER", true))
    var topListLength by mutableStateOf(AppSettings.settings.getString("TOP_SIZE", "50").toFloatOrNull() ?: 50f)
    var quickPicksMode by mutableStateOf(AppSettings.settings.getString("QUICK_PICKS_MODE", "QUICK_PICKS"))

    // Player Settings
    var audioQuality by mutableStateOf(AppSettings.settings.getString("AUDIO_QUALITY", "AUTO"))
    var audioOffload by mutableStateOf(AppSettings.settings.getBoolean("AUDIO_OFFLOAD", false))
    var seekExtraSeconds by mutableStateOf(AppSettings.settings.getBoolean("SEEK_EXTRA_SECONDS", false))
    var pauseOnMute by mutableStateOf(AppSettings.settings.getBoolean("PAUSE_ON_MUTE", false))
    var resumeOnBluetoothConnect by mutableStateOf(AppSettings.settings.getBoolean("RESUME_ON_BLUETOOTH_CONNECT", false))
    var keepScreenOn by mutableStateOf(AppSettings.settings.getBoolean("KEEP_SCREEN_ON", false))

    // Appearance Settings
    var miniPlayerOutline by mutableStateOf(AppSettings.settings.getBoolean("MINI_PLAYER_OUTLINE", false))
    var squigglySlider by mutableStateOf(AppSettings.settings.getBoolean("SQUIGGLY_SLIDER", false))
    var sliderStyle by mutableStateOf(SliderStyle.valueOf(AppSettings.settings.getString("SLIDER_STYLE", "DEFAULT")))

    // Developer & Updates
    var developerMode by mutableStateOf(AppSettings.settings.getBoolean("DEVELOPER_MODE", false))
    var checkForUpdates by mutableStateOf(AppSettings.settings.getBoolean("CHECK_FOR_UPDATES", true))

    // UI Navigation States

    // Player Behavior Settings
    var persistentQueue by mutableStateOf(AppSettings.settings.getBoolean("PERSISTENT_QUEUE", true))
    var persistentShuffleAcrossQueues by mutableStateOf(AppSettings.settings.getBoolean("PERSISTENT_SHUFFLE_ACROSS_QUEUES", false))
    var rememberShuffleAndRepeat by mutableStateOf(AppSettings.settings.getBoolean("REMEMBER_SHUFFLE_AND_REPEAT", false))
    var swipeToSong by mutableStateOf(AppSettings.settings.getBoolean("SWIPE_TO_SONG", false))
    var swipeToRemoveSong by mutableStateOf(AppSettings.settings.getBoolean("SWIPE_TO_REMOVE_SONG", false))
    var showLyrics by mutableStateOf(AppSettings.settings.getBoolean("SHOW_LYRICS", false))

    // Lyrics Animation Settings (matching Android app)
    var lyricsAnimationStyle by mutableStateOf(
        AppSettings.settings.getString("LYRICS_ANIMATION_STYLE", "APPLE"),
    )
    var lyricsGlowEffect by mutableStateOf(AppSettings.settings.getBoolean("LYRICS_GLOW_EFFECT", false))
    var lyricsTextSize by mutableStateOf(AppSettings.settings.getFloat("LYRICS_TEXT_SIZE", 24f).takeIf { it > 0 } ?: 24f)
    var lyricsLineSpacing by mutableStateOf(AppSettings.settings.getFloat("LYRICS_LINE_SPACING", 1.3f).takeIf { it > 0 } ?: 1.3f)
    var lyricsClickToSeek by mutableStateOf(AppSettings.settings.getBoolean("LYRICS_CLICK_TO_SEEK", true))

    fun updateLyricsAnimationStyle(style: String) {
        lyricsAnimationStyle = style
        AppSettings.settings.putString("LYRICS_ANIMATION_STYLE", style)
    }

    fun updateLyricsGlowEffect(enabled: Boolean) {
        lyricsGlowEffect = enabled
        AppSettings.settings.putBoolean("LYRICS_GLOW_EFFECT", enabled)
    }

    fun updateLyricsTextSize(size: Float) {
        lyricsTextSize = size
        AppSettings.settings.putFloat("LYRICS_TEXT_SIZE", size)
    }

    fun updateLyricsLineSpacing(spacing: Float) {
        lyricsLineSpacing = spacing
        AppSettings.settings.putFloat("LYRICS_LINE_SPACING", spacing)
    }

    // Integration Settings
    var lastFmUsername by mutableStateOf(AppSettings.settings.getString("LASTFM_USERNAME", ""))

    // Privacy Settings
    var pauseListenHistory by mutableStateOf(AppSettings.settings.getBoolean("PAUSE_LISTEN_HISTORY", false))
    var pauseSearchHistory by mutableStateOf(AppSettings.settings.getBoolean("PAUSE_SEARCH_HISTORY", false))
    var syncHistoryToYouTube by mutableStateOf(AppSettings.settings.getBoolean("SYNC_HISTORY_TO_YOUTUBE", false))
    var historyDuration by mutableStateOf(AppSettings.settings.getFloat("HISTORY_DURATION", 30f))

    // Default open tab (nav item ID)
    var defaultOpenTab by mutableStateOf(AppSettings.settings.getString("DEFAULT_OPEN_TAB", "home"))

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
        isFloatingPlayer = enabled
        AppSettings.settings.putBoolean("FLOATING_PLAYER", enabled)
    }

    fun updateSliderStyle(style: SliderStyle) {
        sliderStyle = style
        sliderStyleState = style
        AppSettings.settings.putString("SLIDER_STYLE", style.name)
    }

    fun toggleRoundedRectPlayButton(enabled: Boolean) {
        useRoundedRectPlayButton = enabled
        AppSettings.settings.putBoolean("ROUNDED_RECT_PLAY_BUTTON", enabled)
    }


    fun togglePureBlack(enabled: Boolean) {
        pureBlack = enabled
        AppSettings.settings.putBoolean("PURE_BLACK", enabled)
        // Update theme mode based on pure black setting
        if (enabled) {
            _themeMode = ThemeMode.DARK
            AppSettings.settings.putString("THEME_MODE", "PURE_BLACK")
        } else if (themeMode == ThemeMode.DARK) {
            _themeMode = ThemeMode.DARK
            AppSettings.settings.putString("THEME_MODE", "DARK")
        }
    }

    fun toggleAutoNightMode(enabled: Boolean) {
        autoNightMode = enabled
        AppSettings.settings.putBoolean("AUTO_NIGHT_MODE", enabled)
        // Immediately apply to the current track using seed color luma as a proxy
        if (enabled) {
            val luma = 0.299f * UiState.seedColor.red + 0.587f * UiState.seedColor.green + 0.114f * UiState.seedColor.blue
            pureBlack = luma <= 0.3f
        }
    }

    /** Called after each track's album art is decoded; no-op when autoNightMode is off. */
    fun applyAutoNightMode(isBright: Boolean) {
        if (autoNightMode) pureBlack = !isBright
    }


    // Modern theme system functions

    fun toggleDynamicTheme(enabled: Boolean) {
        dynamicTheme = enabled
        AppSettings.settings.putBoolean("DYNAMIC_THEME", enabled)
    }

    // Appearance Settings Functions
    fun toggleHighRefreshRate(enabled: Boolean) {
        enableHighRefreshRate = enabled
        AppSettings.settings.putBoolean("ENABLE_HIGH_REFRESH_RATE", enabled)
    }

    fun toggleNewMiniPlayerDesign(enabled: Boolean) {
        newMiniPlayerDesign = enabled
        AppSettings.settings.putBoolean("NEW_MINI_PLAYER_DESIGN", enabled)
    }

    fun toggleNewPlayerDesign(enabled: Boolean) {
        newPlayerDesign = enabled
        AppSettings.settings.putBoolean("NEW_PLAYER_DESIGN", enabled)
    }

    fun toggleHidePlayerThumbnail(enabled: Boolean) {
        hidePlayerThumbnail = enabled
        AppSettings.settings.putBoolean("HIDE_PLAYER_THUMBNAIL", enabled)
    }

    fun toggleCropAlbumArt(enabled: Boolean) {
        cropAlbumArt = enabled
        AppSettings.settings.putBoolean("CROP_ALBUM_ART", enabled)
    }

    fun toggleUseLoginForBrowse(enabled: Boolean) {
        useLoginForBrowse = enabled
        AppSettings.settings.putBoolean("USE_LOGIN_FOR_BROWSE", enabled)
    }

    fun toggleYtmSync(enabled: Boolean) {
        ytmSync = enabled
        AppSettings.settings.putBoolean("YTM_SYNC", enabled)
    }

    fun setSelectedThemeColor(color: ULong) {
        selectedThemeColor = color.toLong()
        AppSettings.settings.putLong("SELECTED_THEME_COLOR", color.toLong())
        if (!dynamicTheme) {
            // Update seed color when not using dynamic theme
            UiState.seedColor = Color(color)
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        themeMode = mode
    }

    fun updateThemeColor(color: Long) {
        selectedThemeColor = color
        AppSettings.settings.putLong("SELECTED_THEME_COLOR", color)
        if (!dynamicTheme) {
            UiState.seedColor = Color(color.toULong())
        }
    }

    fun getCurrentThemeIsDark(): Boolean =
        when (themeMode) {
            ThemeMode.LIGHT -> {
                false
            }

            ThemeMode.DARK -> {
                true
            }

            ThemeMode.PURE_BLACK -> {
                true
            }

            ThemeMode.AUTO -> {
                // Check system dark mode (Windows registry or JavaFX preference)
                try {
                    val osName = System.getProperty("os.name").lowercase()
                    when {
                        osName.contains("windows") -> {
                            // Check Windows registry for dark mode
                            val process =
                                ProcessBuilder(
                                    "reg",
                                    "query",
                                    "HKEY_CURRENT_USER\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                                    "/v",
                                    "AppsUseLightTheme",
                                ).start()
                            val output = process.inputStream.readBytes().toString(Charsets.UTF_8)
                            process.waitFor()
                            // AppsUseLightTheme: 0 = dark, 1 = light
                            !output.contains("0x1")
                        }

                        osName.contains("mac") -> {
                            // Check macOS system preference
                            val process = ProcessBuilder("defaults", "read", "-g", "AppleInterfaceStyle").start()
                            val output = process.inputStream.readBytes().toString(Charsets.UTF_8)
                            process.waitFor()
                            output.trim().lowercase() == "dark"
                        }

                        else -> {
                            // Linux/other: fallback to current pure black setting
                            pureBlack
                        }
                    }
                } catch (_: Exception) {
                    // Fallback to current pure black setting if detection fails
                    pureBlack
                }
            }
        }

    fun toggleHideExplicit(enabled: Boolean) {
        hideExplicit = enabled
        AppSettings.settings.putBoolean("HIDE_EXPLICIT", enabled)
    }

    fun toggleHideVideoSongs(enabled: Boolean) {
        hideVideoSongs = enabled
        AppSettings.settings.putBoolean("HIDE_VIDEO_SONGS", enabled)
    }

    fun toggleShowArtistPhotos(enabled: Boolean) {
        showArtistPhotos = enabled
        AppSettings.settings.putBoolean("SHOW_ARTIST_PHOTOS", enabled)
    }

    // Content and language settings functions
    fun updateContentLanguage(language: String) {
        contentLanguage = language
        AppSettings.settings.putString("CONTENT_LANGUAGE", language)
    }

    fun updateContentCountry(country: String) {
        contentCountry = country
        AppSettings.settings.putString("CONTENT_COUNTRY", country)
    }

    fun updateAppLanguage(language: String) {
        appLanguage = language
        AppSettings.settings.putString("APP_LANGUAGE", language)
    }

    // Artist page display settings functions
    fun toggleShowArtistDescription(enabled: Boolean) {
        showArtistDescription = enabled
        AppSettings.settings.putBoolean("SHOW_ARTIST_DESCRIPTION", enabled)
    }

    fun toggleShowArtistSubscriberCount(enabled: Boolean) {
        showArtistSubscriberCount = enabled
        AppSettings.settings.putBoolean("SHOW_ARTIST_SUBSCRIBER_COUNT", enabled)
    }

    fun toggleShowMonthlyListeners(enabled: Boolean) {
        showMonthlyListeners = enabled
        AppSettings.settings.putBoolean("SHOW_MONTHLY_LISTENERS", enabled)
    }

    // Home page settings functions
    fun toggleRandomizeHomeOrder(enabled: Boolean) {
        randomizeHomeOrder = enabled
        AppSettings.settings.putBoolean("RANDOMIZE_HOME_ORDER", enabled)
    }

    fun updateTopListLength(size: Float) {
        topListLength = size
        AppSettings.settings.putString("TOP_SIZE", size.toInt().toString())
    }

    fun updateQuickPicksMode(mode: String) {
        quickPicksMode = mode
        AppSettings.settings.putString("QUICK_PICKS_MODE", mode)
    }

    fun togglePauseListenHistory(enabled: Boolean) {
        pauseListenHistory = enabled
        AppSettings.settings.putBoolean("PAUSE_LISTEN_HISTORY", enabled)
    }

    fun togglePauseSearchHistory(enabled: Boolean) {
        pauseSearchHistory = enabled
        AppSettings.settings.putBoolean("PAUSE_SEARCH_HISTORY", enabled)
    }

    fun toggleSyncHistoryToYouTube(enabled: Boolean) {
        syncHistoryToYouTube = enabled
        AppSettings.settings.putBoolean("SYNC_HISTORY_TO_YOUTUBE", enabled)
    }

    fun updateHistoryDuration(duration: Float) {
        historyDuration = duration
        AppSettings.settings.putFloat("HISTORY_DURATION", duration)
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
        audioQuality = quality
        AppSettings.settings.putString("AUDIO_QUALITY", quality)
    }

    fun toggleAudioOffload(enabled: Boolean) {
        audioOffload = enabled
        AppSettings.settings.putBoolean("AUDIO_OFFLOAD", enabled)
    }

    fun togglePersistentQueue(enabled: Boolean) {
        persistentQueue = enabled
        AppSettings.settings.putBoolean("PERSISTENT_QUEUE", enabled)
    }

    fun togglePersistentShuffleAcrossQueues(enabled: Boolean) {
        persistentShuffleAcrossQueues = enabled
        AppSettings.settings.putBoolean("PERSISTENT_SHUFFLE_ACROSS_QUEUES", enabled)
    }

    fun toggleRememberShuffleAndRepeat(enabled: Boolean) {
        rememberShuffleAndRepeat = enabled
        AppSettings.settings.putBoolean("REMEMBER_SHUFFLE_AND_REPEAT", enabled)
    }

    fun toggleSwipeToSong(enabled: Boolean) {
        swipeToSong = enabled
        AppSettings.settings.putBoolean("SWIPE_TO_SONG", enabled)
    }

    fun toggleSwipeToRemoveSong(enabled: Boolean) {
        swipeToRemoveSong = enabled
        AppSettings.settings.putBoolean("SWIPE_TO_REMOVE_SONG", enabled)
    }

    fun toggleShowLyrics(enabled: Boolean) {
        showLyrics = enabled
        AppSettings.settings.putBoolean("SHOW_LYRICS", enabled)
    }

    fun toggleSeekExtraSeconds(enabled: Boolean) {
        seekExtraSeconds = enabled
        AppSettings.settings.putBoolean("SEEK_EXTRA_SECONDS", enabled)
    }

    fun togglePauseOnMute(enabled: Boolean) {
        pauseOnMute = enabled
        AppSettings.settings.putBoolean("PAUSE_ON_MUTE", enabled)
    }

    fun toggleResumeOnBluetoothConnect(enabled: Boolean) {
        resumeOnBluetoothConnect = enabled
        AppSettings.settings.putBoolean("RESUME_ON_BLUETOOTH_CONNECT", enabled)
    }

    fun toggleKeepScreenOn(enabled: Boolean) {
        keepScreenOn = enabled
        AppSettings.settings.putBoolean("KEEP_SCREEN_ON", enabled)
    }

    // Appearance Settings Functions
    fun toggleMiniPlayerOutline(enabled: Boolean) {
        miniPlayerOutline = enabled
        AppSettings.settings.putBoolean("MINI_PLAYER_OUTLINE", enabled)
    }

    fun toggleSquigglySlider(enabled: Boolean) {
        squigglySlider = enabled
        AppSettings.settings.putBoolean("SQUIGGLY_SLIDER", enabled)
    }

    // Privacy Settings Functions
    fun toggleDeveloperMode(enabled: Boolean) {
        developerMode = enabled
        AppSettings.settings.putBoolean("DEVELOPER_MODE", enabled)
    }

    // Integration Settings Functions
    fun toggleCheckForUpdates(enabled: Boolean) {
        checkForUpdates = enabled
        AppSettings.settings.putBoolean("CHECK_FOR_UPDATES", enabled)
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
        defaultOpenTab = tabId
        AppSettings.settings.putString("DEFAULT_OPEN_TAB", tabId)
    }

    fun toggleMiniplayerFocusMode() {
        PlayerState.miniplayerFocusMode = !PlayerState.miniplayerFocusMode
        AppSettings.settings.putBoolean("MINIPLAYER_FOCUS_MODE", PlayerState.miniplayerFocusMode)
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
        homeSectionOrder = order
        AppSettings.settings.putString("HOME_SECTION_ORDER", order.joinToString(","))
    }

    // Home section toggle methods
    fun toggleShowMixedForYou(enabled: Boolean) {
        showMixedForYou = enabled
        AppSettings.settings.putBoolean("SHOW_MIXED_FOR_YOU", enabled)
    }

    fun toggleShowListenAgain(enabled: Boolean) {
        showListenAgain = enabled
        AppSettings.settings.putBoolean("SHOW_LISTEN_AGAIN", enabled)
    }

    fun toggleShowRecentlyPlayed(enabled: Boolean) {
        showRecentlyPlayed = enabled
        AppSettings.settings.putBoolean("SHOW_RECENTLY_PLAYED", enabled)
    }

    fun toggleShowQuickPicks(enabled: Boolean) {
        showQuickPicks = enabled
        AppSettings.settings.putBoolean("SHOW_QUICK_PICKS", enabled)
    }

    fun toggleShowCharts(enabled: Boolean) {
        showCharts = enabled
        AppSettings.settings.putBoolean("SHOW_CHARTS", enabled)
    }

    fun toggleShowNewReleases(enabled: Boolean) {
        showNewReleases = enabled
        AppSettings.settings.putBoolean("SHOW_NEW_RELEASES", enabled)
    }

    fun toggleShowMadeForYou(enabled: Boolean) {
        showMadeForYou = enabled
        AppSettings.settings.putBoolean("SHOW_MADE_FOR_YOU", enabled)
    }

    fun toggleShowSimilarTo(enabled: Boolean) {
        showSimilarTo = enabled
        AppSettings.settings.putBoolean("SHOW_SIMILAR_TO", enabled)
    }

    fun toggleShowTrendingMusic(enabled: Boolean) {
        showTrendingMusic = enabled
        AppSettings.settings.putBoolean("SHOW_TRENDING_MUSIC", enabled)
    }

    // Playlist visibility toggle methods (for future library customization)
    fun toggleShowLikedPlaylist(enabled: Boolean) {
        showLikedPlaylist = enabled
        AppSettings.settings.putBoolean("SHOW_LIKED_PLAYLIST", enabled)
    }

    fun toggleShowDownloadedPlaylist(enabled: Boolean) {
        showDownloadedPlaylist = enabled
        AppSettings.settings.putBoolean("SHOW_DOWNLOADED_PLAYLIST", enabled)
    }

    fun toggleShowTopPlaylist(enabled: Boolean) {
        showTopPlaylist = enabled
        AppSettings.settings.putBoolean("SHOW_TOP_PLAYLIST", enabled)
    }

    fun toggleShowUploadedPlaylist(enabled: Boolean) {
        showUploadedPlaylist = enabled
        AppSettings.settings.putBoolean("SHOW_UPLOADED_PLAYLIST", enabled)
    }

    fun toggleShowCachedPlaylist(enabled: Boolean) {
        showCachedPlaylist = enabled
        AppSettings.settings.putBoolean("SHOW_CACHED_PLAYLIST", enabled)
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
