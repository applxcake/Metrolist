package com.metrolist.android.playback

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.MediaSource.MediaPeriodId
import androidx.media3.exoplayer.source.SinglePeriodTimeline
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.FixedTrackSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class ArtworkVideoLoadControlTest {
    @Test
    fun remoteAndCachedArtworkStopAtEightMiBEvenBelowMinimumDuration() {
        for (uri in listOf("https://media.example.test/cover.mp4", "file:///cover.mp4")) {
            val control = createArtworkVideoLoadControl()
            val timeline = SinglePeriodTimeline(60_000_000, true, false, false, null, MediaItem.fromUri(uri))
            val video = TrackGroup(Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H264).build())
            val parameters =
                LoadControl.Parameters(
                    PlayerId.UNSET,
                    timeline,
                    MediaPeriodId(timeline.getUidOfPeriod(0)),
                    0,
                    500_000,
                    1f,
                    true,
                    false,
                    C.TIME_UNSET,
                    C.TIME_UNSET,
                )
            control.onPrepared(PlayerId.UNSET)
            control.onTracksSelected(parameters, TrackGroupArray(video), arrayOf(FixedTrackSelection(video, 0)))
            val allocator = control.getAllocator(PlayerId.UNSET)
            val allocations = List(128) { allocator.allocate() }
            try {
                assertEquals(8 * 1024 * 1024, allocator.totalBytesAllocated)
                assertFalse(control.shouldContinueLoading(parameters))
                // A high-bitrate cover must be able to start when it reaches the byte budget.
                assertTrue(control.shouldStartPlayback(parameters))
                assertEquals(0L, control.getBackBufferDurationUs(PlayerId.UNSET))
                allocations.forEach(allocator::release)
                assertTrue(control.shouldContinueLoading(parameters))
                assertFalse(control.shouldStartPlayback(parameters))
            } finally {
                control.onReleased(PlayerId.UNSET)
            }
        }
    }
}
