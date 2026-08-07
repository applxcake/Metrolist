package com.metrolist.shared.network

import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.EventListener
import okhttp3.Protocol
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

private const val TAG = "HttpClient"

actual fun createHttpClient(): HttpClient =
    HttpClient(OkHttp) {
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
        engine {
            config {
                AndroidNetworkInspector.configure(this)
                connectionPool(
                    ConnectionPool(
                        10,
                        5,
                        TimeUnit.MINUTES,
                    ),
                )
                connectTimeout(15, TimeUnit.SECONDS)
                readTimeout(30, TimeUnit.SECONDS)
                writeTimeout(30, TimeUnit.SECONDS)
                protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
                retryOnConnectionFailure(true)
                cache(
                    Cache(
                        File(System.getProperty("java.io.tmpdir"), "http_cache"),
                        50L * 1024L * 1024L,
                    ),
                )
                eventListenerFactory { NetworkDiagnosticsListener() }
            }
        }
        expectSuccess = false
    }

/**
 * OkHttp EventListener that logs network-level diagnostics for debugging
 * connectivity issues (e.g. ISP blocking, DNS failures, TLS errors).
 *
 * Does NOT log sensitive information like IP addresses or auth headers.
 * Query parameters are stripped from URLs before logging.
 */
private class NetworkDiagnosticsListener : EventListener() {
    private var connectStartTime = 0L
    private var dnsStartTime = 0L

    override fun dnsStart(
        call: okhttp3.Call,
        domainName: String,
    ) {
        dnsStartTime = System.nanoTime()
    }

    override fun dnsEnd(
        call: okhttp3.Call,
        domainName: String,
        inetAddressList: List<InetAddress>,
    ) {
        if (dnsStartTime == 0L) return
        val elapsed = (System.nanoTime() - dnsStartTime) / 1_000_000.0
        YtLogger.d(TAG, "DNS resolved '$domainName' in %.1fms (%d addresses)".format(elapsed, inetAddressList.size))
        dnsStartTime = 0L
    }

    override fun connectStart(
        call: okhttp3.Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
    ) {
        connectStartTime = System.nanoTime()
        YtLogger.d(TAG, "Connecting (proxy=%s)".format(proxy.type()))
    }

    override fun connectEnd(
        call: okhttp3.Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?,
    ) {
        if (connectStartTime == 0L) return
        val elapsed = (System.nanoTime() - connectStartTime) / 1_000_000.0
        YtLogger.d(TAG, "Connected in %.1fms (protocol=%s)".format(elapsed, protocol))
        connectStartTime = 0L
    }

    override fun connectFailed(
        call: okhttp3.Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?,
        ioe: IOException,
    ) {
        YtLogger.d(
            TAG,
            "Connect attempt failed: [%s] %s".format(
                ioe.javaClass.simpleName,
                ioe.message,
            ),
        )
        connectStartTime = 0L
    }

    override fun callStart(call: okhttp3.Call) {
        YtLogger.d(TAG, "HTTP %s %s".format(call.request().method, redactUrl(call.request().url.toString())))
    }

    override fun callEnd(call: okhttp3.Call) {
        YtLogger.d(TAG, "HTTP call completed: %s".format(redactUrl(call.request().url.toString())))
    }

    override fun callFailed(
        call: okhttp3.Call,
        ioe: IOException,
    ) {
        val message =
            "HTTP call failed: %s — [%s] %s".format(
                redactUrl(call.request().url.toString()),
                ioe.javaClass.simpleName,
                ioe.message,
            )
        if (call.isCanceled()) {
            YtLogger.d(TAG, message)
        } else {
            YtLogger.w(TAG, message)
        }
    }

    override fun responseHeadersEnd(
        call: okhttp3.Call,
        response: okhttp3.Response,
    ) {
        YtLogger.d(
            TAG,
            "HTTP %d %s %s (fromCache=%s)".format(
                response.code,
                response.protocol,
                redactUrl(call.request().url.toString()),
                response.cacheResponse != null,
            ),
        )
    }
}

/**
 * Redact query parameters from URLs to avoid logging sensitive tokens/keys.
 * Only keeps the scheme, host, and path.
 */
private fun redactUrl(url: String): String =
    try {
        val uri = java.net.URI(url)
        uri.scheme + "://" + uri.host + uri.path
    } catch (_: Exception) {
        url.substringBefore("?")
    }
