/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.layouts

import androidx.compose.ui.unit.dp

/**
 * Constants for layout-related functionality to replace magic strings
 */
object LayoutConstants {
    enum class WidthClass {
        COMPACT,
        MEDIUM,
        EXPANDED,
        LARGE,
        EXTRA_LARGE,
    }

    val MinimumPrimaryPaneWidth = 560.dp
    val MinimumSupportingPaneWidth = 240.dp
    val SidebarResizeHandleWidth = 12.dp

    // Page keys - replacing stringly-typed identifiers
    object PageKeys {
        const val SIGN_IN = "signIn"
        const val INTEGRATIONS = "integrations"
        const val LOCAL_PLAYLIST = "localPlaylist"
        const val ARTIST = "artist"
        const val PLAYLIST = "playlist"
        const val ALBUM = "album"
        const val SEARCH = "search"
        const val HOME = "home"
    }

    // Playlist types - replacing magic strings
    object PlaylistTypes {
        const val TOP50 = "top50"
        const val DOWNLOADED = "downloaded"
        const val CACHED = "cached"
        const val UPLOADED = "uploaded"
        const val LIKED = "liked"
    }

    // Playlist display names - centralized mapping
    val PLAYLIST_DISPLAY_NAMES =
        mapOf(
            PlaylistTypes.TOP50 to "My Top 50",
            PlaylistTypes.DOWNLOADED to "Downloaded",
            PlaylistTypes.CACHED to "Cached",
            PlaylistTypes.UPLOADED to "Uploaded",
        )

    // Navigation IDs
    object NavIds {
        const val HOME = "home"
        const val LIBRARY = "library"
        const val HISTORY = "history"
        const val STATS = "stats"
        const val TOGETHER = "together"
    }
}
