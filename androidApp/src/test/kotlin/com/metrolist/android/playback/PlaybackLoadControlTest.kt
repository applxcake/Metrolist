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
class PlaybackLoadControlTest {
    private val timeline = SinglePeriodTimeline(60_000_000, true, false, false, null, MediaItem.EMPTY)

    @Test
    fun audioStopsAtByteBudgetButVideoCanContinueAndNeitherRetainsBackBuffer() {
        val control = createPlaybackLoadControl()
        val audio = TrackGroup(Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AAC).build())
        val video = TrackGroup(Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H264).build())
        val parameters = parameters(bufferedUs = 1_000_000)
        control.onPrepared(PlayerId.UNSET)
        control.onTracksSelected(parameters, TrackGroupArray(audio), arrayOf(FixedTrackSelection(audio, 0)))
        val allocator = control.getAllocator(PlayerId.UNSET)
        val allocations = List(32) { allocator.allocate() }
        assertFalse(control.shouldContinueLoading(parameters))
        control.onTracksSelected(
            parameters,
            TrackGroupArray(audio, video),
            arrayOf(FixedTrackSelection(audio, 0), FixedTrackSelection(video, 0)),
        )
        assertTrue(control.shouldContinueLoading(parameters))
        assertEquals(0L, control.getBackBufferDurationUs(PlayerId.UNSET))
        allocations.forEach(allocator::release)
        control.onReleased(PlayerId.UNSET)
    }

    @Test
    fun nextTrackCanWarmAtHalfASecondWithoutChangingPrimaryOrRebufferThresholds() {
        val primary = createPlaybackLoadControl()
        val next = createPlaybackLoadControl(500)
        primary.onPrepared(PlayerId.UNSET)
        next.onPrepared(PlayerId.UNSET)
        assertFalse(primary.shouldStartPlayback(parameters(500_000)))
        assertTrue(next.shouldStartPlayback(parameters(500_000)))
        assertTrue(primary.shouldStartPlayback(parameters(2_000_000)))
        assertFalse(next.shouldStartPlayback(parameters(2_000_000, rebuffering = true)))
        assertTrue(next.shouldStartPlayback(parameters(5_000_000, rebuffering = true)))
        primary.onReleased(PlayerId.UNSET)
        next.onReleased(PlayerId.UNSET)
    }

    private fun parameters(
        bufferedUs: Long,
        rebuffering: Boolean = false,
    ) = LoadControl.Parameters(
        PlayerId.UNSET,
        timeline,
        MediaPeriodId(timeline.getUidOfPeriod(0)),
        0,
        bufferedUs,
        1f,
        true,
        rebuffering,
        C.TIME_UNSET,
        C.TIME_UNSET,
    )
}
