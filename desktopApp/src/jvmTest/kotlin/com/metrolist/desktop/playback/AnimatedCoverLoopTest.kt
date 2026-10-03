/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.playback

import com.metrolist.shared.playback.VideoPlayer
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AnimatedCoverLoopTest {
    @Test
    fun `local animated cover renders a second cycle`() {
        val directory = Files.createTempDirectory("metrolist-animated-cover-").toFile()
        val video = directory.resolve("cover.mp4")
        try {
            javaClass.getResourceAsStream("/ffmpeg/cover.mp4")!!.use { input ->
                video.outputStream().use(input::copyTo)
            }
            val looped = CountDownLatch(1)
            val previousTimestampMs = AtomicLong(-1L)
            val player =
                VideoPlayer(
                    onFrame = { frame ->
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
                player.setVolume(0f)
                player.play()

                assertTrue(looped.await(8, TimeUnit.SECONDS), "Animated cover did not render a second cycle")
            } finally {
                player.close()
            }
        } finally {
            directory.deleteRecursively()
        }
    }
}
