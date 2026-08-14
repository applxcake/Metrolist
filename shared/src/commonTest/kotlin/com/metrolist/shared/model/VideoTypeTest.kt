package com.metrolist.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoTypeTest {
    @Test
    fun classifiesKnownMarkers() {
        assertEquals(MusicVideoType.OMV, parseMusicVideoType("MUSIC_VIDEO_TYPE_OMV"))
        assertEquals(MusicVideoType.UGC, parseMusicVideoType("MUSIC_VIDEO_TYPE_UGC"))
        assertEquals(MusicVideoType.VIDEO, parseMusicVideoType("MUSIC_VIDEO_TYPE_VIDEO"))
        assertEquals(MusicVideoType.ATV, parseMusicVideoType("MUSIC_VIDEO_TYPE_ATV"))
        assertEquals(MusicVideoType.PODCAST_EPISODE, parseMusicVideoType("MUSIC_VIDEO_TYPE_PODCAST_EPISODE"))
    }

    @Test
    fun treatsAtvAsNonVideo() {
        assertFalse(isVideoType("MUSIC_VIDEO_TYPE_ATV"))
        assertFalse(isVideoType(null))
        assertTrue(isVideoType("MUSIC_VIDEO_TYPE_OMV"))
        assertTrue(isVideoType("MUSIC_VIDEO_TYPE_UGC"))
        assertTrue(isVideoType("MUSIC_VIDEO_TYPE_VIDEO"))
    }

    @Test
    fun identifiesOfficialVideo() {
        assertTrue(isOfficialVideoType("MUSIC_VIDEO_TYPE_OMV"))
        assertFalse(isOfficialVideoType("MUSIC_VIDEO_TYPE_UGC"))
        assertFalse(isOfficialVideoType("MUSIC_VIDEO_TYPE_ATV"))
        assertFalse(isOfficialVideoType(null))
    }
}
