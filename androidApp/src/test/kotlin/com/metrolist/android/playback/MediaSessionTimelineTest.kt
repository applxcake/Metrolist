package com.metrolist.android.playback

import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import com.metrolist.shared.model.SongItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

@UnstableApi
class MediaSessionTimelineTest {
    @Test
    fun `remote unmute restores last audible volume`() {
        val volume = RemoteVolumeTracker(0.4f)

        volume.observe(0f)
        assertEquals(0f, volume.volumeForMutedState(true))
        assertEquals(0.4f, volume.volumeForMutedState(false))
        volume.observe(0.7f)
        assertEquals(0.7f, volume.volumeForMutedState(false))
    }

    @Test
    fun `locked timeline is not seekable`() {
        val song =
            SongItem(
                id = "locked",
                title = "Locked",
                artists = emptyList(),
                album = null,
                duration = 10,
                thumbnail = null,
            )

        val timeline = mediaSessionTimeline(listOf(song), 0, 10_000, isSeekable = false)

        assertFalse(timeline.getWindow(0, Timeline.Window()).isSeekable)
    }

    @Test
    fun `timeline exposes the whole queue and receiver duration for duration-less current item`() {
        val songs =
            listOf(
                SongItem(id = "first", title = "First", artists = emptyList(), album = null, duration = 10, thumbnail = null),
                SongItem(id = "second", title = "Second", artists = emptyList(), album = null, duration = null, thumbnail = null),
            )
        val timeline = mediaSessionTimeline(songs, currentIndex = 1, currentDurationMs = 21_000)

        assertEquals(2, timeline.windowCount)
        assertEquals(2, timeline.periodCount)
        assertEquals("first", timeline.getWindow(0, Timeline.Window()).mediaItem.mediaId)
        assertEquals(21_000, timeline.getWindow(1, Timeline.Window()).durationMs)
        assertEquals(1, timeline.getPeriod(1, Timeline.Period(), true).windowIndex)
    }
}
