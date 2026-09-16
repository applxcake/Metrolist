package com.metrolist.desktop.state

import com.metrolist.shared.model.MUSIC_VIDEO_TYPE_VIDEO
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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
