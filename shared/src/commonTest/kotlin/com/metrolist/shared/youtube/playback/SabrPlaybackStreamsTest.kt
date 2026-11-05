package com.metrolist.shared.youtube.playback

import com.metrolist.innertubex.sabr.ExperimentalSabrApi
import com.metrolist.innertubex.sabr.SabrAudioStream
import com.metrolist.innertubex.sabr.SabrBootstrap
import com.metrolist.innertubex.sabr.SabrFormatId
import com.metrolist.innertubex.sabr.SabrProtocolException
import com.metrolist.innertubex.sabr.SabrVideoStream
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@OptIn(ExperimentalSabrApi::class)
class SabrPlaybackStreamsTest {
    @Test
    fun playbackFailsOnFirstResponseWithoutMediaProgress() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond(byteArrayOf(), headers = headersOf(HttpHeaders.ContentType, "application/vnd.yt-ump"))
                    },
                )

            val error =
                assertFailsWith<SabrProtocolException> {
                    sabrAudioPlaybackChunks(
                        httpClient = client,
                        bootstrap = bootstrap,
                        playbackPositionMs = { 0L },
                        initialPlayerTimeMs = 0L,
                        requestRetryDelay = {},
                    ).toList()
                }

            assertEquals(1, requests)
            assertTrue(error.message.orEmpty().contains("no audio progress for 1 requests"))
            client.close()
        }

    @Test
    fun emptyResponseWithSafeReadaheadIsAllowedToRequestAgain() =
        runBlocking {
            var requests = 0
            var positionReads = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        if (requests == 1) {
                            respond(byteArrayOf(), headers = headersOf(HttpHeaders.ContentType, "application/vnd.yt-ump"))
                        } else {
                            error("Safe readahead must allow the next SABR request")
                        }
                    },
                )

            assertFailsWith<IllegalStateException> {
                sabrAudioPlaybackChunks(
                    httpClient = client,
                    bootstrap = bootstrap,
                    playbackPositionMs = { if (positionReads++ < 2) 0L else 1L },
                    initialPlayerTimeMs = 5_000L,
                    requestRetryDelay = {},
                ).toList()
            }

            assertEquals(2, requests)
            client.close()
        }

    @Test
    fun defaultSabrStreamKeepsItsThreeRequestNoProgressBudget() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond(byteArrayOf(), headers = headersOf(HttpHeaders.ContentType, "application/vnd.yt-ump"))
                    },
                )

            val error =
                assertFailsWith<SabrProtocolException> {
                    SabrAudioStream(client, bootstrap, requestRetryDelay = {}).chunks().toList()
                }

            assertEquals(3, requests)
            assertTrue(error.message.orEmpty().contains("no audio progress for 3 requests"))
            client.close()
        }

    @Test
    fun videoKeepsItsThreeRequestNoProgressBudget() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond(byteArrayOf(), headers = headersOf(HttpHeaders.ContentType, "application/vnd.yt-ump"))
                    },
                )

            val error =
                assertFailsWith<SabrProtocolException> {
                    SabrVideoStream(
                        httpClient = client,
                        bootstrap =
                            bootstrap.copy(
                                selectedVideoFormat = SabrFormatId(137),
                                selectedVideoHeight = 1080,
                                selectedVideoContentLengthBytes = null,
                            ),
                        requestRetryDelay = {},
                    ).chunks().toList()
                }

            assertEquals(3, requests)
            assertTrue(error.message.orEmpty().contains("no video progress for 3 requests"))
            client.close()
        }

    private companion object {
        val bootstrap =
            SabrBootstrap(
                videoId = "video",
                serverAbrStreamingUrl = "https://example.googlevideo.com/videoplayback?sabr=1",
                videoPlaybackUstreamerConfig = byteArrayOf(1),
                clientName = 1,
                clientVersion = "test",
                audioFormat = SabrFormatId(251),
                discardVideoFormat = SabrFormatId(137),
                discardVideoHeight = 1080,
                durationMs = 120_000,
                contentLengthBytes = null,
                mimeType = "audio/webm",
            )
    }
}
