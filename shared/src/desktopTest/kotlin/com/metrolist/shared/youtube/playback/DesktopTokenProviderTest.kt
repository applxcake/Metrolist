package com.metrolist.shared.youtube.playback

import com.metrolist.innertubex.extraction.potoken.requireTrustedAttestationInterpreterUrl
import com.metrolist.innertubex.extraction.strategy.PoTokenProviderKind
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.Collections
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class DesktopTokenProviderTest {
    @Test
    fun defaultEndpointIsManagedLoopbackProvider() {
        val endpoint = DesktopPoTokenEndpoint.parse(null)

        assertEquals("http://127.0.0.1:4416", endpoint.baseUrl)
        assertEquals("127.0.0.1", endpoint.host)
        assertEquals(4416, endpoint.port)
        assertTrue(endpoint.managed)
    }

    @Test
    fun configuredLoopbackProviderIsExternal() {
        val endpoint = DesktopPoTokenEndpoint.parse("http://127.0.0.1:4417/")

        assertEquals("http://127.0.0.1:4417", endpoint.baseUrl)
        assertEquals(4417, endpoint.port)
        assertFalse(endpoint.managed)
        assertEquals(
            setOf(PoTokenProviderKind.WEB_BOTGUARD),
            endpoint.providerKinds(setOf(PoTokenProviderKind.WEB_BOTGUARD)),
        )
        assertEquals(
            setOf(PoTokenProviderKind.WEBPAGE_ATTESTATION),
            endpoint.providerKinds(setOf(PoTokenProviderKind.WEBPAGE_ATTESTATION)),
        )
    }

    @Test
    fun providerReadinessUsesHttpPing() =
        runBlocking {
            val paths = Collections.synchronizedList(mutableListOf<String>())
            val engine =
                MockEngine { request ->
                    paths += request.url.encodedPath
                    when (request.url.encodedPath) {
                        "/ping" -> {
                            respond("pong", HttpStatusCode.OK)
                        }

                        "/get_pot" -> {
                            val body = (request.body as TextContent).text
                            val binding = if ("visitor" in body) "visitor" else "video"
                            respond("""{"poToken":"token-$binding","contentBinding":"$binding"}""")
                        }

                        else -> {
                            error("Unexpected sidecar path ${request.url.encodedPath}")
                        }
                    }
                }
            val provider =
                DesktopTokenProvider(
                    client = HttpClient(engine),
                    providerUrl = "http://127.0.0.1:65534",
                    externalProviderKinds = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                )

            val tokens = requireNotNull(provider.getPoToken("video", "visitor", null))

            assertEquals("token-visitor", tokens.playerRequestToken)
            assertEquals("token-video", tokens.streamingDataToken)
            assertEquals("/ping", paths.first())
            assertEquals(2, paths.count { it == "/get_pot" })
            provider.close()
        }

    @Test
    fun managedProviderCannotClaimExternalAttestationCapabilities() {
        val endpoint = DesktopPoTokenEndpoint.parse(null)

        assertEquals(
            setOf(PoTokenProviderKind.WEB_BOTGUARD),
            endpoint.providerKinds(setOf(PoTokenProviderKind.WEBPAGE_ATTESTATION)),
        )
    }

    @Test
    fun externalProviderRejectsMissingOrNativeCapabilities() {
        val endpoint = DesktopPoTokenEndpoint.parse("http://127.0.0.1:4417")

        assertFailsWith<IllegalArgumentException> { endpoint.providerKinds(emptySet()) }
        assertFailsWith<IllegalArgumentException> {
            endpoint.providerKinds(setOf(PoTokenProviderKind.ANDROID_DROIDGUARD))
        }
    }

    @Test
    fun rejectsNonLoopbackOrAmbiguousProviderUrls() {
        assertFailsWith<IllegalArgumentException> { DesktopPoTokenEndpoint.parse("https://127.0.0.1:4416") }
        assertFailsWith<IllegalArgumentException> { DesktopPoTokenEndpoint.parse("http://localhost:4416") }
        assertFailsWith<IllegalArgumentException> { DesktopPoTokenEndpoint.parse("http://127.0.0.1:4416/provider") }
        assertFailsWith<IllegalArgumentException> { DesktopPoTokenEndpoint.parse("http://user@127.0.0.1:4416") }
        assertFailsWith<IllegalArgumentException> { DesktopPoTokenEndpoint.parse("http://127.0.0.1:4416?redirect=true") }
        assertFailsWith<IllegalArgumentException> { DesktopPoTokenEndpoint.parse("http://127.0.0.1:4416#fragment") }
        assertFailsWith<IllegalArgumentException> { DesktopPoTokenEndpoint.parse("http://example.com:4416") }
    }

    @Test
    fun managedProviderAdvertisesPageAttestationWhenRuntimeIsAvailable() {
        val runtime = FakeDesktopPoTokenRuntime(available = false)
        val provider = DesktopTokenProvider(runtime)

        assertEquals(setOf(PoTokenProviderKind.WEB_BOTGUARD), provider.capabilities.providers)
        assertFalse(provider.capabilities.usesWebView)

        runtime.available = true
        assertEquals(
            setOf(PoTokenProviderKind.WEB_BOTGUARD, PoTokenProviderKind.WEBPAGE_ATTESTATION),
            provider.capabilities.providers,
        )
        assertTrue(provider.capabilities.usesWebView)
    }

    @Test
    fun cancellingATrackDoesNotDiscardBootstrapButClosingProviderDoes() =
        runBlocking {
            val started = CompletableDeferred<Unit>()
            val cancelled = CompletableDeferred<Unit>()
            val client = HttpClient(MockEngine { respond("unavailable", HttpStatusCode.ServiceUnavailable) })
            val provider =
                DesktopTokenProvider(
                    client = client,
                    providerUrl = null,
                    startManagedServer = {
                        started.complete(Unit)
                        try {
                            awaitCancellation()
                        } finally {
                            cancelled.complete(Unit)
                        }
                    },
                )
            try {
                val request = launch { provider.getPoToken("video", "visitor", null) }
                withTimeout(2_000.milliseconds) { started.await() }
                request.cancelAndJoin()
                assertFalse(cancelled.isCompleted)
                withTimeout(2_000.milliseconds) { provider.close() }
                assertTrue(cancelled.isCompleted)
            } finally {
                provider.close()
                client.close()
            }
        }

    @Test
    fun prewarmDoesNotStartSidecarWhenPageRuntimeIsAvailable() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        error("Lazy page runtime must not start the sidecar")
                    },
                )
            val provider = DesktopTokenProvider(client, pageBoundRuntime = FakeDesktopPoTokenRuntime(available = true))
            try {
                provider.prewarm(null)
                assertEquals(0, requests)
            } finally {
                provider.close()
                client.close()
            }
        }

    @Test
    fun attestationInvalidationResetsMountedRuntime() =
        runBlocking {
            val runtime = FakeDesktopPoTokenRuntime(available = true)
            val provider = DesktopTokenProvider(runtime)

            provider.invalidateAttestation()

            assertEquals(1, runtime.resetCount)
        }

    @Test
    fun interpreterMustUseGoogleHttpsHost() {
        assertEquals(
            "https://www.gstatic.com/botguard.js",
            requireTrustedAttestationInterpreterUrl("//www.gstatic.com/botguard.js"),
        )
        assertFailsWith<IllegalStateException> {
            requireTrustedAttestationInterpreterUrl("https://example.com/botguard.js")
        }
        assertFailsWith<IllegalStateException> {
            requireTrustedAttestationInterpreterUrl("http://www.gstatic.com/botguard.js")
        }
        assertFailsWith<IllegalStateException> {
            requireTrustedAttestationInterpreterUrl("https://www.gstatic.com:8443/botguard.js")
        }
        assertFailsWith<IllegalStateException> {
            requireTrustedAttestationInterpreterUrl("https://user@www.gstatic.com/botguard.js")
        }
        assertFailsWith<IllegalStateException> {
            requireTrustedAttestationInterpreterUrl("https://www.gstatic.com/other.js")
        }
    }

    @Test
    fun pageBoundWatchPageBodyIsBound() {
        runBlocking {
            val client =
                HttpClient(
                    MockEngine {
                        respond("x".repeat(4 * 1024 * 1024 + 1), HttpStatusCode.OK)
                    },
                )
            try {
                assertFailsWith<IllegalStateException> {
                    DesktopPageBoundPoTokenMinter.create(
                        client,
                        ScriptedDesktopPoTokenRuntime(),
                        "visitor",
                        null,
                        "video",
                        PAGE_BOUND_PO_TOKEN_USER_AGENT,
                    )
                }
            } finally {
                client.close()
            }
        }
    }

    @Test
    fun managedPageBoundProviderMintsSeparateTokensAndRemintsAfterInvalidation() =
        runBlocking {
            var pageRequests = 0
            var interpreterRequests = 0
            var integrityRequests = 0
            val engine =
                MockEngine { request ->
                    when {
                        request.url.host == "www.youtube.com" && request.url.encodedPath == "/watch" -> {
                            pageRequests++
                            respond(pageAttestation(), HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "text/html"))
                        }

                        request.url.host == "www.gstatic.com" -> {
                            interpreterRequests++
                            respond("interpreter-source", HttpStatusCode.OK)
                        }

                        else -> {
                            assertEquals("www.youtube.com", request.url.host)
                            assertEquals("/api/jnn/v1/GenerateIT", request.url.encodedPath)
                            integrityRequests++
                            respond("[\"AQID\",1200]", HttpStatusCode.OK)
                        }
                    }
                }
            val runtime = ScriptedDesktopPoTokenRuntime()
            val provider = DesktopTokenProvider(client = HttpClient(engine), pageBoundRuntime = runtime)

            val first = requireNotNull(provider.getPoToken("video", "visitor", null))
            val second = requireNotNull(provider.getPoToken("other-video", "visitor", null))
            provider.invalidateAttestation()
            val afterInvalidation = requireNotNull(provider.getPoToken("video", "visitor", null))

            assertEquals("AQID", first.playerRequestToken)
            assertEquals("BAUG", first.streamingDataToken)
            assertEquals("AQID", second.playerRequestToken)
            assertEquals("BAUG", second.streamingDataToken)
            assertEquals("AQID", afterInvalidation.playerRequestToken)
            assertEquals(2, pageRequests)
            assertEquals(2, interpreterRequests)
            assertEquals(2, integrityRequests)
            assertEquals(1, runtime.resetCount)
            assertTrue(runtime.scripts.any { it.contains("EVENT_ID: \"page-event\"") })
            assertTrue(runtime.scripts.any { it.contains("interpreter-source") })
            assertTrue(runtime.scripts.any { it.contains("\"interpreterHash\":\"hash\"") })
            provider.close()
        }

    private fun pageAttestation(): String =
        """
        <script>
        ytcfg.set({"EVENT_ID":"page-event"});
        window.ytAtN({R:'{"bgChallenge":{"interpreterUrl":{"privateDoNotAccessOrElseTrustedResourceUrlWrappedValue":"//www.gstatic.com/botguard.js"},"interpreterHash":"hash","program":"program","globalName":"BotGuard"}}'});
        </script>
        """.trimIndent()

    private class FakeDesktopPoTokenRuntime(
        override var available: Boolean,
    ) : DesktopPoTokenJavaScriptRuntime {
        var resetCount = 0

        override suspend fun evaluate(script: String): String = error("No JavaScript evaluation expected")

        override suspend fun reset() {
            resetCount++
        }
    }

    private class ScriptedDesktopPoTokenRuntime : DesktopPoTokenJavaScriptRuntime {
        override val available = true
        val scripts = mutableListOf<String>()
        var resetCount = 0
        private var nextTokenValue = ""

        override suspend fun evaluate(script: String): String {
            scripts += script
            if (script.contains("obtainPoToken(")) {
                nextTokenValue = if (script.contains("118,105,115")) "1,2,3" else "4,5,6"
            }
            return when {
                script.contains("JSON.stringify(globalThis.__metrolistPoSnapshot") -> {
                    "{\"state\":\"ready\",\"value\":\"botguard-response\"}"
                }

                script.contains("JSON.stringify(globalThis.__metrolistPoMinter") -> {
                    "{\"state\":\"ready\",\"value\":\"ready\"}"
                }

                script.contains("JSON.stringify(globalThis.__metrolistPoToken") -> {
                    "{\"state\":\"ready\",\"value\":\"$nextTokenValue\"}"
                }

                else -> {
                    "started"
                }
            }
        }

        override suspend fun reset() {
            resetCount++
        }
    }
}
