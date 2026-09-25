package com.metrolist.shared.api.artwork

import com.metrolist.shared.settings.YouTubeCanvasMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class YouTubeCanvasClipTest {
    @Test
    fun shortClipsStayWithinKnownVideoDuration() {
        val clips = youtubeCanvasPlaybackClips(YouTubeCanvasMode.SHORT_CLIPS, 10_000L) { it - 1 }

        assertEquals(4, clips.size)
        assertTrue(clips.all { it.startMs == 7_000L && it.endMs == 10_000L })
        assertTrue(youtubeCanvasPlaybackClips(YouTubeCanvasMode.SHORT_CLIPS, 2_000L).all { it == YouTubeCanvasClip(0L, 2_000L) })
    }

    @Test
    fun missingDurationAndFullVideoModeDoNotClip() {
        assertTrue(youtubeCanvasPlaybackClips(YouTubeCanvasMode.SHORT_CLIPS, null).isEmpty())
        assertTrue(youtubeCanvasPlaybackClips(YouTubeCanvasMode.SHORT_CLIPS, 0L).isEmpty())
        assertTrue(youtubeCanvasPlaybackClips(YouTubeCanvasMode.FULL_VIDEO, 10_000L).isEmpty())
    }
}
