package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.cipher.RemotePlayerConfigStore
import com.metrolist.shared.youtube.playback.MetrolistPlayerConfigRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondOk
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class YtConfigParserTest {
    private val client = HttpClient(MockEngine { respondOk() })
    private val parser =
        YtConfigParserImpl(
            client,
            InnerTube(client),
            RemotePlayerConfigStore(client, MetrolistPlayerConfigRepository),
        )

    @Test
    fun extractsEscapedPlayerUrl() {
        assertEquals(
            "https://www.youtube.com/s/player/abc123/player_ias.vflset/en_US/base.js",
            parser.extractPlayerUrl(
                "{\"PLAYER_JS_URL\":\"\\/s\\/player\\/abc123\\/player_ias.vflset\\/en_US\\/base.js\"}",
            ),
        )
    }

    @Test
    fun extractsPlayerIdFromIframeApi() {
        assertEquals(
            "abc123",
            parser.extractPlayerId(
                "https:\\/\\/www.youtube.com\\/s\\/player\\/abc123\\/www-widgetapi.vflset\\/www-widgetapi.js",
            ),
        )
    }

    @Test
    fun extractsEmbeddedPlayerContextFields() {
        val html =
            """{"INNERTUBE_CLIENT_VERSION":"2.20260807.00.00","encryptedHostFlags":"host-flags"}"""

        assertEquals("2.20260807.00.00", parser.extractClientVersion(html))
        assertEquals("host-flags", parser.extractEncryptedHostFlags(html))
    }

    @Test
    fun extractsSignatureTimestampFromMinifiedPlayerJs() {
        assertEquals(
            20668,
            parser.extractSignatureTimestamp(
                "contentPlaybackContext:{html5Preference:'HTML5_PREF_WANTS',signatureTimestamp:20668}",
            ),
        )
    }

    @Test
    fun fetchesPerVideoEmbeddedConfigWithThirdPartyReferer() =
        runBlocking {
            val httpClient =
                HttpClient(
                    MockEngine { request ->
                        assertEquals("https://www.youtube.com/embed/video?html5=1", request.url.toString())
                        assertEquals("https://www.reddit.com/", request.headers["Referer"])
                        respond(
                            content =
                                """{"PLAYER_JS_URL":"/s/player/embed/player_embed/base.js","STS":20668,"visitorData":"visitor","INNERTUBE_CLIENT_VERSION":"2.20260807.00.00","encryptedHostFlags":"host-flags"}""",
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "text/html"),
                        )
                    },
                )
            val embeddedParser =
                YtConfigParserImpl(
                    httpClient,
                    InnerTube(httpClient),
                    RemotePlayerConfigStore(httpClient, MetrolistPlayerConfigRepository),
                )

            val config = embeddedParser.fetchEmbeddedConfig("video")

            assertEquals("host-flags", config.encryptedHostFlags)
            assertEquals("visitor", config.visitorData)
            assertEquals(20668, config.signatureTimestamp)
            assertEquals("2.20260807.00.00", config.clientVersion)
            httpClient.close()
        }

    @Test
    fun iframePlayerUrlFallbackPreservesCancellation() =
        runBlocking {
            val httpClient =
                HttpClient(
                    MockEngine { request ->
                        if (request.url.encodedPath == "/iframe_api") delay(1_000L)
                        respond("{}", HttpStatusCode.OK)
                    },
                )
            val parser =
                YtConfigParserImpl(
                    httpClient,
                    InnerTube(httpClient),
                    RemotePlayerConfigStore(httpClient, MetrolistPlayerConfigRepository),
                )

            assertFailsWith<TimeoutCancellationException> {
                withTimeout(25L) { parser.fetchConfig("video") }
            }
            httpClient.close()
        }
}
