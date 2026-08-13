package com.metrolist.shared.youtube.playback

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.milliseconds

internal class DesktopPageBoundPoTokenMinter private constructor(
    private val runtime: DesktopPoTokenJavaScriptRuntime,
    private val expiresAtMs: Long,
) {
    val isExpired: Boolean
        get() = System.currentTimeMillis() >= expiresAtMs

    suspend fun generate(identifier: String): String {
        runtime.evaluate(
            """
            globalThis.__metrolistPoToken = { state: "running" };
            obtainPoToken(${stringToU8(identifier)}).then(function(token) {
                globalThis.__metrolistPoToken = { state: "ready", value: Array.from(token).join(",") };
            }).catch(function(error) {
                globalThis.__metrolistPoToken = { state: "error", value: String(error) };
            });
            "started";
            """.trimIndent(),
        )
        val result = awaitJavaScriptResult(runtime, "__metrolistPoToken")
        return u8ToBase64(result)
    }

    companion object {
        private const val REQUEST_KEY = "O43z0dpjhgX20SCx4KAo"
        private const val GOOGLE_API_KEY = "AIzaSyDyT5W0Jh49F30Pqqtyfdf7pDLFKLJoAnw"
        private const val CONSENT_COOKIE = "SOCS=CAI"
        private const val EXPIRY_MARGIN_SECONDS = 600L
        private val ALLOWED_INTERPRETER_HOSTS = setOf("www.google.com", "www.gstatic.com")

        suspend fun create(
            client: HttpClient,
            runtime: DesktopPoTokenJavaScriptRuntime,
            visitorData: String,
            cookie: String?,
            videoId: String,
        ): DesktopPageBoundPoTokenMinter {
            check(runtime.available) { "Desktop page-bound JavaScript runtime is unavailable" }
            val page =
                client
                    .get("https://www.youtube.com/watch") {
                        parameter("v", videoId)
                        header(HttpHeaders.UserAgent, PAGE_BOUND_PO_TOKEN_USER_AGENT)
                        header(HttpHeaders.Accept, "text/html")
                        header("X-Goog-Visitor-Id", visitorData)
                        header(HttpHeaders.Cookie, listOfNotNull(cookie, CONSENT_COOKIE).joinToString("; "))
                    }.body<String>()
            val attestation = parseWebPageAttestationContext(page)
            val interpreterUrl = trustedInterpreterUrl(parseAttestationInterpreterUrl(attestation.challenge))
            val interpreterResponse =
                client
                    .get(interpreterUrl) {
                        header(HttpHeaders.UserAgent, PAGE_BOUND_PO_TOKEN_USER_AGENT)
                    }
            trustedInterpreterUrl(
                interpreterResponse.call.request.url
                    .toString(),
            )
            val interpreter = interpreterResponse.body<String>()
            // interpreterHash is Google's opaque interpreter version ID, not a published content digest.
            val challengeData = parseAttestationChallengeData(attestation.challenge, interpreter)
            val eventId = Json.encodeToString(attestation.eventId)
            runtime.evaluate(
                """
                globalThis.__metrolistPoSnapshot = { state: "running" };
                globalThis.yt = { config_: { EVENT_ID: $eventId } };
                globalThis.window.yt = globalThis.yt;
                runBotGuard($challengeData).then(function(result) {
                    globalThis.__metrolistWebPoSignalOutput = result.webPoSignalOutput;
                    globalThis.__metrolistPoSnapshot = { state: "ready", value: result.botguardResponse };
                }).catch(function(error) {
                    globalThis.__metrolistPoSnapshot = { state: "error", value: String(error) };
                });
                "started";
                """.trimIndent(),
            )
            val botguardResponse = awaitJavaScriptResult(runtime, "__metrolistPoSnapshot")
            val integrityResponse =
                client.post("https://www.youtube.com/api/jnn/v1/GenerateIT") {
                    contentType(ContentType.parse("application/json+protobuf"))
                    header(HttpHeaders.Accept, "application/json")
                    header(HttpHeaders.UserAgent, PAGE_BOUND_PO_TOKEN_USER_AGENT)
                    header("x-goog-api-key", GOOGLE_API_KEY)
                    header("x-user-agent", "grpc-web-javascript/0.1")
                    setBody("[\"$REQUEST_KEY\",${Json.encodeToString(botguardResponse)}]")
                }
            check(integrityResponse.status.isSuccess()) {
                "BotGuard integrity request failed with HTTP ${integrityResponse.status.value}"
            }
            val (integrityToken, lifetimeSeconds) = parseIntegrityTokenData(integrityResponse.body())
            runtime.evaluate(
                """
                globalThis.__metrolistPoMinter = { state: "running" };
                createPoTokenMinter(globalThis.__metrolistWebPoSignalOutput, $integrityToken).then(function() {
                    globalThis.__metrolistPoMinter = { state: "ready", value: "ready" };
                }).catch(function(error) {
                    globalThis.__metrolistPoMinter = { state: "error", value: String(error) };
                });
                "started";
                """.trimIndent(),
            )
            awaitJavaScriptResult(runtime, "__metrolistPoMinter")
            val expiresAtMs =
                System.currentTimeMillis() +
                    (lifetimeSeconds - EXPIRY_MARGIN_SECONDS).coerceAtLeast(60L) * 1_000L
            return DesktopPageBoundPoTokenMinter(runtime, expiresAtMs)
        }

        internal fun trustedInterpreterUrl(protocolRelativeUrl: String): String {
            val rawUrl = if (protocolRelativeUrl.startsWith("//")) "https:$protocolRelativeUrl" else protocolRelativeUrl
            val url = Url(rawUrl)
            check(url.protocol.name == "https" && url.port == 443 && url.host in ALLOWED_INTERPRETER_HOSTS) {
                "BotGuard returned an untrusted interpreter URL"
            }
            return url.toString()
        }
    }
}

@Serializable
private data class JavaScriptResult(
    val state: String,
    val value: String? = null,
)

private suspend fun awaitJavaScriptResult(
    runtime: DesktopPoTokenJavaScriptRuntime,
    globalName: String,
): String =
    withTimeout(JAVASCRIPT_TIMEOUT_MS.milliseconds) {
        while (true) {
            val result =
                runCatching {
                    Json.decodeFromString<JavaScriptResult>(runtime.evaluate("JSON.stringify(globalThis.$globalName || null)"))
                }.getOrNull()
            when (result?.state) {
                "ready" -> return@withTimeout result.value.orEmpty()
                "error" -> throw PoTokenException(result.value ?: "Desktop BotGuard JavaScript failed")
            }
            delay(JAVASCRIPT_POLL_INTERVAL_MS.milliseconds)
        }
        error("unreachable")
    }

private const val JAVASCRIPT_TIMEOUT_MS = 17_000L
private const val JAVASCRIPT_POLL_INTERVAL_MS = 25L
