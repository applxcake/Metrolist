package com.metrolist.desktop.state

import com.metrolist.shared.api.musicvideo.CounterpartPositionMap
import com.metrolist.shared.api.musicvideo.CounterpartSegment
import com.metrolist.shared.model.MUSIC_VIDEO_TYPE_VIDEO
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class DesktopVideoPlaybackPolicyTest {
    @Test
    fun availabilityAndAutomaticActivationAreIndependent() {
        assertFalse(shouldRequestDesktopVideo(false, true, true, true, true))
        assertTrue(shouldRequestDesktopVideo(true, false, true, false, false))
        assertTrue(shouldRequestDesktopVideo(true, true, false, false, true))
        assertFalse(shouldRequestDesktopVideo(true, false, false, false, true))
    }

    @Test
    fun manualSelectionRefreshesAnAudioOnlyVideoResource() {
        assertTrue(
            shouldRefreshVideoForManualRequest(
                isVideoAvailable = true,
                currentResourceHasVideo = false,
            ),
        )
        assertFalse(
            shouldRefreshVideoForManualRequest(
                isVideoAvailable = true,
                currentResourceHasVideo = true,
            ),
        )
    }

    @Test
    fun retainedVideoMustRemainValidBeyondTheHandoffWindow() {
        val now = Instant.fromEpochMilliseconds(1_000_000L)

        fun resource(expiresAt: Instant?) = PlaybackResource("song", "audio", emptyMap(), null, expiresAt, videoUrl = "video")

        assertTrue(hasFreshVideoResource(resource(null), now))
        assertTrue(hasFreshVideoResource(resource(now + 61.seconds), now))
        assertFalse(hasFreshVideoResource(resource(now + 60.seconds), now))
        assertFalse(hasFreshVideoResource(resource(now - 1.seconds), now))
        assertFalse(hasFreshVideoResource(resource(null).copy(videoUrl = null), now))
    }

    @Test
    fun counterpartAudioSwitchMapsVideoIntroInBothDirections() {
        val map = CounterpartPositionMap(listOf(CounterpartSegment(sourceStartMs = 0L, targetStartMs = 12_000L, durationMs = 180_000L)))

        assertEquals(42_000L, counterpartPlaybackPosition(30_000L, map, switchToVideo = true))
        assertEquals(30_000L, counterpartPlaybackPosition(42_000L, map, switchToVideo = false))
        assertEquals(30_000L, counterpartPlaybackPosition(30_000L, null, switchToVideo = true))
    }

    @Test
    fun onlyCounterpartResourcesReplaceTheOriginalAudioSource() {
        fun resource(musicVideoId: String?) = PlaybackResource("song", "audio", emptyMap(), null, null, musicVideoId = musicVideoId)

        val original = resource(null)
        assertTrue(shouldSwitchToCounterpartAudio("song", resource("video")))
        assertFalse(shouldSwitchToCounterpartAudio("song", original))
        assertFalse(shouldSwitchToCounterpartAudio("other", resource("video")))
        assertSame(original, originalAudioResource("song", original))
        assertNull(originalAudioResource("other", original))
        assertTrue(shouldResolveOriginalAudio("song", resource("video"), retainedSongId = null))
        assertTrue(shouldResolveOriginalAudio("song", resource("video"), retainedSongId = "previous"))
        assertFalse(shouldResolveOriginalAudio("song", resource("video"), retainedSongId = "song"))
    }

    @Test
    fun stalledVideoRequestsRecoveryOnlyWhileAudioStillOwnsPlayback() {
        assertTrue(shouldRecoverStalledVideo(true, true, false, false, 1_000L, 10_001L, 8_000L))
        assertFalse(shouldRecoverStalledVideo(true, false, false, false, 1_000L, 10_001L, 8_000L))
        assertFalse(shouldRecoverStalledVideo(true, true, true, false, 1_000L, 10_001L, 8_000L))
        assertFalse(shouldRecoverStalledVideo(true, true, false, true, 1_000L, 10_001L, 8_000L))
        assertFalse(shouldRecoverStalledVideo(true, true, false, false, 2_000L, 10_000L, 8_000L))
    }

    @Test
    fun synchronizedSongDoesNotResolveACounterpartFromLocalViewerPreferences() {
        for (viewerOpen in listOf(false, true)) {
            for (fullscreen in listOf(false, true)) {
                assertFalse(shouldRequestDesktopVideo(true, true, viewerOpen, fullscreen, false, synchronizedPlayback = true))
                assertTrue(shouldRequestDesktopVideo(true, true, viewerOpen, fullscreen, true, synchronizedPlayback = true))
                assertFalse(shouldRequestDesktopVideo(true, false, viewerOpen, fullscreen, true, synchronizedPlayback = true))
            }
        }
        assertFalse(shouldRequestDesktopVideo(false, true, true, true, true, synchronizedPlayback = true))
    }

    @Test
    fun synchronizedVideoRecoveryRejectsAnAudioSelectionAndHiddenCounterpartIdentity() {
        val video = SongItem("video", "Video", null, emptyList(), null, musicVideoType = MUSIC_VIDEO_TYPE_VIDEO)
        val resource = PlaybackResource(video.id, "https://example.test/audio", emptyMap(), null, null)
        assertTrue(canUseDesktopVideoResource(video, resource, synchronizedPlayback = true))
        assertFalse(canUseDesktopVideoResource(video.copy(musicVideoType = null), resource, synchronizedPlayback = true))
        assertFalse(canUseDesktopVideoResource(video, resource.copy(musicVideoId = "other"), synchronizedPlayback = true))
        assertFalse(canUseDesktopVideoResource(video.copy(id = "next-video"), resource, synchronizedPlayback = true))
    }

    @Test
    fun directPlaybackKeepsTheRequestedTrackDespiteContentFilters() {
        fun song(id: String) = SongItem(id = id, title = id, thumbnail = null, artists = emptyList(), album = null)

        val target = song("target")
        val allowed = song("allowed")
        val blocked = song("blocked")

        assertEquals(
            listOf(target, allowed),
            directPlaybackQueue(target, listOf(blocked, target, allowed, allowed)) { it.id != "allowed" },
        )
    }
}
