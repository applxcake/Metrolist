package com.metrolist.shared.playback.ffmpeg

import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.models.response.PlayerResponse
import com.metrolist.innertubex.sabr.ExperimentalSabrApi
import com.metrolist.innertubex.sabr.SabrAudioStream
import com.metrolist.innertubex.sabr.toSabrBootstrap
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicPlayer
import com.metrolist.shared.youtube.innertube.LiveInnerTubeSuite
import com.metrolist.shared.youtube.innertube.withLiveInnerTubeClient
import com.metrolist.shared.youtube.playback.PlaybackResource
import io.ktor.client.call.body
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

@OptIn(ExperimentalSabrApi::class)
class LiveDesktopSabrPlaybackTest {
    @Test
    fun visionOsSabrDecodesAndSeeksThroughFfmpeg() =
        runBlocking {
            if (!LiveInnerTubeSuite.liveClientTestsEnabled()) return@runBlocking
            if (System.getProperty("runLiveDesktopSabrPlaybackTest")?.toBooleanStrictOrNull() != true) return@runBlocking

            withLiveInnerTubeClient { httpClient, innerTube ->
                val stream =
                    LiveInnerTubeSuite
                        .liveContentTypes()
                        .first()
                        .streams
                        .first()
                val videoId = System.getProperty("sabrVideoId").orEmpty().ifBlank { stream.videoId }
                val playerConfig = LiveInnerTubeSuite.fetchPlayerConfig(httpClient, innerTube, videoId)
                val response =
                    innerTube
                        .player(
                            client = YouTubeClient.VISIONOS_SABR,
                            videoId = videoId,
                            signatureTimestamp = null,
                            poToken = null,
                        ).body<PlayerResponse>()
                assertEquals("OK", response.playabilityStatus.status, response.playabilityStatus.reason)
                val audioFormat =
                    response.streamingData
                        ?.adaptiveFormats
                        .orEmpty()
                        .filter(PlayerResponse.StreamingData.Format::isAudio)
                        .maxByOrNull(PlayerResponse.StreamingData.Format::bitrate)
                        ?: error("visionOS SABR response has no audio format")
                val rawSabrUrl = response.streamingData?.serverAbrStreamingUrl ?: error("visionOS SABR response has no endpoint")
                val solvedSabrUrl =
                    YouTubeCipherService(httpClient)
                        .processFormats(
                            playerUrl = playerConfig.playerUrl,
                            formats = listOf(audioFormat.copy(url = rawSabrUrl, signatureCipher = null, cipher = null)),
                        ).single()
                        .url ?: error("visionOS SABR endpoint n parameter was not solved")
                val bootstrap =
                    response
                        .toSabrBootstrap(YouTubeClient.VISIONOS_SABR, audioFormat, poToken = null)
                        .copy(serverAbrStreamingUrl = solvedSabrUrl)
                val contentLength = bootstrap.contentLengthBytes ?: error("visionOS SABR response has no content length")
                val input =
                    SabrInputStream(
                        mediaSize = contentLength,
                        streamFactory = { initialPlayerTimeMs, playbackPositionMs ->
                            SabrAudioStream(
                                httpClient = httpClient,
                                bootstrap = bootstrap,
                                playbackPositionMs = playbackPositionMs,
                                initialPlayerTimeMs = initialPlayerTimeMs,
                            ).chunks()
                        },
                    )
                val decoder = AudioDecoder(input, contentLength.coerceAtMost(Int.MAX_VALUE.toLong() - 8L).toInt())
                try {
                    assertNotNull(decoder.readPCMFrame())
                    decoder.seekTo(60_000L)
                    assertNotNull(decoder.readPCMFrame())
                    assertTrue(decoder.getCurrentPosition() >= 59_000L)
                } finally {
                    decoder.close()
                }

                val player = MusicPlayer()
                try {
                    player.setVolume(0)
                    player.play(
                        song =
                            SongItem(
                                id = videoId,
                                title = "SABR live playback test",
                                thumbnail = null,
                                artists = listOf(ArtistTiny(id = null, name = "Test")),
                                album = null,
                            ),
                        resource =
                            PlaybackResource(
                                videoId = videoId,
                                url = "",
                                headers = emptyMap(),
                                loudnessDb = null,
                                expiresAt = null,
                                contentLengthBytes = contentLength,
                                mimeType = bootstrap.mimeType,
                                clientName = YouTubeClient.VISIONOS_SABR.clientName,
                                profileId = "VISIONOS_SABR",
                                sabrBootstrap = bootstrap,
                            ),
                    )
                    withTimeout(30_000L.milliseconds) { player.isPlaying.first { it } }
                    player.pause()
                    withTimeout(5_000L.milliseconds) { player.isPlaying.first { !it } }
                    val seekStarted = TimeSource.Monotonic.markNow()
                    player.seekTo(60_000L)
                    assertTrue(seekStarted.elapsedNow() < 1.seconds, "Paused SABR seek blocked its caller")
                    player.resume()
                    withTimeout(30_000L.milliseconds) { player.currentPosition.first { it >= 59_000L } }
                    delay(500L.milliseconds)
                    player.stop()
                    delay(250L.milliseconds)
                    assertEquals(null, player.currentSong.value)
                    assertEquals(false, player.isPlaying.value)
                } finally {
                    player.release()
                }
            }
        }
}
