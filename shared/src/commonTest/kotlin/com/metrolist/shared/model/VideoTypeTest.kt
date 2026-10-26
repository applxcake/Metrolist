package com.metrolist.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoTypeTest {
    @Test
    fun classifiesKnownMarkers() {
        assertEquals(MusicVideoType.OMV, parseMusicVideoType("MUSIC_VIDEO_TYPE_OMV"))
        assertEquals(MusicVideoType.OMV, parseMusicVideoType("MUSIC_VIDEO_TYPE_OFFICIAL_SOURCE_MUSIC_VIDEO"))
        assertEquals(MusicVideoType.OMV, parseMusicVideoType("OFFICIAL_SOURCE_MUSIC_VIDEO"))
        assertEquals(MusicVideoType.UGC, parseMusicVideoType("MUSIC_VIDEO_TYPE_UGC"))
        assertEquals(MusicVideoType.UGC, parseMusicVideoType("MUSIC_VIDEO_TYPE_USER_GENERATED"))
        assertEquals(MusicVideoType.UGC, parseMusicVideoType("USER_GENERATED"))
        assertEquals(MusicVideoType.VIDEO, parseMusicVideoType("MUSIC_VIDEO_TYPE_VIDEO"))
        assertEquals(MusicVideoType.VIDEO, parseMusicVideoType("VIDEO"))
        assertEquals(MusicVideoType.VIDEO, parseMusicVideoType("VIDEOS"))
        assertEquals(MusicVideoType.VIDEO, parseMusicVideoType("video"))
        assertEquals(MusicVideoType.VIDEO, parseMusicVideoType("videos"))
        assertEquals(MusicVideoType.LIVE, parseMusicVideoType("MUSIC_VIDEO_TYPE_LIVE"))
        assertEquals(MusicVideoType.LIVE, parseMusicVideoType("LIVE"))
        assertEquals(MusicVideoType.LIVE, parseMusicVideoType("live"))
        assertEquals(MusicVideoType.LIVE, parseMusicVideoType("MUSIC_VIDEO_TYPE_LIVE_VIDEO"))
        assertEquals(MusicVideoType.ATV, parseMusicVideoType("MUSIC_VIDEO_TYPE_ATV"))
        assertEquals(MusicVideoType.PODCAST_EPISODE, parseMusicVideoType("MUSIC_VIDEO_TYPE_PODCAST_EPISODE"))
        assertEquals(MusicVideoType.UNKNOWN, parseMusicVideoType("MUSIC_VIDEO_TYPE_UNKNOWN"))
        assertEquals(MusicVideoType.UNKNOWN, parseMusicVideoType("UNKNOWN"))
    }

    @Test
    fun treatsAtvAsNonVideo() {
        assertFalse(isVideoType("MUSIC_VIDEO_TYPE_ATV"))
        assertFalse(isVideoType(null))
        assertTrue(isVideoType("MUSIC_VIDEO_TYPE_OMV"))
        assertTrue(isVideoType("MUSIC_VIDEO_TYPE_OFFICIAL_SOURCE_MUSIC_VIDEO"))
        assertTrue(isVideoType("MUSIC_VIDEO_TYPE_UGC"))
        assertTrue(isVideoType("MUSIC_VIDEO_TYPE_USER_GENERATED"))
        assertTrue(isVideoType("MUSIC_VIDEO_TYPE_VIDEO"))
        assertTrue(isVideoType("VIDEO"))
        assertTrue(isVideoType("VIDEOS"))
        assertTrue(isVideoType("video"))
        assertTrue(isVideoType("videos"))
        assertTrue(isVideoType("MUSIC_VIDEO_TYPE_LIVE"))
        assertTrue(isVideoType("LIVE"))
        assertTrue(isVideoType("MUSIC_VIDEO_TYPE_LIVE_VIDEO"))
        assertFalse(isVideoType("MUSIC_VIDEO_TYPE_UNKNOWN"))
    }

    @Test
    fun identifiesOfficialVideo() {
        assertTrue(isOfficialVideoType("MUSIC_VIDEO_TYPE_OMV"))
        assertTrue(isOfficialVideoType("MUSIC_VIDEO_TYPE_OFFICIAL_SOURCE_MUSIC_VIDEO"))
        assertTrue(isOfficialVideoType("OFFICIAL_SOURCE_MUSIC_VIDEO"))
        assertFalse(isOfficialVideoType("MUSIC_VIDEO_TYPE_UGC"))
        assertFalse(isOfficialVideoType("MUSIC_VIDEO_TYPE_USER_GENERATED"))
        assertFalse(isOfficialVideoType("MUSIC_VIDEO_TYPE_VIDEO"))
        assertFalse(isOfficialVideoType("VIDEO"))
        assertFalse(isOfficialVideoType("MUSIC_VIDEO_TYPE_LIVE"))
        assertFalse(isOfficialVideoType("LIVE"))
        assertFalse(isOfficialVideoType("VIDEOS"))
        assertFalse(isOfficialVideoType("MUSIC_VIDEO_TYPE_ATV"))
        assertFalse(isOfficialVideoType(null))
    }
}
