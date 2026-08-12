package com.metrolist.shared.state

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.api.innertube.models.YouTubeLocale
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContentRegionLocaleTest {

    private fun freshSettings(): Settings = Settings(MapSettings())

    @Test
    fun systemLanguageAndCountryResolvesToSystemLocale() {
        val settings = freshSettings()
        GlobalYouTube.applyContentRegion(
            contentCountry = "SYSTEM",
            contentLanguage = "SYSTEM",
            systemCountry = "IT",
            systemLanguage = "it",
            settings = settings,
        )
        val locale = GlobalYouTube.innerTube.locale
        assertEquals("it", locale.hl)
        assertEquals("IT", locale.gl)
    }

    @Test
    fun explicitLanguageOnlySetsLocaleNotRegion() {
        val settings = freshSettings()
        GlobalYouTube.applyContentRegion(
            contentCountry = "SYSTEM",
            contentLanguage = "ja",
            systemCountry = "IT",
            systemLanguage = "it",
            settings = settings,
        )
        val locale = GlobalYouTube.innerTube.locale
        assertEquals("ja", locale.hl)
        assertEquals("IT", locale.gl)
    }

    @Test
    fun explicitLanguageAndCountryUsesBoth() {
        val settings = freshSettings()
        GlobalYouTube.applyContentRegion(
            contentCountry = "CA",
            contentLanguage = "fr",
            systemCountry = "US",
            systemLanguage = "en",
            settings = settings,
        )
        val locale = GlobalYouTube.innerTube.locale
        assertEquals("fr", locale.hl)
        assertEquals("CA", locale.gl)
    }

    @Test
    fun explicitLanguageWithoutCountryFallsBackToSystemCountry() {
        val settings = freshSettings()
        GlobalYouTube.applyContentRegion(
            contentCountry = "SYSTEM",
            contentLanguage = "de",
            systemCountry = "US",
            systemLanguage = "en",
            settings = settings,
        )
        val locale = GlobalYouTube.innerTube.locale
        assertEquals("de", locale.hl)
        assertEquals("US", locale.gl)
    }

    @Test
    fun explicitCountryOverridesLanguageCountryMap() {
        val settings = freshSettings()
        GlobalYouTube.applyContentRegion(
            contentCountry = "JP",
            contentLanguage = "en",
            systemCountry = "US",
            systemLanguage = "en",
            settings = settings,
        )
        val locale = GlobalYouTube.innerTube.locale
        assertEquals("en", locale.hl)
        assertEquals("JP", locale.gl)
    }

    @Test
    fun explicitLanguageWithoutCountryUsesSystemCountry() {
        val settings = freshSettings()
        GlobalYouTube.applyContentRegion(
            contentCountry = "SYSTEM",
            contentLanguage = "pt",
            systemCountry = "US",
            systemLanguage = "en",
            settings = settings,
        )
        assertEquals("pt", GlobalYouTube.innerTube.locale.hl)
        assertEquals("US", GlobalYouTube.innerTube.locale.gl)
    }

    @Test
    fun unknownLanguageFallsBackToSystemCountry() {
        val settings = freshSettings()
        GlobalYouTube.applyContentRegion(
            contentCountry = "SYSTEM",
            contentLanguage = "bn",
            systemCountry = "US",
            systemLanguage = "en",
            settings = settings,
        )
        assertEquals("bn", GlobalYouTube.innerTube.locale.hl)
        assertEquals("US", GlobalYouTube.innerTube.locale.gl)
    }

    @Test
    fun systemSettingsClearVisitorDataOnRegionChange() {
        val settings = freshSettings().apply { lastResolvedContentCountry = "US" }
        GlobalYouTube.innerTube.visitorData = "stale-visitor"

        GlobalYouTube.applyContentRegion(
            contentCountry = "SYSTEM",
            contentLanguage = "SYSTEM",
            systemCountry = "IT",
            systemLanguage = "it",
            settings = settings,
        )
        assertEquals("", GlobalYouTube.innerTube.visitorData)
    }

    @Test
    fun sameRegionDoesNotClearVisitorData() {
        val settings = freshSettings().apply { lastResolvedContentCountry = "IT" }
        GlobalYouTube.innerTube.visitorData = "keep-this"

        GlobalYouTube.applyContentRegion(
            contentCountry = "SYSTEM",
            contentLanguage = "SYSTEM",
            systemCountry = "IT",
            systemLanguage = "it",
            settings = settings,
        )
        assertEquals("keep-this", GlobalYouTube.innerTube.visitorData)
    }

    @Test
    fun regionOverrideAlwaysActiveAfterApply() {
        val settings = freshSettings()
        GlobalYouTube.innerTube.regionOverrideActive = false

        GlobalYouTube.applyContentRegion(
            contentCountry = "SYSTEM",
            contentLanguage = "SYSTEM",
            systemCountry = "US",
            systemLanguage = "en",
            settings = settings,
        )
        assertTrue(GlobalYouTube.innerTube.regionOverrideActive)
    }

    @Test
    fun lastHomePageJsonClearedOnRegionApply() {
        val settings = freshSettings().apply { lastHomePageJson = "stale-cache" }

        GlobalYouTube.applyContentRegion(
            contentCountry = "SYSTEM",
            contentLanguage = "SYSTEM",
            systemCountry = "US",
            systemLanguage = "en",
            settings = settings,
        )
        assertEquals("", settings.lastHomePageJson)
    }

    @Test
    fun lastResolvedContentCountryIsPersisted() {
        val settings = freshSettings()
        GlobalYouTube.applyContentRegion(
            contentCountry = "SYSTEM",
            contentLanguage = "SYSTEM",
            systemCountry = "IT",
            systemLanguage = "it",
            settings = settings,
        )
        assertEquals("IT", settings.lastResolvedContentCountry)
    }

    // --- Browse request carries correct locale ---

    @Test
    fun browseRequestCarriesHlAndGlInAcceptLanguageHeader() =
        runBlocking {
            val engine = MockEngine { respond("{}", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json")) }
            val innerTube = clientWithContentNegotiation(engine)
            innerTube.locale = YouTubeLocale(gl = "DE", hl = "de")

            innerTube.browse(YouTubeClient.WEB_REMIX, browseId = "FEmusic_home")

            val request = engine.requestHistory.single()
            val acceptLanguage = request.headers["Accept-Language"]
            assertEquals("de-DE,de;q=0.9", acceptLanguage)
        }

    @Test
    fun browseRequestCarriesHlAndGlInPrefCookie() =
        runBlocking {
            val engine = MockEngine { respond("{}", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json")) }
            val innerTube = clientWithContentNegotiation(engine)
            innerTube.locale = YouTubeLocale(gl = "JP", hl = "ja")

            innerTube.browse(YouTubeClient.WEB_REMIX, browseId = "FEmusic_home")

            val request = engine.requestHistory.single()
            val cookie = request.headers["Cookie"]
            assertTrue(cookie!!.contains("PREF=hl=ja&gl=JP"))
        }

    @Test
    fun browseRequestCarriesHlAndGlInContextBody() =
        runBlocking {
            val engine = MockEngine { respond("{}", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json")) }
            val innerTube = clientWithContentNegotiation(engine)
            innerTube.locale = YouTubeLocale(gl = "IT", hl = "it")

            innerTube.browse(YouTubeClient.WEB_REMIX, browseId = "FEmusic_home")

            val request = engine.requestHistory.single()
            val bodyText = (request.body as io.ktor.http.content.TextContent).text
            val body = Json.parseToJsonElement(bodyText).jsonObject
            val contextClient = body["context"]!!.jsonObject["client"]!!.jsonObject
            assertEquals("it", contextClient["hl"]!!.jsonPrimitive.content)
            assertEquals("IT", contextClient["gl"]!!.jsonPrimitive.content)
        }

    @Test
    fun browseRequestWithExistingCookieInjectsHlAndGl() =
        runBlocking {
            val engine = MockEngine { respond("{}", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json")) }
            val innerTube = clientWithContentNegotiation(engine)
            innerTube.cookie = "SAPISID=session; PREF=theme=3"
            innerTube.locale = YouTubeLocale(gl = "FR", hl = "fr")

            innerTube.browse(YouTubeClient.WEB_REMIX, browseId = "FEmusic_home")

            val request = engine.requestHistory.single()
            val cookie = request.headers["Cookie"]!!
            assertTrue(cookie.contains("hl=fr"), "Expected hl=fr in cookie but got: $cookie")
            assertTrue(cookie.contains("gl=FR"), "Expected gl=FR in cookie but got: $cookie")
            assertTrue(cookie.contains("theme=3"), "Expected original PREF theme=3 preserved")
            assertFalse(cookie.contains("hl=en"), "Should not contain old hl=en")
        }

    @Test
    fun differentLanguagesProduceDifferentAcceptLanguageHeaders() =
        runBlocking {
            val locales = listOf(
                YouTubeLocale(gl = "US", hl = "en") to "en-US,en;q=0.9",
                YouTubeLocale(gl = "DE", hl = "de") to "de-DE,de;q=0.9",
                YouTubeLocale(gl = "JP", hl = "ja") to "ja-JP,ja;q=0.9",
                YouTubeLocale(gl = "BR", hl = "pt") to "pt-BR,pt;q=0.9",
                YouTubeLocale(gl = "IT", hl = "it") to "it-IT,it;q=0.9",
            )

            for ((locale, expected) in locales) {
                val engine = MockEngine { respond("{}", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json")) }
                val innerTube = clientWithContentNegotiation(engine)
                innerTube.locale = locale

                innerTube.browse(YouTubeClient.WEB_REMIX, browseId = "FEmusic_home")

                val actual = engine.requestHistory.single().headers["Accept-Language"]!!
                assertEquals(expected, actual, "For locale $locale")
            }
        }

    @Test
    fun searchRequestCarriesCorrectLocale() =
        runBlocking {
            val engine = MockEngine { respond("{}", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json")) }
            val innerTube = clientWithContentNegotiation(engine)
            innerTube.locale = YouTubeLocale(gl = "ES", hl = "es")

            innerTube.search(YouTubeClient.WEB_REMIX, query = "test")

            val request = engine.requestHistory.single()
            val acceptLanguage = request.headers["Accept-Language"]
            assertEquals("es-ES,es;q=0.9", acceptLanguage)

            val bodyText = (request.body as io.ktor.http.content.TextContent).text
            val body = Json.parseToJsonElement(bodyText).jsonObject
            val contextClient = body["context"]!!.jsonObject["client"]!!.jsonObject
            assertEquals("es", contextClient["hl"]!!.jsonPrimitive.content)
            assertEquals("ES", contextClient["gl"]!!.jsonPrimitive.content)
        }

    @Test
    fun systemDefaultLocaleUsesJvmSystemLocale() {
        val jvmLocale = java.util.Locale.getDefault()
        val settings = freshSettings()
        GlobalYouTube.applyContentRegion(
            contentCountry = "SYSTEM",
            contentLanguage = "SYSTEM",
            systemCountry = jvmLocale.country.ifBlank { "US" },
            systemLanguage = jvmLocale.language.ifBlank { "en" },
            settings = settings,
        )
        val locale = GlobalYouTube.innerTube.locale
        assertEquals(jvmLocale.language, locale.hl)
        assertEquals(jvmLocale.country.ifBlank { "US" }, locale.gl)
    }

    @Test
    fun sessionSnapshotReflectsAppliedLocale() {
        val settings = freshSettings()
        GlobalYouTube.applyContentRegion(
            contentCountry = "SYSTEM",
            contentLanguage = "ko",
            systemCountry = "US",
            systemLanguage = "en",
            settings = settings,
        )
        val snapshot = GlobalYouTube.innerTube.sessionSnapshot()
        assertEquals("ko", snapshot.locale.hl)
        assertEquals("US", snapshot.locale.gl)
    }

    private fun clientWithContentNegotiation(engine: MockEngine): InnerTube {
        val httpClient =
            HttpClient(engine) {
                install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            }
        return InnerTube(httpClient, retryDelay = {})
    }
}
