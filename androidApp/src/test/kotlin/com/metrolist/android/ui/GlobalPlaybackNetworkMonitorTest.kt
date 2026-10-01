package com.metrolist.android.ui

import android.os.DeadSystemException
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalPlaybackNetworkMonitorTest {
    @Test
    fun onlySystemServerDeathIsTolerated() {
        withLiveSystem { throw RuntimeException(DeadSystemException()) }
        assertTrue(runCatching { withLiveSystem { throw IllegalStateException() } }.exceptionOrNull() is IllegalStateException)
    }
}
