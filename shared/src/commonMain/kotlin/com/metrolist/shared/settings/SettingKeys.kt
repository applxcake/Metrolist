/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.settings

/**
 * Shared setting keys and defaults
 * These can be used by both desktop and Android platforms
 */
object SettingKeys {
    // Player & Layout Settings
    const val FLOATING_PLAYER = "FLOATING_PLAYER"
    const val ROUNDED_RECT_PLAY_BUTTON = "ROUNDED_RECT_PLAY_BUTTON"
    const val USE_FROSTED_GLASS_CHROME = "USE_FROSTED_GLASS_CHROME"
    const val SONG_CACHE_ENABLED = "SONG_CACHE_ENABLED"
    const val PERSISTENT_SIDE_DRAWER = "PERSISTENT_SIDE_DRAWER"
    const val SLIDER_STYLE = "SLIDER_STYLE"
    const val APP_LAYOUT = "APP_LAYOUT"

    // Theme Settings
    const val PURE_BLACK = "PURE_BLACK"
    const val AUTO_NIGHT_MODE = "AUTO_NIGHT_MODE"
    const val THEME_MODE = "THEME_MODE"
    const val DYNAMIC_THEME = "DYNAMIC_THEME"
    const val SELECTED_THEME_COLOR = "SELECTED_THEME_COLOR"

    // Appearance Settings
    const val ENABLE_HIGH_REFRESH_RATE = "ENABLE_HIGH_REFRESH_RATE"
    const val NEW_MINI_PLAYER_DESIGN = "NEW_MINI_PLAYER_DESIGN"
    const val NEW_PLAYER_DESIGN = "NEW_PLAYER_DESIGN"
    const val HIDE_PLAYER_THUMBNAIL = "HIDE_PLAYER_THUMBNAIL"
    const val CROP_ALBUM_ART = "CROP_ALBUM_ART"
    const val PLAYER_BACKGROUND_STYLE = "PLAYER_BACKGROUND_STYLE"
    const val USE_LOGIN_FOR_BROWSE = "USE_LOGIN_FOR_BROWSE"
    const val YTM_SYNC = "YTM_SYNC"

    // Content Settings
    const val HIDE_EXPLICIT = "HIDE_EXPLICIT"
    const val HIDE_VIDEO_SONGS = "HIDE_VIDEO_SONGS"
    const val SHOW_ARTIST_PHOTOS = "SHOW_ARTIST_PHOTOS"

    // Library playlist visibility settings
    const val SHOW_LIKED_PLAYLIST = "SHOW_LIKED_PLAYLIST"
    const val SHOW_DOWNLOADED_PLAYLIST = "SHOW_DOWNLOADED_PLAYLIST"
    const val SHOW_TOP_PLAYLIST = "SHOW_TOP_PLAYLIST"
    const val SHOW_UPLOADED_PLAYLIST = "SHOW_UPLOADED_PLAYLIST"
    const val SHOW_CACHED_PLAYLIST = "SHOW_CACHED_PLAYLIST"

    // Home section configuration
    const val HOME_SECTION_ORDER = "HOME_SECTION_ORDER"
    const val HOME_SECTION_VISIBILITY = "HOME_SECTION_VISIBILITY"
    const val SHOW_MIXED_FOR_YOU = "SHOW_MIXED_FOR_YOU"
    const val SHOW_LISTEN_AGAIN = "SHOW_LISTEN_AGAIN"
    const val SHOW_RECENTLY_PLAYED = "SHOW_RECENTLY_PLAYED"
    const val SHOW_QUICK_PICKS = "SHOW_QUICK_PICKS"
    const val SHOW_CHARTS = "SHOW_CHARTS"
    const val SHOW_NEW_RELEASES = "SHOW_NEW_RELEASES"
    const val SHOW_MADE_FOR_YOU = "SHOW_MADE_FOR_YOU"
    const val SHOW_SIMILAR_TO = "SHOW_SIMILAR_TO"
    const val SHOW_TRENDING_MUSIC = "SHOW_TRENDING_MUSIC"

    // Content and language settings
    const val CONTENT_LANGUAGE = "CONTENT_LANGUAGE"
    const val CONTENT_COUNTRY = "CONTENT_COUNTRY"
    const val APP_LANGUAGE = "APP_LANGUAGE"

    // Artist page display settings
    const val SHOW_ARTIST_DESCRIPTION = "SHOW_ARTIST_DESCRIPTION"
    const val SHOW_ARTIST_SUBSCRIBER_COUNT = "SHOW_ARTIST_SUBSCRIBER_COUNT"
    const val SHOW_MONTHLY_LISTENERS = "SHOW_MONTHLY_LISTENERS"

    // Proxy settings
    const val PROXY_ENABLED = "PROXY_ENABLED"
    const val PROXY_URL = "PROXY_URL"
    const val PROXY_TYPE = "PROXY_TYPE"
    const val PROXY_USERNAME = "PROXY_USERNAME"
    const val PROXY_PASSWORD = "PROXY_PASSWORD"

    // Home page settings
    const val RANDOMIZE_HOME_ORDER = "RANDOMIZE_HOME_ORDER"
    const val TOP_SIZE = "TOP_SIZE"
    const val QUICK_PICKS_MODE = "QUICK_PICKS_MODE"

    // Player Settings
    const val AUDIO_QUALITY = "AUDIO_QUALITY"
    const val AUDIO_OFFLOAD = "AUDIO_OFFLOAD"
    const val SEEK_EXTRA_SECONDS = "SEEK_EXTRA_SECONDS"
    const val PAUSE_ON_MUTE = "PAUSE_ON_MUTE"
    const val RESUME_ON_BLUETOOTH_CONNECT = "RESUME_ON_BLUETOOTH_CONNECT"
    const val KEEP_SCREEN_ON = "KEEP_SCREEN_ON"

    // Appearance Settings
    const val MINI_PLAYER_OUTLINE = "MINI_PLAYER_OUTLINE"
    const val SQUIGGLY_SLIDER = "SQUIGGLY_SLIDER"

    // Developer & Updates
    const val DEVELOPER_MODE = "DEVELOPER_MODE"
    const val CHECK_FOR_UPDATES = "CHECK_FOR_UPDATES"
    const val ENABLE_LOGGING = "ENABLE_LOGGING"

    // Player Behavior Settings
    const val PERSISTENT_QUEUE = "PERSISTENT_QUEUE"
    const val PERSISTENT_SHUFFLE_ACROSS_QUEUES = "PERSISTENT_SHUFFLE_ACROSS_QUEUES"
    const val REMEMBER_SHUFFLE_AND_REPEAT = "REMEMBER_SHUFFLE_AND_REPEAT"
    const val SWIPE_TO_SONG = "SWIPE_TO_SONG"
    const val SWIPE_TO_REMOVE_SONG = "SWIPE_TO_REMOVE_SONG"
    const val SHOW_LYRICS = "SHOW_LYRICS"

    // Lyrics Animation Settings
    const val LYRICS_ANIMATION_STYLE = "LYRICS_ANIMATION_STYLE"
    const val LYRICS_GLOW_EFFECT = "LYRICS_GLOW_EFFECT"
    const val LYRICS_TEXT_SIZE = "LYRICS_TEXT_SIZE"
    const val LYRICS_LINE_SPACING = "LYRICS_LINE_SPACING"
    const val LYRICS_CLICK_TO_SEEK = "LYRICS_CLICK_TO_SEEK"

    // Integration Settings
    const val LASTFM_USERNAME = "LASTFM_USERNAME"

    // Privacy Settings
    const val PAUSE_LISTEN_HISTORY = "PAUSE_LISTEN_HISTORY"
    const val PAUSE_SEARCH_HISTORY = "PAUSE_SEARCH_HISTORY"
    const val SYNC_HISTORY_TO_YOUTUBE = "SYNC_HISTORY_TO_YOUTUBE"
    const val HISTORY_DURATION = "HISTORY_DURATION"

    // Default open tab
    const val DEFAULT_OPEN_TAB = "DEFAULT_OPEN_TAB"

    // Player State Settings
    const val PLAYER_VOLUME = "PLAYER_VOLUME"
    const val CROSSFADE_ENABLED = "CROSSFADE_ENABLED"
    const val CROSSFADE_DURATION = "CROSSFADE_DURATION"
    const val PLAYER_EXPANDED = "PLAYER_EXPANDED"
    const val SHUFFLE_ENABLED = "SHUFFLE_ENABLED"
    const val SWAP_PLAYER_CONTROLS = "SWAP_PLAYER_CONTROLS"
    const val ANIMATED_GRADIENT = "ANIMATED_GRADIENT"
    const val SHOW_MINIPLAYER = "SHOW_MINIPLAYER"
    const val MINIPLAYER_NIGHT_MODE = "MINIPLAYER_NIGHT_MODE"
    const val MINIPLAYER_FOCUS_MODE = "MINIPLAYER_FOCUS_MODE"
}

/**
 * Shared setting defaults
 */
object SettingDefaults {
    // Player & Layout Settings
    const val FLOATING_PLAYER = false
    const val ROUNDED_RECT_PLAY_BUTTON = false
    const val USE_FROSTED_GLASS_CHROME = false
    const val SONG_CACHE_ENABLED = true
    const val PERSISTENT_SIDE_DRAWER = false
    const val SLIDER_STYLE = "DEFAULT"
    const val APP_LAYOUT = "EXPRESS"

    // Theme Settings
    const val PURE_BLACK = false
    const val AUTO_NIGHT_MODE = false
    const val THEME_MODE = "AUTO"
    const val DYNAMIC_THEME = true

    // Appearance Settings
    const val ENABLE_HIGH_REFRESH_RATE = true
    const val NEW_MINI_PLAYER_DESIGN = true
    const val NEW_PLAYER_DESIGN = true
    const val HIDE_PLAYER_THUMBNAIL = false
    const val CROP_ALBUM_ART = false
    const val PLAYER_BACKGROUND_STYLE = 0
    const val USE_LOGIN_FOR_BROWSE = true
    const val YTM_SYNC = true

    // Content Settings
    const val HIDE_EXPLICIT = false
    const val HIDE_VIDEO_SONGS = false
    const val SHOW_ARTIST_PHOTOS = true

    // Library playlist visibility settings
    const val SHOW_LIKED_PLAYLIST = true
    const val SHOW_DOWNLOADED_PLAYLIST = true
    const val SHOW_TOP_PLAYLIST = true
    const val SHOW_UPLOADED_PLAYLIST = true
    const val SHOW_CACHED_PLAYLIST = true

    // Home section configuration
    const val SHOW_MIXED_FOR_YOU = true
    const val SHOW_LISTEN_AGAIN = true
    const val SHOW_RECENTLY_PLAYED = true
    const val SHOW_QUICK_PICKS = true
    const val SHOW_CHARTS = true
    const val SHOW_NEW_RELEASES = true
    const val SHOW_MADE_FOR_YOU = true
    const val SHOW_SIMILAR_TO = true
    const val SHOW_TRENDING_MUSIC = true

    // Content and language settings
    const val CONTENT_LANGUAGE = "SYSTEM_DEFAULT"
    const val CONTENT_COUNTRY = "SYSTEM_DEFAULT"
    const val APP_LANGUAGE = "SYSTEM_DEFAULT"

    // Artist page display settings
    const val SHOW_ARTIST_DESCRIPTION = true
    const val SHOW_ARTIST_SUBSCRIBER_COUNT = true
    const val SHOW_MONTHLY_LISTENERS = true

    // Proxy settings
    const val PROXY_ENABLED = false
    const val PROXY_URL = "host:port"
    const val PROXY_TYPE = "HTTP"
    const val PROXY_USERNAME = "username"
    const val PROXY_PASSWORD = "password"

    // Home page settings
    const val RANDOMIZE_HOME_ORDER = true
    const val TOP_SIZE = 50f
    const val QUICK_PICKS_MODE = "QUICK_PICKS"

    // Player Settings
    const val AUDIO_QUALITY = "AUTO"
    const val AUDIO_OFFLOAD = false
    const val SEEK_EXTRA_SECONDS = false
    const val PAUSE_ON_MUTE = false
    const val RESUME_ON_BLUETOOTH_CONNECT = false
    const val KEEP_SCREEN_ON = false

    // Appearance Settings
    const val MINI_PLAYER_OUTLINE = false
    const val SQUIGGLY_SLIDER = false

    // Developer & Updates
    const val DEVELOPER_MODE = false
    const val CHECK_FOR_UPDATES = true
    const val ENABLE_LOGGING = false

    // Player Behavior Settings
    const val PERSISTENT_QUEUE = true
    const val PERSISTENT_SHUFFLE_ACROSS_QUEUES = false
    const val REMEMBER_SHUFFLE_AND_REPEAT = false
    const val SWIPE_TO_SONG = false
    const val SWIPE_TO_REMOVE_SONG = false
    const val SHOW_LYRICS = false

    // Lyrics Animation Settings
    const val LYRICS_ANIMATION_STYLE = "APPLE"
    const val LYRICS_GLOW_EFFECT = false
    const val LYRICS_TEXT_SIZE = 24f
    const val LYRICS_LINE_SPACING = 1.3f
    const val LYRICS_CLICK_TO_SEEK = true

    // Integration Settings
    const val LASTFM_USERNAME = ""

    // Privacy Settings
    const val PAUSE_LISTEN_HISTORY = false
    const val PAUSE_SEARCH_HISTORY = false
    const val SYNC_HISTORY_TO_YOUTUBE = false
    const val HISTORY_DURATION = 30f

    // Default open tab
    const val DEFAULT_OPEN_TAB = "home"

    // Player State Settings
    const val PLAYER_VOLUME = 0.7f
    const val CROSSFADE_ENABLED = false
    const val CROSSFADE_DURATION = 5f
    const val PLAYER_EXPANDED = false
    const val SHUFFLE_ENABLED = false
    const val SWAP_PLAYER_CONTROLS = false
    const val ANIMATED_GRADIENT = true
    const val SHOW_MINIPLAYER = false
    const val MINIPLAYER_NIGHT_MODE = false
    const val MINIPLAYER_FOCUS_MODE = false
}