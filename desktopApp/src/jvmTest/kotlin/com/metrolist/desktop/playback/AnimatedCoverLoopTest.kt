/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.playback

import com.metrolist.shared.playback.VideoPlayer
import org.bytedeco.ffmpeg.global.avcodec.AV_CODEC_ID_MPEG4
import org.bytedeco.javacv.FFmpegFrameRecorder
import org.bytedeco.javacv.Frame
import org.junit.AssumptionViolatedException
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AnimatedCoverLoopTest {
    @Test
    fun `local animated cover renders a second cycle`() {
        // Skip when native ffmpeg (jniavutil) cannot load (e.g. Linux ARM CI runners).
        try {
            Class.forName("org.bytedeco.ffmpeg.global.avutil")
        } catch (e: Throwable) {
            throw AssumptionViolatedException(
                "Native ffmpeg (jniavutil) is not loadable in this environment; skipping animated cover loop test.",
                e,
            )
        }
        val directory = Files.createTempDirectory("metrolist-animated-cover-").toFile()
        val video = directory.resolve("cover.mp4")
        try {
            writeTestVideo(video)
            val looped = CountDownLatch(1)
            val frames = LinkedBlockingQueue<Long>()
            val previousTimestampMs = AtomicLong(-1L)
            val player =
                VideoPlayer(
                    onFrame = { frame ->
                        frames.offer(frame.timestampMs)
                        val previous = previousTimestampMs.getAndSet(frame.timestampMs)
                        if (previous >= 200L && frame.timestampMs < previous) {
                            looped.countDown()
                        }
                    },
                    looping = true,
                )
            try {
                // FFmpeg's file: URL handling is platform-dependent. This test is about the
                // local-file loop path, so pass the native filesystem path on every OS.
                val videoPath = video.absolutePath
                assertTrue(
                    player.load(
                        url = videoPath,
                        positionProvider = { 0L },
                    ),
                )
                assertEquals(videoPath, player.currentUrl)
                val readingStats = AtomicBoolean(true)
                val statsFailure = AtomicReference<Throwable?>()
                val statsReader =
                    thread {
                        try {
                            while (readingStats.get()) {
                                assertEquals("64x64", player.getStats().videoResolution)
                                player.getBufferedPositionMs()
                                Thread.sleep(1)
                            }
                        } catch (error: Throwable) {
                            statsFailure.set(error)
                        }
                    }
                try {
                    player.setVolume(0f)
                    player.resume()
                    assertTrue(looped.await(8, TimeUnit.SECONDS), "Animated cover did not render a second cycle")
                    player.pause()
                    Thread.sleep(200) // Let any frame already being delivered finish.
                    frames.clear()
                    assertNull(frames.poll(300, TimeUnit.MILLISECONDS), "Hidden artwork kept decoding")
                    player.resume()
                    assertNotNull(frames.poll(2, TimeUnit.SECONDS), "Artwork did not resume after showing")
                    assertEquals(videoPath, player.currentUrl)
                    player.close()
                } finally {
                    readingStats.set(false)
                    statsReader.join(1_000)
                }
                assertFalse(statsReader.isAlive)
                assertNull(statsFailure.get())
            } finally {
                player.close()
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun writeTestVideo(file: File) {
        val width = 64
        val height = 64
        val recorder =
            FFmpegFrameRecorder(file, width, height).apply {
                format = "mp4"
                videoCodec = AV_CODEC_ID_MPEG4
                frameRate = 10.0
                videoBitrate = 250_000
            }
        val frame = Frame(width, height, Frame.DEPTH_UBYTE, 3)
        try {
            recorder.start()
            repeat(5) { index ->
                val image = frame.image[0] as ByteBuffer
                image.clear()
                repeat(width * height) {
                    image.put((index * 40).toByte())
                    image.put((255 - index * 40).toByte())
                    image.put((index * 20).toByte())
                }
                frame.timestamp = index * 100_000L
                recorder.timestamp = frame.timestamp
                recorder.record(frame)
            }
        } finally {
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
            frame.close()
        }
    }
}
