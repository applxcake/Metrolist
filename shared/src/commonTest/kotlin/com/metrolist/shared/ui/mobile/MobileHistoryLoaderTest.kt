package com.metrolist.shared.ui.mobile

import com.metrolist.shared.db.StoredHistoryRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MobileHistoryLoaderTest {
    private fun row(id: Long) = StoredHistoryRow(id, "song$id", "Song", "Artist", null, null, null, id, "local", null, null)

    @Test
    fun obsoletePageIsIgnoredBeforeRefreshCompletes() = stalePageDuringRefresh(pageFinishesFirst = true)

    @Test
    fun obsoletePageIsIgnoredAfterRefreshCompletes() = stalePageDuringRefresh(pageFinishesFirst = false)

    private fun stalePageDuringRefresh(pageFinishesFirst: Boolean) =
        runTest {
            val initial = (1L..100L).map(::row)
            val refreshed = (1L..150L).map(::row)
            val pageResult = CompletableDeferred<List<StoredHistoryRow>>()
            val refreshResult = CompletableDeferred<List<StoredHistoryRow>>()
            var reads = 0
            val loader =
                MobileHistoryLoader { _, cursor ->
                    if (cursor != null) {
                        pageResult.await()
                    } else if (reads++ == 0) {
                        initial
                    } else {
                        refreshResult.await()
                    }
                }
            loader.refresh(false)
            val pageJob = launch(start = CoroutineStart.UNDISPATCHED) { loader.loadMore(false) }
            val refreshJob = launch(start = CoroutineStart.UNDISPATCHED) { loader.refresh(true) }
            if (pageFinishesFirst) {
                pageResult.complete((101L..200L).map(::row))
                pageJob.join()
                assertEquals(initial, loader.rows)
                assertTrue(loader.isLoading)
            }
            refreshResult.complete(refreshed)
            refreshJob.join()
            if (!pageFinishesFirst) {
                pageResult.complete((101L..200L).map(::row))
                pageJob.join()
            }
            assertEquals(refreshed, loader.rows)
            assertEquals(
                loader.rows.size,
                loader.rows
                    .map { it.id }
                    .toSet()
                    .size,
            )
            assertFalse(loader.hasMore)
            assertFalse(loader.isLoading)
            assertFalse(loader.loadingPage)
            assertFalse(loader.failed)
        }

    @Test
    fun obsoletePageFailureDoesNotResetNewPageState() =
        runTest {
            val initial = (1L..100L).map(::row)
            val oldPage = CompletableDeferred<List<StoredHistoryRow>>()
            val newPage = CompletableDeferred<List<StoredHistoryRow>>()
            var pages = 0
            val loader =
                MobileHistoryLoader { _, cursor ->
                    if (cursor == null) {
                        initial
                    } else if (pages++ == 0) {
                        oldPage.await()
                    } else {
                        newPage.await()
                    }
                }
            loader.refresh(false)
            val oldJob = launch(start = CoroutineStart.UNDISPATCHED) { loader.loadMore(false) }
            loader.refresh(false)
            val newJob = launch(start = CoroutineStart.UNDISPATCHED) { loader.loadMore(false) }
            oldPage.completeExceptionally(IllegalStateException("Obsolete page failed"))
            oldJob.join()
            assertTrue(loader.loadingPage)
            assertFalse(loader.failed)
            newPage.complete(listOf(row(101)))
            newJob.join()
            assertEquals(initial + row(101), loader.rows)
            assertFalse(loader.loadingPage)
        }

    @Test
    fun supersededRefreshCannotOverwriteTheLatestRefresh() =
        runTest {
            val stale = CompletableDeferred<List<StoredHistoryRow>>()
            var reads = 0
            val loader = MobileHistoryLoader { _, _ -> if (reads++ == 0) stale.await() else listOf(row(2)) }
            val oldJob = launch(start = CoroutineStart.UNDISPATCHED) { assertFalse(loader.refresh(false)) }
            assertTrue(loader.refresh(true))
            stale.complete(listOf(row(1)))
            oldJob.join()
            assertEquals(listOf(row(2)), loader.rows)
            assertFalse(loader.isLoading)
        }

    @Test
    fun readFailuresCanBeRetriedWithoutDiscardingLoadedHistory() =
        runTest {
            var fail = true
            val history = listOf(row(1))
            val loader =
                MobileHistoryLoader { _, _ ->
                    if (fail) error("Read failed")
                    history
                }
            assertFalse(loader.refresh(false))
            assertTrue(loader.failed)
            assertFalse(loader.isLoading)
            fail = false
            assertTrue(loader.refresh(false))
            assertEquals(history, loader.rows)
            assertFalse(loader.failed)
            fail = true
            assertFalse(loader.refresh(false))
            assertEquals(history, loader.rows)
            fail = false
            assertTrue(loader.refresh(false))
            assertFalse(loader.failed)
        }

    @Test
    fun failedPageCanBeRetriedFromTheSameCursor() =
        runTest {
            val initial = (1L..100L).map(::row)
            var fail = true
            val loader =
                MobileHistoryLoader { _, cursor ->
                    if (cursor == null) {
                        initial
                    } else {
                        assertEquals(100L, cursor.id)
                        if (fail) error("Page failed")
                        listOf(row(101))
                    }
                }
            loader.refresh(false)
            loader.loadMore(false)
            assertTrue(loader.failed)
            assertFalse(loader.loadingPage)
            assertEquals(initial, loader.rows)
            fail = false
            loader.loadMore(false)
            assertEquals(initial + row(101), loader.rows)
            assertFalse(loader.hasMore)
            assertFalse(loader.failed)
        }

    @Test
    fun cancellationIsNotReportedAsAReadFailure() =
        runTest {
            val loader = MobileHistoryLoader { _, _ -> throw CancellationException() }
            assertFailsWith<CancellationException> { loader.refresh(false) }
            assertFalse(loader.failed)
            assertFalse(loader.isLoading)
        }
}
