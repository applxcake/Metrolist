package com.metrolist.desktop.state

import com.metrolist.desktop.state.content.loadBrowsePages
import com.metrolist.shared.model.BrowsePageData
import com.metrolist.shared.model.HomeSection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BrowsePageLoaderTest {
    @Test
    fun continuationFailureKeepsEverySuccessfullyLoadedPage() =
        runBlocking {
            val first = HomeSection("First", emptyList())
            val second = HomeSection("Second", emptyList())
            val initial = BrowsePageData("Browse", listOf(first), "next-1")
            for (successfulPages in 0..1) {
                var calls = 0
                val result =
                    loadBrowsePages(initial) { token ->
                        calls++
                        assertEquals("next-$calls", token)
                        check(calls <= successfulPages) { "Continuation unavailable" }
                        listOf(second) to "next-2"
                    }
                assertEquals(initial.copy(sections = listOf(first) + listOf(second).take(successfulPages), continuation = null), result)
                assertEquals(successfulPages + 1, calls)
            }
        }

    @Test
    fun paginationStopsAtRepeatedTokensButDoesNotSwallowCancellation() =
        runBlocking<Unit> {
            val section = HomeSection("Section", emptyList())
            val initial = BrowsePageData(sections = listOf(section), continuation = "repeat")
            var calls = 0
            val result =
                loadBrowsePages(initial) { token ->
                    calls++
                    listOf(section) to token
                }
            assertEquals(1, calls)
            assertEquals(initial.copy(sections = listOf(section, section), continuation = null), result)
            assertFailsWith<CancellationException> {
                loadBrowsePages(initial) { throw CancellationException("Cancelled browse") }
            }
        }
}
