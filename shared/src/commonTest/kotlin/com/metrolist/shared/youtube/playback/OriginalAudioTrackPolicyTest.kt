package com.metrolist.shared.youtube.playback

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OriginalAudioTrackPolicyTest {
    @Test
    fun acceptsOriginalAudioTrack() {
        assertTrue(usesOriginalAudioTrack("https://example.com/audio?xtags=acont%3Doriginal%3Alang%3Den-US"))
    }

    @Test
    fun rejectsDubbedAudioTrack() {
        assertFalse(usesOriginalAudioTrack("https://example.com/audio?xtags=acont%3Ddubbed%3Alang%3Des"))
    }

    @Test
    fun acceptsEncodedOriginalAudioTrackFromPlayerResponse() {
        assertTrue(
            usesOriginalAudioTrack(
                "https://example.com/audio?xtags=ChEKBWFjb250EghvcmlnaW5hbAoNCgRsYW5nEgVlbi1VUw",
            ),
        )
    }

    @Test
    fun rejectsEncodedDubbedAudioTrack() {
        assertFalse(
            usesOriginalAudioTrack(
                "https://example.com/audio",
                "Cg8KBWFjb250EgZkdWJiZWQKDQoEbGFuZxIFZXMtRVM",
            ),
        )
    }

    @Test
    fun rejectsDubbedSabrAudioTrack() {
        assertFalse(usesOriginalAudioTrack("https://example.com/audio", "acont=dubbed:lang=es"))
    }

    @Test
    fun acceptsStreamsWithoutAudioTrackMetadata() {
        assertTrue(usesOriginalAudioTrack("https://example.com/audio"))
    }
}
