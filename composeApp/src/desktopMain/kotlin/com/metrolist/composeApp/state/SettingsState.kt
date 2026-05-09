/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.metrolist.composeApp.constants.DefaultThemeColor
import com.metrolist.composeApp.constants.PlayerBackgroundStyle
import com.metrolist.composeApp.constants.SliderStyle
import com.metrolist.shared.model.HomeSection

object SettingsState {
    // Player & Layout Settings
    var isFloatingPlayer by mutableStateOf(AppSettings.settings.getBoolean("FLOATING_PLAYER", false))
    var sliderStyleState by mutableStateOf(
        runCatching {
            SliderStyle.valueOf(AppSettings.settings.getString("SLIDER_STYLE", SliderStyle.DEFAULT.name))
        }.getOrDefault(SliderStyle.DEFAULT),
    )
    var useRoundedRectPlayButton by mutableStateOf(AppSettings.settings.getBoolean("ROUNDED_RECT_PLAY_BUTTON", false))

    var useFrostedGlassChrome by mutableStateOf(AppSettings.settings.getBoolean("USE_FROSTED_GLASS_CHROME", false))
    var songCacheEnabled by mutableStateOf(AppSettings.settings.getBoolean("SONG_CACHE_ENABLED", true))

    fun toggleFrostedGlassChrome(enabled: Boolean) {
        useFrostedGlassChrome = enabled
        AppSettings.settings.putBoolean("USE_FROSTED_GLASS_CHROME", enabled)
    }

    fun toggleSongCache(enabled: Boolean) {
        songCacheEnabled = enabled
        AppSettings.settings.putBoolean("SONG_CACHE_ENABLED", enabled)
    }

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

    var persistentSideDrawer by mutableStateOf(AppSettings.settings.getBoolean("PERSISTENT_SIDE_DRAWER", false))

    fun togglePersistentSideDrawer(enabled: Boolean) {
        persistentSideDrawer = enabled
        AppSettings.settings.putBoolean("PERSISTENT_SIDE_DRAWER", enabled)
    }

    // Theme Settings
    var pureBlack by mutableStateOf(AppSettings.settings.getBoolean("PURE_BLACK", false))
    var autoNightMode by mutableStateOf(AppSettings.settings.getBoolean("AUTO_NIGHT_MODE", false))

    private var _themeMode by mutableStateOf(
        when (AppSettings.settings.getString("THEME_MODE", "AUTO")) {
            "LIGHT" -> ThemeMode.LIGHT
            "DARK" -> ThemeMode.DARK
            "PURE_BLACK" -> ThemeMode.DARK
            else -> ThemeMode.AUTO
        },
    )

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

    fun shouldShowHomeSection(section: HomeSection): Boolean = homeSectionVisibility.getOrDefault(section.title, true)

    fun toggleHomeSectionVisibility(sectionTitle: String, visible: Boolean) {
        homeSectionVisibility = homeSectionVisibility.toMutableMap().apply { this[sectionTitle] = visible }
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

    // Player Behavior Settings
    var persistentQueue by mutableStateOf(AppSettings.settings.getBoolean("PERSISTENT_QUEUE", true))
    var persistentShuffleAcrossQueues by mutableStateOf(AppSettings.settings.getBoolean("PERSISTENT_SHUFFLE_ACROSS_QUEUES", false))
    var rememberShuffleAndRepeat by mutableStateOf(AppSettings.settings.getBoolean("REMEMBER_SHUFFLE_AND_REPEAT", false))
    var swipeToSong by mutableStateOf(AppSettings.settings.getBoolean("SWIPE_TO_SONG", false))
    var swipeToRemoveSong by mutableStateOf(AppSettings.settings.getBoolean("SWIPE_TO_REMOVE_SONG", false))
    var showLyrics by mutableStateOf(AppSettings.settings.getBoolean("SHOW_LYRICS", false))

    // Lyrics Animation Settings
    var lyricsAnimationStyle by mutableStateOf(AppSettings.settings.getString("LYRICS_ANIMATION_STYLE", "APPLE"))
    var lyricsGlowEffect by mutableStateOf(AppSettings.settings.getBoolean("LYRICS_GLOW_EFFECT", false))
    var lyricsTextSize by mutableStateOf(AppSettings.settings.getFloat("LYRICS_TEXT_SIZE", 24f).takeIf { it > 0 } ?: 24f)
    var lyricsLineSpacing by mutableStateOf(AppSettings.settings.getFloat("LYRICS_LINE_SPACING", 1.3f).takeIf { it > 0 } ?: 1.3f)
    var lyricsClickToSeek by mutableStateOf(AppSettings.settings.getBoolean("LYRICS_CLICK_TO_SEEK", true))

    // Integration Settings
    var lastFmUsername by mutableStateOf(AppSettings.settings.getString("LASTFM_USERNAME", ""))

    // Privacy Settings
    var pauseListenHistory by mutableStateOf(AppSettings.settings.getBoolean("PAUSE_LISTEN_HISTORY", false))
    var pauseSearchHistory by mutableStateOf(AppSettings.settings.getBoolean("PAUSE_SEARCH_HISTORY", false))
    var syncHistoryToYouTube by mutableStateOf(AppSettings.settings.getBoolean("SYNC_HISTORY_TO_YOUTUBE", false))
    var historyDuration by mutableStateOf(AppSettings.settings.getFloat("HISTORY_DURATION", 30f))

    // Default open tab
    var defaultOpenTab by mutableStateOf(AppSettings.settings.getString("DEFAULT_OPEN_TAB", "home"))

    // Player State Settings
    var volume by mutableStateOf(AppSettings.settings.getFloat("PLAYER_VOLUME", 0.7f))
    var crossfadeEnabled by mutableStateOf(AppSettings.settings.getBoolean("CROSSFADE_ENABLED", false))
    var crossfadeDuration by mutableStateOf(AppSettings.settings.getFloat("CROSSFADE_DURATION", 5f))
    var isExpanded by mutableStateOf(AppSettings.settings.getBoolean("PLAYER_EXPANDED", false))
    var shuffleEnabled by mutableStateOf(AppSettings.settings.getBoolean("SHUFFLE_ENABLED", false))
    var swapPlayerControls by mutableStateOf(AppSettings.settings.getBoolean("SWAP_PLAYER_CONTROLS", false))
    var animatedGradient by mutableStateOf(AppSettings.settings.getBoolean("ANIMATED_GRADIENT", true))
    var showMiniplayer by mutableStateOf(AppSettings.settings.getBoolean("SHOW_MINIPLAYER", false))
    var miniplayerNightMode by mutableStateOf(AppSettings.settings.getBoolean("MINIPLAYER_NIGHT_MODE", false))
    var miniplayerFocusMode by mutableStateOf(AppSettings.settings.getBoolean("MINIPLAYER_FOCUS_MODE", false))

    fun updateVolume(level: Float) {
        volume = level
        AppSettings.settings.putFloat("PLAYER_VOLUME", level)
    }

    fun updateCrossfade(enabled: Boolean) {
        crossfadeEnabled = enabled
        AppSettings.settings.putBoolean("CROSSFADE_ENABLED", enabled)
    }

    fun updateCrossfadeDuration(seconds: Float) {
        crossfadeDuration = seconds
        AppSettings.settings.putFloat("CROSSFADE_DURATION", seconds)
    }

    fun toggleShuffle(enabled: Boolean) {
        shuffleEnabled = enabled
        AppSettings.settings.putBoolean("SHUFFLE_ENABLED", enabled)
    }

    fun toggleSwapPlayerControls(enabled: Boolean) {
        swapPlayerControls = enabled
        AppSettings.settings.putBoolean("SWAP_PLAYER_CONTROLS", enabled)
    }

    fun toggleAnimatedGradient(enabled: Boolean) {
        animatedGradient = enabled
        AppSettings.settings.putBoolean("ANIMATED_GRADIENT", enabled)
    }

    fun updateShowMiniplayer(enabled: Boolean) {
        showMiniplayer = enabled
        AppSettings.settings.putBoolean("SHOW_MINIPLAYER", enabled)
    }

    fun updateMiniplayerNightMode(enabled: Boolean) {
        miniplayerNightMode = enabled
        AppSettings.settings.putBoolean("MINIPLAYER_NIGHT_MODE", enabled)
    }

    fun updateMiniplayerFocusMode(enabled: Boolean) {
        miniplayerFocusMode = enabled
        AppSettings.settings.putBoolean("MINIPLAYER_FOCUS_MODE", enabled)
    }

    fun updateIsExpanded(expanded: Boolean) {
        isExpanded = expanded
        AppSettings.settings.putBoolean("PLAYER_EXPANDED", expanded)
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
        if (enabled) {
            val luma = 0.299f * UiState.seedColor.red + 0.587f * UiState.seedColor.green + 0.114f * UiState.seedColor.blue
            pureBlack = luma <= 0.3f
        }
    }

    fun applyAutoNightMode(isBright: Boolean) {
        if (autoNightMode) pureBlack = !isBright
    }

    fun toggleDynamicTheme(enabled: Boolean) {
        dynamicTheme = enabled
        AppSettings.settings.putBoolean("DYNAMIC_THEME", enabled)
    }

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
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
            ThemeMode.PURE_BLACK -> true
            ThemeMode.AUTO -> {
                try {
                    val osName = System.getProperty("os.name").lowercase()
                    when {
                        osName.contains("windows") -> {
                            val process = ProcessBuilder("reg", "query", "HKEY_CURRENT_USER\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize", "/v", "AppsUseLightTheme").start()
                            val output = process.inputStream.readBytes().toString(Charsets.UTF_8)
                            process.waitFor()
                            !output.contains("0x1")
                        }
                        osName.contains("mac") -> {
                            val process = ProcessBuilder("defaults", "read", "-g", "AppleInterfaceStyle").start()
                            val output = process.inputStream.readBytes().toString(Charsets.UTF_8)
                            process.waitFor()
                            output.trim().lowercase() == "dark"
                        }
                        else -> pureBlack
                    }
                } catch (_: Exception) {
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

    fun toggleMiniPlayerOutline(enabled: Boolean) {
        miniPlayerOutline = enabled
        AppSettings.settings.putBoolean("MINI_PLAYER_OUTLINE", enabled)
    }

    fun toggleSquigglySlider(enabled: Boolean) {
        squigglySlider = enabled
        AppSettings.settings.putBoolean("SQUIGGLY_SLIDER", enabled)
    }

    fun toggleDeveloperMode(enabled: Boolean) {
        developerMode = enabled
        AppSettings.settings.putBoolean("DEVELOPER_MODE", enabled)
    }

    fun toggleCheckForUpdates(enabled: Boolean) {
        checkForUpdates = enabled
        AppSettings.settings.putBoolean("CHECK_FOR_UPDATES", enabled)
    }

    fun updateDefaultOpenTab(tabId: String) {
        defaultOpenTab = tabId
        AppSettings.settings.putString("DEFAULT_OPEN_TAB", tabId)
    }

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

    fun updateHomeSectionOrder(order: List<Int>) {
        homeSectionOrder = order
        AppSettings.settings.putString("HOME_SECTION_ORDER", order.joinToString(","))
    }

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
}
