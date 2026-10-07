package com.metrolist.android.playback

import com.metrolist.android.models.PersistPlayerState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackPersistencePolicyTest {
    @Test
    fun checkpointsSkipStationaryPlaybackButKeepPositionProgressAndQueueChanges() {
        val state = PersistPlayerState(true, 0, false, 1f, 10_000, 0, 3)
        assertTrue(shouldPersistPlaybackState(null, state))
        assertTrue(shouldPersistPlaybackState(state, null))
        assertFalse(shouldPersistPlaybackState(null, null))
        assertFalse(shouldPersistPlaybackState(state, state))
        assertFalse(shouldPersistPlaybackState(state, state.copy(currentPosition = 14_999)))
        assertTrue(shouldPersistPlaybackState(state, state.copy(currentPosition = 15_000)))
        assertTrue(shouldPersistPlaybackState(state, state.copy(currentPosition = 5_000)))
        assertTrue(shouldPersistPlaybackState(state, state.copy(playWhenReady = false)))
        assertTrue(shouldPersistPlaybackState(state, state.copy(currentMediaItemIndex = 1)))
        assertTrue(shouldPersistPlaybackState(state, state.copy(repeatMode = 1)))
        assertTrue(shouldPersistPlaybackState(state, state.copy(queueTitle = "queue")))
    }
}
