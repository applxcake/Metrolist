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
}
