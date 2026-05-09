/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.state
import com.metrolist.shared.settings.Settings

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.HomePageData
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.state.GlobalInnerTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.launch

object HomeState {
    var isHomeLoading by mutableStateOf(false)
    var homePageData by mutableStateOf(HomePageData())
    var selectedChip by mutableStateOf<Chip?>(null)
    private var previousHomePageData: HomePageData? = null
    var librarySections by mutableStateOf<Map<String, List<YTItem>>>(emptyMap())

    // Scroll state cache for HomeScreen sections to prevent reset on scroll
    private val homeLazyListStates = mutableMapOf<String, LazyListState>()
    private val homeLazyGridStates = mutableMapOf<String, LazyGridState>()

    fun getLazyListState(key: String): LazyListState = homeLazyListStates.getOrPut(key) { LazyListState() }

    fun getLazyGridState(key: String): LazyGridState = homeLazyGridStates.getOrPut(key) { LazyGridState() }

    fun fetchHomeData(params: String? = null) {
        if (isHomeLoading) return
        isHomeLoading = true
        AppState.scope.launch {
            try {
                if (GlobalInnerTube.instance.visitorData == null) {
                    val data = GlobalInnerTube.instance.fetchFreshVisitorData()
                    if (data != null) {
                        Settings.shared.settings.putString("VISITOR_DATA", data)
                    }
                }

                val result = GlobalYouTubeRepository.instance.getHomePageData(params)

                if (params == null) {
                    // Follow all continuation pages (like Android reference) to surface all sections
                    val allSections = result.sections.toMutableList()
                    var continuation = result.continuation
                    while (continuation != null) {
                        val (moreSections, nextToken) =
                            GlobalYouTubeRepository.instance.getHomeSectionsContinuation(
                                continuation,
                            )
                        allSections.addAll(moreSections)
                        continuation = nextToken
                    }
                    homePageData = result.copy(sections = allSections)
                } else {
                    homePageData = result.copy(chips = homePageData.chips)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isHomeLoading = false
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
                val page = GlobalYouTubeRepository.instance.getLibrary()
                librarySections = mapOf("Library" to page.items)
            } catch (_: Exception) {
            }
        }
    }
}
