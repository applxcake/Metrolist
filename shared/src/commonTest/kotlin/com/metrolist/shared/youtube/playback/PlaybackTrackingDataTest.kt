package com.metrolist.shared.youtube.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class PlaybackTrackingDataTest {
    @Test
    fun appendsNonceOnlyToGoogleVideoMediaUrls() {
        val mediaUrl = "https://rr1---sn-test.googlevideo.com/videoplayback?expire=1"
        val otherUrl = "https://music.youtube.com/api/stats/playback?docid=id"

        assertEquals("$mediaUrl&cpn=nonce", appendClientPlaybackNonce(mediaUrl, "nonce"))
        assertEquals(otherUrl, appendClientPlaybackNonce(otherUrl, "nonce"))
    }

    @Test
    fun existingNonceIsPreserved() {
        val mediaUrl = "https://rr1---sn-test.googlevideo.com/videoplayback?cpn=original"

        assertEquals(mediaUrl, appendClientPlaybackNonce(mediaUrl, "replacement"))
    }

    @Test
    fun cachedMediaNonceCanBeReboundWithoutRewritingOtherParameters() {
        val mediaUrl = "https://rr1---sn-test.googlevideo.com/videoplayback?expire=1&cpn=old&sig=signed"

        assertEquals(
            "https://rr1---sn-test.googlevideo.com/videoplayback?expire=1&cpn=new&sig=signed",
            replaceClientPlaybackNonce(mediaUrl, "new"),
        )
    }

    @Test
    fun recoveredResourceKeepsLogicalPlaybackNonce() {
        val resource =
            PlaybackResource(
                videoId = "video",
                url = "https://rr1---sn-test.googlevideo.com/videoplayback?cpn=fresh",
                headers = emptyMap(),
                loudnessDb = null,
                expiresAt = null,
                playbackTracking =
                    PlaybackTrackingData(
                        clientPlaybackNonce = "fresh",
                        playbackUrl = null,
                        watchtimeUrl = null,
                        scheduledFlushWalltimeSeconds = null,
                        defaultFlushIntervalSeconds = null,
                        resolvedAtEpochMs = 0L,
                    ),
            )

        val recovered = resource.withClientPlaybackNonce("logical")

        assertEquals(
            "https://rr1---sn-test.googlevideo.com/videoplayback?cpn=logical",
            recovered.url,
        )
        assertEquals("logical", recovered.playbackTracking?.clientPlaybackNonce)
    }

    @Test
    fun generatedNonceHasWebClientShape() {
        val first = generateClientPlaybackNonce()
        val second = generateClientPlaybackNonce()

        assertEquals(16, first.length)
        assertTrue(first.all { it.isLetterOrDigit() || it == '-' || it == '_' })
        assertNotEquals(first, second)
    }

    @Test
    fun rejectsNonceQueryInjection() {
        assertFailsWith<IllegalArgumentException> {
            appendClientPlaybackNonce(
                "https://rr1---sn-test.googlevideo.com/videoplayback?expire=1",
                "nonce&pot=secret",
            )
        }
    }
}
