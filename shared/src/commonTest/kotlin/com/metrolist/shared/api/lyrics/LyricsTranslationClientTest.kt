package com.metrolist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.forms.FormDataContent
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class LyricsTranslationClientTest {
    @Test
    fun keylessDeepLUsesAnonymousOneshotEndpoint() =
        runBlocking {
            val client =
                HttpClient(
                    MockEngine { request ->
                        assertEquals("oneshot-free.www.deepl.com", request.url.host)
                        assertEquals("None", request.headers[HttpHeaders.Authorization])
                        respond(
                            """{"translations":[{"text":"Hola"},{"text":"Mundo"}]}""",
                            HttpStatusCode.OK,
                            JSON_HEADERS,
                        )
                    },
                )

            val result =
                LyricsTranslationClient(client)
                    .translateLyricsLines(
                        lines = listOf("Hello", "World"),
                        provider = "DeepL (keyless)",
                        targetLanguage = "es",
                        mode = "Literal",
                        apiKey = "",
                        baseUrl = "",
                        model = "",
                    ).getOrThrow()

            assertEquals(listOf("Hola", "Mundo"), result.translatedLines)
        }

    @Test
    fun googleTranslationPreservesLineMarkers() =
        runBlocking {
            val client =
                HttpClient(
                    MockEngine { request ->
                        assertEquals("translate.googleapis.com", request.url.host)
                        assertEquals("gtx", (request.body as FormDataContent).formData["client"])
                        respond(
                            """[[["Hola\n__METROLIST_LINE_1__\nMundo","Hello",null,null,1]],null,"en"]""",
                            HttpStatusCode.OK,
                            JSON_HEADERS,
                        )
                    },
                )

            val result =
                LyricsTranslationClient(client)
                    .translateLyricsLines(
                        lines = listOf("Hello", "World"),
                        provider = "Google Translate",
                        targetLanguage = "es",
                        mode = "Literal",
                        apiKey = "",
                        baseUrl = "",
                        model = "",
                    ).getOrThrow()

            assertEquals(listOf("Hola", "Mundo"), result.translatedLines)
        }

    private companion object {
        val JSON_HEADERS = headersOf(HttpHeaders.ContentType, "application/json")
    }
}
