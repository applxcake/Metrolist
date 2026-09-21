package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SearchResultPage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchPresentationTest {
    @Test
    fun historyRoundTripsDelimiterCharactersAsJson() {
        val history = listOf("earth, wind & fire", "simon | garfunkel")

        assertEquals(history, SearchHistoryCodec.decode(SearchHistoryCodec.encode(history)))
    }

    @Test
    fun historyMigratesCommaAndPipeFormats() {
        assertEquals(listOf("one", "two"), SearchHistoryCodec.decode("one,two"))
        assertEquals(listOf("one", "two"), SearchHistoryCodec.decode("one|two"))
    }

    @Test
    fun presentationClearsSuggestionsBelowThresholdAndAfterSubmission() {
        assertEquals(SearchPresentation.IDLE, searchPresentation("a", false, true))
        assertEquals(SearchPresentation.SUGGESTIONS, searchPresentation("ab", false, true))
        assertEquals(SearchPresentation.RESULTS, searchPresentation("ab", true, true))
    }

    @Test
    fun requestKeyIncludesQueryFilterAndSubmission() {
        val state =
            SearchViewModel.SearchUiState(
                query = "query",
                selectedFilter = SearchFilter.SONG,
                isQuerySubmitted = true,
            )

        assertTrue(isCurrentSearchRequest(state, "query", SearchFilter.SONG, true))
        assertFalse(isCurrentSearchRequest(state, "old", SearchFilter.SONG, true))
        assertFalse(isCurrentSearchRequest(state, "query", SearchFilter.ALBUM, true))
        assertFalse(isCurrentSearchRequest(state, "query", SearchFilter.SONG, false))
    }

    @Test
    fun queryChangeReturnsSearchingResultsToIdleOrSuggestions() {
        val searching =
            SearchViewModel.SearchUiState(
                query = "old query",
                isQuerySubmitted = true,
                isSearching = true,
            )

        val idle = queryChangeState(searching, "a")
        assertEquals("a", idle.query)
        assertFalse(idle.isQuerySubmitted)
        assertFalse(idle.isSearching)

        val suggestions = queryChangeState(searching, "new query")
        assertFalse(suggestions.isQuerySubmitted)
        assertFalse(suggestions.isSearching)
    }

    @Test
    fun submittedQuerySuppressesPendingPrivatePreview() {
        val submitted = SearchViewModel.SearchUiState(query = "query", isQuerySubmitted = true)

        assertFalse(shouldPreviewSearch(submitted, "query"))
        assertTrue(shouldPreviewSearch(submitted, "new query"))
        assertTrue(shouldPreviewSearch(submitted.copy(isQuerySubmitted = false), "query"))
    }

    @Test
    fun continuationPagesAppendWithoutDuplicates() {
        val current =
            SearchResultPage(
                items = listOf(BrowseItem("one", "One")),
                continuation = "requested",
            )
        val next =
            SearchResultPage(
                items = listOf(BrowseItem("one", "One again"), BrowseItem("two", "Two")),
                continuation = "next",
            )

        val merged = appendSearchResultPage(current, next, "requested")

        assertEquals(listOf("one", "two"), merged.items.map { it.id })
        assertEquals("next", merged.continuation)
    }

    @Test
    fun repeatedContinuationTokenStopsPagination() {
        val merged =
            appendSearchResultPage(
                current = SearchResultPage(emptyList(), "same-token"),
                next = SearchResultPage(emptyList(), "same-token"),
                requestedContinuation = "same-token",
            )

        assertEquals(null, merged.continuation)
    }

    @Test
    fun hidingPodcastsClearsAnActiveEpisodeFilter() {
        val filtered = SearchResultPage(listOf(BrowseItem("episode", "Episode")), "next")
        val state =
            SearchViewModel.SearchUiState(
                selectedFilter = SearchFilter.EPISODE,
                unfilteredResults = filtered,
                filteredResults = filtered,
            )

        val updated = state.clearUnavailableSearchFilter(hideVideoSongs = false, hidePodcasts = true)

        assertEquals(null, updated.selectedFilter)
        assertEquals(null, updated.unfilteredResults)
        assertEquals(null, updated.filteredResults)
        assertEquals(state, state.clearUnavailableSearchFilter(hideVideoSongs = false, hidePodcasts = false))
    }

    @Test
    fun paginationRequiresIdleFilteredStateWithContinuation() {
        val ready =
            SearchViewModel.SearchUiState(
                selectedFilter = SearchFilter.SONG,
                filteredResults = SearchResultPage(emptyList(), "next"),
            )

        assertTrue(canLoadMoreFilteredResults(ready, null))
        assertFalse(canLoadMoreFilteredResults(ready.copy(isSearching = true), null))
        assertFalse(canLoadMoreFilteredResults(ready.copy(isLoadingMore = true), null))
        assertFalse(canLoadMoreFilteredResults(ready, "next"))
    }

    @Test
    fun routedYouTubeUrlsAreNotSearchHistoryEntries() {
        assertFalse(shouldAddSearchHistory("https://youtu.be/dQw4w9WgXcQ", paused = false))
        assertTrue(shouldAddSearchHistory("never gonna give you up", paused = false))
        assertFalse(shouldAddSearchHistory("never gonna give you up", paused = true))
    }
}
