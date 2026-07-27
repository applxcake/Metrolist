package com.metrolist.shared.playback.ffmpeg

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AudioPlayerTest {
    @Test
    fun naturalDecoderEndCompletesPlayback() {
        val frames = ArrayDeque(listOf(byteArrayOf(1), byteArrayOf(2)))
        val rendered = mutableListOf<Byte>()

        val completed =
            playDecodedFrames(
                isRunning = { true },
                readFrame = { frames.removeFirstOrNull() },
                writeFrame = { rendered += it.single() },
            )

        assertTrue(completed)
        assertContentEquals(listOf<Byte>(1, 2), rendered)
    }

    @Test
    fun stoppedPlaybackDoesNotComplete() {
        var running = true

        val completed =
            playDecodedFrames(
                isRunning = { running },
                readFrame = { byteArrayOf(1) },
                writeFrame = { running = false },
            )

        assertFalse(completed)
    }
}
