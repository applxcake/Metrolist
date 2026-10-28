package com.metrolist.shared.api.lyrics

import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.forms.FormDataContent
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class LyricsTranslationClientTest {
    @Test
    fun bothDeepLProvidersSendTheSelectedRegionalVariant() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()).apply { contentCountry = "GB" })
            val targets = mutableListOf<String>()
            val client =
                HttpClient(
                    MockEngine { request ->
                        targets +=
                            Json
                                .parseToJsonElement((request.body as TextContent).text)
                                .jsonObject
                                .getValue("target_lang")
                                .jsonPrimitive.content
                        respond("""{"translations":[{"text":"Translated"}]}""", HttpStatusCode.OK, JSON_HEADERS)
                    },
                ) { install(ContentNegotiation) { json() } }
            try {
                for (provider in listOf("DeepL", "DeepL (keyless)")) {
                    LyricsTranslationClient(client)
                        .translateLyricsLines(
                            lines = listOf("Text"),
                            provider = provider,
                            targetLanguage = "en",
                            mode = "Literal",
                            apiKey = "",
                            baseUrl = "",
                            model = "",
                            deepLApiKey = "test-key",
                        ).getOrThrow()
                }
                assertEquals(listOf("EN-GB", "en-GB"), targets)
            } finally {
                client.close()
                Settings.replaceSharedForTest(null)
            }
        }

    @Test
    fun deepLRegionsFollowSelectionAndCountry() {
        assertEquals("en-GB", resolveDeepLTargetLanguage("en", "GB"))
        assertEquals("pt-PT", resolveDeepLTargetLanguage("pt", "PT"))
        assertEquals("pt-BR", resolveDeepLTargetLanguage("pt", "BR"))
        assertEquals("en-GB", resolveDeepLTargetLanguage("en-GB", "US"))
        assertEquals("en", resolveDeepLTargetLanguage("en", "PL"))
    }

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
    fun openAiCompatibleResponsesAcceptStructuredContentParts() =
        runBlocking {
            val client =
                HttpClient(
                    MockEngine {
                        respond(
                            """{"choices":[{"message":{"content":[{"type":"text","text":"{\"lines\":[\"Hola\"]}"}]}}]}""",
                            HttpStatusCode.OK,
                            JSON_HEADERS,
                        )
                    },
                )

            val result =
                LyricsTranslationClient(client)
                    .translateLyricsLines(
                        lines = listOf("Hello"),
                        provider = "OpenAI",
                        targetLanguage = "es",
                        mode = "Literal",
                        apiKey = "test-key",
                        baseUrl = "https://example.test/v1/chat/completions",
                        model = "test-model",
                    ).getOrThrow()

            assertEquals(listOf("Hola"), result.translatedLines)
        }

    @Test
    fun openAiCompatibleResponsesAcceptToolCallsWhenContentIsEmpty() =
        runBlocking {
            val client =
                HttpClient(
                    MockEngine {
                        respond(
                            """{"choices":[{"message":{"content":"","tool_calls":[{"function":{"arguments":"{\"lines\":[\"Hola\"]}"}}]}}]}""",
                            HttpStatusCode.OK,
                            JSON_HEADERS,
                        )
                    },
                )

            val result =
                LyricsTranslationClient(client)
                    .translateLyricsLines(
                        lines = listOf("Hello"),
                        provider = "OpenRouter",
                        targetLanguage = "es",
                        mode = "Literal",
                        apiKey = "test-key",
                        baseUrl = "https://example.test/v1/chat/completions",
                        model = "test-model",
                    ).getOrThrow()

            assertEquals(listOf("Hola"), result.translatedLines)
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
                            """{"candidates":[{"content":{"parts":[{"text":"{\"lines\":[\"Hola\","},{"text":"\"Mundo\"]}"}]}}]}""",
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
                            """{"content":[{"type":"text","text":"Preparing output"},{"type":"tool_use","input":{"lines":["Hola"]}}]}""",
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

    @Test
    fun rejectsMisalignedAiLineAndWordResponses() =
        runBlocking {
            var response = """{"choices":[{"message":{"content":"{\"lines\":[\"Hola\"]}"}}]}"""
            val client = HttpClient(MockEngine { respond(response, HttpStatusCode.OK, JSON_HEADERS) })
            val translationClient = LyricsTranslationClient(client)

            val linesResult =
                translationClient.translateLyricsLines(
                    lines = listOf("Hello", "World"),
                    provider = "Mistral",
                    targetLanguage = "es",
                    mode = "Literal",
                    apiKey = "test-key",
                    baseUrl = "https://example.test/chat/completions",
                    model = "test-model",
                )
            assertTrue(linesResult.isFailure)

            response =
                """{"choices":[{"message":{"content":"{\"lines\":[{\"romanizedLine\":\"kimi no\",\"romanizedWords\":[\"kimi\"]}]}"}}]}"""
            val wordsResult =
                translationClient.translateLyricsLines(
                    lines = listOf("君の"),
                    provider = "xAI",
                    targetLanguage = "en",
                    mode = "Romanized",
                    apiKey = "test-key",
                    baseUrl = "https://example.test/chat/completions",
                    model = "test-model",
                    wordsPerLine = listOf(listOf("君", "の")),
                )
            assertTrue(wordsResult.isFailure)
        }

    @Test
    fun languageDetectionIncludesMixedLanguageLinesBeyondTheOldSample() =
        runBlocking {
            var capturedBody = ""
            val client =
                HttpClient(
                    MockEngine { request ->
                        capturedBody = (request.body as io.ktor.http.content.TextContent).text
                        respond(
                            """{"choices":[{"message":{"content":"{\"needs_translation\":true}"}}]}""",
                            HttpStatusCode.OK,
                            JSON_HEADERS,
                        )
                    },
                )

            LyricsTranslationClient(client)
                .shouldTranslateLyrics(
                    lines =
                        List(100) { index -> "English line $index ${"a".repeat(100)}" } +
                            "日本語の歌詞",
                    provider = "OpenAI",
                    targetLanguage = "en",
                    apiKey = "test-key",
                    baseUrl = "https://example.test/chat/completions",
                    model = "test-model",
                ).getOrThrow()

            assertTrue(capturedBody.contains("日本語の歌詞"))
            assertTrue(capturedBody.contains("any lyric line"))
            assertTrue(capturedBody.contains("majority or dominant"))
        }

    @Test
    fun aiProvidersRejectMissingCredentialsWithoutRequesting() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond("", HttpStatusCode.OK)
                    },
                )

            val result =
                LyricsTranslationClient(client)
                    .translateLyricsLines(
                        lines = listOf("Hello"),
                        provider = "Perplexity",
                        targetLanguage = "es",
                        mode = "Literal",
                        apiKey = "",
                        baseUrl = "https://example.test/chat/completions",
                        model = "test-model",
                    )

            assertTrue(result.isFailure)
            assertEquals(0, requests)
        }

    @Test
    fun upstreamRejectionIsNotRetriedWithAnotherBody() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond("rejected", HttpStatusCode.Unauthorized)
                    },
                )

            val result =
                LyricsTranslationClient(client).translateLyricsLines(
                    lines = listOf("Hello"),
                    provider = "OpenAI",
                    targetLanguage = "es",
                    mode = "Literal",
                    apiKey = "invalid-key",
                    baseUrl = "https://example.test/chat/completions",
                    model = "test-model",
                )
            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull()?.message?.contains("401") == true)
            assertEquals(1, requests)
        }

    @Test
    fun slowAiCompletionOutlivesSharedHttpTimeoutWithoutRetrying(): Unit =
        runBlocking {
            var requests = 0
            HttpClient(
                MockEngine {
                    requests++
                    delay(150.milliseconds)
                    respond("""{"choices":[{"message":{"content":"{\"lines\":[\"Hola\"]}"}}]}""", HttpStatusCode.OK, JSON_HEADERS)
                },
            ) {
                install(HttpTimeout) { requestTimeoutMillis = 50 }
            }.use { client ->
                val result =
                    LyricsTranslationClient(client).translateLyricsLines(
                        lines = listOf("Hello"),
                        provider = "OpenRouter",
                        targetLanguage = "es",
                        mode = "Literal",
                        apiKey = "test-key",
                        baseUrl = "https://example.test/chat/completions",
                        model = "test-model",
                    )
                assertEquals(listOf("Hola"), result.getOrThrow().translatedLines)
                assertEquals(1, requests)
            }
        }

    @Test
    fun reasoningOnlyCompletionFailsWithoutRepeatingPaidRequest(): Unit =
        runBlocking {
            var requests = 0
            HttpClient(
                MockEngine {
                    requests++
                    respond(
                        """{"choices":[{"message":{"content":null,"reasoning":"Thinking"},"finish_reason":null}]}""",
                        HttpStatusCode.OK,
                        JSON_HEADERS,
                    )
                },
            ).use { client ->
                val result =
                    LyricsTranslationClient(client).translateLyricsLines(
                        lines = listOf("Hello"),
                        provider = "OpenRouter",
                        targetLanguage = "es",
                        mode = "Literal",
                        apiKey = "test-key",
                        baseUrl = "https://example.test/chat/completions",
                        model = "test-model",
                    )
                assertTrue(result.isFailure)
                assertEquals(1, requests)
            }
        }

    @Test
    fun aiRequestCancellationIsPropagated(): Unit =
        runBlocking {
            val client =
                HttpClient(
                    MockEngine {
                        delay(Long.MAX_VALUE.milliseconds)
                        respond("", HttpStatusCode.OK)
                    },
                )

            assertFailsWith<TimeoutCancellationException> {
                withTimeout(100.milliseconds) {
                    LyricsTranslationClient(client).translateLyricsLines(
                        lines = listOf("Hello"),
                        provider = "OpenAI",
                        targetLanguage = "es",
                        mode = "Literal",
                        apiKey = "test-key",
                        baseUrl = "https://example.test/chat/completions",
                        model = "test-model",
                    )
                }
            }
        }

    private companion object {
        val JSON_HEADERS = headersOf(HttpHeaders.ContentType, "application/json")
    }
}
