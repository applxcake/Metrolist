package com.metrolist.android.playback

import androidx.media3.common.Player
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
}
