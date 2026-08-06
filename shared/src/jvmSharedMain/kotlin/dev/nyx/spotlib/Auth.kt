package meow.nyx.spotlib

import io.ktor.client.request.headers
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.contentType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.URLEncoder
import java.util.UUID

private const val TOKEN_URL = "https://open.spotify.com/api/token"
private const val CLIENT_TOKEN_URL = "https://clienttoken.spotify.com/v1/clienttoken"
private const val ACCOUNTS_LOGIN_URL = "https://accounts.spotify.com/en/login"
private const val ACCOUNTS_CODE_SEND = "https://accounts.spotify.com/login/code/send"
private const val ACCOUNTS_CODE_VERIFY = "https://accounts.spotify.com/login/code/verify"
private const val ACCOUNTS_CODE_RESEND = "https://accounts.spotify.com/login/code/resend"
private const val ACCOUNTS_HOST = "https://accounts.spotify.com"
private const val OPEN_HOST = "https://open.spotify.com"
private const val FLOW_EXPIRY_SECONDS = 21_600L

@Serializable
internal data class TokenResponse(
    val accessToken: String? = null,
    val accessTokenExpirationTimestampMs: Long? = null,
    val isAnonymous: Boolean = true,
)

@Serializable
internal data class ClientTokenResponse(
    val response_type: String? = null,
    val granted_token: GrantedToken? = null,
)

@Serializable
internal data class GrantedToken(
    val token: String? = null,
)

internal class AuthHttp(
    private val http: ApiHttp,
    private val config: SpotifyConfig,
    private val jar: SpotifyCookieJar,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchAccessToken(): TokenResponse {
        val code = Totp.code()
        val url = "$TOKEN_URL?reason=init&productType=web-player&totp=$code&totpServer=$code&totpVer=${Totp.version()}"
        val response =
            http.get(url) {
                headers {
                    append(HttpHeaders.Accept, "*/*")
                    append(HttpHeaders.Referrer, "https://open.spotify.com/")
                }
            }
        if (response.status.value >= 400) {
            val message = "/api/token failed: HTTP ${response.status.value}"
            if (response.status.value == 401 || response.status.value == 403) {
                throw SpotifySessionExpiredException(message)
            }
            throw SpotifyAuthException(message)
        }
        val body = json.parseToJsonElement(response.bodyAsText()).jsonObject
        val token = json.decodeFromJsonElement(TokenResponse.serializer(), body)
        if (token.isAnonymous) {
            throw SpotifySessionExpiredException("Spotify reports the session is anonymous. Sign in to Spotify and try again.")
        }
        if (token.accessToken == null) throw SpotifyAuthException("/api/token returned no access token")
        Log.info("Access token exchange succeeded")
        return token
    }

    suspend fun fetchClientToken(): String {
        val deviceId = jar.cookieValue(Url(OPEN_HOST), "sp_t") ?: UUID.randomUUID().toString()
        val payload =
            buildJsonObject {
                put(
                    "client_data",
                    buildJsonObject {
                        put("client_version", config.appVersion)
                        put("client_id", config.webClientId)
                        put(
                            "js_sdk_data",
                            buildJsonObject {
                                put("device_brand", "unknown")
                                put("device_model", "unknown")
                                put("os", "android")
                                put("os_version", "unknown")
                                put("device_id", deviceId)
                                put("device_type", "computer")
                            },
                        )
                    },
                )
            }
        val response =
            http.post(CLIENT_TOKEN_URL) {
                headers {
                    append(HttpHeaders.Accept, ContentType.Application.Json.toString())
                    append(HttpHeaders.Origin, "https://open.spotify.com")
                    append(HttpHeaders.Referrer, "https://open.spotify.com/")
                }
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(JsonObject.serializer(), payload))
            }
        if (response.status.value >= 400) {
            throw SpotifyAuthException("clienttoken failed: HTTP ${response.status.value}")
        }
        val body = json.parseToJsonElement(response.bodyAsText()).jsonObject
        val token =
            json.decodeFromJsonElement(ClientTokenResponse.serializer(), body).granted_token?.token
                ?: throw SpotifyAuthException("clienttoken returned no token")
        Log.info("Client token exchange succeeded")
        return token
    }

    suspend fun getLoginPage(continueUrl: String): String {
        val response =
            http.get("$ACCOUNTS_LOGIN_URL?continue=${continueUrl.encodeQuery()}") {
                headers {
                    append(HttpHeaders.Accept, "text/html,application/xhtml+xml")
                    append(HttpHeaders.AcceptLanguage, "en-US,en;q=0.9")
                }
            }
        if (response.status.value >= 400) {
            throw SpotifyAuthException("accounts login page failed: HTTP ${response.status.value}")
        }
        return response.bodyAsText()
    }

    suspend fun postJson(
        url: String,
        referer: String,
        body: JsonObject,
    ): JsonObject {
        val csrf = jar.cookieValue(Url(ACCOUNTS_HOST), "sp_sso_csrf_token")
        val response =
            http.post(url) {
                headers {
                    append(HttpHeaders.Accept, ContentType.Application.Json.toString())
                    append(HttpHeaders.Origin, ACCOUNTS_HOST)
                    append(HttpHeaders.Referrer, referer)
                    if (csrf != null) append("X-CSRF-Token", csrf)
                }
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(JsonObject.serializer(), body))
            }
        val text = response.bodyAsText()
        return if (text.isBlank()) JsonObject(emptyMap()) else json.parseToJsonElement(text).jsonObject
    }
}

private val FLOW_ID_REGEX = Regex("\"flowId\":\"([^\"]+)\"")

internal class AccountsPasswordlessFlow(
    private val auth: AuthHttp,
    private val http: ApiHttp,
    private val config: SpotifyConfig,
    private val jar: SpotifyCookieJar,
    private val email: String,
    private val continueUrl: String,
) : PasswordlessLoginFlow {
    private var flowId: String? = null
    private var requestContext: String? = null
    private var codeLength: Int = 6

    suspend fun begin() {
        flowId =
            FLOW_ID_REGEX.find(auth.getLoginPage(continueUrl))?.groupValues?.get(1)
                ?: throw SpotifyAuthException("could not find flowId in the login page")
        Log.debug("Accounts passwordless flow started")
    }

    override suspend fun sendCode(recaptchaToken: String): CodeRequested {
        val id = flowId ?: throw SpotifyAuthException("login flow not started")
        val body =
            buildJsonObject {
                put("email", email)
                put("automationKey", "")
                put("intent", "login")
                put("continue", withFlowContext(continueUrl, id))
                put("recaptchaToken", recaptchaToken)
            }
        val response =
            auth.postJson(
                "$ACCOUNTS_CODE_SEND?continue=${continueUrl.encodeQuery()}",
                "$ACCOUNTS_LOGIN_URL?continue=${continueUrl.encodeQuery()}",
                body,
            )
        if (response["result"]?.jsonPrimitive?.content != "success") {
            throw SpotifyAuthException("code/send failed")
        }
        val context =
            response["requestContext"]?.jsonPrimitive?.content
                ?: throw SpotifyAuthException("code/send missing requestContext")
        requestContext = context
        codeLength = response["codeLength"]?.jsonPrimitive?.content?.toIntOrNull() ?: 6
        val obfuscatedEmail = response["obfuscatedEmail"]?.jsonPrimitive?.content ?: "your email address"
        Log.info("Passwordless code sent")
        return CodeRequested(context, obfuscatedEmail, codeLength)
    }

    override suspend fun resendCode() {
        val id = flowId ?: throw SpotifyAuthException("login flow not started")
        val context = requestContext ?: throw SpotifyAuthException("sendCode not called yet")
        auth.postJson(
            "$ACCOUNTS_CODE_RESEND?continue=${continueUrl.encodeQuery()}",
            "$ACCOUNTS_LOGIN_URL?continue=${continueUrl.encodeQuery()}",
            buildJsonObject {
                put("email", email)
                put("requestContext", context)
                put("flowCtx", id)
                put("continue", withFlowContext(continueUrl, id))
            },
        )
        Log.info("Passwordless code resent")
    }

    override suspend fun verifyPin(pin: String): SpotifySession {
        val id = flowId ?: throw SpotifyAuthException("login flow not started")
        val context = requestContext ?: throw SpotifyAuthException("sendCode not called yet")
        val continueWithFlow = withFlowContext(continueUrl, id)
        val response =
            auth.postJson(
                "$ACCOUNTS_CODE_VERIFY?continue=${continueUrl.encodeQuery()}&flow_ctx=${id.encodeQuery()}:${expirySeconds()}" +
                    "&login_hint=${email.encodeQuery()}",
                "$ACCOUNTS_LOGIN_URL?continue=${continueUrl.encodeQuery()}",
                buildJsonObject {
                    put("code", pin)
                    put("requestContext", context)
                    put("flowCtx", id)
                    put("continue", continueWithFlow)
                },
            )
        if (response["result"]?.jsonPrimitive?.content != "login") {
            throw SpotifyAuthException("code/verify failed")
        }
        Log.info("Passwordless code verified")
        runCatching {
            http.get(continueWithFlow) {
                headers { append(HttpHeaders.Accept, "text/html") }
            }
        }
        return SpotifySession(cookies = readOpenCookies())
    }

    private fun readOpenCookies(): Map<String, String> {
        val wanted = setOf("sp_dc", "sp_key", "sp_t", "sp_gaid", "sp_landing", "sp_new")
        return jar.all().filter { it.name in wanted }.associate { it.name to it.value }
    }

    private fun withFlowContext(
        base: String,
        flowId: String,
    ): String = "$base${if (base.contains('?')) "&" else "?"}flow_ctx=${flowId.encodeQuery()}:${expirySeconds()}"

    private fun expirySeconds(): Long = System.currentTimeMillis() / 1000 + FLOW_EXPIRY_SECONDS
}

private fun String.encodeQuery(): String = URLEncoder.encode(this, "UTF-8")
