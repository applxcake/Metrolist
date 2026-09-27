/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state.content

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.desktop.state.app.AppState
import com.metrolist.desktop.state.app.DesktopNavigation
import com.metrolist.desktop.storage.DownloadManager
import com.metrolist.desktop.storage.DownloadedFile
import com.metrolist.shared.settings.LibrarySortMode
import com.metrolist.shared.settings.LibraryViewType
import com.metrolist.shared.settings.NavItem
import com.metrolist.shared.settings.NavigationId
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.navigation.Screen
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

object LibraryState {
    // Download manager state
    var downloadStates by mutableStateOf(DownloadManager.downloadStates.value)
    var downloadProgress by mutableStateOf(DownloadManager.downloadProgress.value)
    var downloadedFiles by mutableStateOf<List<DownloadedFile>>(DownloadManager.downloadedFiles.value)
        private set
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
            DownloadManager.downloadedFiles.collectLatest { files ->
                downloadedFiles = files
                isDownloadManagerLoaded = true
            }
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

    private fun loadSidebarNavItems(): List<NavItem> {
        val saved = Settings.shared.sidebarNavItems
        val defaultItems =
            listOf(
                NavItem(NavigationId.HOME),
                NavItem(NavigationId.LIBRARY),
                NavItem(NavigationId.HISTORY),
                NavItem(NavigationId.STATISTICS),
                NavItem(NavigationId.LISTEN_TOGETHER),
            )

        return try {
            saved.split(",").map { item: String ->
                val parts = item.split(":")
                val id = parts[0]
                val visible = parts[1].toBoolean()
                NavItem(id, visible)
            }
        } catch (_: Exception) {
            defaultItems
        }
    }

    var isEditingSidebar by mutableStateOf(false)

    fun saveSidebarNavItems(items: List<NavItem>) {
        sidebarNavItems = items
        val stringValue = items.joinToString(",") { "${it.id}:${it.visible}" }
        Settings.shared.sidebarNavItems = stringValue
    }

    fun navigateToAutoPlaylist(type: String) {
        DesktopNavigation.navigate(Screen.AutoPlaylist(type))
    }
}
