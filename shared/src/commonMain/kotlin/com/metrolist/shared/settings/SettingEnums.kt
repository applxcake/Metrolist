/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.settings

enum class ThemeMode {
    LIGHT,
    DARK,
    AUTO, // Follows system theme
    PURE_BLACK, // Pure black dark mode
}

enum class AppLayout {
    EXPRESS, // Clean foundation - sidebar + main content + bottom player (default)
    COMFORTABLE, // Expanded sidebar, search at top, no top bar, floating controls
    FOCUSED, // Player in top bar, search in sidebar below player
    DYNAMIC, // Player in top bar, search in top left corner
}

enum class SliderStyle {
    DEFAULT,
    WAVY,
    SLIM,
    SQUIGGLY,
    LINEAR,
    LINEAR_WAVY,
}

enum class PlayerThumbnailStyle {
    COMPACT,
    FULLSCREEN,
}

enum class PlayerBackgroundStyle {
    BLURRED_ARTWORK,
    SOLID,
    GRADIENT,
    ANIMATED_GRADIENT,
    LIQUID,
}

enum class ThemePaletteStyle {
    TONAL_SPOT,
    VIBRANT,
    EXPRESSIVE,
    RAINBOW,
    FRUIT_SALAD,
    MONOCHROME,
    NEUTRAL,
}

enum class LibraryViewType {
    LIST,
    GRID,
}

enum class LibrarySortMode {
    RECENTS,
    RECENTLY_ADDED,
    ALPHABETICAL,
    CREATOR,
}

enum class LibraryFilterType {
    DEFAULT,
    ALL,
    PLAYLISTS,
    OWNED,
    ARTISTS,
    ALBUMS,
    PODCASTS,
}

enum class LibraryContentSort {
    RECENTLY_ADDED,
    NAME,
    LAST_UPDATED,
}

enum class FontOption {
    SYSTEM,
    INTER,
    GOOGLE_SANS,
    MAPLE_MONO,
}

enum class AnimatedCoverResolution {
    LOW_360,
    MEDIUM_720,
    HIGH_1080,
    ORIGINAL,
}

enum class MusicVideoQuality {
    AUTO,
    SMART,
    P144,
    P240,
    P360,
    P480,
    P720,
    P1080,
    P1440,
    P2160,
}

val MusicVideoQuality.targetHeight: Int?
    get() =
        when (this) {
            MusicVideoQuality.AUTO, MusicVideoQuality.SMART -> null
            MusicVideoQuality.P144 -> 144
            MusicVideoQuality.P240 -> 240
            MusicVideoQuality.P360 -> 360
            MusicVideoQuality.P480 -> 480
            MusicVideoQuality.P720 -> 720
            MusicVideoQuality.P1080 -> 1080
            MusicVideoQuality.P1440 -> 1440
            MusicVideoQuality.P2160 -> 2160
        }

enum class PlayerType {
    MODERN,
    VINTAGE,
}

enum class MiniPlayerType {
    MODERN,
    VINTAGE,
}
