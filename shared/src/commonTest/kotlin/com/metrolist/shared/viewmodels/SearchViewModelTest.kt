package com.metrolist.shared.viewmodels

import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        Settings.shared.pauseSearchHistory = true
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun typingLoadsOnlySuggestionsAndSubmittingLoadsOneSummary() =
        runTest {
            val engine = MockEngine { respond("{}", headers = headersOf(HttpHeaders.ContentType, "application/json")) }
            val client = HttpClient(engine) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
            try {
                val viewModel = SearchViewModel(backgroundScope, YouTubeRepository(InnerTube(client, retryDelay = {})))
                viewModel.onQueryChange("partial")
                advanceTimeBy(200)
                viewModel.onQueryChange("complete")
                advanceTimeBy(300)
                val suggestions = viewModel.uiState.first { it.searchSuggestions != null }
                runCurrent()
                assertFalse(suggestions.isQuerySubmitted)
                assertNull(suggestions.searchSummary)
                assertEquals(listOf("get_search_suggestions"), engine.requestHistory.map { it.url.encodedPath.substringAfterLast('/') })

                viewModel.searchQuery("complete")
                val submitted = viewModel.uiState.first { it.searchSummary != null && !it.isSearching }
                assertTrue(submitted.isQuerySubmitted)
                assertNull(submitted.searchSuggestions)
                assertEquals(
                    listOf("get_search_suggestions", "search"),
                    engine.requestHistory.map { it.url.encodedPath.substringAfterLast('/') },
                )
            } finally {
                client.close()
            }
        }

    @Test
    fun explicitPreviewCancelsDebounceAndStillLoadsResults() =
        runTest {
            val engine = MockEngine { respond("{}", headers = headersOf(HttpHeaders.ContentType, "application/json")) }
            val client = HttpClient(engine) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
            try {
                val viewModel = SearchViewModel(backgroundScope, YouTubeRepository(InnerTube(client, retryDelay = {})))
                viewModel.onQueryChange("preview")
                advanceTimeBy(100)
                viewModel.previewSearchQuery("preview")
                val preview = viewModel.uiState.first { it.searchSummary != null && !it.isSearching }
                advanceTimeBy(500)
                runCurrent()
                assertTrue(preview.isQuerySubmitted)
                assertEquals(listOf("search"), engine.requestHistory.map { it.url.encodedPath.substringAfterLast('/') })
                assertTrue(Settings.shared.searchHistory.isBlank())
            } finally {
                client.close()
            }
        }

    @Test
    fun recentSongsRespectBlocksBeforeAndAfterRestoringHistory() =
        runTest {
            val client = HttpClient(MockEngine { error("Recent songs must not fetch the network") })
            try {
                val repository = YouTubeRepository(InnerTube(client))
                val blocked = SongItem("blocked", "Blocked", null, emptyList(), null)
                val clean = blocked.copy(id = "clean", title = "Clean")
                val viewModel = SearchViewModel(backgroundScope, repository)
                runCurrent()
                viewModel.addPlayedSearchSong(blocked)
                viewModel.addPlayedSearchSong(clean)
                val persisted = Settings.shared.recentPlayedSearchSongsJson

                BlockedContent.rememberDislikedSong(blocked)
                runCurrent()
                assertEquals(listOf(clean), viewModel.uiState.value.recentSearchItems)
                viewModel.close()

                val restored = SearchViewModel(backgroundScope, repository)
                runCurrent()
                assertEquals(listOf(clean), restored.uiState.value.recentSearchItems)
                BlockedContent.unblockSong(blocked.id)
                runCurrent()
                assertEquals(listOf(clean, blocked), restored.uiState.value.recentSearchItems)
                assertEquals(persisted, Settings.shared.recentPlayedSearchSongsJson)
            } finally {
                client.close()
            }
        }

    @Test
    fun editingVisibleRecentSongsPreservesHiddenHistoryUntilExplicitlyCleared() =
        runTest {
            val client = HttpClient(MockEngine { error("Recent songs must not fetch the network") })
            try {
                val viewModel = SearchViewModel(backgroundScope, YouTubeRepository(InnerTube(client)))
                val blocked = SongItem("blocked", "Blocked", null, emptyList(), null)
                val clean = blocked.copy(id = "clean", title = "Clean")
                runCurrent()
                viewModel.addPlayedSearchSong(blocked)
                BlockedContent.rememberDislikedSong(blocked)
                runCurrent()
                viewModel.addPlayedSearchSong(clean)
                assertEquals(listOf(clean), viewModel.uiState.value.recentSearchItems)
                viewModel.removeRecentPlayedSearchSong(clean)
                assertTrue(
                    viewModel.uiState.value.recentSearchItems
                        .isEmpty(),
                )

                BlockedContent.unblockSong(blocked.id)
                runCurrent()
                assertEquals(listOf(blocked), viewModel.uiState.value.recentSearchItems)
                BlockedContent.rememberDislikedSong(blocked)
                runCurrent()
                viewModel.clearRecentPlayedSearchSongs()
                BlockedContent.unblockSong(blocked.id)
                runCurrent()
                assertTrue(
                    viewModel.uiState.value.recentSearchItems
                        .isEmpty(),
                )
                assertTrue(Settings.shared.recentPlayedSearchSongsJson.isBlank())
            } finally {
                client.close()
            }
        }
}
