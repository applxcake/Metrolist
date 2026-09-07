package com.metrolist.android.playback

import com.metrolist.shared.model.SongItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun onlyTerminalBatchesComplete() {
        assertTrue(listOf(DownloadQueueState.COMPLETED).isTerminalBatch())
        assertTrue(listOf(DownloadQueueState.COMPLETED, DownloadQueueState.FAILED).isTerminalBatch())
        assertFalse(emptyList<DownloadQueueState>().isTerminalBatch())
        assertFalse(listOf(DownloadQueueState.COMPLETED, DownloadQueueState.QUEUED).isTerminalBatch())
        assertFalse(listOf(DownloadQueueState.COMPLETED, DownloadQueueState.PAUSED).isTerminalBatch())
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

    private fun song(id: String) =
        SongItem(
            id = id,
            title = id,
            thumbnail = null,
            artists = emptyList(),
            album = null,
        )
}
