package com.metrolist.android.playback

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class QueuePreCacheSchedulerTest {
    @Test
    fun preparationInterruptsUnfinishedDownloadsAndResumesCachingAfterPlayerIsReady() =
        runTest {
            val scheduler = QueuePreCacheScheduler(backgroundScope)
            val events = mutableListOf<String>()
            val download = CompletableDeferred<Unit>()
            scheduler.schedule {
                events += "cache started"
                try {
                    download.await()
                } finally {
                    events += "cache stopped"
                }
            }
            runCurrent()

            val token =
                scheduler.prepare {
                    events += "player ready"
                    42L
                }
            runCurrent()

            assertEquals(42L, token)
            assertFalse(download.isCompleted)
            assertEquals(listOf("cache started", "cache stopped", "player ready", "cache started"), events)
            download.complete(Unit)
            runCurrent()
        }

    @Test
    fun queueReplacementDuringPreparationCachesOnlyTheLatestTargetAfterPreparation() =
        runTest {
            val scheduler = QueuePreCacheScheduler(backgroundScope)
            val prepared = CompletableDeferred<Unit>()
            val events = mutableListOf<String>()
            scheduler.schedule {
                events += "old queue"
                awaitCancellation()
            }
            runCurrent()
            val preparation = launch { scheduler.prepare { prepared.await() } }
            runCurrent()

            scheduler.cancel()
            scheduler.schedule { events += "new queue" }
            runCurrent()
            assertEquals(listOf("old queue"), events)

            prepared.complete(Unit)
            preparation.join()
            runCurrent()
            assertEquals(listOf("old queue", "new queue"), events)
        }

    @Test
    fun cancelledAndFailedPreparationsReleaseCachingPriority() =
        runTest {
            val scheduler = QueuePreCacheScheduler(backgroundScope)
            var cacheStarts = 0
            scheduler.schedule {
                cacheStarts++
                awaitCancellation()
            }
            runCurrent()
            val preparation = launch { scheduler.prepare { awaitCancellation() } }
            runCurrent()
            assertEquals(1, cacheStarts)

            preparation.cancel()
            preparation.join()
            runCurrent()
            assertEquals(2, cacheStarts)

            var failed = false
            try {
                scheduler.prepare { throw IOException() }
            } catch (_: IOException) {
                failed = true
            }
            runCurrent()
            assertTrue(failed)
            assertEquals(3, cacheStarts)
        }

    @Test
    fun cancellingTheCacheDuringPreparationDoesNotRestartObsoleteDownloads() =
        runTest {
            val scheduler = QueuePreCacheScheduler(backgroundScope)
            var cacheStarts = 0
            scheduler.schedule {
                cacheStarts++
                awaitCancellation()
            }
            runCurrent()
            scheduler.prepare { scheduler.cancel() }
            runCurrent()
            assertEquals(1, cacheStarts)
        }
}
