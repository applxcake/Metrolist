package com.metrolist.shared.api.innertube

import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.api.innertube.models.YouTubeLocale
import com.metrolist.shared.api.innertube.models.body.AccountMenuBody
import com.metrolist.shared.api.innertube.models.body.AccountsListBody
import com.metrolist.shared.api.innertube.models.body.Action
import com.metrolist.shared.api.innertube.models.body.BrowseBody
import com.metrolist.shared.api.innertube.models.body.CreatePlaylistBody
import com.metrolist.shared.api.innertube.models.body.EditPlaylistBody
import com.metrolist.shared.api.innertube.models.body.FeedbackBody
import com.metrolist.shared.api.innertube.models.body.GetQueueBody
import com.metrolist.shared.api.innertube.models.body.GetSearchSuggestionsBody
import com.metrolist.shared.api.innertube.models.body.GetTranscriptBody
import com.metrolist.shared.api.innertube.models.body.LikeBody
import com.metrolist.shared.api.innertube.models.body.NextBody
import com.metrolist.shared.api.innertube.models.body.PlayerBody
import com.metrolist.shared.api.innertube.models.body.PlaylistDeleteBody
import com.metrolist.shared.api.innertube.models.body.SearchBody
import com.metrolist.shared.api.innertube.models.body.SubscribeBody
import com.metrolist.shared.api.innertube.utils.parseCookieString
import com.metrolist.shared.api.innertube.utils.sanitizeCookieString
import com.metrolist.shared.api.innertube.utils.sha1
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.get
import io.ktor.client.request.head
import io.ktor.client.request.header
import io.ktor.client.request.headers
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.http.contentLength
import io.ktor.http.contentType
import io.ktor.http.encodedPath
import io.ktor.http.isSuccess
import io.ktor.http.userAgent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalAtomicApi::class)
class InnerTube(
    val httpClient: HttpClient,
    private val retryDelay: suspend (kotlin.time.Duration) -> Unit = { delay(it) },
    private val logger: InnerTubeLogger = InnerTubeLogger.NONE,
) {
    companion object {
        private const val TAG = "InnerTube"
        private const val ORIGIN_WWW = "https://www.youtube.com"
        private const val REFERER_WWW = "$ORIGIN_WWW/"
        private const val API_BASE_WWW = "$ORIGIN_WWW/youtubei/v1"

        private const val ORIGIN_MWEB = "https://m.youtube.com"
        private const val REFERER_MWEB = "$ORIGIN_MWEB/"
        private const val API_BASE_MWEB = "$ORIGIN_MWEB/youtubei/v1"

        private const val ORIGIN_MUSIC = "https://music.youtube.com"
        private const val REFERER_MUSIC = "$ORIGIN_MUSIC/"
        private const val API_BASE_MUSIC = "$ORIGIN_MUSIC/youtubei/v1"
        private const val VISITOR_DATA_URL = "$ORIGIN_WWW/sw.js_data"

        private const val ORIGIN_STUDIO = "https://studio.youtube.com"
        private const val REFERER_STUDIO = "$ORIGIN_STUDIO/"
        private const val API_BASE_STUDIO = "$ORIGIN_STUDIO/youtubei/v1"

        private val TRANSIENT_STATUS_CODES = setOf(408, 425, 429, 500, 502, 503, 504)
    }

    /** Immutable request identity. Contains credentials and must not be serialized or logged directly. */
    data class SessionSnapshot(
        val locale: YouTubeLocale = systemYouTubeLocale(),
        val visitorData: String? = null,
        val dataSyncId: String? = null,
        val authUser: String = "0",
        val cookie: String? = null,
        val sapisid: String? = null,
        val useLoginForBrowse: Boolean = false,
        val regionOverrideActive: Boolean = false,
        val generation: Long = 0,
    ) {
        override fun toString(): String =
            "SessionSnapshot(" +
                "locale=$locale, " +
                "visitorData=${visitorData.presence()}, " +
                "dataSyncId=${dataSyncId.presence()}, " +
                "authUser=${authUser.presence()}, " +
                "cookie=${cookie.presence()}, " +
                "sapisid=${sapisid.presence()}, " +
                "useLoginForBrowse=$useLoginForBrowse, " +
                "regionOverrideActive=$regionOverrideActive, " +
                "generation=$generation)"

        private fun String?.presence(): String = if (isNullOrBlank()) "missing" else "present"
    }

    private data class VisitorDataFlight(
        val sessionIdentity: SessionSnapshot,
        val result: CompletableDeferred<String?>,
    )

    private data class SessionBoundRequest(
        val session: SessionSnapshot,
        val job: Job,
    )

    private val session = AtomicReference(SessionSnapshot())
    private val mutableSessionFlow = MutableStateFlow(session.load())
    val sessionFlow: StateFlow<SessionSnapshot> = mutableSessionFlow.asStateFlow()

    private val visitorDataFetchMutex = Mutex()
    private val visitorDataScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var visitorDataFlight: VisitorDataFlight? = null
    private val sessionBoundRequests = AtomicReference<List<SessionBoundRequest>>(emptyList())

    var locale: YouTubeLocale
        get() = session.load().locale
        set(value) = updateSession { it.copy(locale = value) }

    var visitorData: String?
        get() = session.load().visitorData
        set(value) = updateSession { it.copy(visitorData = value) }

    var dataSyncId: String?
        get() = session.load().dataSyncId
        set(value) = updateSession { it.copy(dataSyncId = value) }

    var authUser: String
        get() = session.load().authUser
        set(value) = updateSession { it.copy(authUser = sanitizeAuthUser(value)) }

    var cookie: String?
        get() = session.load().cookie
        set(value) {
            val sanitized = value?.let(::sanitizeCookieString)
            updateSession { it.copy(cookie = sanitized, sapisid = resolveSapisidValue(sanitized)) }
        }

    var useLoginForBrowse: Boolean
        get() = session.load().useLoginForBrowse
        set(value) = updateSession { it.copy(useLoginForBrowse = value) }

    var regionOverrideActive: Boolean
        get() = session.load().regionOverrideActive
        set(value) = updateSession { it.copy(regionOverrideActive = value) }

    fun createIsolatedSession(includeAccount: Boolean): InnerTube =
        InnerTube(httpClient, retryDelay, logger).also { isolated ->
            isolated.locale = locale
            isolated.regionOverrideActive = regionOverrideActive
            sessionSnapshot().let { current ->
                isolated.replaceSession(
                    cookie = current.cookie.takeIf { includeAccount },
                    visitorData = current.visitorData,
                    dataSyncId = current.dataSyncId.takeIf { includeAccount },
                    authUser = current.authUser.takeIf { includeAccount } ?: "0",
                    useLoginForBrowse = current.useLoginForBrowse && includeAccount,
                )
            }
        }

    private inline fun updateSession(transform: (SessionSnapshot) -> SessionSnapshot) {
        while (true) {
            val current = session.load()
            val updated = transform(current)
            if (updated == current) return
            if (publishSession(current, updated)) return
        }
    }

    fun sessionSnapshot(): SessionSnapshot = session.load()

    fun sessionSnapshotWithVisitorData(
        expected: SessionSnapshot,
        visitorData: String,
    ): SessionSnapshot? {
        val current = session.load()
        return current.takeIf {
            expected.copy(visitorData = visitorData, generation = current.generation) == current
        }
    }

    fun clearSessionIfMatches(expected: SessionSnapshot): Boolean =
        publishSession(
            expected,
            expected.copy(
                visitorData = null,
                dataSyncId = null,
                authUser = "0",
                cookie = null,
                sapisid = null,
                useLoginForBrowse = false,
            ),
        )

    private fun publishSession(
        expected: SessionSnapshot,
        updated: SessionSnapshot,
    ): Boolean {
        if (updated == expected) return session.load() == expected
        val versioned = updated.copy(generation = expected.generation + 1)
        if (!session.compareAndSet(expected, versioned)) return false
        mutableSessionFlow.value = versioned
        cancelStaleSessionRequests(versioned.generation)
        return true
    }

    private fun cancelStaleSessionRequests(currentGeneration: Long) {
        while (true) {
            val requests = sessionBoundRequests.load()
            val active = requests.filter { it.session.generation >= currentGeneration }
            if (!sessionBoundRequests.compareAndSet(requests, active)) continue
            requests
                .asSequence()
                .filter { it.session.generation < currentGeneration }
                .forEach { it.job.cancel(CancellationException("InnerTube session changed")) }
            return
        }
    }

    private suspend fun <T> withSessionBoundRequest(
        requestSession: SessionSnapshot,
        block: suspend () -> T,
    ): T {
        val job = currentCoroutineContext()[Job] ?: return block()
        val request = SessionBoundRequest(requestSession, job)
        while (true) {
            if (session.load().generation != requestSession.generation) throw CancellationException("InnerTube session changed")
            val requests = sessionBoundRequests.load()
            if (sessionBoundRequests.compareAndSet(requests, requests + request)) break
        }
        try {
            if (session.load().generation != requestSession.generation) throw CancellationException("InnerTube session changed")
            return block()
        } finally {
            while (true) {
                val requests = sessionBoundRequests.load()
                if (request !in requests || sessionBoundRequests.compareAndSet(requests, requests - request)) break
            }
        }
    }

    fun replaceSession(
        cookie: String?,
        visitorData: String?,
        dataSyncId: String?,
        authUser: String,
        useLoginForBrowse: Boolean,
    ) {
        val sanitizedCookie = cookie?.let(::sanitizeCookieString)
        updateSession { current ->
            current.copy(
                visitorData = visitorData,
                dataSyncId = dataSyncId,
                authUser = sanitizeAuthUser(authUser),
                cookie = sanitizedCookie,
                sapisid = resolveSapisidValue(sanitizedCookie),
                useLoginForBrowse = useLoginForBrowse,
            )
        }
    }

    private fun sanitizeAuthUser(value: String): String = value.filter { it.isDigit() }.ifBlank { "0" }

    private fun resolveSapisidValue(cookie: String?): String? {
        val cookieMap = cookie?.let(::parseCookieString).orEmpty()
        return cookieMap["SAPISID"]
            ?: cookieMap["__Secure-3PAPISID"]
            ?: cookieMap["__Secure-1PAPISID"]
    }

    private fun sapisidAuthHeader(
        origin: String,
        sapisid: String?,
    ): String? {
        sapisid ?: return null
        val currentTime = Clock.System.now().toEpochMilliseconds() / 1000
        val sapisidHash = sha1("$currentTime $sapisid $origin")
        return "SAPISIDHASH ${currentTime}_$sapisidHash"
    }

    /** SAPISID present so SAPISIDHASH auth can be sent for [YouTubeClient.loginSupported] clients. */
    fun hasSapCookieAuth(): Boolean = hasSapCookieAuth(session.load())

    fun hasSapCookieAuth(session: SessionSnapshot): Boolean = !session.cookie.isNullOrBlank() && !session.sapisid.isNullOrBlank()

    private fun HttpRequestBuilder.uploadAuthHeaders(session: SessionSnapshot) {
        userAgent(YouTubeClient.WEB_REMIX.userAgent)
        headers {
            append("X-Goog-Api-Format-Version", "1")
            append("X-YouTube-Client-Name", YouTubeClient.WEB_REMIX.clientId)
            append("X-YouTube-Client-Version", YouTubeClient.WEB_REMIX.clientVersion)
            append("Origin", ORIGIN_MUSIC)
            append("X-Origin", ORIGIN_MUSIC)
            append("Referer", REFERER_MUSIC)
            append("X-Goog-AuthUser", session.authUser)
            append("Accept-Language", "${session.locale.hl}-${session.locale.gl},${session.locale.hl};q=0.9")
            session.visitorData?.let { append("X-Goog-Visitor-Id", it) }
            val effectiveCookie = injectPrefCookie(session.cookie, session.locale.hl, session.locale.gl)
            effectiveCookie?.let { append(HttpHeaders.Cookie, it) }
            sapisidAuthHeader(ORIGIN_MUSIC, session.sapisid)?.let { append(HttpHeaders.Authorization, it) }
        }
    }

    private fun HttpRequestBuilder.ytClient(
        client: YouTubeClient,
        session: SessionSnapshot,
        setLogin: Boolean = false,
        visitorData: String? = session.visitorData,
        includeAccountCookies: Boolean = true,
    ) {
        val endpoint = url.encodedPath.removePrefix("/")
        val (apiBase, origin, referer) =
            when {
                endpoint == "player" && client.useMusicPlayerEndpoint -> {
                    Triple(API_BASE_MUSIC, ORIGIN_MUSIC, REFERER_MUSIC)
                }

                client.clientName == "WEB_REMIX" -> {
                    Triple(API_BASE_MUSIC, ORIGIN_MUSIC, REFERER_MUSIC)
                }

                client.clientName == "WEB_CREATOR" -> {
                    Triple(API_BASE_STUDIO, ORIGIN_STUDIO, REFERER_STUDIO)
                }

                client.clientName == "MWEB" -> {
                    Triple(API_BASE_MWEB, ORIGIN_MWEB, REFERER_MWEB)
                }

                else -> {
                    Triple(API_BASE_WWW, ORIGIN_WWW, REFERER_WWW)
                }
            }
        val requestReferer = if (client.isEmbedded) "https://www.reddit.com/" else referer

        contentType(ContentType.Application.Json)
        headers {
            append("X-Goog-Api-Format-Version", "1")
            append("X-YouTube-Client-Name", client.clientId)
            append("X-YouTube-Client-Version", client.clientVersion)
            append("Origin", origin)
            append("X-Origin", origin)
            append("Referer", requestReferer)
            append(
                "Accept-Language",
                "${session.locale.hl}-${session.locale.gl},${session.locale.hl};q=0.9",
            )
            visitorData?.let { append("X-Goog-Visitor-Id", it) }
            if (client.loginSupported && includeAccountCookies) {
                val effectiveCookie = injectPrefCookie(session.cookie, session.locale.hl, session.locale.gl)
                effectiveCookie?.let { cookieValue ->
                    append(HttpHeaders.Cookie, cookieValue)
                }
            }
            if (setLogin && client.loginSupported && !session.cookie.isNullOrBlank()) {
                append("X-Goog-AuthUser", session.authUser)
                val sapisid = session.sapisid
                if (!sapisid.isNullOrBlank()) {
                    val currentTime = Clock.System.now().toEpochMilliseconds() / 1000
                    val sapisidHash = sha1("$currentTime $sapisid $origin")
                    append("Authorization", "SAPISIDHASH ${currentTime}_$sapisidHash")
                }
            }
        }

        url("$apiBase/$endpoint")
        parameter("prettyPrint", false)
        userAgent(client.userAgent)
    }

    private suspend fun executeRequest(
        operation: String = "request",
        retryTransientFailures: Boolean = true,
        requireSuccess: Boolean = true,
        maxAttempts: Int = 3,
        initialDelay: Long = 500L,
        factor: Double = 2.0,
        block: suspend () -> HttpResponse,
    ): HttpResponse {
        var currentDelay = initialDelay
        var attempt = 0
        while (true) {
            try {
                val response = block()
                val retryableStatus = response.status.value in TRANSIENT_STATUS_CODES
                if (!retryTransientFailures || !retryableStatus || attempt + 1 >= maxAttempts) {
                    if (attempt > 0 && !retryableStatus) {
                        logger.w(TAG, "$operation succeeded on retry ${attempt + 1}/$maxAttempts")
                    }
                    if (requireSuccess && response.status.value !in 200..299) {
                        response.bodyAsChannel().cancel(null)
                        throw InnerTubeHttpException(operation, response.status)
                    }
                    return response
                }
                response.bodyAsChannel().cancel(null)
                attempt++
                logger.w(
                    TAG,
                    "$operation returned HTTP ${response.status.value} on attempt $attempt/$maxAttempts, retrying in ${currentDelay}ms",
                )
                retryDelay(currentDelay.milliseconds)
                currentDelay = (currentDelay * factor).toLong()
            } catch (e: CancellationException) {
                throw e
            } catch (e: InnerTubeHttpException) {
                throw e
            } catch (e: Exception) {
                attempt++
                if (!retryTransientFailures || attempt >= maxAttempts) {
                    logger.w(TAG, "$operation failed after $attempt attempts: ${e.message}")
                    throw e
                }
                logger.w(
                    TAG,
                    "$operation failed on attempt $attempt/$maxAttempts, retrying in ${currentDelay}ms: ${e.message}",
                )
                retryDelay(currentDelay.milliseconds)
                currentDelay = (currentDelay * factor).toLong()
            }
        }
    }

    private suspend fun executeMutation(
        operation: String,
        requestSession: SessionSnapshot = sessionSnapshot(),
        block: suspend (SessionSnapshot) -> HttpResponse,
    ): HttpResponse =
        executeRequest(operation = operation, retryTransientFailures = false, requireSuccess = false) {
            block(requestSession)
        }

    suspend fun browse(
        client: YouTubeClient,
        browseId: String? = null,
        params: String? = null,
        continuation: String? = null,
        setLogin: Boolean = false,
    ): HttpResponse {
        val requestSession = sessionSnapshot()
        val setLoginForRequest = setLogin || requestSession.useLoginForBrowse
        val visitorDataForRequest = requestSession.visitorData.takeUnless { requestSession.regionOverrideActive }
        return executeRequest(operation = "browse") {
            httpClient.post("browse") {
                ytClient(client, requestSession, setLogin = setLoginForRequest, visitorData = visitorDataForRequest)
                setBody(
                    BrowseBody(
                        context =
                            client.toContext(
                                requestSession.locale,
                                visitorDataForRequest,
                                if (setLoginForRequest) requestSession.dataSyncId else null,
                            ),
                        browseId = browseId,
                        params = params,
                        continuation = continuation,
                    ),
                )
            }
        }
    }

    suspend fun player(
        client: YouTubeClient,
        videoId: String,
        playlistId: String? = null,
        signatureTimestamp: Int? = null,
        poToken: String? = null,
        requestVisitorData: String? = null,
        encryptedHostFlags: String? = null,
    ): HttpResponse =
        playerWithSession(
            client,
            videoId,
            playlistId,
            signatureTimestamp,
            poToken,
            requestVisitorData,
            sessionSnapshot(),
            encryptedHostFlags,
        )

    internal suspend fun playerWithSession(
        client: YouTubeClient,
        videoId: String,
        playlistId: String?,
        signatureTimestamp: Int?,
        poToken: String?,
        requestVisitorData: String?,
        requestSession: SessionSnapshot,
        encryptedHostFlags: String? = null,
    ): HttpResponse {
        val visitorDataForRequest = requestVisitorData ?: requestSession.visitorData
        val requestClient =
            if ("{language}" in client.userAgent) {
                client.copy(userAgent = client.userAgent.replace("{language}", requestSession.locale.hl))
            } else {
                client
            }
        return executeRequest(operation = "player:${client.clientName}:$videoId") {
            val startTime = Clock.System.now().toEpochMilliseconds()
            val hasCookie = !requestSession.cookie.isNullOrBlank()
            val hasSapisid = !requestSession.sapisid.isNullOrBlank()
            val authHeaderEligible = client.loginSupported
            val hasDataSync = !requestSession.dataSyncId.isNullOrBlank()
            logger.d(
                TAG,
                "player request client=${client.clientName} version=${client.clientVersion} " +
                    "videoId=$videoId poToken=${poToken != null} sts=${signatureTimestamp != null} " +
                    "loginSupported=${client.loginSupported} loginRequired=${client.loginRequired} " +
                    "hasCookie=$hasCookie hasSapisid=$hasSapisid authEligible=$authHeaderEligible hasDataSync=$hasDataSync",
            )
            val response =
                httpClient.post("player") {
                    ytClient(requestClient, requestSession, setLogin = true, visitorData = visitorDataForRequest)
                    setBody(
                        PlayerBody(
                            context =
                                requestClient.toContext(
                                    requestSession.locale,
                                    visitorDataForRequest,
                                    requestSession.dataSyncId.takeIf { client.loginSupported },
                                ),
                            videoId = videoId,
                            playlistId = playlistId,
                            playbackContext =
                                if (client.useSignatureTimestamp || client.isEmbedded) {
                                    PlayerBody.PlaybackContext(
                                        PlayerBody.PlaybackContext.ContentPlaybackContext(
                                            html5Preference =
                                                "HTML5_PREF_WANTS".takeUnless { client.useMusicPlayerEndpoint },
                                            signatureTimestamp = signatureTimestamp.takeIf { client.useSignatureTimestamp },
                                            encryptedHostFlags = encryptedHostFlags.takeIf { client.isEmbedded },
                                        ),
                                    )
                                } else {
                                    null
                                },
                            thirdParty =
                                if (client.isEmbedded) {
                                    PlayerBody.ThirdParty(embedUrl = "https://www.youtube.com/embed/$videoId")
                                } else {
                                    null
                                },
                            serviceIntegrityDimensions =
                                if (poToken != null) {
                                    PlayerBody.ServiceIntegrityDimensions(poToken)
                                } else {
                                    null
                                },
                            contentCheckOk = true,
                            racyCheckOk = true,
                            videoCheckOk = true.takeUnless { client.useMusicPlayerEndpoint },
                        ),
                    )
                    userAgent(requestClient.userAgent)
                }
            val elapsed = Clock.System.now().toEpochMilliseconds() - startTime
            logger.d(TAG, "player response client=${client.clientName} videoId=$videoId elapsed=${elapsed}ms")
            response
        }
    }

    suspend fun mediaContentLength(
        url: String,
        requestHeaders: Map<String, String>,
    ): Long? =
        try {
            httpClient
                .head(url) {
                    requestHeaders.forEach { (name, value) -> header(name, value) }
                }.contentLength()
                ?.takeIf { it > 0L }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    suspend fun playerWithSessionBound(
        client: YouTubeClient,
        videoId: String,
        playlistId: String?,
        signatureTimestamp: Int?,
        poToken: String?,
        requestVisitorData: String?,
        requestSession: SessionSnapshot,
        encryptedHostFlags: String? = null,
    ): HttpResponse =
        withSessionBoundRequest(requestSession) {
            playerWithSession(
                client,
                videoId,
                playlistId,
                signatureTimestamp,
                poToken,
                requestVisitorData,
                requestSession,
                encryptedHostFlags,
            )
        }

    suspend fun next(
        client: YouTubeClient,
        videoId: String? = null,
        playlistId: String? = null,
        playlistSetVideoId: String? = null,
        index: Int? = null,
        params: String? = null,
        continuation: String? = null,
    ): HttpResponse {
        val requestSession = sessionSnapshot()
        return executeRequest(operation = "next") {
            httpClient.post("next") {
                ytClient(client, requestSession, setLogin = true)
                setBody(
                    NextBody(
                        context = client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                        videoId = videoId,
                        playlistId = playlistId,
                        playlistSetVideoId = playlistSetVideoId,
                        index = index,
                        params = params,
                        continuation = continuation,
                    ),
                )
            }
        }
    }

    suspend fun registerPlayback(
        client: YouTubeClient,
        url: String,
        cpn: String,
        playlistId: String? = null,
        currentMediaTime: String? = null,
        final: Boolean? = null,
        format: Int? = null,
    ): HttpResponse =
        registerPlaybackWithSession(
            client = client,
            url = url,
            cpn = cpn,
            playlistId = playlistId,
            requestSession = sessionSnapshot(),
            currentMediaTime = currentMediaTime,
            final = final,
            format = format,
        )

    suspend fun registerPlaybackWithSession(
        client: YouTubeClient,
        url: String,
        cpn: String,
        playlistId: String?,
        requestSession: SessionSnapshot,
        currentMediaTime: String? = null,
        final: Boolean? = null,
        format: Int? = null,
    ): HttpResponse =
        registerStatsWithSession(
            operation = "registerPlayback",
            client = client,
            url = url,
            cpn = cpn,
            requestSession = requestSession,
            playlistId = playlistId,
            currentMediaTime = currentMediaTime,
            final = final,
            format = format,
        )

    suspend fun registerWatchtimeWithSession(
        client: YouTubeClient,
        url: String,
        cpn: String,
        startTimes: String,
        endTimes: String,
        currentMediaTime: String,
        realTime: String,
        final: Boolean,
        format: Int?,
        requestSession: SessionSnapshot,
    ): HttpResponse =
        registerStatsWithSession(
            operation = "registerWatchtime",
            client = client,
            url = url,
            cpn = cpn,
            requestSession = requestSession,
            startTimes = startTimes,
            endTimes = endTimes,
            currentMediaTime = currentMediaTime,
            realTime = realTime,
            final = final,
            format = format,
        )

    private suspend fun registerStatsWithSession(
        operation: String,
        client: YouTubeClient,
        url: String,
        cpn: String,
        requestSession: SessionSnapshot,
        playlistId: String? = null,
        startTimes: String? = null,
        endTimes: String? = null,
        currentMediaTime: String? = null,
        realTime: String? = null,
        final: Boolean? = null,
        format: Int? = null,
    ): HttpResponse {
        val origin = if (client.clientName == "WEB_REMIX") ORIGIN_MUSIC else ORIGIN_WWW
        return withSessionBoundRequest(requestSession) {
            executeRequest(operation = operation, retryTransientFailures = false, requireSuccess = false) {
                httpClient.get(url) {
                    userAgent(client.userAgent)
                    headers {
                        append("X-Goog-Api-Format-Version", "1")
                        append("X-YouTube-Client-Name", client.clientId)
                        append("X-YouTube-Client-Version", client.clientVersion)
                        append("Origin", origin)
                        append("X-Origin", origin)
                        append("Referer", if (client.clientName == "WEB_REMIX") REFERER_MUSIC else REFERER_WWW)
                        append(
                            "Accept-Language",
                            "${requestSession.locale.hl}-${requestSession.locale.gl},${requestSession.locale.hl};q=0.9",
                        )
                        append("Cache-Control", "no-cache")
                        append("Content-Type", "application/json")
                        requestSession.visitorData?.let { append("X-Goog-Visitor-Id", it) }
                        requestSession.cookie?.let { cookieValue ->
                            append("Cookie", cookieValue)
                            append("X-Goog-AuthUser", requestSession.authUser)
                            val sapisid = requestSession.sapisid
                            if (!sapisid.isNullOrBlank()) {
                                val currentTime = Clock.System.now().toEpochMilliseconds() / 1000
                                val sapisidHash = sha1("$currentTime $sapisid $origin")
                                append("Authorization", "SAPISIDHASH ${currentTime}_$sapisidHash")
                            }
                        }
                    }
                    url {
                        parameters.append("prettyPrint", "false")
                        parameters.append("ver", "2")
                        parameters.append("c", client.clientName)
                        parameters.remove("cpn")
                        parameters.append("cpn", cpn)
                        startTimes?.let { parameters.append("st", it) }
                        endTimes?.let { parameters.append("et", it) }
                        currentMediaTime?.let { parameters.append("cmt", it) }
                        realTime?.let { parameters.append("rt", it) }
                        final?.let { parameters.append("final", if (it) "1" else "0") }
                        format?.let { parameters.append("fmt", it.toString()) }
                        if (playlistId != null) {
                            parameters.append("list", playlistId)
                        }
                    }
                }
            }
        }
    }

    suspend fun search(
        client: YouTubeClient,
        query: String? = null,
        params: String? = null,
        continuation: String? = null,
        setLogin: Boolean? = null,
    ): HttpResponse {
        val requestSession = sessionSnapshot()
        val setLoginForRequest = setLogin ?: requestSession.useLoginForBrowse
        val visitorDataForRequest = requestSession.visitorData.takeUnless { requestSession.regionOverrideActive }
        return executeRequest(operation = "search") {
            httpClient.post("search") {
                ytClient(
                    client,
                    requestSession,
                    setLogin = setLoginForRequest,
                    visitorData = visitorDataForRequest,
                    includeAccountCookies = setLoginForRequest,
                )
                setBody(
                    SearchBody(
                        context =
                            client.toContext(
                                requestSession.locale,
                                visitorDataForRequest,
                                if (setLoginForRequest) requestSession.dataSyncId else null,
                            ),
                        query = query,
                        params = params,
                    ),
                )
                if (continuation != null) {
                    parameter("continuation", continuation)
                    parameter("ctoken", continuation)
                }
            }
        }
    }

    suspend fun getSearchSuggestions(
        client: YouTubeClient,
        input: String,
        setLogin: Boolean = false,
    ): HttpResponse {
        val requestSession = sessionSnapshot()
        return executeRequest(operation = "getSearchSuggestions") {
            httpClient.post("music/get_search_suggestions") {
                ytClient(client, requestSession, setLogin = setLogin, includeAccountCookies = setLogin)
                setBody(
                    GetSearchSuggestionsBody(
                        context =
                            client.toContext(
                                requestSession.locale,
                                requestSession.visitorData,
                                if (setLogin) requestSession.dataSyncId else null,
                            ),
                        input = input,
                    ),
                )
            }
        }
    }

    suspend fun feedback(
        client: YouTubeClient,
        tokens: List<String>,
    ): HttpResponse {
        val requestSession = sessionSnapshot()
        return executeRequest(operation = "feedback", retryTransientFailures = false, requireSuccess = false) {
            httpClient.post("feedback") {
                ytClient(client, requestSession, setLogin = true)
                setBody(
                    FeedbackBody(
                        context = client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                        feedbackTokens = tokens,
                    ),
                )
            }
        }
    }

    suspend fun getQueue(
        client: YouTubeClient,
        videoIds: List<String>?,
        playlistId: String?,
    ): HttpResponse {
        val requestSession = sessionSnapshot()
        return executeRequest(operation = "getQueue") {
            httpClient.post("music/get_queue") {
                ytClient(client, requestSession)
                setBody(
                    GetQueueBody(
                        context = client.toContext(requestSession.locale, requestSession.visitorData, null),
                        videoIds = videoIds,
                        playlistId = playlistId,
                    ),
                )
            }
        }
    }

    @OptIn(ExperimentalEncodingApi::class)
    suspend fun getTranscript(
        client: YouTubeClient,
        videoId: String,
    ): HttpResponse {
        val requestSession = sessionSnapshot()
        return executeRequest(operation = "getTranscript") {
            httpClient.post("https://music.youtube.com/youtubei/v1/get_transcript") {
                parameter("key", "AIzaSyC9XL3ZjWddXya6X74dJoCTL-WEYFDNX30")
                headers {
                    append("Content-Type", "application/json")
                }
                setBody(
                    GetTranscriptBody(
                        context = client.toContext(requestSession.locale, null, null),
                        params =
                            Base64.encode(
                                "\n${11.toChar()}$videoId".encodeToByteArray(),
                            ),
                    ),
                )
            }
        }
    }

    suspend fun accountMenu(client: YouTubeClient): HttpResponse {
        val requestSession = sessionSnapshot()
        return executeRequest(operation = "accountMenu", requireSuccess = false) {
            httpClient.post("account/account_menu") {
                ytClient(client, requestSession, setLogin = true)
                setBody(
                    AccountMenuBody(
                        client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                    ),
                )
            }
        }
    }

    suspend fun accountsList(client: YouTubeClient): HttpResponse {
        val requestSession = sessionSnapshot()
        return executeRequest(operation = "accountsList", requireSuccess = false) {
            httpClient.post("account/accounts_list") {
                ytClient(client, requestSession, setLogin = true)
                setBody(
                    AccountsListBody(
                        context = client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                    ),
                )
            }
        }
    }

    suspend fun uploadSong(
        fileName: String,
        bytes: ByteArray,
    ): HttpResponse {
        val requestSession = sessionSnapshot()
        val uploadContentType = fileName.uploadContentType()
        val startResponse =
            executeRequest(operation = "uploadSong:start", retryTransientFailures = false, requireSuccess = false) {
                httpClient.post("https://upload.youtube.com/upload/usermusic/http?authuser=${requestSession.authUser}") {
                    uploadAuthHeaders(requestSession)
                    header("X-Goog-Upload-Command", "start")
                    header("X-Goog-Upload-Header-Content-Length", bytes.size.toString())
                    header("X-Goog-Upload-Header-Content-Type", uploadContentType)
                    header("X-Goog-Upload-Protocol", "resumable")
                    setBody(
                        FormDataContent(
                            Parameters.build {
                                append("filename", fileName)
                            },
                        ),
                    )
                }
            }
        val uploadUrl = startResponse.headers["X-Goog-Upload-URL"]
        startResponse.bodyAsText()
        check(startResponse.status.isSuccess()) { "Upload session start failed with HTTP ${startResponse.status.value}" }
        checkNotNull(uploadUrl) { "Missing upload session URL" }
        return executeRequest(operation = "uploadSong:finalize", retryTransientFailures = false, requireSuccess = false) {
            httpClient.post(uploadUrl) {
                timeout {
                    requestTimeoutMillis = 600_000L
                    socketTimeoutMillis = 600_000L
                }
                uploadAuthHeaders(requestSession)
                contentType(ContentType.Application.OctetStream)
                header("X-Goog-Upload-Command", "upload, finalize")
                header("X-Goog-Upload-Offset", "0")
                setBody(bytes)
            }
        }
    }

    private fun String.uploadContentType(): String =
        when (substringAfterLast('.', missingDelimiterValue = "").lowercase()) {
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "wma" -> "audio/x-ms-wma"
            "flac" -> "audio/flac"
            "ogg" -> "audio/ogg"
            else -> ContentType.Application.OctetStream.toString()
        }

    suspend fun likeVideo(
        client: YouTubeClient,
        videoId: String,
    ) = likeVideo(client, videoId, sessionSnapshot())

    suspend fun likeVideo(
        client: YouTubeClient,
        videoId: String,
        requestSession: SessionSnapshot,
    ) = executeMutation("likeVideo", requestSession) { requestSession ->
        httpClient.post("like/like") {
            ytClient(client, requestSession, setLogin = true)
            setBody(
                LikeBody(
                    client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                    LikeBody.Target.video(videoId),
                ),
            )
        }
    }

    suspend fun unlikeVideo(
        client: YouTubeClient,
        videoId: String,
    ) = unlikeVideo(client, videoId, sessionSnapshot())

    suspend fun unlikeVideo(
        client: YouTubeClient,
        videoId: String,
        requestSession: SessionSnapshot,
    ) = executeMutation("unlikeVideo", requestSession) { requestSession ->
        httpClient.post("like/removelike") {
            ytClient(client, requestSession, setLogin = true)
            setBody(
                LikeBody(
                    client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                    LikeBody.Target.video(videoId),
                ),
            )
        }
    }

    suspend fun dislikeVideo(
        client: YouTubeClient,
        videoId: String,
    ) = dislikeVideo(client, videoId, sessionSnapshot())

    suspend fun dislikeVideo(
        client: YouTubeClient,
        videoId: String,
        requestSession: SessionSnapshot,
    ) = executeMutation("dislikeVideo", requestSession) { requestSession ->
        httpClient.post("like/dislike") {
            ytClient(client, requestSession, setLogin = true)
            setBody(
                LikeBody(
                    client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                    LikeBody.Target.video(videoId),
                ),
            )
        }
    }

    suspend fun subscribeChannel(
        client: YouTubeClient,
        channelId: String,
        params: String? = null,
    ) = executeMutation("subscribeChannel") { requestSession ->
        httpClient.post("subscription/subscribe") {
            ytClient(client, requestSession, setLogin = true)
            setBody(
                SubscribeBody(
                    client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                    listOf(channelId),
                    params,
                ),
            )
        }
    }

    suspend fun unsubscribeChannel(
        client: YouTubeClient,
        channelId: String,
        params: String? = null,
    ) = executeMutation("unsubscribeChannel") { requestSession ->
        httpClient.post("subscription/unsubscribe") {
            ytClient(client, requestSession, setLogin = true)
            setBody(
                SubscribeBody(
                    client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                    listOf(channelId),
                    params,
                ),
            )
        }
    }

    suspend fun likePlaylist(
        client: YouTubeClient,
        playlistId: String,
    ) = executeMutation("likePlaylist") { requestSession ->
        httpClient.post("like/like") {
            ytClient(client, requestSession, setLogin = true)
            setBody(
                LikeBody(
                    client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                    LikeBody.Target.playlist(playlistId),
                ),
            )
        }
    }

    suspend fun unlikePlaylist(
        client: YouTubeClient,
        playlistId: String,
    ) = executeMutation("unlikePlaylist") { requestSession ->
        httpClient.post("like/removelike") {
            ytClient(client, requestSession, setLogin = true)
            setBody(
                LikeBody(
                    client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                    LikeBody.Target.playlist(playlistId),
                ),
            )
        }
    }

    suspend fun addToPlaylist(
        client: YouTubeClient,
        playlistId: String,
        videoId: String,
    ) = executeMutation("addToPlaylist") { requestSession ->
        httpClient.post("browse/edit_playlist") {
            ytClient(client, requestSession, setLogin = true)
            setBody(
                EditPlaylistBody(
                    client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                    playlistId.removePrefix("VL"),
                    listOf(Action.AddVideoAction(addedVideoId = videoId)),
                ),
            )
        }
    }

    suspend fun movePlaylistSong(
        client: YouTubeClient,
        playlistId: String,
        setVideoId: String,
        successorSetVideoId: String?,
    ) = executeMutation("movePlaylistSong") { requestSession ->
        httpClient.post("browse/edit_playlist") {
            ytClient(client, requestSession, setLogin = true)
            setBody(
                EditPlaylistBody(
                    client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                    playlistId.removePrefix("VL"),
                    listOf(Action.MoveVideoAction(setVideoId = setVideoId, movedSetVideoIdSuccessor = successorSetVideoId)),
                ),
            )
        }
    }

    suspend fun removePlaylistSong(
        client: YouTubeClient,
        playlistId: String,
        setVideoId: String,
        videoId: String,
    ) = executeMutation("removePlaylistSong") { requestSession ->
        httpClient.post("browse/edit_playlist") {
            ytClient(client, requestSession, setLogin = true)
            setBody(
                EditPlaylistBody(
                    client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                    playlistId.removePrefix("VL"),
                    listOf(Action.RemoveVideoAction(setVideoId = setVideoId, removedVideoId = videoId)),
                ),
            )
        }
    }

    suspend fun removePlaylistSongs(
        client: YouTubeClient,
        playlistId: String,
        songs: List<Pair<String, String>>,
    ) = executeMutation("removePlaylistSongs") { requestSession ->
        httpClient.post("browse/edit_playlist") {
            ytClient(client, requestSession, setLogin = true)
            setBody(
                EditPlaylistBody(
                    client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                    playlistId.removePrefix("VL"),
                    songs.map { (setVideoId, videoId) -> Action.RemoveVideoAction(setVideoId, videoId) },
                ),
            )
        }
    }

    suspend fun createPlaylist(
        client: YouTubeClient,
        title: String,
    ) = executeMutation("createPlaylist") { requestSession ->
        httpClient.post("playlist/create") {
            ytClient(client, requestSession, setLogin = true)
            setBody(
                CreatePlaylistBody(
                    client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                    title,
                    "PRIVATE",
                ),
            )
        }
    }

    suspend fun renamePlaylist(
        client: YouTubeClient,
        playlistId: String,
        title: String,
    ) = executeMutation("renamePlaylist") { requestSession ->
        httpClient.post("browse/edit_playlist") {
            ytClient(client, requestSession, setLogin = true)
            setBody(
                EditPlaylistBody(
                    client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                    playlistId.removePrefix("VL"),
                    listOf(Action.RenamePlaylistAction(title)),
                ),
            )
        }
    }

    suspend fun setPlaylistDescription(
        client: YouTubeClient,
        playlistId: String,
        description: String,
    ) = executeMutation("setPlaylistDescription") { requestSession ->
        httpClient.post("browse/edit_playlist") {
            ytClient(client, requestSession, setLogin = true)
            setBody(
                EditPlaylistBody(
                    client.toContext(requestSession.locale, requestSession.visitorData, requestSession.dataSyncId),
                    playlistId.removePrefix("VL"),
                    listOf(Action.SetPlaylistDescriptionAction(description)),
                ),
            )
        }
    }

    suspend fun deletePlaylist(
        client: YouTubeClient,
        playlistId: String,
    ) = executeMutation("deletePlaylist") { requestSession ->
        httpClient.post("playlist/delete") {
            ytClient(client, requestSession, setLogin = true)
            setBody(
                PlaylistDeleteBody(
                    context =
                        client.toContext(
                            requestSession.locale,
                            requestSession.visitorData,
                            requestSession.dataSyncId,
                        ),
                    playlistId = playlistId.removePrefix("VL"),
                ),
            )
        }
    }

    suspend fun fetchFreshVisitorData(): String? = fetchFreshVisitorData(sessionSnapshot(), forceRefresh = true)

    suspend fun fetchFreshVisitorData(
        requestSession: SessionSnapshot,
        forceRefresh: Boolean = false,
    ): String? {
        val deferred =
            visitorDataFetchMutex.withLock {
                val currentSession = session.load()
                if (!forceRefresh || requestSession != currentSession) {
                    currentSession.visitorData
                        ?.takeIf { visitorData ->
                            visitorData.isNotBlank() && requestSession.copy(visitorData = visitorData) == currentSession
                        }?.let { visitorData ->
                            return@withLock CompletableDeferred<String?>().also { it.complete(visitorData) }
                        }
                }

                val sessionIdentity = requestSession.copy(visitorData = null)
                visitorDataFlight
                    ?.takeIf { it.sessionIdentity == sessionIdentity }
                    ?.result
                    ?: CompletableDeferred<String?>().also { result ->
                        visitorDataFlight = VisitorDataFlight(sessionIdentity, result)
                        visitorDataScope.launch {
                            try {
                                result.complete(fetchFreshVisitorDataNetwork(requestSession))
                            } catch (e: Throwable) {
                                result.completeExceptionally(e)
                            } finally {
                                withContext(NonCancellable) {
                                    visitorDataFetchMutex.withLock {
                                        if (visitorDataFlight?.result === result) visitorDataFlight = null
                                    }
                                }
                            }
                        }
                    }
            }
        return deferred.await()
    }

    private suspend fun fetchFreshVisitorDataNetwork(requestSession: SessionSnapshot): String? =
        try {
            val startTime = Clock.System.now().toEpochMilliseconds()
            logger.d(TAG, "fetchFreshVisitorData start")
            val serviceWorkerData =
                try {
                    val response =
                        executeRequest(operation = "fetchFreshVisitorData", requireSuccess = false) {
                            httpClient.get(VISITOR_DATA_URL) {
                                header("User-Agent", YouTubeClient.USER_AGENT_WEB)
                                header(HttpHeaders.Accept, "application/json,text/plain,*/*")
                                header(
                                    HttpHeaders.AcceptLanguage,
                                    "${requestSession.locale.hl}-${requestSession.locale.gl},${requestSession.locale.hl};q=0.9",
                                )
                            }
                        }
                    if (response.status.value in 200..299) {
                        parseServiceWorkerVisitorData(response.bodyAsText())
                    } else {
                        response.bodyAsChannel().cancel(null)
                        null
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    logger.d(TAG, "service-worker visitor data unavailable: ${error.message}")
                    null
                }
            val data =
                serviceWorkerData
                    ?: fetchHomepageVisitorData(requestSession)
            if (!data.isNullOrBlank()) {
                publishSession(requestSession, requestSession.copy(visitorData = data))
            }
            val elapsed = Clock.System.now().toEpochMilliseconds() - startTime
            logger.d(
                TAG,
                "fetchFreshVisitorData success hasVisitorData=${!data.isNullOrBlank()} source=${if (serviceWorkerData != null) "service-worker" else "homepage"} elapsed=${elapsed}ms",
            )
            data
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.w(TAG, "fetchFreshVisitorData failed: ${e.message}")
            null
        }

    private suspend fun fetchHomepageVisitorData(requestSession: SessionSnapshot): String? {
        val response =
            executeRequest(operation = "fetchFreshVisitorData", requireSuccess = false) {
                httpClient.get(ORIGIN_MUSIC) {
                    header("User-Agent", YouTubeClient.USER_AGENT_WEB)
                    header(HttpHeaders.Accept, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    header(
                        HttpHeaders.AcceptLanguage,
                        "${requestSession.locale.hl}-${requestSession.locale.gl},${requestSession.locale.hl};q=0.9",
                    )
                }
            }
        if (response.status.value !in 200..299) return null
        return Regex(""""(?:VISITOR_DATA|visitorData)"\s*:\s*"([^"]+)"""")
            .find(response.bodyAsText())
            ?.groupValues
            ?.get(1)
    }

    private fun parseServiceWorkerVisitorData(responseText: String): String? =
        runCatching {
            Json
                .parseToJsonElement(responseText.substringAfter('\n').trimStart())
                .jsonArray[0]
                .jsonArray[2]
                .jsonArray[0]
                .jsonArray[0]
                .jsonArray[13]
                .jsonPrimitive
                .contentOrNull
                ?.takeIf { it.isNotBlank() }
        }.getOrNull()
}

class InnerTubeHttpException(
    val operation: String,
    val status: HttpStatusCode,
) : IllegalStateException("$operation failed with HTTP ${status.value}")

private fun systemYouTubeLocale(): YouTubeLocale {
    val tag = Locale.getDefault().toLanguageTag()
    val parts = tag.split("-")
    val hl = parts.getOrElse(0) { "" }
    val gl = parts.getOrElse(1) { "" }.uppercase()
    return YouTubeLocale(gl = gl, hl = hl)
}

private fun injectPrefCookie(
    cookie: String?,
    hl: String,
    gl: String,
): String {
    if (cookie.isNullOrBlank()) return "PREF=hl=$hl&gl=$gl"
    val parts = cookie.split(";").map { it.trim() }.filter { it.isNotEmpty() }
    val prefParts = mutableListOf<String>()
    val otherParts = mutableListOf<String>()
    var foundPref = false
    for (part in parts) {
        if (part.startsWith("PREF=", ignoreCase = true)) {
            foundPref = true
            val prefValue = part.substringAfter("=")
            prefValue.split("&").filterTo(prefParts) { !it.startsWith("hl=") && !it.startsWith("gl=") }
        } else {
            otherParts.add(part)
        }
    }
    prefParts.add(0, "hl=$hl")
    prefParts.add(1, "gl=$gl")
    val newPref = "PREF=${prefParts.joinToString("&")}"
    return (otherParts + newPref).joinToString("; ")
}
