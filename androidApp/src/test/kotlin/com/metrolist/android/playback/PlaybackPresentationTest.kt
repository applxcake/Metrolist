package com.metrolist.android.playback

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackPresentationTest {
    @Test
    fun seekingBufferingPreservesPlayIntent() {
        assertTrue(shouldPresentPlaying(playWhenReady = true, playbackState = Player.STATE_BUFFERING))
        assertFalse(shouldPresentPlaying(playWhenReady = false, playbackState = Player.STATE_BUFFERING))
        assertFalse(shouldPresentPlaying(playWhenReady = true, playbackState = Player.STATE_ENDED))
    }

    @Test
    fun endedPlaybackRestoresPausedAtBeginning() {
        assertFalse(shouldResumePersistedPlayback(playWhenReady = true, playbackState = Player.STATE_ENDED))
        assertTrue(shouldResumePersistedPlayback(playWhenReady = true, playbackState = Player.STATE_IDLE))
        assertTrue(shouldResumePersistedPlayback(playWhenReady = true, playbackState = Player.STATE_READY))
        assertFalse(shouldResumePersistedPlayback(playWhenReady = false, playbackState = Player.STATE_READY))

        assertEquals(0L, restoredPlaybackPosition(currentPosition = 180_000L, playbackState = Player.STATE_ENDED))
        assertEquals(42_000L, restoredPlaybackPosition(currentPosition = 42_000L, playbackState = Player.STATE_READY))
    }
}
