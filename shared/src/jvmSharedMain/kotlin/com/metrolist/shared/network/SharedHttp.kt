package com.metrolist.shared.network

import com.metrolist.shared.youtube.playback.ExtractionHttpCooldown
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * The process-wide OkHttp connection pool and dispatcher. Derive clients with [OkHttpClient.newBuilder]
 * instead of building new ones, so every caller shares sockets, TLS sessions, and threads.
 */
val sharedOkHttpClient: OkHttpClient by lazy {
    OkHttpClient
        .Builder()
        .connectionPool(ConnectionPool(10, 5, TimeUnit.MINUTES))
        .build()
}

/** The OkHttp client behind [sharedHttpEngine]; Android adds its HTTP cache and network diagnostics. */
internal expect fun apiOkHttpClient(): OkHttpClient

/**
 * The process-wide Ktor engine. Build clients with `HttpClient(sharedHttpEngine) { ... }`: Ktor never
 * closes an engine it was given, whereas closing a client that owns an engine built on a shared
 * OkHttpClient shuts down that client's dispatcher for everyone.
 */
val sharedHttpEngine: HttpClientEngine by lazy {
    OkHttp.create { preconfigured = apiOkHttpClient() }
}

actual fun createHttpClient(): HttpClient =
    HttpClient(sharedHttpEngine) {
        install(ExtractionHttpCooldown)
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    explicitNulls = false
                },
            )
        }
        install(WebSockets)
        install(ContentEncoding) {
            gzip(0.9F)
            deflate(0.8F)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 30_000
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 30_000
        }
        expectSuccess = false
    }
