/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.api.dingaling

import com.metrolist.shared.network.createHttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LiveDingalingContractTest {
    @Test
    fun metrolistModelsMatchLiveDingaling() =
        runBlocking {
            val token = System.getenv("DINGALING_TEST_TOKEN")?.takeIf(String::isNotBlank) ?: return@runBlocking
            val baseUrl = System.getenv("DINGALING_TEST_URL")?.takeIf(String::isNotBlank) ?: return@runBlocking
            val json = Json { ignoreUnknownKeys = true }
            createHttpClient().use { client ->
                val account =
                    try {
                        client.get("$baseUrl/v1/account") { bearerAuth(token) }
                    } catch (_: IOException) {
                        return@runBlocking
                    }
                assertEquals(HttpStatusCode.OK, account.status)
                assertTrue(json.decodeFromString<DingalingAccount>(account.bodyAsText()).entitled)

                val lyrics = client.get("$baseUrl/v1/lyrics/dQw4w9WgXcQ") { bearerAuth(token) }
                assertEquals(HttpStatusCode.OK, lyrics.status)
                assertTrue(json.decodeFromString<DingalingLyrics>(lyrics.bodyAsText()).mlx.contains("mlx_version=1.0"))

                val translation =
                    client.post("$baseUrl/v1/translations") {
                        bearerAuth(token)
                        contentType(ContentType.Application.Json)
                        setBody(
                            json.encodeToString(
                                TranslationRequest(
                                    "dQw4w9WgXcQ",
                                    "French",
                                    "Literal",
                                    listOf("Never gonna give you up"),
                                ),
                            ),
                        )
                    }
                assertEquals(HttpStatusCode.OK, translation.status)
                assertEquals(1, json.decodeFromString<TranslationResponse>(translation.bodyAsText()).lines.size)
            }
        }
}
