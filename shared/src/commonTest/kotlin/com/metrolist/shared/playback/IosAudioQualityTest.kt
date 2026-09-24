package com.metrolist.shared.playback

import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class IosAudioQualityTest {
    @Test
    fun mapsSavedQualityToAppleSupportedStreams() {
        assertEquals(AudioQuality.MP4, iosPlaybackAudioQuality("AUTO"))
        assertEquals(AudioQuality.LOW, iosPlaybackAudioQuality("LOW"))
        assertEquals(AudioQuality.MP4, iosPlaybackAudioQuality("HIGH"))
        assertEquals(AudioQuality.MP4, iosPlaybackAudioQuality("MP4"))
        assertEquals(AudioQuality.MP4, iosPlaybackAudioQuality("unknown"))
    }

    @Test
    fun lowQualityResolutionFallsBackToMp4ForResolveAndRefresh() =
        runTest {
            for (refresh in listOf(false, true)) {
                val requests = mutableListOf<Pair<AudioQuality, Boolean>>()
                val result =
                    resolveIosAudioResource(AudioQuality.LOW, refresh) { quality, isRefresh ->
                        requests += quality to isRefresh
                        resource(if (quality == AudioQuality.LOW) "audio/webm" else "audio/mp4")
                    }

                assertEquals(listOf(AudioQuality.LOW to refresh, AudioQuality.MP4 to refresh), requests)
                assertEquals("audio/mp4", result.mimeType)
            }
        }

    @Test
    fun compatibleLowResourceIsKeptAndResolverFailuresDoNotTriggerFallback() =
        runTest {
            val requests = mutableListOf<AudioQuality>()
            val compatible =
                resolveIosAudioResource(AudioQuality.LOW) { quality, _ ->
                    requests += quality
                    resource("audio/mp4")
                }
            assertEquals("audio/mp4", compatible.mimeType)
            assertEquals(listOf(AudioQuality.LOW), requests)

            requests.clear()
            assertFailsWith<IllegalStateException> {
                resolveIosAudioResource(AudioQuality.LOW) { quality, _ ->
                    requests += quality
                    error("resolver failed")
                }
            }
            assertEquals(listOf(AudioQuality.LOW), requests)
        }

    private fun resource(mimeType: String) =
        PlaybackResource(
            videoId = "song",
            url = "https://media.example/audio",
            headers = emptyMap(),
            loudnessDb = null,
            expiresAt = null,
            mimeType = mimeType,
        )
}
