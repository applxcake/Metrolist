package com.metrolist.desktop

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class DesktopStartupTasksTest {
    @Test
    fun visitorFetchDoesNotBlockStartup() =
        runBlocking {
            val response = CompletableDeferred<String>()
            var saved: String? = null

            val job =
                launchVisitorDataFetch(
                    shouldFetch = true,
                    dispatcher = Dispatchers.Unconfined,
                    fetch = { response.await() },
                    save = { saved = it },
                )

            assertFalse(job!!.isCompleted)
            response.complete("visitor")
            job.join()
            assertEquals("visitor", saved)
        }

    @Test
    fun visitorFetchIsSkippedForAnExistingSession() =
        runBlocking {
            val job =
                launchVisitorDataFetch(
                    shouldFetch = false,
                    dispatcher = Dispatchers.Unconfined,
                    fetch = { error("should not run") },
                    save = {},
                )

            assertNull(job)
        }
}
