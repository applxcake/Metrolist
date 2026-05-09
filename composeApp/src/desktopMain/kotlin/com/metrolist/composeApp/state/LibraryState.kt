/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.composeApp.ui.screens.LibraryViewType
import com.metrolist.composeApp.utils.DownloadManager
import com.metrolist.composeApp.utils.DownloadedFile
import com.metrolist.shared.model.PlaylistItem
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

object LibraryState {
    // Download manager state
    var downloadStates by mutableStateOf(DownloadManager.downloadStates.value)
    var downloadProgress by mutableStateOf(DownloadManager.downloadProgress.value)
    var downloadedFiles by mutableStateOf<List<DownloadedFile>>(emptyList())
    var isDownloadManagerLoaded by mutableStateOf(false)

    init {
        // Collect DownloadManager states
        AppState.scope.launch {
            DownloadManager.downloadStates.collectLatest { states ->
                downloadStates = states
            }
        }
        AppState.scope.launch {
            DownloadManager.downloadProgress.collectLatest { progress ->
                downloadProgress = progress
            }
        }
        AppState.scope.launch {
            downloadedFiles = DownloadManager.getDownloadedFiles()
            isDownloadManagerLoaded = true
        }
    }

    private var libraryViewTypeInternal by mutableStateOf(
        try {
            AppSettings.settings.getStringOrNull("LIBRARY_VIEW_TYPE")?.let { LibraryViewType.valueOf(it) }
        } catch (_: Exception) {
            null
        }
            ?: LibraryViewType.LIST,
    )

    val libraryViewType: LibraryViewType
        get() = libraryViewTypeInternal

    fun setLibraryViewType(type: LibraryViewType) {
        libraryViewTypeInternal = type
        AppSettings.settings.putString("LIBRARY_VIEW_TYPE", type.name)
    }

    // Sidebar Navigation items
    var sidebarNavItems by mutableStateOf(loadSidebarNavItems())
    var isEditingSidebar by mutableStateOf(false)

    // Sidebar playlist order/visibility
    var playlistOrder by mutableStateOf(loadPlaylistOrder())
    var hiddenPlaylistIds by mutableStateOf(loadHiddenPlaylistIds())

    private fun loadSidebarNavItems(): List<NavItem> {
        val saved = AppSettings.settings.getStringOrNull("SIDEBAR_NAV_ITEMS")
        val defaultItems =
            listOf(
                NavItem("home", "Home"),
                NavItem("library", "Library"),
                NavItem("history", "History"),
                NavItem("stats", "Stats"),
                NavItem("together", "Together"),
            )
        if (saved == null) return defaultItems

        return try {
            saved.split(",").map { it ->
                val parts = it.split(":")
                val id = parts[0]
                val visible = parts[1].toBoolean()
                val label = defaultItems.find { it.id == id }?.label ?: id.replaceFirstChar { it.uppercase() }
                NavItem(id, label, visible)
            }
        } catch (_: Exception) {
            defaultItems
        }
    }

    fun saveSidebarNavItems(items: List<NavItem>) {
        sidebarNavItems = items
        val stringValue = items.joinToString(",") { "${it.id}:${it.visible}" }
        AppSettings.settings.putString("SIDEBAR_NAV_ITEMS", stringValue)
    }

    private fun loadPlaylistOrder(): List<String> {
        val saved = AppSettings.settings.getStringOrNull("PLAYLIST_ORDER") ?: return emptyList()
        return saved.split(",").filter { it.isNotBlank() }
    }

    private fun loadHiddenPlaylistIds(): Set<String> {
        val saved = AppSettings.settings.getStringOrNull("HIDDEN_PLAYLIST_IDS") ?: return emptySet()
        return saved.split(",").filter { it.isNotBlank() }.toSet()
    }

    fun savePlaylistOrder(ids: List<String>) {
        playlistOrder = ids
        AppSettings.settings.putString("PLAYLIST_ORDER", ids.joinToString(","))
    }

    fun togglePlaylistVisibility(playlistId: String) {
        val newSet = hiddenPlaylistIds.toMutableSet()
        if (playlistId in newSet) newSet.remove(playlistId) else newSet.add(playlistId)
        hiddenPlaylistIds = newSet
        AppSettings.settings.putString("HIDDEN_PLAYLIST_IDS", newSet.joinToString(","))
    }

    fun getOrderedPlaylists(playlists: List<PlaylistItem>): List<PlaylistItem> {
        if (playlistOrder.isEmpty()) return playlists
        val orderMap = playlistOrder.withIndex().associate { (i, id) -> id to i }
        return playlists.sortedWith(compareBy { orderMap[it.id] ?: Int.MAX_VALUE })
    }
}
