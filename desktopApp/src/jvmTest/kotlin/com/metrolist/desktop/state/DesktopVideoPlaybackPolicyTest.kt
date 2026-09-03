package com.metrolist.desktop.state

import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopVideoPlaybackPolicyTest {
    @Test
    fun disabledMusicVideosAlwaysRequestAudio() {
        assertFalse(shouldRequestDesktopVideo(false, true, true, true))
        assertTrue(shouldRequestDesktopVideo(true, false, false, true))
        assertTrue(shouldRequestDesktopVideo(true, true, false, false))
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
