package com.metrolist.android.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.model.BrowsePageData
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Keeps a browse page loaded while it sits under other screens on the back stack. */
class BrowseViewModel(
    private val browseId: String,
    private val params: String?,
    private val title: String?,
) : ViewModel() {
    var page by mutableStateOf(BrowsePageData(title = title))
        private set
    var isLoading by mutableStateOf(true)
        private set
    var isLoadingMore by mutableStateOf(false)
        private set
    var loadFailed by mutableStateOf(false)
        private set
    var loadMoreFailed by mutableStateOf(false)
        private set

    init {
        load()
    }

    fun load() {
        isLoading = true
        loadFailed = false
        viewModelScope.launch {
            try {
                val loaded = GlobalYouTubeRepository.instance.getBrowsePageData(browseId, params, title)
                page = loaded.copy(sections = BlockedContent.filterSections(loaded.sections))
            } catch (throwable: CancellationException) {
                throw throwable
            } catch (_: Exception) {
                loadFailed = true
            } finally {
                isLoading = false
            }
        }
    }

    fun loadMore() {
        val continuation = page.continuation
        if (continuation == null || isLoadingMore) return
        isLoadingMore = true
        loadMoreFailed = false
        viewModelScope.launch {
            try {
                val (sections, next) =
                    GlobalYouTubeRepository.instance.getHomeSectionsContinuation(
                        continuation,
                        isPersonal = true,
                    )
                page = page.copy(sections = page.sections + BlockedContent.filterSections(sections), continuation = next)
            } catch (throwable: CancellationException) {
                throw throwable
            } catch (_: Exception) {
                loadMoreFailed = true
            } finally {
                isLoadingMore = false
            }
        }
    }
}
