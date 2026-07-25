package com.metrolist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.forms.FormDataContent
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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

    @Test
    fun geminiRequestStripsAdditionalProperties() =
        runBlocking {
            var capturedBody = ""
            val client =
                HttpClient(
                    MockEngine { request ->
                        capturedBody = (request.body as io.ktor.http.content.TextContent).text
                        respond(
                            """{"candidates":[{"content":{"parts":[{"text":"{\"lines\":[\"Hola\",\"Mundo\"]}"}]}}]}""",
                            HttpStatusCode.OK,
                            JSON_HEADERS,
                        )
                    },
                )

            val result =
                LyricsTranslationClient(client)
                    .translateLyricsLines(
                        lines = listOf("Hello", "World"),
                        provider = "Gemini",
                        targetLanguage = "es",
                        mode = "Literal",
                        apiKey = "test-key",
                        baseUrl = "https://generativelanguage.googleapis.com",
                        model = "gemini-2.5-flash",
                    ).getOrThrow()

            assertEquals(listOf("Hola", "Mundo"), result.translatedLines)
            kotlin.test.assertFalse(capturedBody.contains("additionalProperties"))
        }

    @Test
    fun anthropicRequestUsesToolSchemaAndAnthropicHeaders() =
        runBlocking {
            var capturedBody = ""
            val client =
                HttpClient(
                    MockEngine { request ->
                        assertEquals("test-key", request.headers["x-api-key"])
                        assertEquals("2023-06-01", request.headers["anthropic-version"])
                        capturedBody = (request.body as io.ktor.http.content.TextContent).text
                        respond(
                            """{"content":[{"type":"tool_use","input":{"lines":["Hola"]}}]}""",
                            HttpStatusCode.OK,
                            JSON_HEADERS,
                        )
                    },
                )

            val result =
                LyricsTranslationClient(client)
                    .translateLyricsLines(
                        lines = listOf("Hello"),
                        provider = "Anthropic",
                        targetLanguage = "es",
                        mode = "Literal",
                        apiKey = "test-key",
                        baseUrl = "https://api.anthropic.com/v1/messages",
                        model = "claude-test",
                    ).getOrThrow()

            val body = Json.parseToJsonElement(capturedBody).jsonObject
            assertEquals("claude-test", body["model"]?.jsonPrimitive?.content)
            assertEquals(
                "return_lyrics_translation",
                body["tool_choice"]
                    ?.jsonObject
                    ?.get("name")
                    ?.jsonPrimitive
                    ?.content,
            )
            assertEquals(listOf("Hola"), result.translatedLines)
        }

    private companion object {
        val JSON_HEADERS = headersOf(HttpHeaders.ContentType, "application/json")
    }
}
