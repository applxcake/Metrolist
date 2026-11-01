package com.metrolist.desktop.state.history

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HistoryScreenStateTest {
    @Test
    fun failedLocalReadEndsLoadingAndCanBeRetried() =
        runBlocking {
            var fail = true
            var synced = false
            val state =
                HistoryScreenState(
                    readRecentHistory = { if (fail) error("database unavailable") else emptyList() },
                    syncHistory = {
                        synced = true
                        false
                    },
                )
            coroutineScope { state.loadHistory(this) }
            assertFalse(state.isLoading)
            assertTrue(state.loadFailed)
            assertFalse(synced)
            fail = false
            coroutineScope { state.loadHistory(this) }
            assertFalse(state.isLoading)
            assertFalse(state.loadFailed)
            assertTrue(synced)
        }
}
