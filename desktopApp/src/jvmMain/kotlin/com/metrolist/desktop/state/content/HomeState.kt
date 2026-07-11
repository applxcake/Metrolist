/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.logging.YtLogger

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.HomePageData
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object HomeState {
    private const val MAX_SCROLL_STATES = 32
    private var homeLoadJob: Job? = null
    private var homeRequestId = 0L
    var isHomeLoading by mutableStateOf(false)
    var homePageData by mutableStateOf(HomePageData())
    var selectedChip by mutableStateOf<Chip?>(null)
    private var previousHomePageData: HomePageData? = null
    var librarySections by mutableStateOf<Map<String, List<YTItem>>>(emptyMap())

    // Scroll state cache for HomeScreen sections to prevent reset on scroll
    private val homeLazyListStates = boundedStateCache<LazyListState>()
    private val homeLazyGridStates = boundedStateCache<LazyGridState>()

    init {
        AppState.scope.launch {
            BlockedContent.version.drop(1).collect {
                applyBlockedContentFilter()
            }
        }
    }

    fun getLazyListState(key: String): LazyListState = homeLazyListStates.getOrPut(key) { LazyListState() }

    fun getLazyGridState(key: String): LazyGridState = homeLazyGridStates.getOrPut(key) { LazyGridState() }

    private fun <T> boundedStateCache() =
        object : LinkedHashMap<String, T>(MAX_SCROLL_STATES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, T>?): Boolean =
                size > MAX_SCROLL_STATES
        }

    fun fetchHomeData(params: String? = null) {
        val requestId = ++homeRequestId
        homeLoadJob?.cancel()
        YtLogger.d("HomeState", "fetchHomeData called params=$params")
        isHomeLoading = true
        val existingChips = homePageData.chips
        homeLoadJob = AppState.scope.launch {
            try {
                val updatedHomePageData =
                    withContext(Dispatchers.IO) {
                        if (GlobalInnerTube.instance.visitorData == null) {
                            YtLogger.d("HomeState", "visitorData null, fetching fresh...")
                            val data = GlobalInnerTube.instance.fetchFreshVisitorData()
                            if (data != null) {
                                Settings.shared.visitorData = data
                                YtLogger.d("HomeState", "visitorData fetched: $data")
                            } else {
                                YtLogger.w("HomeState", "fetchFreshVisitorData returned null")
                            }
                        }

                        val result = GlobalYouTubeRepository.instance.getHomePageData(params)
                        YtLogger.d("HomeState", "getHomePageData returned sections=${result.sections.size} chips=${result.chips.size} continuation=${result.continuation != null}")
                        result.sections.forEachIndexed { i, s ->
                            YtLogger.d("HomeState", "  section[$i]: title='${s.title}' browseId=${s.browseId} items=${s.items.size} isList=${s.isListStyle}")
                            s.items.take(3).forEach { item ->
                                YtLogger.d("HomeState", "    item: ${item::class.simpleName} id=${(item as? com.metrolist.shared.model.SongItem)?.id ?: item.title}")
                            }
                        }

                        if (params == null) {
                            // Follow all continuation pages (like Android reference) to surface all sections
                            val allSections = result.sections.toMutableList()
                            var continuation = result.continuation
                            while (continuation != null) {
                                val (moreSections, nextToken) =
                                    GlobalYouTubeRepository.instance.getHomeSectionsContinuation(
                                        continuation,
                                    )
                                YtLogger.d("HomeState", "continuation returned ${moreSections.size} sections")
                                allSections.addAll(moreSections)
                                continuation = nextToken
                            }
                            result.copy(sections = allSections)
                        } else {
                            result.copy(chips = existingChips)
                        }
                    }

                if (homeRequestId != requestId) return@launch
                homePageData = updatedHomePageData.withoutBlockedContent()
                if (params == null) {
                    YtLogger.d("HomeState", "homePageData updated with ${updatedHomePageData.sections.size} total sections")
                } else {
                    YtLogger.d("HomeState", "homePageData updated with chip filter")
                }
            } catch (e: Exception) {
                YtLogger.e("HomeState", "fetchHomeData failed: ${e.message}", e)
            } finally {
                if (homeRequestId == requestId) isHomeLoading = false
            }
        }
    }

    fun toggleChip(chip: Chip?) {
        if (chip == null || chip == selectedChip && previousHomePageData != null) {
            homePageData = previousHomePageData ?: homePageData
            previousHomePageData = null
            selectedChip = null
            return
        }

        if (selectedChip == null) {
            previousHomePageData = homePageData
        }

        selectedChip = chip
        fetchHomeData(chip.params)
    }

    fun fetchLibraryData() {
        AppState.scope.launch {
            try {
                val page = withContext(Dispatchers.IO) { GlobalYouTubeRepository.instance.getLibrary() }
                librarySections = mapOf("Library" to BlockedContent.filterItems(page.items))
            } catch (_: Exception) {
            }
        }
    }

    private fun applyBlockedContentFilter() {
        homePageData = homePageData.withoutBlockedContent()
        previousHomePageData = previousHomePageData?.withoutBlockedContent()
        librarySections = librarySections.mapValues { (_, items) -> BlockedContent.filterItems(items) }
    }

    private fun HomePageData.withoutBlockedContent(): HomePageData =
        copy(sections = BlockedContent.filterSections(sections))
}
