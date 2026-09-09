/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.api.dingaling

import com.metrolist.shared.model.LyricsProvider
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DingalingContractTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun mspEndpointAndProviderOrderAreFixed() {
        assertEquals("https://msp.meowery.eu", MSP_BASE_URL)
        val providers = LyricsProvider.parseUserOrderFromStoredCsv("BETTERLYRICS,UNISON,LRCLIB")
        assertEquals(LyricsProvider.DINGALING, providers.first())
        assertEquals(
            LyricsProvider.DINGALING,
            LyricsProvider.parseUserOrderFromStoredCsv("LRCLIB,DINGALING,BETTERLYRICS").first(),
        )
        assertEquals(
            listOf(LyricsProvider.DINGALING, LyricsProvider.LRCLIB, LyricsProvider.BETTERLYRICS) +
                LyricsProvider.afterUserLyricsFallbacks,
            LyricsProvider.preferredProvidersForFetch(
                userOrder = listOf(LyricsProvider.LRCLIB, LyricsProvider.DINGALING, LyricsProvider.BETTERLYRICS),
                enabled = setOf(LyricsProvider.LRCLIB, LyricsProvider.DINGALING, LyricsProvider.BETTERLYRICS),
            ),
        )
    }

    @Test
    fun transientDevicePollFailuresKeepPolling() {
        assertTrue(isRetryableDevicePollStatus(HttpStatusCode.Accepted))
        assertTrue(isRetryableDevicePollStatus(HttpStatusCode.TooManyRequests))
        assertTrue(isRetryableDevicePollStatus(HttpStatusCode.BadGateway))
        assertEquals(false, isRetryableDevicePollStatus(HttpStatusCode.Unauthorized))
    }

    @Test
    fun requestAndResponseFieldsMatchServerContract() {
        val contribution =
            json.encodeToString(
                ContributionBatch(
                    requestId = "request-1",
                    items = listOf(DingalingDemand(videoId = "dQw4w9WgXcQ", watchMs = 42)),
                ),
            )
        assertTrue("\"requestId\"" in contribution)
        assertTrue("\"items\"" in contribution)
        assertTrue("\"watchMs\"" in contribution)

        val start =
            json.decodeFromString<DeviceStart>(
                """{"flowId":"flow","userCode":"CODE","verificationUri":"https://github.com/login/device","expiresIn":900,"interval":5}""",
            )
        assertEquals("flow", start.flowId)

        val session =
            json.decodeFromString<SessionResponse>(
                """{"token":"token","login":"user","entitled":true,"balanceMicrousd":350000}""",
            )
        assertEquals(350_000, session.balanceMicrousd)
        assertEquals(
            350_000,
            json.decodeFromString<DingalingAccount>("""{"login":"user","entitled":true,"balanceMicrousd":350000}""").balanceMicroUsd,
        )

        val translation = json.encodeToString(TranslationRequest("dQw4w9WgXcQ", "es", "Literal", listOf("hello")))
        assertTrue("\"targetLanguage\"" in translation)
        val romanization = json.encodeToString(TranslationRequest("dQw4w9WgXcQ", "Japanese", "Romanized", listOf("日本語")))
        assertTrue("\"mode\":\"Romanized\"" in romanization)
        assertEquals(listOf("hola"), json.decodeFromString<TranslationResponse>("""{"lines":["hola"],"balanceMicrousd":349700}""").lines)
    }
}
