package com.metrolist.shared.api.artwork

import com.metrolist.shared.settings.YouTubeCanvasMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class YouTubeCanvasClipTest {
    @Test
    fun shortClipsKeepRandomOrderAndBounds() {
        val starts = mutableListOf(7_000L, 1_000L, 6_000L, 3_000L)
        val clips = youtubeCanvasClips(10_000L) { starts.removeFirst() }

        assertEquals(
            listOf(
                YouTubeCanvasClip(7_000L, 10_000L),
                YouTubeCanvasClip(1_000L, 4_000L),
                YouTubeCanvasClip(6_000L, 9_000L),
                YouTubeCanvasClip(3_000L, 6_000L),
            ),
            clips,
        )
        assertTrue(clips.all { it.startMs in 0L..7_000L })
    }

    @Test
    fun shortDurationsAreClippedToDuration() {
        assertEquals(List(4) { YouTubeCanvasClip(0L, 2_000L) }, youtubeCanvasClips(2_000L))
        assertEquals(emptyList(), youtubeCanvasClips(null))
    }

    @Test
    fun fullVideoModeDoesNotClip() {
        assertEquals(emptyList(), youtubeCanvasPlaybackClips(YouTubeCanvasMode.FULL_VIDEO, 10_000L))
        assertEquals(4, youtubeCanvasPlaybackClips(YouTubeCanvasMode.SHORT_CLIPS, 10_000L) { 0L }.size)
    }
}
