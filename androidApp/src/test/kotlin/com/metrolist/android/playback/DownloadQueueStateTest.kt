package com.metrolist.android.playback

import org.junit.Assert.assertFalse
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
    fun onlyTerminalBatchesComplete() {
        assertTrue(listOf(DownloadQueueState.COMPLETED).isTerminalBatch())
        assertTrue(listOf(DownloadQueueState.COMPLETED, DownloadQueueState.FAILED).isTerminalBatch())
        assertFalse(emptyList<DownloadQueueState>().isTerminalBatch())
        assertFalse(listOf(DownloadQueueState.COMPLETED, DownloadQueueState.QUEUED).isTerminalBatch())
        assertFalse(listOf(DownloadQueueState.COMPLETED, DownloadQueueState.PAUSED).isTerminalBatch())
    }
}
