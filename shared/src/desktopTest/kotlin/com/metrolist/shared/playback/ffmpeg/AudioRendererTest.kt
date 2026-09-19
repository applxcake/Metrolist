package com.metrolist.shared.playback.ffmpeg

import com.metrolist.shared.playback.assumeAudioOutputAvailable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertTrue

class AudioRendererTest {
    @Test
    fun clockReadsDoNotWaitForBlockingDeviceWrites() {
        assumeAudioOutputAvailable()
        val renderer = AudioRenderer(sampleRate = 48_000, channelCount = 2)
        val writing = CountDownLatch(1)
        val clockRead = CountDownLatch(1)
        val writer =
            thread(isDaemon = true) {
                writing.countDown()
                renderer.writePcmData(ByteArray(48_000 * 2 * 2 * 2))
            }
        try {
            assertTrue(writing.await(5, TimeUnit.SECONDS))
            Thread.sleep(100)
            assertTrue(writer.isAlive, "Write should still be waiting for the two seconds of PCM to drain")
            thread(isDaemon = true) {
                renderer.getPlayedPositionMs()
                clockRead.countDown()
            }
            assertTrue(clockRead.await(500, TimeUnit.MILLISECONDS), "Audio/video clock blocked behind PCM output")
        } finally {
            writer.join(5_000)
            renderer.close()
        }
    }
}
