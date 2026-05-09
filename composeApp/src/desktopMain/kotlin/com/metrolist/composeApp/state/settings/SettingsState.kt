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
import com.metrolist.shared.settings.SettingKeys
import com.metrolist.shared.settings.SettingDefaults
import com.metrolist.composeApp.constants.DefaultThemeColor
import com.metrolist.composeApp.constants.PlayerBackgroundStyle
import com.metrolist.composeApp.constants.SliderStyle
import com.metrolist.shared.model.HomeSection

object SettingsState {
    // Player & Layout Settings
    var isFloatingPlayer by BooleanSetting(SettingKeys.FLOATING_PLAYER, SettingDefaults.FLOATING_PLAYER)
    var useRoundedRectPlayButton by BooleanSetting(SettingKeys.ROUNDED_RECT_PLAY_BUTTON, SettingDefaults.ROUNDED_RECT_PLAY_BUTTON)
    var useFrostedGlassChrome by BooleanSetting(SettingKeys.USE_FROSTED_GLASS_CHROME, SettingDefaults.USE_FROSTED_GLASS_CHROME)
    var songCacheEnabled by BooleanSetting(SettingKeys.SONG_CACHE_ENABLED, SettingDefaults.SONG_CACHE_ENABLED)
    var persistentSideDrawer by BooleanSetting(SettingKeys.PERSISTENT_SIDE_DRAWER, SettingDefaults.PERSISTENT_SIDE_DRAWER)

    var sliderStyle by StringSetting(SettingKeys.SLIDER_STYLE, SettingDefaults.SLIDER_STYLE)
    var sliderStyleState: SliderStyle
        get() = runCatching { SliderStyle.valueOf(sliderStyle) }.getOrDefault(SliderStyle.DEFAULT)
        set(value) { sliderStyle = value.name }

    var appLayout: AppLayout
        get() = when (settings.getString(SettingKeys.APP_LAYOUT, SettingDefaults.APP_LAYOUT)) {
            "COMFORTABLE" -> AppLayout.COMFORTABLE
            "FOCUSED" -> AppLayout.FOCUSED
            "DYNAMIC" -> AppLayout.DYNAMIC
            else -> AppLayout.EXPRESS
        }
        set(value) { settings.putString(SettingKeys.APP_LAYOUT, value.name) }

    // Theme Settings
    var pureBlack by BooleanSetting(SettingKeys.PURE_BLACK, SettingDefaults.PURE_BLACK)
    var autoNightMode by BooleanSetting(SettingKeys.AUTO_NIGHT_MODE, SettingDefaults.AUTO_NIGHT_MODE)

    private var _themeMode by StringSetting(SettingKeys.THEME_MODE, SettingDefaults.THEME_MODE)

    init {
        if (settings.getString(SettingKeys.THEME_MODE, SettingDefaults.THEME_MODE) == "PURE_BLACK") {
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

    var dynamicTheme by BooleanSetting(SettingKeys.DYNAMIC_THEME, SettingDefaults.DYNAMIC_THEME)
    var selectedThemeColor by LongSetting(SettingKeys.SELECTED_THEME_COLOR, DefaultThemeColor.value.toLong())

    // Appearance Settings
    var enableHighRefreshRate by BooleanSetting(SettingKeys.ENABLE_HIGH_REFRESH_RATE, SettingDefaults.ENABLE_HIGH_REFRESH_RATE)
    var newMiniPlayerDesign by BooleanSetting(SettingKeys.NEW_MINI_PLAYER_DESIGN, SettingDefaults.NEW_MINI_PLAYER_DESIGN)
    var newPlayerDesign by BooleanSetting(SettingKeys.NEW_PLAYER_DESIGN, SettingDefaults.NEW_PLAYER_DESIGN)
    var hidePlayerThumbnail by BooleanSetting(SettingKeys.HIDE_PLAYER_THUMBNAIL, SettingDefaults.HIDE_PLAYER_THUMBNAIL)
    var cropAlbumArt by BooleanSetting(SettingKeys.CROP_ALBUM_ART, SettingDefaults.CROP_ALBUM_ART)

    var playerBackgroundStyle: PlayerBackgroundStyle
        get() = PlayerBackgroundStyle.entries.getOrNull(settings.getInt(SettingKeys.PLAYER_BACKGROUND_STYLE, SettingDefaults.PLAYER_BACKGROUND_STYLE))
            ?: PlayerBackgroundStyle.BLURRED_ARTWORK
        set(value) { settings.putInt(SettingKeys.PLAYER_BACKGROUND_STYLE, value.ordinal) }

    var useLoginForBrowse by BooleanSetting(SettingKeys.USE_LOGIN_FOR_BROWSE, SettingDefaults.USE_LOGIN_FOR_BROWSE)
    var ytmSync by BooleanSetting(SettingKeys.YTM_SYNC, SettingDefaults.YTM_SYNC)

    // Content Settings
    var hideExplicit by BooleanSetting(SettingKeys.HIDE_EXPLICIT, SettingDefaults.HIDE_EXPLICIT)
    var hideVideoSongs by BooleanSetting(SettingKeys.HIDE_VIDEO_SONGS, SettingDefaults.HIDE_VIDEO_SONGS)
    var showArtistPhotos by BooleanSetting(SettingKeys.SHOW_ARTIST_PHOTOS, SettingDefaults.SHOW_ARTIST_PHOTOS)

    // Library playlist visibility settings
    var showLikedPlaylist by BooleanSetting(SettingKeys.SHOW_LIKED_PLAYLIST, SettingDefaults.SHOW_LIKED_PLAYLIST)
    var showDownloadedPlaylist by BooleanSetting(SettingKeys.SHOW_DOWNLOADED_PLAYLIST, SettingDefaults.SHOW_DOWNLOADED_PLAYLIST)
    var showTopPlaylist by BooleanSetting(SettingKeys.SHOW_TOP_PLAYLIST, SettingDefaults.SHOW_TOP_PLAYLIST)
    var showUploadedPlaylist by BooleanSetting(SettingKeys.SHOW_UPLOADED_PLAYLIST, SettingDefaults.SHOW_UPLOADED_PLAYLIST)
    var showCachedPlaylist by BooleanSetting(SettingKeys.SHOW_CACHED_PLAYLIST, SettingDefaults.SHOW_CACHED_PLAYLIST)

    // Home section configuration
    private val _homeSectionOrder =
        mutableStateOf(
            settings.getString(SettingKeys.HOME_SECTION_ORDER, "")
                .split(",")
                .filter { it.isNotEmpty() }
                .map { it.toIntOrNull() ?: 0 },
        )

    var homeSectionOrder: List<Int>
        get() = _homeSectionOrder.value
        set(value) {
            _homeSectionOrder.value = value
            settings.putString(SettingKeys.HOME_SECTION_ORDER, value.joinToString(","))
        }

    private val _homeSectionVisibility =
        mutableStateOf(
            settings.getString(SettingKeys.HOME_SECTION_VISIBILITY, "")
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
                SettingKeys.HOME_SECTION_VISIBILITY,
                value.entries.joinToString(",") { "${it.key}:${it.value}" },
            )
        }

    var showMixedForYou by BooleanSetting(SettingKeys.SHOW_MIXED_FOR_YOU, SettingDefaults.SHOW_MIXED_FOR_YOU)
    var showListenAgain by BooleanSetting(SettingKeys.SHOW_LISTEN_AGAIN, SettingDefaults.SHOW_LISTEN_AGAIN)
    var showRecentlyPlayed by BooleanSetting(SettingKeys.SHOW_RECENTLY_PLAYED, SettingDefaults.SHOW_RECENTLY_PLAYED)
    var showQuickPicks by BooleanSetting(SettingKeys.SHOW_QUICK_PICKS, SettingDefaults.SHOW_QUICK_PICKS)
    var showCharts by BooleanSetting(SettingKeys.SHOW_CHARTS, SettingDefaults.SHOW_CHARTS)
    var showNewReleases by BooleanSetting(SettingKeys.SHOW_NEW_RELEASES, SettingDefaults.SHOW_NEW_RELEASES)
    var showMadeForYou by BooleanSetting(SettingKeys.SHOW_MADE_FOR_YOU, SettingDefaults.SHOW_MADE_FOR_YOU)
    var showSimilarTo by BooleanSetting(SettingKeys.SHOW_SIMILAR_TO, SettingDefaults.SHOW_SIMILAR_TO)
    var showTrendingMusic by BooleanSetting(SettingKeys.SHOW_TRENDING_MUSIC, SettingDefaults.SHOW_TRENDING_MUSIC)

    fun shouldShowHomeSection(section: HomeSection): Boolean =
        homeSectionVisibility.getOrDefault(section.title, true)

    fun toggleHomeSectionVisibility(sectionTitle: String, visible: Boolean) {
        homeSectionVisibility = homeSectionVisibility.toMutableMap().apply {
            this[sectionTitle] = visible
        }
    }

    // Content and language settings
    var contentLanguage by StringSetting(SettingKeys.CONTENT_LANGUAGE, SettingDefaults.CONTENT_LANGUAGE)
    var contentCountry by StringSetting(SettingKeys.CONTENT_COUNTRY, SettingDefaults.CONTENT_COUNTRY)
    var appLanguage by StringSetting(SettingKeys.APP_LANGUAGE, SettingDefaults.APP_LANGUAGE)

    // Artist page display settings
    var showArtistDescription by BooleanSetting(SettingKeys.SHOW_ARTIST_DESCRIPTION, SettingDefaults.SHOW_ARTIST_DESCRIPTION)
    var showArtistSubscriberCount by BooleanSetting(SettingKeys.SHOW_ARTIST_SUBSCRIBER_COUNT, SettingDefaults.SHOW_ARTIST_SUBSCRIBER_COUNT)
    var showMonthlyListeners by BooleanSetting(SettingKeys.SHOW_MONTHLY_LISTENERS, SettingDefaults.SHOW_MONTHLY_LISTENERS)

    // Proxy settings
    var proxyEnabled by BooleanSetting(SettingKeys.PROXY_ENABLED, SettingDefaults.PROXY_ENABLED)
    var proxyUrl by StringSetting(SettingKeys.PROXY_URL, SettingDefaults.PROXY_URL)
    var proxyType by StringSetting(SettingKeys.PROXY_TYPE, SettingDefaults.PROXY_TYPE)
    var proxyUsername by StringSetting(SettingKeys.PROXY_USERNAME, SettingDefaults.PROXY_USERNAME)
    var proxyPassword by StringSetting(SettingKeys.PROXY_PASSWORD, SettingDefaults.PROXY_PASSWORD)

    // Home page settings
    var randomizeHomeOrder by BooleanSetting(SettingKeys.RANDOMIZE_HOME_ORDER, SettingDefaults.RANDOMIZE_HOME_ORDER)
    var topListLength by FloatSetting(SettingKeys.TOP_SIZE, SettingDefaults.TOP_SIZE)
    var quickPicksMode by StringSetting(SettingKeys.QUICK_PICKS_MODE, SettingDefaults.QUICK_PICKS_MODE)

    // Player Settings
    var audioQuality by StringSetting(SettingKeys.AUDIO_QUALITY, SettingDefaults.AUDIO_QUALITY)
    var audioOffload by BooleanSetting(SettingKeys.AUDIO_OFFLOAD, SettingDefaults.AUDIO_OFFLOAD)
    var seekExtraSeconds by BooleanSetting(SettingKeys.SEEK_EXTRA_SECONDS, SettingDefaults.SEEK_EXTRA_SECONDS)
    var pauseOnMute by BooleanSetting(SettingKeys.PAUSE_ON_MUTE, SettingDefaults.PAUSE_ON_MUTE)
    var resumeOnBluetoothConnect by BooleanSetting(SettingKeys.RESUME_ON_BLUETOOTH_CONNECT, SettingDefaults.RESUME_ON_BLUETOOTH_CONNECT)
    var keepScreenOn by BooleanSetting(SettingKeys.KEEP_SCREEN_ON, SettingDefaults.KEEP_SCREEN_ON)

    // Appearance Settings
    var miniPlayerOutline by BooleanSetting(SettingKeys.MINI_PLAYER_OUTLINE, SettingDefaults.MINI_PLAYER_OUTLINE)
    var squigglySlider by BooleanSetting(SettingKeys.SQUIGGLY_SLIDER, SettingDefaults.SQUIGGLY_SLIDER)

    // Developer & Updates
    var developerMode by BooleanSetting(SettingKeys.DEVELOPER_MODE, SettingDefaults.DEVELOPER_MODE)
    var checkForUpdates by BooleanSetting(SettingKeys.CHECK_FOR_UPDATES, SettingDefaults.CHECK_FOR_UPDATES)
    var enableLogging by BooleanSetting(SettingKeys.ENABLE_LOGGING, SettingDefaults.ENABLE_LOGGING)

    // Player Behavior Settings
    var persistentQueue by BooleanSetting(SettingKeys.PERSISTENT_QUEUE, SettingDefaults.PERSISTENT_QUEUE)
    var persistentShuffleAcrossQueues by BooleanSetting(SettingKeys.PERSISTENT_SHUFFLE_ACROSS_QUEUES, SettingDefaults.PERSISTENT_SHUFFLE_ACROSS_QUEUES)
    var rememberShuffleAndRepeat by BooleanSetting(SettingKeys.REMEMBER_SHUFFLE_AND_REPEAT, SettingDefaults.REMEMBER_SHUFFLE_AND_REPEAT)
    var swipeToSong by BooleanSetting(SettingKeys.SWIPE_TO_SONG, SettingDefaults.SWIPE_TO_SONG)
    var swipeToRemoveSong by BooleanSetting(SettingKeys.SWIPE_TO_REMOVE_SONG, SettingDefaults.SWIPE_TO_REMOVE_SONG)
    var showLyrics by BooleanSetting(SettingKeys.SHOW_LYRICS, SettingDefaults.SHOW_LYRICS)

    // Lyrics Animation Settings
    var lyricsAnimationStyle by StringSetting(SettingKeys.LYRICS_ANIMATION_STYLE, SettingDefaults.LYRICS_ANIMATION_STYLE)
    var lyricsGlowEffect by BooleanSetting(SettingKeys.LYRICS_GLOW_EFFECT, SettingDefaults.LYRICS_GLOW_EFFECT)
    var lyricsTextSize by FloatSetting(SettingKeys.LYRICS_TEXT_SIZE, SettingDefaults.LYRICS_TEXT_SIZE)
    var lyricsLineSpacing by FloatSetting(SettingKeys.LYRICS_LINE_SPACING, SettingDefaults.LYRICS_LINE_SPACING)
    var lyricsClickToSeek by BooleanSetting(SettingKeys.LYRICS_CLICK_TO_SEEK, SettingDefaults.LYRICS_CLICK_TO_SEEK)

    // Integration Settings
    var lastFmUsername by StringSetting(SettingKeys.LASTFM_USERNAME, SettingDefaults.LASTFM_USERNAME)

    // Privacy Settings
    var pauseListenHistory by BooleanSetting(SettingKeys.PAUSE_LISTEN_HISTORY, SettingDefaults.PAUSE_LISTEN_HISTORY)
    var pauseSearchHistory by BooleanSetting(SettingKeys.PAUSE_SEARCH_HISTORY, SettingDefaults.PAUSE_SEARCH_HISTORY)
    var syncHistoryToYouTube by BooleanSetting(SettingKeys.SYNC_HISTORY_TO_YOUTUBE, SettingDefaults.SYNC_HISTORY_TO_YOUTUBE)
    var historyDuration by FloatSetting(SettingKeys.HISTORY_DURATION, SettingDefaults.HISTORY_DURATION)

    // Default open tab
    var defaultOpenTab by StringSetting(SettingKeys.DEFAULT_OPEN_TAB, SettingDefaults.DEFAULT_OPEN_TAB)

    // Player State Settings
    var volume by FloatSetting(SettingKeys.PLAYER_VOLUME, SettingDefaults.PLAYER_VOLUME)
    var crossfadeEnabled by BooleanSetting(SettingKeys.CROSSFADE_ENABLED, SettingDefaults.CROSSFADE_ENABLED)
    var crossfadeDuration by FloatSetting(SettingKeys.CROSSFADE_DURATION, SettingDefaults.CROSSFADE_DURATION)
    var isExpanded by BooleanSetting(SettingKeys.PLAYER_EXPANDED, SettingDefaults.PLAYER_EXPANDED)
    var shuffleEnabled by BooleanSetting(SettingKeys.SHUFFLE_ENABLED, SettingDefaults.SHUFFLE_ENABLED)
    var swapPlayerControls by BooleanSetting(SettingKeys.SWAP_PLAYER_CONTROLS, SettingDefaults.SWAP_PLAYER_CONTROLS)
    var animatedGradient by BooleanSetting(SettingKeys.ANIMATED_GRADIENT, SettingDefaults.ANIMATED_GRADIENT)
    var showMiniplayer by BooleanSetting(SettingKeys.SHOW_MINIPLAYER, SettingDefaults.SHOW_MINIPLAYER)
    var miniplayerNightMode by BooleanSetting(SettingKeys.MINIPLAYER_NIGHT_MODE, SettingDefaults.MINIPLAYER_NIGHT_MODE)
    var miniplayerFocusMode by BooleanSetting(SettingKeys.MINIPLAYER_FOCUS_MODE, SettingDefaults.MINIPLAYER_FOCUS_MODE)

    fun togglePureBlack(enabled: Boolean) {
        pureBlack = enabled
        if (enabled) {
            settings.putString(SettingKeys.THEME_MODE, "PURE_BLACK")
        } else if (themeMode == ThemeMode.DARK) {
            settings.putString(SettingKeys.THEME_MODE, "DARK")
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
                            output.contains("0x0")
                        }
                        osName.contains("mac") -> {
                            val process = ProcessBuilder("defaults", "read", "-g", "AppleInterfaceStyle").start()
                            val output = process.inputStream.readBytes().toString(Charsets.UTF_8)
                            process.waitFor()
                            output.trim().lowercase() == "dark"
                        }
                        osName.contains("linux") -> {
                            val process = ProcessBuilder("gsettings", "get", "org.gnome.desktop.interface", "gtk-theme").start()
                            val output = process.inputStream.readBytes().toString(Charsets.UTF_8)
                            process.waitFor()
                            val theme = output.trim().lowercase()
                            theme.contains("dark") || theme.contains("night")
                        }
                        else -> pureBlack
                    }
                } catch (_: Exception) {
                    pureBlack
                }
            }
        }
}
