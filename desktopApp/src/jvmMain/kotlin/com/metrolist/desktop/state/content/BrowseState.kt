/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.model.BrowsePageData
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.NavigationState
import com.metrolist.shared.youtube.logging.YtLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object BrowseState {
    var selectedBrowseId by mutableStateOf<String?>(null)
    var selectedBrowseParams by mutableStateOf<String?>(null)
    var selectedBrowseTitle by mutableStateOf<String?>(null)
    var browsePageData by mutableStateOf(BrowsePageData())
    var isBrowseLoading by mutableStateOf(false)

    init {
        AppState.scope.launch {
            BlockedContent.version.drop(1).collect {
                browsePageData = browsePageData.withoutBlockedContent()
            }
        }
    }

    fun fetchBrowseData(
        browseId: String,
        params: String? = null,
        title: String? = null,
        addToHistory: Boolean = true,
    ) {
        selectedBrowseId = browseId
        selectedBrowseParams = params
        selectedBrowseTitle = title
        isBrowseLoading = true
        browsePageData = BrowsePageData(title = title)

        PlaylistAlbumState.selectedLocalPlaylist = null
        PlaylistAlbumState.selectedPlaylistId = null
        PlaylistAlbumState.selectedAlbumId = null
        ArtistState.selectedArtistId = null
        UiState.showIntegrations = false

        if (addToHistory) {
            NavigationState.navigateTo(browseId = browseId, browseParams = params, browseTitle = title)
        }

        AppState.scope.launch {
            try {
                val pageData = withContext(Dispatchers.IO) {
                    val result = GlobalYouTubeRepository.instance.getBrowsePageData(browseId, params, title)
                    val allSections = result.sections.toMutableList()
                    var continuation = result.continuation
                    while (continuation != null) {
                        val (moreSections, nextToken) = GlobalYouTubeRepository.instance.getHomeSectionsContinuation(continuation)
                        allSections.addAll(moreSections)
                        continuation = nextToken
                    }
                    result.copy(sections = allSections, continuation = null)
                }
                browsePageData = pageData.withoutBlockedContent()
                selectedBrowseTitle = browsePageData.title ?: title
            } catch (e: Exception) {
                YtLogger.e("BrowseState", "fetchBrowseData failed for $browseId: ${e.message}", e)
            } finally {
                isBrowseLoading = false
            }
        }
    }

    fun clear() {
        selectedBrowseId = null
        selectedBrowseParams = null
        selectedBrowseTitle = null
        browsePageData = BrowsePageData()
        isBrowseLoading = false
    }

    private fun BrowsePageData.withoutBlockedContent(): BrowsePageData =
        copy(sections = BlockedContent.filterSections(sections))
}
