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
import com.metrolist.shared.model.BrowsePageData
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.youtube.logging.YtLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object BrowseState {
    private var browseLoadJob: Job? = null
    private var activeBrowseRequest: Triple<String, String?, String?>? = null
    var selectedBrowseId by mutableStateOf<String?>(null)
    var selectedBrowseParams by mutableStateOf<String?>(null)
    var selectedBrowseTitle by mutableStateOf<String?>(null)
    var browsePageData by mutableStateOf(BrowsePageData())
    private var unfilteredBrowsePageData = BrowsePageData()
    var isBrowseLoading by mutableStateOf(false)

    init {
        AppState.scope.launch {
            BlockedContent.version.drop(1).collect {
                browsePageData = unfilteredBrowsePageData.withoutBlockedContent()
            }
        }
    }

    fun fetchBrowseData(
        browseId: String,
        params: String? = null,
        title: String? = null,
        addToHistory: Boolean = true,
    ) {
        PodcastState.clear()
        selectedBrowseId = browseId
        selectedBrowseParams = params
        selectedBrowseTitle = title
        isBrowseLoading = true
        browsePageData = BrowsePageData(title = title)
        unfilteredBrowsePageData = BrowsePageData(title = title)

        PlaylistAlbumState.selectedLocalPlaylist = null
        PlaylistAlbumState.selectedPlaylistId = null
        PlaylistAlbumState.selectedAlbumId = null
        ArtistState.selectedArtistId = null

        if (addToHistory) {
            DesktopNavigation.navigate(Screen.Browse(browseId, params, title))
        }

        val requestKey = Triple(browseId, params, title)
        activeBrowseRequest = requestKey
        browseLoadJob?.cancel()
        browseLoadJob =
            AppState.scope.launch {
                try {
                    val pageData =
                        withContext(Dispatchers.IO) {
                            loadBrowsePages(GlobalYouTubeRepository.instance.getBrowsePageData(browseId, params, title)) { continuation ->
                                GlobalYouTubeRepository.instance.getHomeSectionsContinuation(continuation, isPersonal = true)
                            }
                        }
                    if (activeBrowseRequest == requestKey) {
                        unfilteredBrowsePageData = pageData
                        browsePageData = unfilteredBrowsePageData.withoutBlockedContent()
                        selectedBrowseTitle = browsePageData.title ?: title
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    YtLogger.e("BrowseState", "fetchBrowseData failed for $browseId: ${e.message}", e)
                } finally {
                    if (activeBrowseRequest == requestKey) isBrowseLoading = false
                }
            }
    }

    fun clear() {
        browseLoadJob?.cancel()
        activeBrowseRequest = null
        selectedBrowseId = null
        selectedBrowseParams = null
        selectedBrowseTitle = null
        browsePageData = BrowsePageData()
        unfilteredBrowsePageData = BrowsePageData()
        isBrowseLoading = false
    }

    private fun BrowsePageData.withoutBlockedContent(): BrowsePageData = copy(sections = BlockedContent.filterSections(sections))
}

private const val MAX_BROWSE_PAGES = 50
private const val MAX_BROWSE_SECTIONS = 1_000

internal suspend fun loadBrowsePages(
    initial: BrowsePageData,
    loadContinuation: suspend (String) -> Pair<List<HomeSection>, String?>,
): BrowsePageData {
    val sections = initial.sections.take(MAX_BROWSE_SECTIONS).toMutableList()
    val seenContinuations = mutableSetOf<String>()
    var continuation = initial.continuation
    var pageCount = 1
    while (
        continuation != null &&
        seenContinuations.add(continuation) &&
        pageCount++ < MAX_BROWSE_PAGES &&
        sections.size < MAX_BROWSE_SECTIONS
    ) {
        val (moreSections, nextToken) =
            try {
                loadContinuation(continuation)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                break
            }
        sections.addAll(moreSections.take(MAX_BROWSE_SECTIONS - sections.size))
        continuation = nextToken
    }
    return initial.copy(sections = sections, continuation = null)
}
