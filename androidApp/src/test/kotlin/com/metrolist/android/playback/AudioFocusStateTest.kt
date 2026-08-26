package com.metrolist.android.playback

import android.media.AudioManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioFocusStateTest {
    @Test
    fun permanentLossPausesWithoutResumingOnGain() {
        val state = AudioFocusState()

        assertEquals(AudioFocusAction.PAUSE, state.onFocusChange(AudioManager.AUDIOFOCUS_LOSS, true))
        assertEquals(AudioFocusAction.NONE, state.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, false))
    }

    @Test
    fun transientLossPausesAndResumesOnceOnGain() {
        val state = AudioFocusState()

        assertEquals(AudioFocusAction.PAUSE, state.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, true))
        assertTrue(state.resumeOnGain)
        assertEquals(AudioFocusAction.RESUME, state.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, false))
        assertFalse(state.resumeOnGain)
        assertEquals(AudioFocusAction.NONE, state.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, false))
    }

    @Test
    fun explicitPauseCancelsTransientResume() {
        val state = AudioFocusState()
        state.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK, true)

        state.cancelResume()

        assertEquals(AudioFocusAction.NONE, state.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, false))
    }
}
