package com.metrolist.shared.repository

import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.model.LyricsTimingKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LyricsProviderSearchTest {
    @Test
    fun searchesOnlyExpandedProvidersIncludingDisabledOnesAndCachesResults() =
        runTest {
            val calls = mutableListOf<LyricsProvider>()
            val slow = CompletableDeferred<Unit>()
            val search =
                LyricsProviderSearch(this, "LRCLIB,BETTERLYRICS") { provider ->
                    calls += provider
                    if (provider == LyricsProvider.BETTERLYRICS) slow.await()
                    listOf(LyricsProviderResult(provider, provider.name, "Lyrics", LyricsTimingKind.UNSYNCED))
                }
            assertEquals(
                listOf(LyricsProvider.USER) + LyricsProvider.parseUserOrderFromStoredCsv("LRCLIB,BETTERLYRICS") +
                    LyricsProvider.afterUserLyricsFallbacks,
                search.groups.value.map { it.provider },
            )
            assertTrue(calls.isEmpty())
            assertEquals(1 + LyricsProvider.userConfigurable.size + LyricsProvider.afterUserLyricsFallbacks.size, search.groups.value.size)
            search.toggle(LyricsProvider.BETTERLYRICS)
            search.toggle(LyricsProvider.LRCLIB)
            runCurrent()
            assertEquals(listOf(LyricsProvider.BETTERLYRICS, LyricsProvider.LRCLIB), calls)
            assertTrue(
                search.groups.value
                    .first { it.provider == LyricsProvider.BETTERLYRICS }
                    .loading,
            )
            assertEquals(
                1,
                search.groups.value
                    .first { it.provider == LyricsProvider.LRCLIB }
                    .results
                    ?.size,
            )
            search.toggle(LyricsProvider.LRCLIB)
            search.toggle(LyricsProvider.LRCLIB)
            runCurrent()
            assertEquals(2, calls.size)
            slow.complete(Unit)
            runCurrent()
            assertTrue(search.groups.value.none { it.loading })
            search.cancel()
        }

    @Test
    fun collapseAndDismissCancelRequestsAndFailedGroupsCanRetry() =
        runTest {
            var cancelled = 0
            var attempts = 0
            val search =
                LyricsProviderSearch(this, "LRCLIB,BETTERLYRICS") { provider ->
                    if (provider == LyricsProvider.LRCLIB && attempts++ == 0) error("Offline")
                    try {
                        awaitCancellation()
                    } finally {
                        cancelled++
                    }
                }
            search.toggle(LyricsProvider.LRCLIB)
            runCurrent()
            assertTrue(
                search.groups.value
                    .first { it.provider == LyricsProvider.LRCLIB }
                    .failed,
            )
            search.toggle(LyricsProvider.LRCLIB)
            search.toggle(LyricsProvider.LRCLIB)
            search.toggle(LyricsProvider.BETTERLYRICS)
            runCurrent()
            search.toggle(LyricsProvider.BETTERLYRICS)
            runCurrent()
            assertEquals(1, cancelled)
            assertFalse(
                search.groups.value
                    .first { it.provider == LyricsProvider.BETTERLYRICS }
                    .loading,
            )
            search.cancel()
            runCurrent()
            assertEquals(2, cancelled)
            search.toggle(LyricsProvider.YOUTUBE)
            assertFalse(
                search.groups.value
                    .last()
                    .expanded,
            )
        }

    @Test
    fun selectionCancelsOtherProvidersAndCannotApplyTwiceOrAfterDismissal() =
        runTest {
            val result = LyricsProviderResult(LyricsProvider.LRCLIB, "LRCLIB", "Lyrics", LyricsTimingKind.UNSYNCED)
            var cancelled = false
            val search =
                LyricsProviderSearch(this, "LRCLIB,BETTERLYRICS") { provider ->
                    if (provider == LyricsProvider.LRCLIB) {
                        listOf(result)
                    } else {
                        try {
                            awaitCancellation()
                        } finally {
                            cancelled = true
                        }
                    }
                }
            val selected = mutableListOf<LyricsProviderResult>()
            search.toggle(LyricsProvider.LRCLIB)
            search.toggle(LyricsProvider.BETTERLYRICS)
            runCurrent()
            search.select(result, selected::add)
            search.select(result, selected::add)
            runCurrent()
            assertEquals(listOf(result), selected)
            assertTrue(cancelled)
            val dismissed = LyricsProviderSearch(this, "LRCLIB") { listOf(result) }
            dismissed.toggle(LyricsProvider.LRCLIB)
            runCurrent()
            dismissed.cancel()
            dismissed.select(result, selected::add)
            assertEquals(1, selected.size)
        }

    @Test
    fun emptyResultsAreCachedUntilThePopupCloses() =
        runTest {
            var calls = 0
            val search =
                LyricsProviderSearch(this, "LRCLIB") {
                    calls++
                    emptyList()
                }
            search.toggle(LyricsProvider.LRCLIB)
            runCurrent()
            search.toggle(LyricsProvider.LRCLIB)
            search.toggle(LyricsProvider.LRCLIB)
            runCurrent()
            assertEquals(1, calls)
            assertEquals(
                emptyList(),
                search.groups.value
                    .first { it.provider == LyricsProvider.LRCLIB }
                    .results,
            )
            search.cancel()
        }

    @Test
    fun previewsRetainTimestampsAndPlainLyrics() {
        assertEquals(
            "[00:24.25] First\n[01:03.07] Second",
            lyricsResultPreview(
                listOf(
                    LyricsEntry(24_250, "First"),
                    LyricsEntry(63_070, "Second"),
                ),
            ),
        )
        assertEquals("First\nSecond", lyricsResultPreview(listOf(LyricsEntry(0, "First"), LyricsEntry(0, "Second"))))
    }
}
