package com.metrolist.shared.playback

import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class VideoDecodeLifecycleTest {
    @Test
    fun outputSizeFitsOrFillsPhysicalViewportWithoutUpscaling() {
        assertEquals(640 to 360, videoOutputSize(3840, 2160, 640, 480, false))
        assertEquals(852 to 480, videoOutputSize(3840, 2160, 640, 480, true))
        assertEquals(3840 to 2160, videoOutputSize(3840, 2160, 3840, 2160, false))
        assertEquals(1920 to 1080, videoOutputSize(1920, 1080, 3840, 2160, true))
        assertEquals(1920 to 1080, videoOutputSize(1920, 1080, 0, 0, false))
        assertEquals(2 to 2, videoOutputSize(1920, 1080, 1, 1, false))
        val (width, height) = videoOutputSize(1920, 1080, 701, 399, false)
        assertEquals(0, width % 2)
        assertEquals(0, height % 2)
        assertTrue(width <= 701 && height <= 399)
    }

    @Test
    fun pausedDecoderWaitsAndSeekResumeAndCloseWakeIt() {
        val directory = createTempDirectory("metrolist-video-pause").toFile()
        val frames = LinkedBlockingQueue<VideoFrame>()
        val position = AtomicLong()
        val player = VideoPlayer(onFrame = { frames.offer(it) }, onEnded = {})
        try {
            val file = File(directory, "video.y4m")
            file.outputStream().use { output ->
                output.write("YUV4MPEG2 W64 H36 F25:1 Ip A1:1 C420jpeg\n".toByteArray())
                repeat(100) {
                    output.write("FRAME\n".toByteArray())
                    output.write(ByteArray(64 * 36) { 100 })
                    output.write(ByteArray(64 * 36 / 2) { 128.toByte() })
                }
            }
            player.setTargetSize(32, 18)
            assertTrue(player.load(file.path, emptyMap()) { position.get() })
            player.play(startPaused = true)
            val first = assertNotNull(frames.poll(10, TimeUnit.SECONDS))
            assertEquals(32 to 18, first.width to first.height)
            assertEquals(VideoPixelFormat.YUV420P, first.format)
            first.drawSafely {
                assertEquals(32, planeY!!.width)
                assertEquals(16, planeU!!.width)
                assertEquals(16, planeV!!.width)
            }
            val decodeThread =
                VideoPlayer::class.java
                    .getDeclaredField("decodeThread")
                    .apply { isAccessible = true }
                    .get(player) as Thread
            awaitWaiting(decodeThread)
            assertTrue(frames.isEmpty())

            player.setTargetSize(64, 36)
            player.seekTo(400)
            val sought = assertNotNull(frames.poll(5, TimeUnit.SECONDS))
            assertEquals(64 to 36, sought.width to sought.height)
            awaitWaiting(decodeThread)
            position.set(500)
            player.resume()
            assertNotNull(frames.poll(5, TimeUnit.SECONDS))
            player.pause()
            awaitWaiting(decodeThread)
            player.close()
            assertFalse(decodeThread.isAlive)
        } finally {
            player.close()
            directory.deleteRecursively()
        }
    }

    private fun awaitWaiting(worker: Thread) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (worker.state != Thread.State.WAITING && System.nanoTime() < deadline) Thread.sleep(5)
        assertEquals(Thread.State.WAITING, worker.state)
    }
}
