package com.metrolist.shared.playback

import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.StreamResolveException
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class IosAudioQualityTest {
    @Test
    fun opusQualityIsAvailableOnlyWhenExplicitlyEnabled() =
        runTest {
            assertEquals(AudioQuality.MP4, iosPlaybackAudioQuality("HIGH"))
            assertEquals(AudioQuality.MP4, iosPlaybackAudioQuality("AUTO"))
            assertEquals(AudioQuality.HIGH, iosPlaybackAudioQuality("HIGH", opusEnabled = true))
            assertEquals(AudioQuality.AUTO, iosPlaybackAudioQuality("AUTO", opusEnabled = true))
            assertEquals(AudioQuality.MP4, iosPlaybackAudioQuality("MP4", opusEnabled = true))
            val opus = resource("audio/webm").copy(itag = 251, codecs = "opus")
            val requested = mutableListOf<AudioQuality>()
            val resolved =
                resolveIosAudioResource(AudioQuality.LOW, opusEnabled = true) { quality, _, _ ->
                    requested += quality
                    opus
                }
            assertEquals(opus, resolved)
            assertEquals(listOf(AudioQuality.LOW), requested)
            requested.clear()
            resolveIosAudioResource(AudioQuality.LOW, opusEnabled = false) { quality, _, _ ->
                requested += quality
                if (quality == AudioQuality.LOW) opus else resource("audio/mp4")
            }
            assertEquals(listOf(AudioQuality.LOW, AudioQuality.MP4), requested)
        }

    @Test
    fun lowQualityResolutionFallsBackToMp4ForResolveAndRefresh() =
        runTest {
            for (refresh in listOf(false, true)) {
                val requests = mutableListOf<Triple<AudioQuality, Boolean, Boolean>>()
                val result =
                    resolveIosAudioResource(AudioQuality.LOW, refresh) { quality, isRefresh, allowHls ->
                        requests += Triple(quality, isRefresh, allowHls)
                        resource(if (quality == AudioQuality.LOW) "audio/webm" else "audio/mp4")
                    }

                assertEquals(
                    listOf(Triple(AudioQuality.LOW, refresh, false), Triple(AudioQuality.MP4, refresh, false)),
                    requests,
                )
                assertEquals("audio/mp4", result.mimeType)
            }
        }

    @Test
    fun retriesHlsOnlyWhenNoProgressiveAudioStreamExists() =
        runTest {
            for (
            reason in
            listOf(
                StreamResolveException.Reason.NO_PLAYABLE_STREAM,
                StreamResolveException.Reason.EXPLICIT_UNSUPPORTED,
            )
            ) {
                val requests = mutableListOf<Boolean>()
                var firstAttempt = true
                val result =
                    resolveIosAudioResource(AudioQuality.MP4) { _, _, allowHls ->
                        requests += allowHls
                        if (firstAttempt) {
                            firstAttempt = false
                            throw StreamResolveException(reason = reason, message = "No progressive audio stream found")
                        }
                        resource("application/vnd.apple.mpegurl")
                    }

                assertEquals(listOf(false, true), requests)
                assertEquals("application/vnd.apple.mpegurl", result.mimeType)
            }
        }

    @Test
    fun compatibleLowResourceIsKeptAndResolverFailuresDoNotTriggerFallback() =
        runTest {
            val requests = mutableListOf<AudioQuality>()
            val compatible =
                resolveIosAudioResource(AudioQuality.LOW) { quality, _, allowHls ->
                    assertEquals(false, allowHls)
                    requests += quality
                    resource("audio/mp4")
                }
            assertEquals("audio/mp4", compatible.mimeType)
            assertEquals(listOf(AudioQuality.LOW), requests)

            requests.clear()
            assertFailsWith<IllegalStateException> {
                resolveIosAudioResource(AudioQuality.LOW) { quality, _, allowHls ->
                    assertEquals(false, allowHls)
                    requests += quality
                    error("resolver failed")
                }
            }
            assertEquals(listOf(AudioQuality.LOW), requests)

            requests.clear()
            assertFailsWith<StreamResolveException> {
                resolveIosAudioResource(AudioQuality.MP4) { _, _, allowHls ->
                    assertEquals(false, allowHls)
                    requests += AudioQuality.MP4
                    throw StreamResolveException(
                        reason = StreamResolveException.Reason.NETWORK,
                        message = "Network request failed",
                    )
                }
            }
            assertEquals(listOf(AudioQuality.MP4), requests)
        }

    @Test
    fun downloadsNeverRetryWithHlsDuringResolveOrRefresh() =
        runTest {
            for (refresh in listOf(false, true)) {
                val requests = mutableListOf<Triple<AudioQuality, Boolean, Boolean>>()
                assertFailsWith<StreamResolveException> {
                    resolveIosAudioResource(AudioQuality.MP4, refresh, allowHlsFallback = false) { quality, isRefresh, allowHls ->
                        requests += Triple(quality, isRefresh, allowHls)
                        throw StreamResolveException(
                            reason = StreamResolveException.Reason.NO_PLAYABLE_STREAM,
                            message = "No downloadable audio stream",
                        )
                    }
                }
                assertEquals(listOf(Triple(AudioQuality.MP4, refresh, false)), requests)
            }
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
