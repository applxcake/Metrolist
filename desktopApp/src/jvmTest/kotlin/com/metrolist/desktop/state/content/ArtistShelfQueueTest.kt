package com.metrolist.desktop.state.content

import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals

class ArtistShelfQueueTest {
    @Test
    fun selectingATrackQueuesOnlyItsShelfIncludingTheTappedVideoShelf() {
        val track = SongItem("track", "Track", null, emptyList(), null)
        val otherTrack = track.copy(id = "other")
        val video = track.copy(id = "video")
        val duplicate = track.copy()
        val sections = mapOf("tracks" to listOf(track, otherTrack), "videos" to listOf(video, duplicate))
        assertEquals(listOf(track, otherTrack), artistShelfQueue(track, sections))
        assertEquals(listOf(video, duplicate), artistShelfQueue(duplicate, sections))
        assertEquals(listOf(video), artistShelfQueue(video.copy(), sections))
    }
}
