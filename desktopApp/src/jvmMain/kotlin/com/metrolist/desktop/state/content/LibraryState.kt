/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.desktop.utils.DownloadManager
import com.metrolist.desktop.utils.DownloadedFile
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.HiddenLibraryItem
import com.metrolist.shared.settings.HiddenLibraryItems
import com.metrolist.shared.settings.LibrarySortMode
import com.metrolist.shared.settings.LibraryViewType
import com.metrolist.shared.settings.NavItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.NavigationState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object LibraryState {
    // Download manager state
    var downloadStates by mutableStateOf(DownloadManager.downloadStates.value)
    var downloadProgress by mutableStateOf(DownloadManager.downloadProgress.value)
    var downloadedFiles by mutableStateOf<List<DownloadedFile>>(emptyList())
    var isDownloadManagerLoaded by mutableStateOf(false)
    var sessionCompletedCount by mutableStateOf(DownloadManager.sessionCompletedCount.value)
    var sessionTotalCount by mutableStateOf(DownloadManager.sessionTotalCount.value)
    var downloadTitles by mutableStateOf(DownloadManager.downloadTitles.value)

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
            DownloadManager.downloadTitles.collectLatest { titles ->
                downloadTitles = titles
            }
        }
        AppState.scope.launch {
            DownloadManager.sessionCompletedCount.collectLatest { count ->
                sessionCompletedCount = count
            }
        }
        AppState.scope.launch {
            DownloadManager.sessionTotalCount.collectLatest { count ->
                sessionTotalCount = count
            }
        }
        AppState.scope.launch {
            downloadedFiles = withContext(Dispatchers.IO) { DownloadManager.getDownloadedFiles() }
            isDownloadManagerLoaded = true
        }
    }

    var libraryViewType by mutableStateOf(Settings.shared.libraryViewType)
        private set

    fun updateLibraryViewType(type: LibraryViewType) {
        libraryViewType = type
        Settings.shared.libraryViewType = type
    }

    var editPlaylistViewType by mutableStateOf(Settings.shared.editPlaylistViewType)
        private set

    fun updateEditPlaylistViewType(type: LibraryViewType) {
        editPlaylistViewType = type
        Settings.shared.editPlaylistViewType = type
    }

    var librarySortMode by mutableStateOf(Settings.shared.librarySortMode)
        private set

    fun updateLibrarySortMode(mode: LibrarySortMode) {
        librarySortMode = mode
        Settings.shared.librarySortMode = mode
    }

    // Sidebar Navigation items
    var sidebarNavItems by mutableStateOf(loadSidebarNavItems())
    var isEditingSidebar by mutableStateOf(false)

    // Sidebar playlist order/visibility
    var playlistOrder by mutableStateOf(emptyList<String>())
    var hiddenPlaylistIds by mutableStateOf(emptyList<String>())
    var hiddenLibraryItemKeys by mutableStateOf(HiddenLibraryItems.keys())
        private set

    fun refreshHiddenLibraryItems() {
        hiddenLibraryItemKeys = HiddenLibraryItems.keys()
    }

    fun isHiddenLibraryItem(item: YTItem): Boolean = HiddenLibraryItem.from(item).key in hiddenLibraryItemKeys

    private fun loadSidebarNavItems(): List<NavItem> {
        val saved = Settings.shared.sidebarNavItems
        val defaultItems =
            listOf(
                NavItem("home", "Home"),
                NavItem("library", "Library"),
                NavItem("history", "History"),
                NavItem("stats", "Stats"),
                NavItem("together", "Together"),
            )

        return try {
            saved.split(",").map { item: String ->
                val parts = item.split(":")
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
        Settings.shared.sidebarNavItems = stringValue
    }

    // TODO: use room for these
    private fun loadPlaylistOrder(): List<String> {
        // val saved = Settings.shared.settings.getStringOrNull("PLAYLIST_ORDER") ?: return emptyList()
        // return saved.split(",").filter { it.isNotBlank() }
        return emptyList()
    }

    private fun loadHiddenPlaylistIds(): Set<String> {
        // val saved = Settings.shared.settings.getStringOrNull("HIDDEN_PLAYLIST_IDS") ?: return emptySet()
        // return saved.split(",").filter { it.isNotBlank() }.toSet()
        return emptySet()
    }

    fun savePlaylistOrder(ids: List<String>) {
        // playlistOrder = ids
        // Settings.shared.settings.putString("PLAYLIST_ORDER", ids.joinToString(","))
    }

    fun togglePlaylistVisibility(playlistId: String) {
        val newSet = hiddenPlaylistIds.toMutableSet()
        if (playlistId in newSet) newSet.remove(playlistId) else newSet.add(playlistId)
        hiddenPlaylistIds = newSet.toList()
    }

    fun getOrderedPlaylists(playlists: List<PlaylistItem>): List<PlaylistItem> {
        if (playlistOrder.isEmpty()) return playlists
        val orderMap = playlistOrder.withIndex().associate { (i, id) -> id to i }
        return playlists.sortedWith(compareBy { orderMap[it.id] ?: Int.MAX_VALUE })
    }

    fun navigateToAutoPlaylist(type: String) {
        NavigationState.navigateTo(localPlaylist = type)
    }
}
