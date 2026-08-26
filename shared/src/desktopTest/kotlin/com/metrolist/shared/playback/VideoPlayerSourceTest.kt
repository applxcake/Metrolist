/**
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
    fun `direct HTTP media uses the range stream`() {
        assertTrue(shouldUseRangeStreamForVideoUrl("https://example.com/cover.mp4"))
        assertTrue(shouldUseRangeStreamForVideoUrl("http://example.com/video.webm?token=abc"))
        assertEquals(LoopRestartAction.SEEK_TO_START, loopRestartAction(hasSeekableSource = true))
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
    fun `load job identifiers advance and wrap without reusing zero`() {
        assertEquals(1L, nextLoadJobId(0L))
        assertEquals(1L, nextLoadJobId(Long.MAX_VALUE))
    }
}
