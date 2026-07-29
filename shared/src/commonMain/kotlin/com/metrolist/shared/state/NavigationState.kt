/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object NavigationState {
    enum class NavDirection { FORWARD, BACK }

    private val navigationHistory = mutableListOf<NavEntry>()
    private var historyIndex by mutableStateOf(-1)

    /** Direction of the most recent navigation action — consumed by PageTransition. */
    var lastDirection by mutableStateOf(NavDirection.FORWARD)
        private set

    data class NavEntry(
        val localPlaylist: String? = null,
        val artistId: String? = null,
        val playlistId: String? = null,
        val albumId: String? = null,
        val browseId: String? = null,
        val browseParams: String? = null,
        val browseTitle: String? = null,
        val podcastId: String? = null,
        val mainTabIndex: Int? = null,
    )

    val canGoBack: Boolean get() = historyIndex > 0
    val canGoForward: Boolean get() = historyIndex < navigationHistory.size - 1

    fun navigateTo(
        localPlaylist: String? = null,
        artistId: String? = null,
        playlistId: String? = null,
        albumId: String? = null,
        browseId: String? = null,
        browseParams: String? = null,
        browseTitle: String? = null,
        podcastId: String? = null,
        mainTabIndex: Int? = null,
    ) {
        // Truncate forward stack (browser-style)
        while (navigationHistory.size > historyIndex + 1) {
            navigationHistory.removeAt(navigationHistory.size - 1)
        }
        navigationHistory.add(
            NavEntry(
                localPlaylist = localPlaylist,
                artistId = artistId,
                playlistId = playlistId,
                albumId = albumId,
                browseId = browseId,
                browseParams = browseParams,
                browseTitle = browseTitle,
                podcastId = podcastId,
                mainTabIndex = mainTabIndex,
            ),
        )
        historyIndex = navigationHistory.size - 1
        lastDirection = NavDirection.FORWARD
    }

    fun goBack(): NavEntry? {
        if (canGoBack) {
            lastDirection = NavDirection.BACK
            historyIndex--
            return navigationHistory[historyIndex]
        }
        return null
    }

    fun goForward(): NavEntry? {
        if (canGoForward) {
            lastDirection = NavDirection.FORWARD
            historyIndex++
            return navigationHistory[historyIndex]
        }
        return null
    }
}
