package com.metrolist.android.playback

import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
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

        val timeline = mediaSessionTimeline(listOf(MusicQueueEntry(7, song)), 0, 10_000, isSeekable = false)

        assertFalse(timeline.getWindow(0, Timeline.Window()).isSeekable)
    }

    @Test
    fun `timeline exposes the whole queue and receiver duration for duration-less current item`() {
        val songs =
            listOf(
                SongItem(id = "first", title = "First", artists = emptyList(), album = null, duration = 10, thumbnail = null),
                SongItem(id = "second", title = "Second", artists = emptyList(), album = null, duration = null, thumbnail = null),
            )
        val timeline =
            mediaSessionTimeline(
                songs.mapIndexed { index, song -> MusicQueueEntry(index.toLong(), song) },
                currentIndex = 1,
                currentDurationMs = 21_000,
            )

        assertEquals(2, timeline.windowCount)
        assertEquals(2, timeline.periodCount)
        assertEquals(
            AutomotiveMediaIds.QueueSong(0, "first"),
            AutomotiveMediaIds.queueSong(timeline.getWindow(0, Timeline.Window()).mediaItem.mediaId),
        )
        assertEquals(21_000, timeline.getWindow(1, Timeline.Window()).durationMs)
        assertEquals(1, timeline.getPeriod(1, Timeline.Period(), true).windowIndex)
    }

    @Test
    fun `duplicate queue songs have stable occurrence media ids`() {
        val song = SongItem(id = "duplicate", title = "Duplicate", artists = emptyList(), album = null, thumbnail = null)
        val timeline =
            mediaSessionTimeline(
                listOf(MusicQueueEntry(4, song), MusicQueueEntry(9, song)),
                currentIndex = 0,
                currentDurationMs = 10_000,
            )

        val first = timeline.getWindow(0, Timeline.Window()).mediaItem.mediaId
        val second = timeline.getWindow(1, Timeline.Window()).mediaItem.mediaId

        assertNotEquals(first, second)
        assertEquals(AutomotiveMediaIds.QueueSong(4, song.id), AutomotiveMediaIds.queueSong(first))
        assertEquals(AutomotiveMediaIds.QueueSong(9, song.id), AutomotiveMediaIds.queueSong(second))
    }

    @Test
    fun `runtime duration publishes once for each consecutive duplicate occurrence`() {
        val stream = SongItem(id = "stream", title = "Stream", artists = emptyList(), album = null, thumbnail = null)
        val next = stream.copy(id = "next", duration = 30)
        val tracker = TimelineDurationPublicationTracker()

        assertFalse(tracker.shouldPublish(stream, playbackRequestId = 1, durationMs = 0))
        assertTrue(tracker.shouldPublish(stream, playbackRequestId = 1, durationMs = 1_000))
        assertFalse(tracker.shouldPublish(stream, playbackRequestId = 1, durationMs = 2_000))
        assertFalse(tracker.shouldPublish(stream, playbackRequestId = 2, durationMs = 0))
        assertTrue(tracker.shouldPublish(stream, playbackRequestId = 2, durationMs = 2_000))
        assertFalse(tracker.shouldPublish(stream, playbackRequestId = 2, durationMs = 3_000))
        assertFalse(tracker.shouldPublish(next, playbackRequestId = 3, durationMs = 30_000))
        assertTrue(tracker.shouldPublish(next, playbackRequestId = 3, durationMs = 29_000))
        assertFalse(tracker.shouldPublish(next, playbackRequestId = 3, durationMs = 28_000))
        assertTrue(tracker.shouldPublish(stream, playbackRequestId = 4, durationMs = 3_000))
    }
}
