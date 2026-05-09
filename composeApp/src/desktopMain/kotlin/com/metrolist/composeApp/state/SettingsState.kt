/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.metrolist.shared.settings.settings
import com.metrolist.composeApp.constants.DefaultThemeColor
import com.metrolist.composeApp.constants.PlayerBackgroundStyle
import com.metrolist.composeApp.constants.SliderStyle
import com.metrolist.shared.model.HomeSection

object SettingsState {
    // Player & Layout Settings
    var isFloatingPlayer by BooleanSetting("FLOATING_PLAYER", false)
    var useRoundedRectPlayButton by BooleanSetting("ROUNDED_RECT_PLAY_BUTTON", false)
    var useFrostedGlassChrome by BooleanSetting("USE_FROSTED_GLASS_CHROME", false)
    var songCacheEnabled by BooleanSetting("SONG_CACHE_ENABLED", true)
    var persistentSideDrawer by BooleanSetting("PERSISTENT_SIDE_DRAWER", false)

    var sliderStyle by StringSetting("SLIDER_STYLE", SliderStyle.DEFAULT.name)
    var sliderStyleState: SliderStyle
        get() = runCatching { SliderStyle.valueOf(sliderStyle) }.getOrDefault(SliderStyle.DEFAULT)
        set(value) { sliderStyle = value.name }

    var appLayout: AppLayout
        get() = when (settings.getString("APP_LAYOUT", "EXPRESS")) {
            "COMFORTABLE" -> AppLayout.COMFORTABLE
            "FOCUSED" -> AppLayout.FOCUSED
            "DYNAMIC" -> AppLayout.DYNAMIC
            else -> AppLayout.EXPRESS
        }
        set(value) { settings.putString("APP_LAYOUT", value.name) }

    // Theme Settings
    var pureBlack by BooleanSetting("PURE_BLACK", false)
    var autoNightMode by BooleanSetting("AUTO_NIGHT_MODE", false)

    private var _themeMode by StringSetting("THEME_MODE", "AUTO")

    init {
        if (settings.getString("THEME_MODE", "AUTO") == "PURE_BLACK") {
            pureBlack = true
        }
    }

    var themeMode: ThemeMode
        get() = when (_themeMode) {
            "LIGHT" -> ThemeMode.LIGHT
            "DARK" -> ThemeMode.DARK
            else -> ThemeMode.AUTO
        }
        set(value) {
            _themeMode = value.name
            when (value) {
                ThemeMode.PURE_BLACK -> {
                    _themeMode = "PURE_BLACK"
                    pureBlack = true
                }
                ThemeMode.DARK -> pureBlack = false
                else -> {}
            }
        }

    var dynamicTheme by BooleanSetting("DYNAMIC_THEME", true)
    var selectedThemeColor by LongSetting("SELECTED_THEME_COLOR", DefaultThemeColor.value.toLong())

    // Appearance Settings
    var enableHighRefreshRate by BooleanSetting("ENABLE_HIGH_REFRESH_RATE", true)
    var newMiniPlayerDesign by BooleanSetting("NEW_MINI_PLAYER_DESIGN", true)
    var newPlayerDesign by BooleanSetting("NEW_PLAYER_DESIGN", true)
    var hidePlayerThumbnail by BooleanSetting("HIDE_PLAYER_THUMBNAIL", false)
    var cropAlbumArt by BooleanSetting("CROP_ALBUM_ART", false)

    var playerBackgroundStyle: PlayerBackgroundStyle
        get() = PlayerBackgroundStyle.entries.getOrNull(settings.getInt("PLAYER_BACKGROUND_STYLE", 0))
            ?: PlayerBackgroundStyle.BLURRED_ARTWORK
        set(value) { settings.putInt("PLAYER_BACKGROUND_STYLE", value.ordinal) }

    var useLoginForBrowse by BooleanSetting("USE_LOGIN_FOR_BROWSE", true)
    var ytmSync by BooleanSetting("YTM_SYNC", true)

    // Content Settings
    var hideExplicit by BooleanSetting("HIDE_EXPLICIT", false)
    var hideVideoSongs by BooleanSetting("HIDE_VIDEO_SONGS", false)
    var showArtistPhotos by BooleanSetting("SHOW_ARTIST_PHOTOS", true)

    // Library playlist visibility settings
    var showLikedPlaylist by BooleanSetting("SHOW_LIKED_PLAYLIST", true)
    var showDownloadedPlaylist by BooleanSetting("SHOW_DOWNLOADED_PLAYLIST", true)
    var showTopPlaylist by BooleanSetting("SHOW_TOP_PLAYLIST", true)
    var showUploadedPlaylist by BooleanSetting("SHOW_UPLOADED_PLAYLIST", true)
    var showCachedPlaylist by BooleanSetting("SHOW_CACHED_PLAYLIST", true)

    // Home section configuration
    private val _homeSectionOrder =
        mutableStateOf(
            settings.getString("HOME_SECTION_ORDER", "")
                .split(",")
                .filter { it.isNotEmpty() }
                .map { it.toIntOrNull() ?: 0 },
        )

    var homeSectionOrder: List<Int>
        get() = _homeSectionOrder.value
        set(value) {
            _homeSectionOrder.value = value
            settings.putString("HOME_SECTION_ORDER", value.joinToString(","))
        }

    private val _homeSectionVisibility =
        mutableStateOf(
            settings.getString("HOME_SECTION_VISIBILITY", "")
                .split(",")
                .filter { it.contains(":") }
                .associate<String, String, Boolean> { entry ->
                    val parts = entry.split(":", limit = 2)
                    parts[0] to (parts.getOrNull(1) == "true")
                }
                .toMutableMap(),
        )

    var homeSectionVisibility: MutableMap<String, Boolean>
        get() = _homeSectionVisibility.value
        set(value) {
            _homeSectionVisibility.value = value
            settings.putString(
                "HOME_SECTION_VISIBILITY",
                value.entries.joinToString(",") { "${it.key}:${it.value}" },
            )
        }

    var showMixedForYou by BooleanSetting("SHOW_MIXED_FOR_YOU", true)
    var showListenAgain by BooleanSetting("SHOW_LISTEN_AGAIN", true)
    var showRecentlyPlayed by BooleanSetting("SHOW_RECENTLY_PLAYED", true)
    var showQuickPicks by BooleanSetting("SHOW_QUICK_PICKS", true)
    var showCharts by BooleanSetting("SHOW_CHARTS", true)
    var showNewReleases by BooleanSetting("SHOW_NEW_RELEASES", true)
    var showMadeForYou by BooleanSetting("SHOW_MADE_FOR_YOU", true)
    var showSimilarTo by BooleanSetting("SHOW_SIMILAR_TO", true)
    var showTrendingMusic by BooleanSetting("SHOW_TRENDING_MUSIC", true)

    fun shouldShowHomeSection(section: HomeSection): Boolean =
        homeSectionVisibility.getOrDefault(section.title, true)

    fun toggleHomeSectionVisibility(sectionTitle: String, visible: Boolean) {
        homeSectionVisibility = homeSectionVisibility.toMutableMap().apply {
            this[sectionTitle] = visible
        }
    }

    // Content and language settings
    var contentLanguage by StringSetting("CONTENT_LANGUAGE", "SYSTEM_DEFAULT")
    var contentCountry by StringSetting("CONTENT_COUNTRY", "SYSTEM_DEFAULT")
    var appLanguage by StringSetting("APP_LANGUAGE", "SYSTEM_DEFAULT")

    // Artist page display settings
    var showArtistDescription by BooleanSetting("SHOW_ARTIST_DESCRIPTION", true)
    var showArtistSubscriberCount by BooleanSetting("SHOW_ARTIST_SUBSCRIBER_COUNT", true)
    var showMonthlyListeners by BooleanSetting("SHOW_MONTHLY_LISTENERS", true)

    // Proxy settings
    var proxyEnabled by BooleanSetting("PROXY_ENABLED", false)
    var proxyUrl by StringSetting("PROXY_URL", "host:port")
    var proxyType by StringSetting("PROXY_TYPE", "HTTP")
    var proxyUsername by StringSetting("PROXY_USERNAME", "username")
    var proxyPassword by StringSetting("PROXY_PASSWORD", "password")

    // Home page settings
    var randomizeHomeOrder by BooleanSetting("RANDOMIZE_HOME_ORDER", true)
    var topListLength by FloatSetting("TOP_SIZE", 50f)
    var quickPicksMode by StringSetting("QUICK_PICKS_MODE", "QUICK_PICKS")

    // Player Settings
    var audioQuality by StringSetting("AUDIO_QUALITY", "AUTO")
    var audioOffload by BooleanSetting("AUDIO_OFFLOAD", false)
    var seekExtraSeconds by BooleanSetting("SEEK_EXTRA_SECONDS", false)
    var pauseOnMute by BooleanSetting("PAUSE_ON_MUTE", false)
    var resumeOnBluetoothConnect by BooleanSetting("RESUME_ON_BLUETOOTH_CONNECT", false)
    var keepScreenOn by BooleanSetting("KEEP_SCREEN_ON", false)

    // Appearance Settings
    var miniPlayerOutline by BooleanSetting("MINI_PLAYER_OUTLINE", false)
    var squigglySlider by BooleanSetting("SQUIGGLY_SLIDER", false)

    // Developer & Updates
    var developerMode by BooleanSetting("DEVELOPER_MODE", false)
    var checkForUpdates by BooleanSetting("CHECK_FOR_UPDATES", true)

    // Player Behavior Settings
    var persistentQueue by BooleanSetting("PERSISTENT_QUEUE", true)
    var persistentShuffleAcrossQueues by BooleanSetting("PERSISTENT_SHUFFLE_ACROSS_QUEUES", false)
    var rememberShuffleAndRepeat by BooleanSetting("REMEMBER_SHUFFLE_AND_REPEAT", false)
    var swipeToSong by BooleanSetting("SWIPE_TO_SONG", false)
    var swipeToRemoveSong by BooleanSetting("SWIPE_TO_REMOVE_SONG", false)
    var showLyrics by BooleanSetting("SHOW_LYRICS", false)

    // Lyrics Animation Settings
    var lyricsAnimationStyle by StringSetting("LYRICS_ANIMATION_STYLE", "APPLE")
    var lyricsGlowEffect by BooleanSetting("LYRICS_GLOW_EFFECT", false)
    var lyricsTextSize by FloatSetting("LYRICS_TEXT_SIZE", 24f)
    var lyricsLineSpacing by FloatSetting("LYRICS_LINE_SPACING", 1.3f)
    var lyricsClickToSeek by BooleanSetting("LYRICS_CLICK_TO_SEEK", true)

    // Integration Settings
    var lastFmUsername by StringSetting("LASTFM_USERNAME", "")

    // Privacy Settings
    var pauseListenHistory by BooleanSetting("PAUSE_LISTEN_HISTORY", false)
    var pauseSearchHistory by BooleanSetting("PAUSE_SEARCH_HISTORY", false)
    var syncHistoryToYouTube by BooleanSetting("SYNC_HISTORY_TO_YOUTUBE", false)
    var historyDuration by FloatSetting("HISTORY_DURATION", 30f)

    // Default open tab
    var defaultOpenTab by StringSetting("DEFAULT_OPEN_TAB", "home")

    // Player State Settings
    var volume by FloatSetting("PLAYER_VOLUME", 0.7f)
    var crossfadeEnabled by BooleanSetting("CROSSFADE_ENABLED", false)
    var crossfadeDuration by FloatSetting("CROSSFADE_DURATION", 5f)
    var isExpanded by BooleanSetting("PLAYER_EXPANDED", false)
    var shuffleEnabled by BooleanSetting("SHUFFLE_ENABLED", false)
    var swapPlayerControls by BooleanSetting("SWAP_PLAYER_CONTROLS", false)
    var animatedGradient by BooleanSetting("ANIMATED_GRADIENT", true)
    var showMiniplayer by BooleanSetting("SHOW_MINIPLAYER", false)
    var miniplayerNightMode by BooleanSetting("MINIPLAYER_NIGHT_MODE", false)
    var miniplayerFocusMode by BooleanSetting("MINIPLAYER_FOCUS_MODE", false)

    fun togglePureBlack(enabled: Boolean) {
        pureBlack = enabled
        if (enabled) {
            settings.putString("THEME_MODE", "PURE_BLACK")
        } else if (themeMode == ThemeMode.DARK) {
            settings.putString("THEME_MODE", "DARK")
        }
    }

    fun toggleAutoNightMode(enabled: Boolean) {
        autoNightMode = enabled
        if (enabled) {
            val luma = 0.299f * UiState.seedColor.red + 0.587f * UiState.seedColor.green + 0.114f * UiState.seedColor.blue
            pureBlack = luma <= 0.3f
        }
    }

    fun applyAutoNightMode(isBright: Boolean) {
        if (autoNightMode) pureBlack = !isBright
    }

    fun setSelectedThemeColor(color: ULong) {
        selectedThemeColor = color.toLong()
        if (!dynamicTheme) {
            UiState.seedColor = Color(color)
        }
    }

    fun updateThemeColor(color: Long) {
        selectedThemeColor = color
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
}
