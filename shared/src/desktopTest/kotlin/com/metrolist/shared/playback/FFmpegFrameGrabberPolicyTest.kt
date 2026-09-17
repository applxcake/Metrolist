package com.metrolist.shared.playback

import com.metrolist.shared.playback.ffmpeg.softwareVideoDecoderThreadCount
import kotlin.test.Test
import kotlin.test.assertEquals

class FFmpegFrameGrabberPolicyTest {
    @Test
    fun boundsSoftwareVideoDecoderThreads() {
        assertEquals(1, softwareVideoDecoderThreadCount(0))
        assertEquals(2, softwareVideoDecoderThreadCount(2))
        assertEquals(4, softwareVideoDecoderThreadCount(32))
    }
}
