package com.metrolist.shared.ui.mobile

import com.metrolist.shared.db.StoredHistoryRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MobileHistoryLoaderTest {
    private fun row(id: Long) = StoredHistoryRow(id, "song$id", "Song", "Artist", null, null, null, id, "local", null, null)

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
