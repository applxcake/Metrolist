package com.metrolist.shared.playback

import java.nio.file.Files
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VideoPlaybackClockTest {
    @Test
    fun videoFollowsAudioClockJumpsAndDoesNotAdvanceDuringUnderruns() {
        val file = Files.createTempFile("metrolist-video-clock", ".y4m")
        val audioPosition = AtomicLong(0L)
        val renderedPosition = AtomicLong(-1L)
        val player = VideoPlayer(onFrame = { renderedPosition.set(it.timestampMs) })
        try {
            Files.newOutputStream(file).use { output ->
                output.write("YUV4MPEG2 W64 H48 F25:1 Ip A1:1 C420jpeg\n".toByteArray())
                val pixels = ByteArray(64 * 48 * 3 / 2) { 128.toByte() }
                repeat(100) {
                    output.write("FRAME\n".toByteArray())
                    output.write(pixels)
                }
            }
            assertTrue(player.load(file.toString(), positionProvider = audioPosition::get))
            player.play(startPaused = false)
            awaitFrame(renderedPosition, 0L)
            Thread.sleep(500)
            assertEquals(0L, renderedPosition.get(), "Video must not invent progress while audio is stalled")

            audioPosition.set(1_000L)
            awaitFrame(renderedPosition, 1_000L)
            assertEquals(1_000L, player.getStats().audioClockMs, "Do not hide a real audio-clock jump")
            Thread.sleep(500)
            assertEquals(1_000L, renderedPosition.get())

            player.pause()
            audioPosition.set(2_000L)
            Thread.sleep(100)
            assertTrue(renderedPosition.get() <= 1_040L)
            val worker =
                VideoPlayer::class.java
                    .getDeclaredField("decodeThread")
                    .apply { isAccessible = true }
                    .get(player) as Thread
            assertEquals(Thread.State.WAITING, worker.state, "Paused video must have no pacing deadline")
            player.setPlaybackSpeed(2f)
            player.resume()
            awaitFrame(renderedPosition, 2_000L)
            Thread.sleep(300)
            assertEquals(2_000L, renderedPosition.get(), "Speed must not advance video ahead of the audio renderer")
        } finally {
            player.close()
            Files.deleteIfExists(file)
        }
    }

    private fun awaitFrame(
        position: AtomicLong,
        expected: Long,
    ) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (position.get() < expected && System.nanoTime() < deadline) Thread.sleep(10)
        assertEquals(expected, position.get())
    }
}
