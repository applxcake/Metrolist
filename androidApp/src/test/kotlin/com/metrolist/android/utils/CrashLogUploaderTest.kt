package com.metrolist.android.utils

import com.metrolist.android.ui.screens.crashLogWithPaste
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashLogUploaderTest {
    @Test
    fun uploadsCrashLogAndBuildsPasteLink() =
        runBlocking {
            var requestUrl: String? = null
            var requestBody: String? = null
            val client =
                OkHttpClient
                    .Builder()
                    .addInterceptor { chain ->
                        requestUrl = chain.request().url.toString()
                        requestBody =
                            Buffer().use { buffer ->
                                chain.request().body?.writeTo(buffer)
                                buffer.readUtf8()
                            }
                        Response
                            .Builder()
                            .request(chain.request())
                            .protocol(Protocol.HTTP_1_1)
                            .code(201)
                            .message("Created")
                            .body(
                                """{"id":"abc123","ignored":"value"}"""
                                    .toResponseBody("application/json".toMediaType()),
                            ).build()
                    }.build()

            try {
                val paste =
                    CrashLogUploader(
                        client = client,
                        baseUrl = "https://paste.example/".toHttpUrl(),
                    ).upload("crash contents")

                assertEquals("https://paste.example/api/v2/pastes", requestUrl)
                assertEquals(
                    "crash contents",
                    Json
                        .parseToJsonElement(checkNotNull(requestBody))
                        .jsonObject["content"]
                        ?.jsonPrimitive
                        ?.content,
                )
                assertEquals(CrashPaste("abc123", "https://paste.example/abc123"), paste)
                assertTrue(
                    crashLogWithPaste(
                        "crash contents",
                        paste,
                        "Paste ID: abc123",
                        "Paste URL: https://paste.example/abc123",
                    ).startsWith("Paste ID: abc123\n"),
                )
            } finally {
                client.dispatcher.executorService.shutdown()
                client.connectionPool.evictAll()
            }
        }
}
