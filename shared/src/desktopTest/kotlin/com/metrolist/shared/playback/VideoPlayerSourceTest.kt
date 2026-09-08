/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoPlayerSourceTest {
    @Test
    fun `HLS playlists use FFmpeg URL decoding`() {
        assertFalse(shouldUseRangeStreamForVideoUrl("https://example.com/cover.m3u8"))
        assertFalse(shouldUseRangeStreamForVideoUrl("https://example.com/COVER.M3U8?token=abc"))
        assertEquals(LoopRestartAction.REOPEN_GRABBER, loopRestartAction(hasSeekableSource = false))
    }

    @Test
    fun `YouTube direct media uses the range stream`() {
        assertTrue(shouldUseRangeStreamForVideoUrl("https://rr1.googlevideo.com/videoplayback?token=abc"))
        assertTrue(shouldUseRangeStreamForVideoUrl("https://www.youtube.com/videoplayback"))
        assertEquals(LoopRestartAction.SEEK_TO_START, loopRestartAction(hasSeekableSource = true))
    }

    @Test
    fun `non-YouTube direct media uses FFmpeg URL decoding`() {
        assertFalse(shouldUseRangeStreamForVideoUrl("https://is1-ssl.mzstatic.com/image/video.mp4"))
        assertFalse(shouldUseRangeStreamForVideoUrl("http://example.com/video.webm?token=abc"))
    }

    @Test
    fun `local media does not use the HTTP range stream`() {
        assertFalse(shouldUseRangeStreamForVideoUrl("/tmp/cover.mp4"))
        assertFalse(shouldUseRangeStreamForVideoUrl("file:///tmp/cover.mp4"))
    }

    @Test
    fun `looping timeline normalizes non-zero stream timestamps`() {
        val timeline = LoopingVideoTimeline()

        assertEquals(0L, timeline.normalize(10_042L))
        assertEquals(42L, timeline.normalize(10_084L))

        timeline.reset()

        assertEquals(0L, timeline.normalize(10_042L))
    }

    @Test
    fun `playback clock and frame delay respect playback speed`() {
        assertEquals(1_000L, scaledClockElapsedMs(500_000_000L, 2f))
        assertEquals(250_000_000L, frameDelayNanos(500L, 2f))
        assertEquals(1_000_000_000L, frameDelayNanos(500L, 0.5f))
        val positionAtSpeedChange = advancedClockPositionMs(0L, 500_000_000L, 1f)
        assertEquals(1_500L, advancedClockPositionMs(positionAtSpeedChange, 500_000_000L, 2f))
    }

    @Test
    fun `decode size fits viewport without upscaling`() {
        assertEquals(1280 to 720, scaledVideoSize(3840, 2160, 1280, 720, 2160))
        assertEquals(1920 to 1080, scaledVideoSize(3840, 2160, 0, 1080, 2160))
        assertEquals(640 to 360, scaledVideoSize(640, 360, 1920, 1080, 2160))
        assertEquals(3840 to 2160, scaledVideoSize(7680, 4320, 0, 0, 2160))
        assertEquals(300 to 168, scaledVideoSize(1920, 1080, 300, 600, 2160))
        assertEquals(1066 to 600, scaledVideoSize(1920, 1080, 300, 600, 2160, fillViewport = true))
    }

    @Test
    fun `load job identifiers advance and wrap without reusing zero`() {
        assertEquals(1L, nextLoadJobId(0L))
        assertEquals(1L, nextLoadJobId(Long.MAX_VALUE))
    }
}
