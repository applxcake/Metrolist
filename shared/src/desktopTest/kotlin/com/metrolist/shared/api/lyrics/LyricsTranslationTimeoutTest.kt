package com.metrolist.shared.api.lyrics

import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals

class LyricsTranslationTimeoutTest {
    @Test
    fun slowAiResponseOverridesBothSharedRequestAndSocketTimeouts() =
        runBlocking {
            val requests = AtomicInteger()
            val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            server.createContext("/chat") { exchange ->
                requests.incrementAndGet()
                Thread.sleep(400)
                val response = """{"choices":[{"message":{"content":"{\"lines\":[\"Hola\"]}"}}]}""".encodeToByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, response.size.toLong())
                exchange.responseBody.use { it.write(response) }
            }
            server.start()
            try {
                HttpClient(OkHttp) {
                    install(HttpTimeout) {
                        requestTimeoutMillis = 100
                        socketTimeoutMillis = 100
                    }
                    engine { config { readTimeout(100, TimeUnit.MILLISECONDS) } }
                }.use { client ->
                    val result =
                        LyricsTranslationClient(client).translateLyricsLines(
                            lines = listOf("Hello"),
                            provider = "OpenRouter",
                            targetLanguage = "es",
                            mode = "Literal",
                            apiKey = "test-key",
                            baseUrl = "http://127.0.0.1:${server.address.port}/chat",
                            model = "test-model",
                        )
                    assertEquals(listOf("Hola"), result.getOrThrow().translatedLines)
                    assertEquals(1, requests.get())
                }
            } finally {
                server.stop(0)
            }
        }
}
