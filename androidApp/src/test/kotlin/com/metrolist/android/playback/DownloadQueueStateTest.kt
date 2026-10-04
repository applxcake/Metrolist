package com.metrolist.android.playback

import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.sabr.SabrBootstrap
import com.metrolist.innertubex.sabr.SabrFormatId
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class DownloadQueueStateTest {
    @Test
    fun onlyQueuedAndRunningDownloadsKeepTheServiceAlive() {
        assertTrue(DownloadQueueState.QUEUED.isRunnable)
        assertTrue(DownloadQueueState.RUNNING.isRunnable)
        assertFalse(DownloadQueueState.PAUSED.isRunnable)
        assertFalse(DownloadQueueState.FAILED.isRunnable)
        assertFalse(DownloadQueueState.COMPLETED.isRunnable)
        assertFalse(DownloadQueueState.CANCELLED.isRunnable)
    }

    @Test
    fun playlistDownloadIntentUsesStableRemoteIdsOnly() {
        assertEquals("PL123", trackablePlaylistId("VLPL123"))
        assertEquals("LM", trackablePlaylistId("VLLM"))
        assertNull(trackablePlaylistId("LP_LOCAL"))
        assertNull(trackablePlaylistId("auto:weekly"))
        assertNull(trackablePlaylistId(""))
    }

    @Test
    fun trackedPlaylistReconciliationQueuesOnlyNewSongs() {
        val songs = listOf(song("a"), song("b"), song("b"))

        assertEquals(listOf("b"), pendingPlaylistDownloads(songs, setOf("a")).map(SongItem::id))
    }

    @Test
    fun trackedPlaylistSyncKeepsExistingAndNewSongsPausedUntilResume() {
        val paused = DownloadRequest(song("paused"), DownloadQueueState.PAUSED, enqueuedAt = 1L)
        val songs = listOf(song("paused"), song("new"))

        val merged = mergeTrackedPlaylistDownloads(listOf(paused), songs, 2L)

        assertEquals(listOf("paused", "new"), merged.map { it.song.id })
        assertEquals(listOf(DownloadQueueState.PAUSED, DownloadQueueState.PAUSED), merged.map { it.state })
        assertEquals(paused, merged.first())
        assertEquals(DownloadQueueState.QUEUED, mergeDownloadQueue(listOf(paused), songs, 2L).first().state)
    }

    @Test
    fun cancelledRequestsRemainDurableWithoutBlockingNewTracks() {
        val queued = DownloadRequest(song("cancelled"), DownloadQueueState.QUEUED, enqueuedAt = 1L)
        val cancelled = Json.decodeFromString<List<DownloadRequest>>(Json.encodeToString(cancelDownloadQueue(listOf(queued))))

        assertEquals(DownloadQueueState.CANCELLED, cancelled.single().state)
        assertEquals(
            listOf(DownloadQueueState.CANCELLED, DownloadQueueState.QUEUED),
            mergeTrackedPlaylistDownloads(cancelled, listOf(song("cancelled"), song("new")), 2L).map { it.state },
        )
        assertEquals(DownloadQueueState.QUEUED, mergeDownloadQueue(cancelled, listOf(song("cancelled")), 2L).single().state)
    }

    @Test
    fun individualCancelSurvivesTrackedSyncWithoutAffectingOtherRequests() {
        val queued =
            listOf(
                DownloadRequest(song("cancelled"), DownloadQueueState.RUNNING, enqueuedAt = 1L),
                DownloadRequest(song("other"), DownloadQueueState.PAUSED, enqueuedAt = 1L),
            )
        val restored =
            Json.decodeFromString<List<DownloadRequest>>(
                Json.encodeToString(cancelDownloadQueue(queued, song("cancelled"))),
            )

        assertEquals(listOf(DownloadQueueState.CANCELLED, DownloadQueueState.PAUSED), restored.map { it.state })
        assertEquals(
            listOf(DownloadQueueState.CANCELLED, DownloadQueueState.PAUSED, DownloadQueueState.PAUSED),
            mergeTrackedPlaylistDownloads(restored, listOf(song("cancelled"), song("other"), song("new")), 2L).map { it.state },
        )
        assertEquals(DownloadQueueState.QUEUED, mergeDownloadQueue(restored, listOf(song("cancelled")), 3L).first().state)

        val alreadyStored = cancelDownloadQueue(emptyList(), song("stored"))
        assertEquals(DownloadQueueState.CANCELLED, alreadyStored.single().state)
        assertEquals(
            DownloadQueueState.CANCELLED,
            mergeTrackedPlaylistDownloads(alreadyStored, listOf(song("stored")), 4L).single().state,
        )
    }

    @Test
    fun finishingWorkerCannotOverwritePersistedCancellation() {
        val running = DownloadRequest(song("canceled"), DownloadQueueState.RUNNING, enqueuedAt = 1L)
        val cancelled =
            Json.decodeFromString<List<DownloadRequest>>(
                Json.encodeToString(cancelDownloadQueue(listOf(running), song("canceled"))),
            )

        for (terminal in listOf(DownloadQueueState.COMPLETED, DownloadQueueState.FAILED)) {
            assertSame(cancelled, updateDownloadQueue(cancelled, "canceled") { it.copy(state = terminal) })
        }
        assertSame(cancelled, updateDownloadQueue(cancelled, "canceled") { it.copy(downloadedBytes = 100L) })
        assertEquals(
            DownloadQueueState.COMPLETED,
            updateDownloadQueue(listOf(running), "canceled") { it.copy(state = DownloadQueueState.COMPLETED) }.single().state,
        )
    }

    @Test
    fun onlyTerminalBatchesComplete() {
        assertTrue(listOf(DownloadQueueState.COMPLETED).isTerminalBatch())
        assertTrue(listOf(DownloadQueueState.COMPLETED, DownloadQueueState.FAILED).isTerminalBatch())
        assertFalse(emptyList<DownloadQueueState>().isTerminalBatch())
        assertFalse(listOf(DownloadQueueState.COMPLETED, DownloadQueueState.QUEUED).isTerminalBatch())
        assertFalse(listOf(DownloadQueueState.COMPLETED, DownloadQueueState.PAUSED).isTerminalBatch())
        assertFalse(listOf(DownloadQueueState.CANCELLED).isTerminalBatch())
    }

    @Test
    fun batchQueueMergePreservesRunningRequestsAndRefreshesPendingRequests() {
        val running = DownloadRequest(song("running"), DownloadQueueState.RUNNING, enqueuedAt = 1L)
        val paused = DownloadRequest(song("paused"), DownloadQueueState.PAUSED, enqueuedAt = 2L)

        val merged = mergeDownloadQueue(listOf(running, paused), listOf(song("paused"), song("new")), enqueuedAt = 3L)

        assertEquals(listOf("running", "paused", "new"), merged.map { it.song.id })
        assertEquals(running, merged[0])
        assertEquals(DownloadQueueState.QUEUED, merged[1].state)
        assertEquals(3L, merged[1].enqueuedAt)
        assertEquals(DownloadQueueState.QUEUED, merged[2].state)
    }

    @Test
    fun downloadsAlwaysRequestAudioOnlyResources() {
        val hints =
            ContentHints(
                wantVideo = true,
                playbackClientOverrideId = "video-client",
                sabrFirst = true,
            ).forAudioDownload()

        assertFalse(hints.wantVideo)
        assertNull(hints.playbackClientOverrideId)
        assertFalse(hints.sabrFirst)
        assertFalse(hints.allowHls)
        assertTrue(hints.allowSabr)
        assertTrue(hints.allowBoundedRange)
    }

    @Test
    fun sabrAudioCanBeDownloadedWithoutForcingADirectResource() =
        runTest {
            val direct = PlaybackResource("video", "https://example.test/audio", emptyMap(), null, null, mimeType = "audio/webm")
            val cachedSabr =
                direct.copy(
                    sabrBootstrap =
                        SabrBootstrap(
                            videoId = "video",
                            serverAbrStreamingUrl = "https://example.test/sabr",
                            videoPlaybackUstreamerConfig = byteArrayOf(1),
                            clientName = 1,
                            clientVersion = "test",
                            audioFormat = SabrFormatId(251),
                            discardVideoFormat = SabrFormatId(136),
                            discardVideoHeight = 720,
                            durationMs = 30_000L,
                            contentLengthBytes = 1_000L,
                            mimeType = "audio/webm",
                        ),
                )
            val refreshes = mutableListOf<Boolean>()
            val transferred = mutableListOf<PlaybackResource>()

            downloadWithResourceRefresh(
                resolve = { refresh ->
                    refreshes += refresh
                    if (refresh) direct else cachedSabr
                },
            ) { resource ->
                requireDownloadableAudioResource(resource)
                transferred += resource
            }

            assertEquals(listOf(false), refreshes)
            assertEquals(listOf(cachedSabr), transferred)
            // Bounded direct range downloads remain eligible as well.
            requireDownloadableAudioResource(direct.copy(useRangeChunks = true, requireBoundedRange = true))
        }

    @Test
    fun cancellingStalledSabrDownloadStopsTransferAndKeepsQueueWorkerAlive() =
        runTest {
            val control = AudioDownloadControl()
            val started = CompletableDeferred<Unit>()
            var closed = false
            launch {
                started.await()
                control.cancel()
            }
            try {
                withSabrDownloadControl(control) {
                    try {
                        started.complete(Unit)
                        awaitCancellation()
                    } finally {
                        closed = true
                    }
                }
                fail("Expected download cancellation")
            } catch (_: IOException) {
                // Explicit queue cancellation must not cancel the service worker.
            }
            assertTrue(closed)
            assertEquals("next", withSabrDownloadControl(AudioDownloadControl()) { "next" })
        }

    @Test
    fun failedDownloadRefreshesTheResourceOnce() =
        runTest {
            val refreshRequests = mutableListOf<Boolean>()
            val downloadedResources = mutableListOf<String>()

            downloadWithResourceRefresh(
                resolve = { refresh ->
                    refreshRequests += refresh
                    if (refresh) "fresh" else "stale"
                },
            ) { resource ->
                if (resource == "stale") throw DownloadTransferException(IllegalStateException("expired resource"))
                downloadedResources += resource
            }

            assertEquals(listOf(false, true), refreshRequests)
            assertEquals(listOf("fresh"), downloadedResources)
        }

    @Test
    fun resourceRefreshStopsAfterTwoFailedAttempts() =
        runTest {
            var attempts = 0

            try {
                downloadWithResourceRefresh(resolve = { "resource" }) {
                    attempts++
                    throw DownloadTransferException(IllegalStateException("download failed"))
                }
                throw AssertionError("Expected download failure")
            } catch (_: DownloadTransferException) {
            }

            assertEquals(2, attempts)
        }

    @Test
    fun userCancelledRangeStopsOnlyItsTransferAndLeavesNextDownloadRunnable() =
        runTest {
            val control = AudioDownloadControl()
            var singleCalls = 0
            val failure = IllegalStateException("cancelled range")
            var caught: Exception? = null

            try {
                downloadWithRangeFallback(
                    control = control,
                    range = {
                        control.cancel()
                        throw failure
                    },
                    single = {
                        singleCalls++
                        "unexpected fallback"
                    },
                )
            } catch (e: Exception) {
                caught = e
            }
            assertSame(failure, caught)
            assertFalse(caught is CancellationException)
            assertEquals(0, singleCalls)
            var cancelledAfterProbe: Exception? = null
            try {
                downloadWithRangeFallback(
                    control = control,
                    range = { null },
                    single = {
                        singleCalls++
                        "unexpected fallback"
                    },
                )
            } catch (e: Exception) {
                cancelledAfterProbe = e
            }
            assertTrue(cancelledAfterProbe is IllegalStateException)
            assertEquals(0, singleCalls)
            assertEquals(
                "next song",
                downloadWithRangeFallback(
                    control = AudioDownloadControl(),
                    range = { null },
                    single = {
                        singleCalls++
                        "next song"
                    },
                ),
            )
            assertEquals(1, singleCalls)
        }

    @Test
    fun coroutineCancellationFromRangeDoesNotFallBackToSingleStream() =
        runTest {
            val cancellation = CancellationException("worker stopped")
            var caught: Exception? = null
            var singleCalled = false
            try {
                downloadWithRangeFallback(
                    control = null,
                    range = { throw cancellation },
                    single = {
                        singleCalled = true
                        "unexpected fallback"
                    },
                )
            } catch (e: CancellationException) {
                caught = e
            }
            assertSame(cancellation, caught)
            assertFalse(singleCalled)
        }

    @Test
    fun cancelledTransferDoesNotRetryOrRefresh() =
        runTest {
            val refreshes = mutableListOf<Boolean>()
            val cancellation = CancellationException("cancelled")
            var caught: Exception? = null

            try {
                downloadWithResourceRefresh(resolve = { refresh ->
                    refreshes += refresh
                    "direct"
                }) {
                    throw cancellation
                }
            } catch (e: CancellationException) {
                caught = e
            }

            assertSame(cancellation, caught)
            assertEquals(listOf(false), refreshes)
        }

    @Test
    fun finalizationFailureDoesNotRefreshTheResource() =
        runTest {
            val failure = IllegalStateException("database failed")
            val refreshRequests = mutableListOf<Boolean>()
            var thrown: Exception? = null

            try {
                downloadWithResourceRefresh(
                    resolve = { refresh ->
                        refreshRequests += refresh
                        "resource"
                    },
                ) { throw failure }
            } catch (e: Exception) {
                thrown = e
            }

            assertSame(failure, thrown)
            assertEquals(listOf(false), refreshRequests)
        }

    private fun song(id: String) =
        SongItem(
            id = id,
            title = id,
            thumbnail = null,
            artists = emptyList(),
            album = null,
        )
}
