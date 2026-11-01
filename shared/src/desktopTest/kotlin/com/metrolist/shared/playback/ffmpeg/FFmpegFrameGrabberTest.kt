package com.metrolist.shared.playback.ffmpeg

import org.bytedeco.ffmpeg.global.avutil.AVERROR_INVALIDDATA
import org.junit.Test
import java.io.ByteArrayInputStream
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FFmpegFrameGrabberTest {
    @Test(timeout = 30_000)
    fun failedCustomInputPreservesDemuxerError() {
        val error =
            assertFailsWith<FFmpegFrameGrabber.Companion.Exception> {
                AudioDecoder(ByteArrayInputStream(ByteArray(32)), maximumSize = 0)
            }

        assertTrue(error.message.orEmpty().contains("avformat_open_input() error $AVERROR_INVALIDDATA:"), error.message)
        assertTrue(error.message.orEmpty().contains("Invalid data found when processing input"), error.message)
    }

    @Test(timeout = 30_000)
    fun failedCustomInputReleasesItsCallbackRegistration() {
        val registrations = inputStreams()
        val initialSize = registrations.size

        repeat(3) {
            var closed = false
            val input =
                object : ByteArrayInputStream(ByteArray(32)) {
                    override fun close() {
                        closed = true
                        super.close()
                    }
                }

            assertFailsWith<FFmpegFrameGrabber.Companion.Exception> { AudioDecoder(input, maximumSize = 0) }

            assertTrue(closed)
            assertEquals(initialSize, registrations.size)
        }
    }

    @Test(timeout = 30_000)
    fun customInputSupportsSeekAndReleasesItsCallbackRegistration() {
        val registrations = inputStreams()
        val initialSize = registrations.size
        val bytes = assertNotNull(javaClass.getResourceAsStream("/ffmpeg/aac-140.m4a")).use { it.readBytes() }
        val decoder = AudioDecoder(ByteArrayInputStream(bytes), maximumSize = bytes.size)
        try {
            assertEquals(initialSize + 1, registrations.size)
            assertNotNull(decoder.readPCMFrame())
            decoder.seekTo(1_000L)
            assertNotNull(decoder.readPCMFrame())
            val seekPosition = decoder.getCurrentPosition()
            assertTrue(seekPosition in 950L..1_050L, "Forward seek landed at ${seekPosition}ms")
            decoder.seekTo(0L)
            assertNotNull(decoder.readPCMFrame())
            assertTrue(decoder.getCurrentPosition() < 100L)
        } finally {
            decoder.close()
        }
        assertEquals(initialSize, registrations.size)
    }

    private fun inputStreams(): Map<*, *> =
        FFmpegFrameGrabber::class.java
            .getDeclaredField("inputStreams")
            .apply { isAccessible = true }
            .get(null) as Map<*, *>
}
