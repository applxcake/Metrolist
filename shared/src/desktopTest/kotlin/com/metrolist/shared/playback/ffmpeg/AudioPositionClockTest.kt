package com.metrolist.shared.playback.ffmpeg

import kotlin.test.Test
import kotlin.test.assertEquals

class AudioPositionClockTest {
    @Test
    fun transientOutputCounterRegressionCannotMovePlaybackBackward() {
        val clock = AudioPositionClock(sampleRate = 48_000f)
        clock.reset(mediaMs = 10_000L, lineFrame = 1_000L, playbackSpeed = 1f)

        assertEquals(10_010L, clock.position(lineFrame = 1_480L))
        assertEquals(10_010L, clock.position(lineFrame = 1_200L))
        assertEquals(10_020L, clock.position(lineFrame = 1_960L))
    }

    @Test
    fun queuedOutputKeepsItsOldSpeedBeforeTheNewSpeedBoundary() {
        val clock = AudioPositionClock(sampleRate = 48_000f)
        clock.reset(mediaMs = 0L, lineFrame = 0L, playbackSpeed = 1f)
        clock.changeSpeed(firstFrameAtNewSpeed = 96_000L, playbackSpeed = 2f)

        assertEquals(1_000L, clock.position(lineFrame = 48_000L))
        assertEquals(2_000L, clock.position(lineFrame = 96_000L))
        assertEquals(3_000L, clock.position(lineFrame = 120_000L))
    }

    @Test
    fun explicitSeekCanMoveBackward() {
        val clock = AudioPositionClock(sampleRate = 48_000f)
        clock.reset(mediaMs = 10_000L, lineFrame = 0L, playbackSpeed = 1f)
        assertEquals(11_000L, clock.position(lineFrame = 48_000L))

        clock.reset(mediaMs = 500L, lineFrame = 48_000L, playbackSpeed = 2f)
        assertEquals(500L, clock.position(lineFrame = 48_000L))
    }
}
