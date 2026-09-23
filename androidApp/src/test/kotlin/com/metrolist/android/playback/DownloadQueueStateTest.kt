package com.metrolist.android.playback

import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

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
