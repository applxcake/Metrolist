package com.metrolist.shared.youtube.innertube

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.PlayerConfig
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.extraction.strategy.PlaybackClientCatalog
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.models.response.PlayerResponse
import com.metrolist.shared.network.createHttpClient
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.MetrolistPlayerConfigRepository
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.lang.reflect.Modifier
import java.util.Base64
import java.util.Properties
import kotlin.test.fail
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

internal object LiveInnerTubeSuite {
    const val NORMAL_VIDEO_ID = "6LEs1yKXnb8"
    const val SEARCH_QUERY = "Never Gonna Give You Up"

    private const val CLIENT_TEST_FLAG = "runLiveInnerTubeClientTests"
    private const val CLIENT_TEST_ENV = "RUN_LIVE_INNERTUBE_CLIENT_TESTS"
    private const val BENCHMARK_FLAG = "runLiveInnerTubeClientBenchmarks"
    private const val BENCHMARK_ENV = "RUN_LIVE_INNERTUBE_CLIENT_BENCHMARKS"
    private const val SIGNED_OUT_MATRIX_FLAG = "runLiveSignedOutPlaybackMatrix"
    private const val SIGNED_OUT_MATRIX_ENV = "RUN_LIVE_SIGNED_OUT_PLAYBACK_MATRIX"
    private const val PLAYBACK_MATRIX_FLAG = "runLiveInnerTubePlaybackMatrix"
    private const val PLAYBACK_MATRIX_ENV = "RUN_LIVE_INNERTUBE_PLAYBACK_MATRIX"
    private const val TOKEN_PROPERTY = "innerTubeTokenBase64"
    private const val TOKEN_ENV = "INNERTUBE_TOKEN_BASE64"
    private const val METROLIST_TOKEN_ENV = "METROLIST_INNERTUBE_TOKEN_BASE64"
    private const val TOKEN_FILE_PROPERTY = "innerTubeTokenFile"
    private const val TOKEN_FILE_ENV = "INNERTUBE_TOKEN_FILE"
    private const val DESKTOP_SESSION_ENV = "INNERTUBE_USE_DESKTOP_SESSION"
    private const val DESKTOP_SESSION_PROPERTY = "innerTubeUseDesktopSession"
    private const val TOKEN_FILE = "innertube_cookie.txt"
    private const val MAX_TOKEN_FILE_BYTES = 1L * 1024L * 1024L
    private const val SIGNED_OUT_FLAG = "innerTubeSignedOut"
    private const val SIGNED_OUT_ENV = "INNERTUBE_SIGNED_OUT"
    private const val MIN_STREAM_DELAY_SECONDS = 10L
    private const val MIN_GROUP_DELAY_SECONDS = 20L
    private const val MIN_PLAYBACK_CASE_DELAY_SECONDS = 20L
    private const val FINAL_STREAM_PROBE_TIMEOUT_MS = 15_000L
    private const val FINAL_STREAM_PROBE_CHUNK_BYTES = 262_144L
    private const val FINAL_STREAM_PROBE_TARGET_BYTES = 2_097_152L

    private val json = Json { ignoreUnknownKeys = true }

    data class ClientCase(
        val propertyName: String,
        val client: YouTubeClient,
    ) {
        val displayName: String =
            buildString {
                append(propertyName)
                append(" (")
                append(client.friendlyName ?: client.clientName)
                append(' ')
                append(client.clientVersion)
                append(')')
            }
    }

    data class DecodedInnerTubeToken(
        val cookie: String,
        val visitorData: String,
        val dataSyncId: String,
        val authUser: String,
    )

    data class ContentTypeCase(
        val name: String,
        val hints: ContentHints,
        val streams: List<StreamCase>,
    )

    data class StreamCase(
        val typeName: String,
        val ordinal: Int,
        val videoId: String,
        val url: String,
        val hints: ContentHints,
    ) {
        val displayName: String = "$typeName#$ordinal"
    }

    data class PlayerProbeResult(
        val case: ClientCase,
        val stream: StreamCase,
        val httpStatus: Int,
        val elapsedMs: Long,
        val playabilityStatus: String?,
        val playabilityReason: String?,
        val hasStreamingData: Boolean,
        val formatCount: Int,
        val audioFormatCount: Int,
        val directAudioUrlCount: Int,
        val cipherAudioCount: Int,
        val processedAudioUrlCount: Int,
        val finalStreamHttpStatus: Int? = null,
        val iteration: Int? = null,
        val requestError: String? = null,
        val decodeError: String? = null,
        val finalStreamError: String? = null,
    ) {
        val targetLabel: String =
            buildString {
                append(case.propertyName)
                append(' ')
                append(stream.displayName)
                append(' ')
                append(stream.videoId)
                iteration?.let { append(" iteration=$it") }
            }

        fun validationFailure(): String? =
            when {
                requestError != null -> {
                    "$targetLabel: request failed: $requestError"
                }

                httpStatus !in 200..299 -> {
                    "$targetLabel: HTTP $httpStatus"
                }

                decodeError != null -> {
                    "$targetLabel: failed to decode PlayerResponse: $decodeError"
                }

                playabilityStatus != "OK" -> {
                    "$targetLabel: playability=$playabilityStatus reason=${playabilityReason.orEmpty()}"
                }

                !hasStreamingData -> {
                    "$targetLabel: missing streamingData"
                }

                audioFormatCount == 0 -> {
                    "$targetLabel: no audio formats in $formatCount formats"
                }

                directAudioUrlCount == 0 && cipherAudioCount == 0 -> {
                    "$targetLabel: audio formats have neither direct URLs nor cipher payloads"
                }

                processedAudioUrlCount == 0 -> {
                    "$targetLabel: audio formats did not produce any final URLs after cipher processing"
                }

                finalStreamError != null -> {
                    "$targetLabel: final stream probe failed: $finalStreamError"
                }

                finalStreamHttpStatus !in 200..299 -> {
                    "$targetLabel: final stream HTTP ${finalStreamHttpStatus ?: 0}"
                }

                else -> {
                    null
                }
            }
    }

    private data class FinalStreamProbe(
        val httpStatus: Int?,
        val error: String?,
    )

    val contentTypes: List<ContentTypeCase> =
        listOf(
            contentType(
                name = "normal",
                hints = ContentHints(),
                urls =
                    listOf(
                        "https://music.youtube.com/watch?v=6LEs1yKXnb8",
                        "https://music.youtube.com/watch?v=PeOutAG5wwE",
                    ),
            ),
            contentType(
                name = "explicit",
                hints = ContentHints(isExplicit = true),
                urls =
                    listOf(
                        "https://music.youtube.com/watch?v=5QBLlknVo7E",
                        "https://music.youtube.com/watch?v=lENt7-t8I-I",
                    ),
            ),
            contentType(
                name = "kids",
                hints = ContentHints(isKidsContent = true),
                urls =
                    listOf(
                        "https://music.youtube.com/watch?v=1-iKwZKc7Ok",
                        "https://music.youtube.com/watch?v=zySaOMmL34Y",
                    ),
            ),
        )

    val streamCases: List<StreamCase> = contentTypes.flatMap { it.streams }

    fun liveClientTestsEnabled(): Boolean = flagEnabled(CLIENT_TEST_FLAG, CLIENT_TEST_ENV)

    fun liveBenchmarksEnabled(): Boolean = flagEnabled(BENCHMARK_FLAG, BENCHMARK_ENV)

    fun signedOutPlaybackMatrixEnabled(): Boolean = flagEnabled(SIGNED_OUT_MATRIX_FLAG, SIGNED_OUT_MATRIX_ENV)

    fun playbackMatrixEnabled(): Boolean = flagEnabled(PLAYBACK_MATRIX_FLAG, PLAYBACK_MATRIX_ENV)

    fun failOnClientFailures(): Boolean = flagEnabled("failLiveInnerTubeClientFailures", "FAIL_LIVE_INNERTUBE_CLIENT_FAILURES")

    fun streamDelayMs(): Long =
        configuredDelayMs(
            propertyName = "innerTubeStreamDelaySeconds",
            envName = "INNERTUBE_STREAM_DELAY_SECONDS",
            minSeconds = MIN_STREAM_DELAY_SECONDS,
        )

    fun groupDelayMs(): Long =
        configuredDelayMs(
            propertyName = "innerTubeGroupDelaySeconds",
            envName = "INNERTUBE_GROUP_DELAY_SECONDS",
            minSeconds = MIN_GROUP_DELAY_SECONDS,
        )

    fun playbackCaseDelayMs(): Long =
        configuredDelayMs(
            propertyName = "innerTubePlaybackCaseDelaySeconds",
            envName = "INNERTUBE_PLAYBACK_CASE_DELAY_SECONDS",
            minSeconds = MIN_PLAYBACK_CASE_DELAY_SECONDS,
        )

    fun benchmarkIterations(): Int =
        firstNonBlank(
            System.getProperty("innerTubeBenchmarkIterations"),
            System.getenv("INNERTUBE_BENCHMARK_ITERATIONS"),
            readLocalProperty("innerTubeBenchmarkIterations"),
            readLocalProperty("INNERTUBE_BENCHMARK_ITERATIONS"),
        )?.toIntOrNull()?.coerceIn(1, 20) ?: 3

    fun benchmarkReportDir(): File =
        firstNonBlank(
            System.getProperty("liveInnerTubeBenchmarkReportDir"),
            readLocalProperty("liveInnerTubeBenchmarkReportDir"),
        )?.let(::File) ?: File("build/reports/live-innertube")

    fun allYouTubeClients(): List<ClientCase> {
        val companion = YouTubeClient.Companion
        return companion::class.java.methods
            .asSequence()
            .filter { method ->
                Modifier.isPublic(method.modifiers) &&
                    method.parameterCount == 0 &&
                    method.returnType == YouTubeClient::class.java &&
                    method.name.startsWith("get")
            }.map { method ->
                val propertyName = method.name.removePrefix("get")
                ClientCase(propertyName, method.invoke(companion) as YouTubeClient)
            }.sortedBy { it.propertyName }
            .toList()
    }

    fun liveYouTubeClients(sabrOnly: Boolean = false): List<ClientCase> {
        val clients = PlaybackClientCatalog.options.map { ClientCase(it.id, it.client) }
        val filter = liveClientFilterIds()
        val selected =
            clients
                .filter { filter.isEmpty() || it.propertyName.uppercase() in filter }
                .filter { it.client.useSabr == sabrOnly }
        require(selected.isNotEmpty()) {
            if (sabrOnly) "The client filter selected no SABR clients" else "The client filter selected no direct clients"
        }
        return selected
    }

    fun liveClientFilterIds(): Set<String> {
        val filter =
            firstNonBlank(
                System.getProperty("innerTubeClientFilter"),
                System.getenv("INNERTUBE_CLIENT_FILTER"),
                readLocalProperty("innerTubeClientFilter"),
                readLocalProperty("INNERTUBE_CLIENT_FILTER"),
            )?.split(',')
                ?.map { it.trim().uppercase() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                .orEmpty()
        val knownNames = PlaybackClientCatalog.options.map { it.id.uppercase() }.toSet()
        val unknownNames = filter - knownNames
        require(unknownNames.isEmpty()) { "Unknown InnerTube client filter: ${unknownNames.sorted().joinToString()}" }
        return filter
    }

    fun liveContentTypes(): List<ContentTypeCase> {
        val typeFilter =
            firstNonBlank(
                System.getProperty("innerTubeContentTypeFilter"),
                System.getenv("INNERTUBE_CONTENT_TYPE_FILTER"),
                readLocalProperty("innerTubeContentTypeFilter"),
                readLocalProperty("INNERTUBE_CONTENT_TYPE_FILTER"),
            )?.split(',')
                ?.map { it.trim().lowercase() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                .orEmpty()
        val knownTypes = contentTypes.map { it.name }.toSet()
        val unknownTypes = typeFilter - knownTypes
        require(unknownTypes.isEmpty()) { "Unknown InnerTube content type filter: ${unknownTypes.sorted().joinToString()}" }

        val ordinalFilter =
            firstNonBlank(
                System.getProperty("innerTubeStreamOrdinalFilter"),
                System.getenv("INNERTUBE_STREAM_ORDINAL_FILTER"),
                readLocalProperty("innerTubeStreamOrdinalFilter"),
                readLocalProperty("INNERTUBE_STREAM_ORDINAL_FILTER"),
            )?.split(',')
                ?.map { value ->
                    value.trim().toIntOrNull()
                        ?: error("Invalid InnerTube stream ordinal filter: $value")
                }?.toSet()
                .orEmpty()

        val selected =
            contentTypes
                .filter { typeFilter.isEmpty() || it.name in typeFilter }
                .map { contentType ->
                    contentType.copy(
                        streams = contentType.streams.filter { ordinalFilter.isEmpty() || it.ordinal in ordinalFilter },
                    )
                }.filter { it.streams.isNotEmpty() }
        require(selected.isNotEmpty()) { "InnerTube content/stream filters selected no streams." }
        return selected
    }

    fun playbackStreamCases(): List<StreamCase> {
        val configuredUrls =
            firstNonBlank(
                System.getProperty("innerTubePlaybackUrls"),
                System.getenv("INNERTUBE_PLAYBACK_URLS"),
                readLocalProperty("innerTubePlaybackUrls"),
                readLocalProperty("INNERTUBE_PLAYBACK_URLS"),
            )?.split(',')
                ?.map(String::trim)
                ?.filter(String::isNotEmpty)
        val defaults = contentTypes.map { it.streams.first().url }
        val urls = configuredUrls ?: defaults
        require(urls.size == 3) {
            "The playback matrix requires exactly three comma-separated YouTube URLs; received ${urls.size}."
        }
        val streams =
            urls.mapIndexed { index, url ->
                val parsed = runCatching { Url(url) }.getOrElse { error("Invalid playback URL #${index + 1}") }
                val host = parsed.host.lowercase()
                require(
                    parsed.protocol == URLProtocol.HTTPS &&
                        (host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")),
                ) { "Playback URL #${index + 1} must be an HTTPS YouTube URL." }
                val videoId =
                    if (host == "youtu.be") {
                        parsed.encodedPath.trim('/').substringBefore('/')
                    } else {
                        parsed.parameters["v"].orEmpty()
                    }
                require(videoId.matches(Regex("[A-Za-z0-9_-]{11}"))) {
                    "Playback URL #${index + 1} does not contain a valid YouTube video ID."
                }
                val contentType = contentTypes[index]
                StreamCase(
                    typeName = contentType.name,
                    ordinal = index + 1,
                    videoId = videoId,
                    url = url,
                    hints = contentType.hints,
                )
            }
        require(streams.map(StreamCase::videoId).distinct().size == streams.size) {
            "The playback matrix requires three distinct YouTube videos."
        }
        val ordinalFilter =
            firstNonBlank(
                System.getProperty("innerTubePlaybackStreamOrdinalFilter"),
                System.getenv("INNERTUBE_PLAYBACK_STREAM_ORDINAL_FILTER"),
            )?.split(',')
                ?.map { value ->
                    value.trim().toIntOrNull()
                        ?: error("Invalid InnerTube playback stream ordinal filter: $value")
                }?.toSet()
                .orEmpty()
        require(ordinalFilter.all { it in 1..streams.size }) {
            "InnerTube playback stream ordinals must be between 1 and ${streams.size}."
        }
        return streams.filter { ordinalFilter.isEmpty() || it.ordinal in ordinalFilter }
    }

    fun playbackClientFilterIds(): Set<String> {
        val filter =
            firstNonBlank(
                System.getProperty("innerTubePlaybackClientFilter"),
                System.getenv("INNERTUBE_PLAYBACK_CLIENT_FILTER"),
                readLocalProperty("innerTubePlaybackClientFilter"),
                readLocalProperty("INNERTUBE_PLAYBACK_CLIENT_FILTER"),
            )?.split(',')
                ?.map { it.trim().uppercase() }
                ?.filter(String::isNotEmpty)
                ?.toSet()
                .orEmpty()
        val knownNames = PlaybackClientCatalog.options.map { it.id.uppercase() }.toSet()
        val unknownNames = filter - knownNames
        require(unknownNames.isEmpty()) {
            "Unknown InnerTube playback client filter: ${unknownNames.sorted().joinToString()}"
        }
        return filter
    }

    fun createConfiguredInnerTube(httpClient: HttpClient): InnerTube {
        if (signedOutMode()) return InnerTube(httpClient)
        return createConfiguredInnerTube(httpClient, requireToken())
    }

    fun createConfiguredInnerTube(
        httpClient: HttpClient,
        token: DecodedInnerTubeToken,
    ): InnerTube =
        if (signedOutMode()) {
            InnerTube(httpClient)
        } else {
            InnerTube(httpClient).also { applyToken(it, token) }
        }

    fun signedOutMode(): Boolean = flagEnabled(SIGNED_OUT_FLAG, SIGNED_OUT_ENV)

    fun applyToken(
        innerTube: InnerTube,
        token: DecodedInnerTubeToken,
    ) {
        innerTube.cookie = token.cookie
        innerTube.visitorData = token.visitorData.takeIf { it.isNotBlank() }
        innerTube.dataSyncId = token.dataSyncId.takeIf { it.isNotBlank() }
        innerTube.authUser = token.authUser
        innerTube.useLoginForBrowse = true
    }

    fun requireToken(): DecodedInnerTubeToken {
        val tokenText =
            readTokenText()
                ?: fail(
                    "Live InnerTube client tests require a base64 app token. Set $TOKEN_ENV in the environment, " +
                        "local.properties, or $TOKEN_FILE.",
                )
        val decoded = decodeTokenText(tokenText)
        val token = parseDecodedToken(decoded)
        if (token.cookie.isBlank()) {
            fail("Decoded InnerTube token did not contain an INNERTUBE COOKIE section.")
        }
        val cookieMap = parseCookieString(token.cookie)
        val hasSapisid =
            cookieMap.containsKey("SAPISID") ||
                cookieMap.containsKey("__Secure-3PAPISID") ||
                cookieMap.containsKey("__Secure-1PAPISID")
        if (!hasSapisid) {
            fail("InnerTube token cookie must include SAPISID or a __Secure-*PAPISID cookie for authenticated client tests.")
        }
        return token
    }

    suspend fun fetchPlayerConfig(
        httpClient: HttpClient,
        innerTube: InnerTube,
        videoId: String = NORMAL_VIDEO_ID,
        signedOut: Boolean = signedOutMode(),
    ): PlayerConfig {
        val configParser =
            YtConfigParserImpl(
                httpClient,
                innerTube,
                RemotePlayerConfigStore(httpClient, MetrolistPlayerConfigRepository),
            )
        val config = configParser.fetchConfig(videoId, useLoginCookies = !signedOut)
        if (!config.visitorData.isNullOrBlank()) {
            innerTube.visitorData = config.visitorData
        }
        return config
    }

    suspend fun fetchEmbeddedPlayerConfig(
        httpClient: HttpClient,
        innerTube: InnerTube,
        videoId: String,
        signedOut: Boolean = signedOutMode(),
    ): PlayerConfig {
        val configParser =
            YtConfigParserImpl(
                httpClient,
                innerTube,
                RemotePlayerConfigStore(httpClient, MetrolistPlayerConfigRepository),
            )
        val config = configParser.fetchEmbeddedConfig(videoId, useLoginCookies = !signedOut)
        if (!config.visitorData.isNullOrBlank()) {
            innerTube.visitorData = config.visitorData
        }
        return config
    }

    suspend fun probePlayer(
        innerTube: InnerTube,
        case: ClientCase,
        playerConfig: PlayerConfig,
        stream: StreamCase,
        cipherService: YouTubeCipherService,
        iteration: Int? = null,
        timeoutMs: Long = 45_000L,
    ): PlayerProbeResult =
        withTimeout(timeoutMs.milliseconds) {
            log(
                "START client=${case.displayName} type=${stream.typeName} stream=${stream.ordinal}/2 " +
                    "videoId=${stream.videoId} hints=${stream.hints} iteration=${iteration ?: 1}",
            )
            val start = Clock.System.now().toEpochMilliseconds()
            val httpResponse =
                try {
                    innerTube.player(
                        client = case.client,
                        videoId = stream.videoId,
                        signatureTimestamp = playerConfig.signatureTimestamp,
                    )
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    val elapsed = Clock.System.now().toEpochMilliseconds() - start
                    val result =
                        PlayerProbeResult(
                            case = case,
                            stream = stream,
                            httpStatus = 0,
                            elapsedMs = elapsed,
                            playabilityStatus = null,
                            playabilityReason = null,
                            hasStreamingData = false,
                            formatCount = 0,
                            audioFormatCount = 0,
                            directAudioUrlCount = 0,
                            cipherAudioCount = 0,
                            processedAudioUrlCount = 0,
                            iteration = iteration,
                            requestError = error::class.simpleName,
                        )
                    logProbeResult(result)
                    return@withTimeout result
                }
            val body = httpResponse.bodyAsTextLimitedForLive()
            val elapsed = Clock.System.now().toEpochMilliseconds() - start
            if (httpResponse.status.value !in 200..299) {
                val result =
                    PlayerProbeResult(
                        case = case,
                        stream = stream,
                        httpStatus = httpResponse.status.value,
                        elapsedMs = elapsed,
                        playabilityStatus = "HTTP_${httpResponse.status.value}",
                        playabilityReason = parseErrorMessage(body),
                        hasStreamingData = false,
                        formatCount = 0,
                        audioFormatCount = 0,
                        directAudioUrlCount = 0,
                        cipherAudioCount = 0,
                        processedAudioUrlCount = 0,
                        iteration = iteration,
                    )
                logProbeResult(result)
                return@withTimeout result
            }
            val response =
                runCatching { json.decodeFromString<PlayerResponse>(body) }.getOrElse { error ->
                    val result =
                        PlayerProbeResult(
                            case = case,
                            stream = stream,
                            httpStatus = httpResponse.status.value,
                            elapsedMs = elapsed,
                            playabilityStatus = null,
                            playabilityReason = null,
                            hasStreamingData = false,
                            formatCount = 0,
                            audioFormatCount = 0,
                            directAudioUrlCount = 0,
                            cipherAudioCount = 0,
                            processedAudioUrlCount = 0,
                            iteration = iteration,
                            decodeError = error::class.simpleName,
                        )
                    logProbeResult(result)
                    return@withTimeout result
                }
            val formats = (response.streamingData?.formats ?: emptyList()) + response.streamingData?.adaptiveFormats.orEmpty()
            val audioFormats = formats.filter { it.isAudio }
            val processedAudioFormats =
                try {
                    cipherService.processFormats(playerConfig.playerUrl, audioFormats)
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    emptyList()
                }
            val processedAudioUrlCount = processedAudioFormats.count { !it.url.isNullOrBlank() }
            val finalProbe =
                if (response.playabilityStatus.status == "OK" && processedAudioUrlCount > 0) {
                    probeFinalStreamUrl(innerTube.httpClient, case.client, processedAudioFormats)
                } else {
                    FinalStreamProbe(httpStatus = null, error = null)
                }
            val result =
                PlayerProbeResult(
                    case = case,
                    stream = stream,
                    httpStatus = httpResponse.status.value,
                    elapsedMs = elapsed,
                    playabilityStatus = response.playabilityStatus.status,
                    playabilityReason = response.playabilityStatus.reason,
                    hasStreamingData = response.streamingData != null,
                    formatCount = formats.size,
                    audioFormatCount = audioFormats.size,
                    directAudioUrlCount = audioFormats.count { !it.url.isNullOrBlank() },
                    cipherAudioCount = audioFormats.count { !it.signatureCipher.isNullOrBlank() || !it.cipher.isNullOrBlank() },
                    processedAudioUrlCount = processedAudioUrlCount,
                    finalStreamHttpStatus = finalProbe.httpStatus,
                    iteration = iteration,
                    finalStreamError = finalProbe.error,
                )
            logProbeResult(result)
            result
        }

    fun failedProbeResult(
        case: ClientCase,
        stream: StreamCase,
        error: Throwable,
        iteration: Int? = null,
    ): PlayerProbeResult =
        PlayerProbeResult(
            case = case,
            stream = stream,
            httpStatus = 0,
            elapsedMs = 0,
            playabilityStatus = null,
            playabilityReason = null,
            hasStreamingData = false,
            formatCount = 0,
            audioFormatCount = 0,
            directAudioUrlCount = 0,
            cipherAudioCount = 0,
            processedAudioUrlCount = 0,
            iteration = iteration,
            requestError = error::class.simpleName,
        ).also(::logProbeResult)

    fun log(message: String) {
        val color =
            when {
                message.contains("CAPABILITY", ignoreCase = true) -> ANSI_YELLOW

                FAILURE_LOG_PATTERN.containsMatchIn(message) -> ANSI_RED

                message.contains("PASS", ignoreCase = true) || message.contains("complete", ignoreCase = true) -> ANSI_GREEN

                message.contains("PAUSE", ignoreCase = true) ||
                    message.contains("SKIP", ignoreCase = true) -> ANSI_YELLOW

                message.contains("CLIENT", ignoreCase = true) ||
                    message.contains("SESSION", ignoreCase = true) ||
                    message.contains("START", ignoreCase = true) ||
                    message.contains("TYPE", ignoreCase = true) -> ANSI_CYAN

                else -> ANSI_DEFAULT
            }
        val colorsEnabled = System.getenv("NO_COLOR") == null
        if (colorsEnabled) {
            println(
                "$ANSI_DIM[${Clock.System.now()}]$ANSI_RESET " +
                    "$ANSI_BLUE[live-innertube]$ANSI_RESET $color$message$ANSI_RESET",
            )
        } else {
            println("[${Clock.System.now()}] [live-innertube] $message")
        }
        System.out.flush()
    }

    suspend fun pauseBetweenStreams(reason: String) {
        pause("stream", streamDelayMs(), reason)
    }

    suspend fun pauseBetweenGroups(reason: String) {
        pause("group", groupDelayMs(), reason)
    }

    suspend fun pauseBetweenPlaybackCases(reason: String) {
        pause("playback case", playbackCaseDelayMs(), reason)
    }

    fun probeTable(results: List<PlayerProbeResult>): String =
        buildString {
            appendLine(
                "| Type | Stream | Video | Client | Iteration | HTTP | Status | Audio | Direct | Cipher | Final URLs | GVS | Time | Failure |",
            )
            appendLine("|---|---:|---|---|---:|---:|---|---:|---:|---:|---:|---:|---:|---|")
            results.forEach { result ->
                appendLine(
                    "| ${result.stream.typeName} | ${result.stream.ordinal} | ${result.stream.videoId} | ${result.case.propertyName} | " +
                        "${result.iteration ?: 1} | ${result.httpStatus} | " +
                        "${result.playabilityStatus ?: result.decodeError ?: result.requestError.orEmpty()} | " +
                        "${result.audioFormatCount} | ${result.directAudioUrlCount} | ${result.cipherAudioCount} | " +
                        "${result.processedAudioUrlCount} | ${result.finalStreamHttpStatus ?: 0} | ${result.elapsedMs}ms | " +
                        "${escapeTableCell(result.validationFailure().orEmpty())} |",
                )
            }
        }

    fun resultsMissingAnyUsableClient(
        results: List<PlayerProbeResult>,
        streams: List<StreamCase> = streamCases,
    ): List<StreamCase> =
        streams.filter { stream ->
            results.none { it.stream == stream && it.validationFailure() == null }
        }

    private fun flagEnabled(
        propertyName: String,
        envName: String,
    ): Boolean = System.getProperty(propertyName) == "true" || System.getenv(envName) == "true"

    private fun contentType(
        name: String,
        hints: ContentHints,
        urls: List<String>,
    ): ContentTypeCase =
        ContentTypeCase(
            name = name,
            hints = hints,
            streams =
                urls.mapIndexed { index, url ->
                    StreamCase(
                        typeName = name,
                        ordinal = index + 1,
                        videoId = url.substringAfter("watch?v=").substringBefore('&'),
                        url = url,
                        hints = hints,
                    )
                },
        )

    private suspend fun pause(
        kind: String,
        delayMs: Long,
        reason: String,
    ) {
        log("PAUSE ${delayMs / 1000}s between $kind probes before $reason")
        delay(delayMs.milliseconds)
    }

    private fun logProbeResult(result: PlayerProbeResult) {
        val failure = result.validationFailure()
        log(
            "DONE client=${result.case.propertyName} type=${result.stream.typeName} stream=${result.stream.ordinal}/2 " +
                "videoId=${result.stream.videoId} http=${result.httpStatus} " +
                "status=${result.playabilityStatus ?: result.decodeError ?: result.requestError} " +
                "audio=${result.audioFormatCount} direct=${result.directAudioUrlCount} " +
                "cipher=${result.cipherAudioCount} finalUrls=${result.processedAudioUrlCount} " +
                "gvs=${result.finalStreamHttpStatus ?: result.finalStreamError ?: "none"} " +
                "elapsed=${result.elapsedMs}ms result=${if (failure == null) "usable" else "failed"}",
        )
        if (failure != null) log("FAILURE $failure")
    }

    private fun configuredDelayMs(
        propertyName: String,
        envName: String,
        minSeconds: Long,
    ): Long {
        val seconds =
            firstNonBlank(
                System.getProperty(propertyName),
                System.getenv(envName),
                readLocalProperty(propertyName),
                readLocalProperty(envName),
            )?.toLongOrNull()?.coerceIn(minSeconds, Long.MAX_VALUE / 1000L) ?: minSeconds
        return seconds * 1000L
    }

    private fun parseErrorMessage(body: String): String? =
        runCatching {
            json
                .parseToJsonElement(body)
                .jsonObject["error"]
                ?.jsonObject
                ?.get("message")
                ?.jsonPrimitive
                ?.contentOrNull
        }.getOrNull()

    private suspend fun probeFinalStreamUrl(
        httpClient: HttpClient,
        client: YouTubeClient,
        formats: List<PlayerResponse.StreamingData.Format>,
    ): FinalStreamProbe {
        val format =
            formats.firstOrNull { !it.url.isNullOrBlank() }
                ?: return FinalStreamProbe(httpStatus = null, error = "missing final URL")
        val url =
            format.url
                ?: return FinalStreamProbe(httpStatus = null, error = "missing final URL")
        val targetBytes =
            format.contentLength
                ?.takeIf { it > 0L }
                ?.coerceAtMost(FINAL_STREAM_PROBE_TARGET_BYTES)
                ?: FINAL_STREAM_PROBE_TARGET_BYTES
        var start = 0L
        var lastStatus: Int? = null
        return try {
            while (start < targetBytes) {
                val end = minOf(start + FINAL_STREAM_PROBE_CHUNK_BYTES - 1L, targetBytes - 1L)
                val response =
                    httpClient.get(url) {
                        header(HttpHeaders.UserAgent, client.userAgent)
                        header(HttpHeaders.Accept, "*/*")
                        header(HttpHeaders.AcceptLanguage, "en-US,en;q=0.9")
                        header("Range", "bytes=$start-$end")
                        applyPlaybackOriginHeaders(client.clientName)
                        timeout {
                            requestTimeoutMillis = FINAL_STREAM_PROBE_TIMEOUT_MS
                            connectTimeoutMillis = FINAL_STREAM_PROBE_TIMEOUT_MS
                            socketTimeoutMillis = FINAL_STREAM_PROBE_TIMEOUT_MS
                        }
                    }
                response.bodyAsChannel().cancel(CancellationException("final stream probe complete"))
                lastStatus = response.status.value
                if (response.status.value !in 200..299) {
                    return FinalStreamProbe(
                        httpStatus = response.status.value,
                        error = "range bytes=$start-$end HTTP ${response.status.value}",
                    )
                }
                start = end + 1L
            }
            FinalStreamProbe(httpStatus = lastStatus, error = null)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            FinalStreamProbe(httpStatus = null, error = error::class.simpleName)
        }
    }

    private fun HttpRequestBuilder.applyPlaybackOriginHeaders(clientName: String) {
        when (clientName) {
            "WEB_REMIX" -> {
                header("Referer", "https://music.youtube.com/")
                header("Origin", "https://music.youtube.com")
            }

            "MWEB" -> {
                header("Referer", "https://m.youtube.com/")
                header("Origin", "https://m.youtube.com")
            }

            "WEB_EMBEDDED_PLAYER" -> {
                header("Referer", "https://www.youtube-nocookie.com/")
                header("Origin", "https://www.youtube-nocookie.com")
            }

            "WEB_CREATOR" -> {
                header("Referer", "https://studio.youtube.com/")
                header("Origin", "https://studio.youtube.com")
            }

            else -> {
                header("Referer", "https://www.youtube.com/")
                header("Origin", "https://www.youtube.com")
            }
        }
    }

    private fun escapeTableCell(value: String): String = value.replace("|", "\\|").replace("\n", " ")

    private fun readTokenText(): String? =
        selectTokenText(
            useDesktopSession = flagEnabled(DESKTOP_SESSION_PROPERTY, DESKTOP_SESSION_ENV),
            desktopSessionToken = { readDesktopSettingsToken(Settings.shared) },
            fallbackToken = {
                firstNonBlank(
                    System.getProperty(TOKEN_PROPERTY),
                    System.getenv(TOKEN_ENV),
                    System.getenv(METROLIST_TOKEN_ENV),
                    readLocalProperty(TOKEN_PROPERTY),
                    readLocalProperty(TOKEN_ENV),
                    readLocalProperty(METROLIST_TOKEN_ENV),
                    readLocalTokenFile(),
                )
            },
        )

    internal fun selectTokenText(
        useDesktopSession: Boolean,
        desktopSessionToken: () -> String?,
        fallbackToken: () -> String?,
    ): String? =
        if (useDesktopSession) {
            desktopSessionToken()?.takeIf { it.isNotBlank() }
                ?: fail("INNERTUBE_USE_DESKTOP_SESSION=true but desktop session credentials are unavailable.")
        } else {
            fallbackToken()
        }

    private fun parseDecodedToken(decoded: String): DecodedInnerTubeToken {
        val cookie =
            section(decoded, "INNERTUBE COOKIE").ifBlank {
                decoded
                    .takeIf { it.contains("SAPISID=") || it.contains("__Secure-3PAPISID=") }
                    ?.let(::sanitizeCookie)
                    .orEmpty()
            }
        return DecodedInnerTubeToken(
            cookie = cookie,
            visitorData = section(decoded, "VISITOR DATA").trim().removePrefix("=").trim(),
            dataSyncId = sanitizeDataSyncId(section(decoded, "DATASYNC ID")),
            authUser = sanitizeAuthUser(section(decoded, "AUTH USER").ifBlank { section(decoded, "SESSION INDEX") }),
        )
    }

    private fun section(
        token: String,
        label: String,
    ): String =
        Regex(
            """\*\*\*${Regex.escape(label)}\*\*\*\s*=?\s*(.*?)(?=\r?\n\*\*\*|$)""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        ).find(token)?.groupValues?.getOrNull(1)?.trim().orEmpty()

    private fun sanitizeCookie(cookie: String): String =
        cookie
            .filterNot { it.isISOControl() }
            .trim()
            .removePrefix("Cookie:")
            .removePrefix("cookie:")
            .trim()
            .removeSuffix(";")
            .trim()

    private fun sanitizeDataSyncId(dataSyncId: String): String =
        dataSyncId
            .trim()
            .substringBefore("||")
            .ifBlank { dataSyncId.trim().substringAfter("||", "").trim() }

    private fun sanitizeAuthUser(authUser: String): String = authUser.filter { it.isDigit() }.ifBlank { "0" }

    private fun decodeTokenText(value: String): String {
        decodeBase64OrNull(value)?.let { return it }
        val raw = value.trim()
        if (raw.contains("PAPISID=") || raw.contains("***INNERTUBE COOKIE***", ignoreCase = true)) return raw
        fail("$TOKEN_ENV is not valid base64 and $TOKEN_FILE did not contain a recognizable InnerTube token.")
    }

    private fun decodeBase64OrNull(value: String): String? {
        val compact = value.filterNot { it.isWhitespace() }
        val bytes =
            listOf(
                Base64.getDecoder(),
                Base64.getUrlDecoder(),
                Base64.getMimeDecoder(),
            ).firstNotNullOfOrNull { decoder ->
                runCatching { decoder.decode(compact) }.getOrNull()
            } ?: return null
        return bytes.toString(Charsets.UTF_8)
    }

    private fun readLocalTokenFile(): String? =
        listOfNotNull(
            firstNonBlank(System.getProperty(TOKEN_FILE_PROPERTY), System.getenv(TOKEN_FILE_ENV))?.let(::File),
            File(TOKEN_FILE),
            File("../$TOKEN_FILE"),
            File("../innertubex/$TOKEN_FILE"),
        ).firstOrNull { it.isFile && it.length() in 1..MAX_TOKEN_FILE_BYTES }
            ?.readText()
            ?.takeIf { it.isNotBlank() }

    internal fun readDesktopSettingsToken(settings: Settings): String? {
        val cookie = settings.innerTubeCookie.takeIf { it.isNotBlank() } ?: return null
        return listOf(
            "***INNERTUBE COOKIE***",
            cookie,
            "***VISITOR DATA***",
            settings.visitorData,
            "***DATASYNC ID***",
            settings.dataSyncId,
            "***AUTH USER***",
            settings.innerTubeAuthUser,
        ).joinToString("\n")
    }

    private fun readLocalProperty(name: String): String? {
        val files = listOf(File("local.properties"), File("../local.properties"))
        for (file in files) {
            if (!file.exists()) continue
            val properties = Properties()
            file.inputStream().use(properties::load)
            properties.getProperty(name)?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return null
    }

    private fun firstNonBlank(vararg values: String?): String? = values.firstOrNull { !it.isNullOrBlank() }?.trim()

    private const val ANSI_RESET = "\u001B[0m"
    private const val ANSI_DIM = "\u001B[2m"
    private const val ANSI_RED = "\u001B[31m"
    private const val ANSI_GREEN = "\u001B[32m"
    private const val ANSI_YELLOW = "\u001B[33m"
    private const val ANSI_BLUE = "\u001B[34m"
    private const val ANSI_CYAN = "\u001B[36m"
    private const val ANSI_DEFAULT = "\u001B[39m"
    private val FAILURE_LOG_PATTERN = Regex("\\b(?:fail|failure|error)\\b", RegexOption.IGNORE_CASE)
}

private fun parseCookieString(cookie: String): Map<String, String> =
    cookie
        .split(';')
        .mapNotNull { entry ->
            val separator = entry.indexOf('=')
            if (separator <= 0) return@mapNotNull null
            entry.substring(0, separator).trim() to entry.substring(separator + 1).trim()
        }.toMap()

internal suspend fun withLiveInnerTubeClient(block: suspend (HttpClient, InnerTube) -> Unit) {
    createHttpClient().use { httpClient ->
        block(httpClient, LiveInnerTubeSuite.createConfiguredInnerTube(httpClient))
    }
}

internal suspend fun withLiveInnerTubeClient(
    token: LiveInnerTubeSuite.DecodedInnerTubeToken,
    block: suspend (HttpClient, InnerTube) -> Unit,
) {
    createHttpClient().use { httpClient ->
        block(httpClient, LiveInnerTubeSuite.createConfiguredInnerTube(httpClient, token))
    }
}

internal suspend fun withSignedOutInnerTubeClient(block: suspend (HttpClient, InnerTube) -> Unit) {
    createHttpClient().use { httpClient ->
        block(httpClient, InnerTube(httpClient))
    }
}
