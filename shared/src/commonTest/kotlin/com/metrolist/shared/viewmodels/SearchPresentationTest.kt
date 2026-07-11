package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.SearchFilter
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
        val state = SearchViewModel.SearchUiState(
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
        val searching = SearchViewModel.SearchUiState(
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
}
