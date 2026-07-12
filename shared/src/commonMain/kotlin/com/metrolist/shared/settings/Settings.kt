/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.settings

import com.russhwolf.settings.Settings as KmpSettings
import com.metrolist.shared.constants.AndroidMiniPlayerVisibleKey
import com.metrolist.shared.constants.AndroidAutoPinnedPlaylistPlaybackModeKey
import com.metrolist.shared.constants.AndroidAutoPinnedPlaylistsJsonKey
import com.metrolist.shared.constants.AppIconKey
import com.metrolist.shared.constants.EnableHighRefreshRateKey
import com.metrolist.shared.constants.GitHubNTransformEnabledKey
import com.metrolist.shared.constants.GitHubNTransformConfigUrlKey
import com.metrolist.shared.constants.PlayerConfigRemoteSourceUrlKey
import com.metrolist.shared.constants.PromptContinuePlaybackKey
import com.metrolist.shared.constants.PendingContinuePlaybackKey
import com.metrolist.shared.constants.QueuedYouTubeHistoryJsonKey
import com.metrolist.shared.constants.RecentPlayedSearchSongsJsonKey
import com.metrolist.shared.constants.SlimNavBarKey
import com.metrolist.shared.constants.SwipeToRemoveSongKey
import com.metrolist.shared.constants.SwipeToSongKey
import com.metrolist.shared.constants.UseColorfulIconsKey
import com.metrolist.shared.constants.VoiceSearchEnabledKey

/**
 * Central settings manager for Metrolist.
 * Handles persistence and reactivity for all user preferences.
 */
class Settings(settings: KmpSettings) : BasePreferenceManager(settings) {
    // --- Account & Session ---
    var visitorData by preference("")
    var dataSyncId by preference("")
    var innerTubeAuthUser by preference("0")
    var accountName by preference("")
    var accountEmail by preference("")
    var accountChannelHandle by preference("")
    var accountThumbnail by preference("")
    var useLoginForBrowse by preference(false)

    // --- Localization & Content ---
    var contentLanguage by preference("en")
    var contentCountry by preference("US")
    var hideExplicit by preference(false)
    var hideVideoSongs by preference(false)
    var randomizeHomeOrder by preference(false)

    // --- Appearance & Theme ---
    var dynamicTheme by preference(true)
    var themeMode by preference(ThemeMode.AUTO)
    var selectedThemeColor by preference(0L)
    var themePaletteStyle by preference(ThemePaletteStyle.TONAL_SPOT)
    var pureBlack by preference(false)

    var appFont by preference(FontOption.SYSTEM)
    var useGoogleSans by preference(false)
    var animatedGradient by preference(true)
    var enableHighRefreshRate by preference(EnableHighRefreshRateKey.name, false)
    var appIcon by preference(AppIconKey.name, "ORIGINAL")
    var enableHapticFeedback by preference(true)

    // --- Player UI & Design ---
    var appLayout by preference(AppLayout.EXPRESS)
    var newPlayerDesign by preference(true)
    var showMiniplayer by preference(false)
    var androidMiniPlayerVisible by preference(AndroidMiniPlayerVisibleKey.name, true)
    var miniplayerFocusMode by preference(false)
    var miniPlayerBackgroundStyle by preference("DEFAULT")
    var playerThumbnailStyle by preference(PlayerThumbnailStyle.COMPACT)
    var playerBackgroundStyle by preference(PlayerBackgroundStyle.BLURRED_ARTWORK)
    var sliderStyle by preference(SliderStyle.DEFAULT)
    var useRoundedRectPlayButton by preference(false)
    var hidePlayerThumbnail by preference(false)
    var cropAlbumArt by preference(false)
    var swapPlayerControls by preference(false)
    var immersivePlayer by preference(false)
    var isExpanded by preference(false)
    var slimNavBar by preference(SlimNavBarKey.name, false)
    var floatingSearch by preference(false)
    var voiceSearchEnabled by preference(VoiceSearchEnabledKey.name, true)

    // --- Playback ---
    var audioQuality by preference("AUTO")
    var audioNormalization by preference(false)
    var audioOffload by preference(false)
    var volume by preference(0.7f)
    var previousVolume by preference(0.7f)
    var persistentQueue by preference(true)
    var persistentPlaybackState by preference("")
    var promptContinuePlayback by preference(PromptContinuePlaybackKey.name, false)
    var pendingContinuePlayback by preference(PendingContinuePlaybackKey.name, false)
    var persistentShuffleAcrossQueues by preference(false)
    var rememberShuffleAndRepeat by preference(true)
    var shuffleEnabled by preference(false)
    var androidAutoPinnedPlaylistsJson by preference(AndroidAutoPinnedPlaylistsJsonKey.name, "[]")
    var androidAutoPinnedPlaylistPlaybackMode by preference(
        AndroidAutoPinnedPlaylistPlaybackModeKey.name,
        AutomotivePinnedPlaylistPlaybackMode.IN_ORDER,
    )
    var crossfadeEnabled by preference(false)
    var crossfadeDuration by preference(0f)
    var crossfadeGapless by preference(true)
    var skipSilence by preference(false)
    var skipSilenceInstant by preference(false)
    var autoSkipNextOnError by preference(false)
    var seekExtraSeconds by preference(false)
    var pauseOnMute by preference(false)
    var resumeOnBluetoothConnect by preference(false)
    var stopMusicOnTaskClear by preference(false)
    var githubNTransformEnabled by preference(GitHubNTransformEnabledKey.name, true)
    var githubNTransformConfigUrl by preference(
        GitHubNTransformConfigUrlKey.name,
        DEFAULT_FARADAY_PLAYER_CONFIG_URL,
    )

    // --- Lyrics ---
    var showLyrics by preference(true)
    var lyricsAnimationStyle by preference("APPLE")
    var lyricsGlowEffect by preference(false)
    var lyricsTextSize by preference(36f)
    var lyricsLineSpacing by preference(1.3f)
    var lyricsClickToSeek by preference(true)
    /** LEFT, CENTER, or RIGHT */
    var lyricsTextPosition by preference("CENTER")
    var lyricsAutoScroll by preference(true)
    var lyricsProviderOrder by preference("BETTERLYRICS,UNISON,LRCLIB,KUGOU,PAXSENIX,LYRICSPLUS")
    var lyricsEnabledProviders by preference("BETTERLYRICS,UNISON,LRCLIB,KUGOU,PAXSENIX,LYRICSPLUS")
    var lyricsAiTranslationEnabled by preference(false)
    var lyricsAiProvider by preference("OpenRouter")
    var lyricsAiApiKey by preference("")
    var lyricsAiBaseUrl by preference("https://openrouter.ai/api/v1/chat/completions")
    var lyricsAiModel by preference("google/gemini-2.5-flash-lite")
    var lyricsAiDetectorModel by preference("google/gemini-2.5-flash-lite")
    var lyricsAiTargetLanguage by preference("en")
    var lyricsAiTranslationMode by preference("Literal")
    var lyricsAiActivationMode by preference("Automatic")
    var lyricsAiSystemPrompt by preference("")
    var lyricsDeepLApiKey by preference("")
    var lyricsDeepLFormality by preference("default")
    var lyricsRomanizationEnabled by preference(false)
    var lyricsRomanizeAsMain by preference(false)
    var lyricsRomanizeCyrillicByLine by preference(false)
    var lyricsRomanizeLanguages by preference("Japanese:true,Korean:true,Chinese:true,Hindi:true,Punjabi:true,Russian:true,Ukrainian:true,Serbian:true,Bulgarian:true,Belarusian:true,Kyrgyz:true,Macedonian:true")
    /** When true, dual-vocal lyrics use alternating sides (e.g. v1 left, v2 right). When false, both follow [lyricsTextPosition]. */
    var respectAgentPositioning by preference(true)
    /** When true, status bars are hidden while lyrics fullscreen is active in the player. */
    var lyricsHideStatusBarInFullscreen by preference(false)

    // --- Library & History ---
    var pauseListenHistory by preference(false)
    var pauseSearchHistory by preference(false)
    var searchHistory by preference("")
    var recentPlayedSearchSongsJson by preference(RecentPlayedSearchSongsJsonKey.name, "")
    var historyDuration by preference(30f)
    var ytmSync by preference(true)
    var queueYouTubeHistoryWhenOffline by preference(false)
    var queuedYouTubeHistoryJson by preference(QueuedYouTubeHistoryJsonKey.name, "")
    var defaultOpenTab by preference("HOME")
    var defaultLibraryChip by preference("LIBRARY")
    var topListLength by preference(50f)
    var quickPicksMode by preference("QUICK_PICKS")

    // --- Visibility Toggles ---
    var showArtistPhotos by preference(true)
    var showArtistDescription by preference(true)
    var showArtistSubscriberCount by preference(true)
    var showMonthlyListeners by preference(true)
    var showLikedPlaylist by preference(true)
    var showDownloadedPlaylist by preference(true)
    var showTopPlaylist by preference(true)
    var showUploadedPlaylist by preference(true)
    var showCachedPlaylist by preference(true)

    // --- Cache & Storage ---
    var songCacheEnabled by preference(true)
    var maxSongCacheSize by preference(1024)
    var maxImageCacheSize by preference(512)
    var audioCacheLocation by preference("INTERNAL")
    var downloadLocation by preference("INTERNAL")
    var autoDownloadOnLike by preference(false)

    // --- System & Integrations ---
    var checkForUpdates by preference(true)
    var updateNotifications by preference(true)
    var lastUpdateCheckTimestamp by preference(0L)
    var lastUpdateCheckAttemptTimestamp by preference(0L)
    var lastRunAppVersion by preference("")
    var cachedAvailableUpdateJson by preference("")
    var cachedUpdateReleasesJson by preference("")
    var updateCacheSource by preference("")
    var updatePromptVersion by preference("")
    var launchesSinceUpdatePrompt by preference(0)
    var lastNotifiedUpdateVersion by preference("")
    var pendingUpdateReleaseJson by preference("")
    var enableLogging by preference(false)
    var blockScreenshots by preference(false)
    var keepScreenOn by preference(false)
    var enableDiscordIntegration by preference(false)
    var discordRpcShowIdle by preference(true)
    var discordRpcUseDetails by preference(true)
    var discordRpcShowButtons by preference(true)
    var discordRpcAppId by preference("")
    var discordRpcActivityType by preference("LISTENING")
    var discordRpcButton1Text by preference("Listen on YouTube Music")
    var discordRpcButton2Text by preference("Visit Metrolist")
    var discordRpcButton1Url by preference("https://music.youtube.com/watch?v={video_id}")
    var discordRpcButton2Url by preference("https://github.com/MetrolistGroup/Metrolist")
    var discordRpcShowArtistIcon by preference(true)
    var discordRpcButton1Visible by preference(true)
    var discordRpcButton2Visible by preference(true)
    var discordAdvancedMode by preference(false)
    var discordActivityType by preference("2")
    var discordActivityName by preference("")
    var discordStateTemplate by preference("{artist.name}")
    var discordDetailsTemplate by preference("{song.name}")
    var discordButton1Enabled by preference(true)
    var discordButton1Text by preference("Listen on YouTube Music")
    var discordButton1Url by preference("{song.url}")
    var discordButton2Enabled by preference(true)
    var discordButton2Text by preference("Visit Metrolist")
    var discordButton2Url by preference("https://github.com/MetrolistGroup/Metrolist")
    var discordUsername by preference("")
    var discordName by preference("")
    var discordAvatar by preference("")
    var lastFmUsername by preference("")
    var lastFmSession by preference("")
    var lastFmEnabled by preference(true)
    var lastFmUseNowPlaying by preference(true)
    var lastFmDelayPercent by preference(0.5f)
    var lastFmMinDuration by preference(30)
    var lastFmMaxDelay by preference(180)
    var lastFmPhotoAutoCycle by preference(false)
    var lastFmPhotoCycleInterval by preference(6f)
    var systemInDarkTheme by preference(false)
    var enableGoogleCast by preference(false)
    var listenTogetherDesktopSession by preference("")
    var listenTogetherUsername by preference("")
    var listenTogetherServerUrl by preference("wss://metroserverx.meowery.eu/ws")
    var listenTogetherCustomServers by preference("")
    var listenTogetherAutoApproveJoinRequests by preference(false)
    var listenTogetherAutoApproveSongSuggestions by preference(false)
    var listenTogetherSyncHostVolume by preference(true)
    var listenTogetherBlockedUsers by preference("")
    var listenTogetherPairedRoomCode by preference("")
    var listenTogetherAutoJoinPairedRoom by preference(false)

    // --- Feature Specific ---
    var swipeThumbnail by preference(false)
    var swipeSensitivity by preference(73f)
    var swipeToSong by preference(SwipeToSongKey.name, false)
    var swipeToRemoveSong by preference(SwipeToRemoveSongKey.name, false)
    var autoLoadMore by preference(true)
    var disableLoadMoreWhenRepeatAll by preference(false)
    var similarContent by preference(true)
    var shufflePlaylistFirst by preference(false)
    var preventDuplicateTracksInQueue by preference(false)
    var innerTubeCookie by preference("")
    var isQueueLocked by preference(true)
    var playerConfigRemoteJson by preference("")
    var playerConfigRemoteFetchedAt by preference(0L)
    var playerConfigRemoteSourceUrl by preference(PlayerConfigRemoteSourceUrlKey.name, "")

    // --- Apple Music Artwork ---
    var enableAppleMusicArtwork by preference(false)
    var appleMusicArtworkCacheJson by preference("{}")

    // --- Animated Covers ---
    var enableAnimatedCovers by preference(false)
    var animatedCoverResolution by preference(AnimatedCoverResolution.MEDIUM_720)
    var animatedCoverCacheSize by preference(1024)
    var animatedCoverCacheJson by preference("{}")

    // --- Library ---
    var libraryViewType by preference(LibraryViewType.LIST)
    var librarySortMode by preference(LibrarySortMode.RECENTS)
    var editPlaylistViewType by preference(LibraryViewType.LIST)
    var visibleAutoPlaylists by preference("liked,downloaded,top,uploaded,cached")
    var likedSongsJson by preference("[]")
    var likedSongIds by preference("")
    var dislikedSongIds by preference("")
    var blockedSongIds by preference("")
    var blockedSongsJson by preference("[]")
    var blockedArtistIds by preference("")
    var blockedArtistsJson by preference("[]")
    var lastLibraryItemsJson by preference("")
    var libraryGridView by preference(true)
    var hiddenLibraryPlaylistsJson by preference("[]")

    // --- Complex Logic & Helpers ---
    var homeSectionOrder by preference("")
    var homeSectionVisibility by preference("")
    var lastHomePageJson by preference("")
    var showHomeGreeting by preference(false)
    var useColorfulIcons by preference(UseColorfulIconsKey.name, false)

    // Desktop-specific settings
    var macosWindowButtons by preference(false)
    var enableSystemWindowFrame by preference(false)
    var waylandDefaultFrameApplied by preference(false)
    var windowPlacement by preference("Maximized")
    var windowX by preference(100)
    var windowY by preference(100)
    var savedWidth by preference(1200)
    var savedHeight by preference(800)
    var desktopSidebarVisible by preference(true)
    var desktopSidebarWidth by preference(240f)
    var sidebarNavItems by preference(
        listOf(
            NavItem("home", "Home"),
            NavItem("library", "Library"),
            NavItem("history", "History"),
            NavItem("stats", "Stats"),
            NavItem("together", "Together"),
        ).joinToString(",") { "${it.id}:${it.visible}" }
    )

    fun getHomeSectionOrderList(): List<Int> =
        homeSectionOrder.split(",").filter { it.isNotEmpty() }.map { it.toIntOrNull() ?: 0 }

    fun setHomeSectionOrderList(value: List<Int>) {
        homeSectionOrder = value.joinToString(",")
    }

    private fun getHomeSectionVisibilityMap(): Map<String, Boolean> =
        homeSectionVisibility.split(",").filter { it.contains(":") }.associate { entry ->
            val parts = entry.split(":", limit = 2)
            parts[0] to (parts.getOrNull(1) == "true")
        }

    fun shouldShowHomeSection(sectionTitle: String): Boolean =
        getHomeSectionVisibilityMap().getOrDefault(sectionTitle, true)

    fun toggleHomeSectionVisibility(sectionTitle: String, visible: Boolean) {
        val current = getHomeSectionVisibilityMap().toMutableMap()
        current[sectionTitle] = visible
        homeSectionVisibility = current.entries.joinToString(",") { "${it.key}:${it.value}" }
    }

    fun getBlockedSongIdSet(): Set<String> =
        blockedSongIds
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    fun isSongBlocked(songId: String): Boolean = songId.isNotBlank() && getBlockedSongIdSet().contains(songId)

    fun setSongBlocked(
        songId: String,
        blocked: Boolean,
    ) {
        if (songId.isBlank()) return
        val updated = getBlockedSongIdSet().toMutableSet()
        if (blocked) {
            updated.add(songId)
        } else {
            updated.remove(songId)
        }
        blockedSongIds = updated.joinToString(",")
    }

    fun getCurrentThemeIsDark(): Boolean =
        when (themeMode) {
            ThemeMode.LIGHT -> false
            ThemeMode.DARK, ThemeMode.PURE_BLACK -> true
            ThemeMode.AUTO -> systemInDarkTheme
        }

    fun applyAutoNightMode(
        isBright: Boolean,
        red: Float,
        green: Float,
        blue: Float,
    ) {
        if (themeMode != ThemeMode.AUTO) return
        themeMode = if (isBright) ThemeMode.LIGHT else ThemeMode.DARK
    }

    companion object {
        const val DEFAULT_FARADAY_PLAYER_CONFIG_URL =
            "https://raw.githubusercontent.com/MetrolistGroup/faraday/master/registry/player_configs.json"

        val shared by lazy { Settings(defaultKmpSettings()) }
    }
}
