package com.metrolist.shared.ui.settings

import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OpenRouterAuthControllerTest {
    @Test
    fun browserResultArrivesAfterStartAndDisposalWithoutLosingTheVerifier() {
        val settings = Settings(MapSettings())
        var complete: ((Boolean) -> Unit)? = null
        val controller =
            OpenRouterAuthController(
                settings,
                HttpClient(MockEngine { respond("{}") }),
                CoroutineScope(SupervisorJob()),
            ) { _, result -> complete = result }
        controller.start()
        assertTrue(controller.busy)
        assertFalse(controller.awaitingCode)
        val verifier = settings.lyricsOpenRouterOAuthSession
        assertTrue(verifier.isNotBlank())
        controller.dispose()
        checkNotNull(complete)(true)
        assertFalse(controller.busy)
        assertEquals(verifier, settings.lyricsOpenRouterOAuthSession)
    }

    @Test
    fun disposedControllerFinishesExchangeAndConsumesVerifierBeforeRequest() =
        runBlocking {
            val settings = Settings(MapSettings())
            val requestStarted = CompletableDeferred<Unit>()
            val finishRequest = CompletableDeferred<Unit>()
            val client =
                HttpClient(
                    MockEngine {
                        assertEquals("", settings.lyricsOpenRouterOAuthSession)
                        requestStarted.complete(Unit)
                        finishRequest.await()
                        respond("""{"key":"persisted-key"}""")
                    },
                )
            val controller =
                OpenRouterAuthController(
                    settings,
                    client,
                    CoroutineScope(SupervisorJob() + Dispatchers.Default),
                ) { _, result -> result(true) }
            controller.start()
            assertTrue(controller.awaitingCode)
            assertTrue(settings.lyricsOpenRouterOAuthSession.isNotBlank())
            controller.exchange("sample-code")
            withTimeout(5_000) { requestStarted.await() }
            controller.dispose()
            finishRequest.complete(Unit)
            withTimeout(5_000) {
                while (settings.lyricsOpenRouterOAuthKey != "persisted-key") kotlinx.coroutines.yield()
            }
            assertEquals("", settings.lyricsOpenRouterOAuthSession)
            assertEquals("persisted-key", settings.lyricsOpenRouterOAuthKey)
        }

    @Test
    fun pendingVerifierSurvivesIdleDisposalAndRestoresOnReturn() {
        val settings = Settings(MapSettings())

        fun controller() =
            OpenRouterAuthController(
                settings,
                HttpClient(MockEngine { respond("{}") }),
                CoroutineScope(SupervisorJob()),
            ) { _, result -> result(true) }

        val first = controller()
        first.start()
        val pending = settings.lyricsOpenRouterOAuthSession
        assertTrue(pending.isNotBlank())
        first.dispose()
        assertEquals(pending, settings.lyricsOpenRouterOAuthSession)
        val restored = controller()
        assertTrue(restored.awaitingCode)
        restored.cancel()
        assertEquals("", settings.lyricsOpenRouterOAuthSession)
        restored.dispose()
    }

    @Test
    fun cancelAndFailedBrowserLaunchDiscardVerifier() {
        val settings = Settings(MapSettings())
        val client = HttpClient(MockEngine { respond("""{"key":"unused"}""") })
        val controller =
            OpenRouterAuthController(settings, client, CoroutineScope(SupervisorJob() + Dispatchers.Default)) { _, result -> result(true) }
        controller.start()
        controller.cancel()
        assertFalse(controller.awaitingCode)
        assertEquals("", settings.lyricsOpenRouterOAuthSession)
        controller.dispose()

        val failed =
            OpenRouterAuthController(
                settings,
                HttpClient(MockEngine { respond("{}") }),
                CoroutineScope(SupervisorJob()),
            ) { _, result -> result(false) }
        failed.start()
        assertTrue(failed.failed)
        assertEquals("", settings.lyricsOpenRouterOAuthSession)
        failed.dispose()
    }
}
