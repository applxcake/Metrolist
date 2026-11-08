package com.metrolist.desktop.state.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopPlaybackResumeTest {
    @Test
    fun resumeUsesTheLatestIntentAfterSubmittingTheSeek() {
        var desiredPlaying = true
        var playing = true
        assertTrue(
            completeDesktopPlaybackResume(
                positionMs = 60_000L,
                prepared = true,
                currentTransition = true,
                desiredPlaying = { desiredPlaying },
                seek = { desiredPlaying = false },
                setPlaying = { playing = it },
            ),
        )
        assertFalse(playing)
        desiredPlaying = false
        completeDesktopPlaybackResume(0L, true, true, { desiredPlaying }, { desiredPlaying = true }, { playing = it })
        assertTrue(playing)
    }

    @Test
    fun resumeWaitsForPreparationAndNeverSeeksASupersedingTransition() {
        val calls = mutableListOf<String>()

        fun complete(
            ready: Boolean,
            current: Boolean,
            paused: Boolean = false,
        ) = completeDesktopPlaybackResume(
            120_000L,
            ready,
            current,
            { !paused },
            { calls += "seek:$it" },
            { calls += "playing:$it" },
        )

        assertFalse(complete(ready = false, current = true))
        assertFalse(complete(ready = true, current = false))
        assertTrue(calls.isEmpty())
        assertTrue(complete(ready = true, current = true))
        assertEquals(listOf("seek:120000", "playing:true"), calls)
        calls.clear()
        assertTrue(complete(ready = true, current = true, paused = true))
        assertEquals(listOf("seek:120000", "playing:false"), calls)
    }
}
