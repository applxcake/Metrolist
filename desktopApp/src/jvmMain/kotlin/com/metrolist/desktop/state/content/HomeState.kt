/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.HomePageData
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.db.getDatabaseBuilder
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.viewmodels.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object HomeState {
    private const val MAX_SCROLL_STATES = 32
    private val homeViewModel = HomeViewModel(getDatabaseBuilder().build(), AppState.scope)
    var uiState by mutableStateOf(HomeViewModel.HomeUiState())
        private set
    var isHomeLoading by mutableStateOf(false)
    var isLoadingMore by mutableStateOf(false)
    var homeError by mutableStateOf<String?>(null)
    var homePageData by mutableStateOf(HomePageData())
    var selectedChip by mutableStateOf<Chip?>(null)
    var librarySections by mutableStateOf<Map<String, List<YTItem>>>(emptyMap())

    // Scroll state cache for HomeScreen sections to prevent reset on scroll
    private val homeLazyListStates = boundedStateCache<LazyListState>()
    private val homeLazyGridStates = boundedStateCache<LazyGridState>()

    init {
        AppState.scope.launch {
            homeViewModel.uiState.collect { state ->
                uiState = state
                homePageData = HomePageData(
                    chips = state.chips,
                    sections = state.data.orEmpty(),
                    continuation = state.continuation,
                )
                selectedChip = state.selectedChip
                isHomeLoading = state.isLoading || state.isRefreshing
                isLoadingMore = state.isLoadingMore
                homeError = state.error
            }
        }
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

    fun fetchHomeData(
        params: String? = null,
        onComplete: () -> Unit = {},
    ) {
        val chip = params?.let { value -> uiState.chips.firstOrNull { it.params == value } }
        if (chip != null) {
            homeViewModel.toggleChip(chip)
            onComplete()
        } else {
            homeViewModel.refresh(onComplete)
        }
    }

    fun loadMoreSections() = homeViewModel.loadMoreSections()

    fun refresh() = fetchHomeData(selectedChip?.params)

    fun toggleChip(chip: Chip?) {
        homeViewModel.toggleChip(chip)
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
        librarySections = librarySections.mapValues { (_, items) -> BlockedContent.filterItems(items) }
    }

}
