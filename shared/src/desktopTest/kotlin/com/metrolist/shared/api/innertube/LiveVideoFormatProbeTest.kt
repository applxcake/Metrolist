package com.metrolist.shared.api.innertube

import com.metrolist.shared.api.innertube.cipher.RemotePlayerConfigStore
import com.metrolist.shared.api.innertube.cipher.YouTubeCipherService
import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.api.innertube.models.response.PlayerResponse
import com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format
import com.metrolist.shared.network.createHttpClient
import com.metrolist.shared.youtube.extraction.YtConfigParserImpl
import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.extraction.models.PlayerConfig
import com.metrolist.shared.youtube.strategy.ContentAwareFallbackStrategy
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

/**
 * Live probe (opt-in) that verifies whether InnerTube player responses carry playable video
 * formats for music videos, using the same anonymous client set the app resolves for normal songs.
 *
 * Run with: ./gradlew :shared:desktopTest --tests com.metrolist.shared.api.innertube.LiveVideoFormatProbeTest -DrunLiveVideoFormatProbe=true
 */
class LiveVideoFormatProbeTest {
    companion object {
        private const val PROBE_FLAG = "runLiveVideoFormatProbe"
        private const val PROBE_ENV = "RUN_LIVE_VIDEO_FORMAT_PROBE"
        private const val PLAYER_TIMEOUT_MS = 45_000L
        private const val RANGE_PROBE_TIMEOUT_MS = 15_000L
        private const val RANGE_PROBE_CHUNK_BYTES = 262_144L
        private const val RANGE_PROBE_TARGET_BYTES = 1_048_576L
        private const val DELAY_BETWEEN_PROBES_MS = 2_000L
        private const val DELAY_BETWEEN_VIDEOS_MS = 5_000L
        private val VIDEO_IDS = listOf("6LEs1yKXnb8", "PeOutAG5wwE", "dQw4w9WgXcQ", "fHI8X4OXluQ")
        private val json = Json { ignoreUnknownKeys = true }
    }

    data class VideoProbeResult(
        val videoId: String,
        val clientName: String,
        val videoTitle: String? = null,
        val musicVideoType: String? = null,
        val httpStatus: Int = 0,
        val playabilityStatus: String? = null,
        val playabilityReason: String? = null,
        val requestError: String? = null,
        val decodeError: String? = null,
        val formatCount: Int = 0,
        val audioFormatCount: Int = 0,
        val videoFormatCount: Int = 0,
        val videoMimeCounts: String = "",
        val directVideoUrlCount: Int = 0,
        val cipherVideoCount: Int = 0,
        val processedVideoUrlCount: Int = 0,
        val bestVideoFormat: String? = null,
        val videoRangeProbeStatus: Int? = null,
        val videoRangeProbeError: String? = null,
        val elapsedMs: Long = 0,
    ) {
        val label: String
            get() = "video=$videoId client=$clientName"
    }

    @Test
    fun probeVideoFormatsAcrossDefaultClients() =
        runBlocking {
            if (!probeEnabled()) return@runBlocking

            createHttpClient().use { httpClient ->
                val innerTube = InnerTube(httpClient)
                val cipherService = YouTubeCipherService(httpClient)
                val configParser = YtConfigParserImpl(httpClient, innerTube, RemotePlayerConfigStore(httpClient))
                val clients = ContentAwareFallbackStrategy().resolveClients(ContentHints())
                log(
                    "video format probe start videos=${VIDEO_IDS.size} " +
                        "clients=${clients.joinToString { it.clientName }}",
                )

                val results = mutableListOf<VideoProbeResult>()
                var firstVideo = true
                for (videoId in VIDEO_IDS) {
                    if (!firstVideo) delay(DELAY_BETWEEN_VIDEOS_MS.milliseconds)
                    firstVideo = false
                    log("fetching player config videoId=$videoId")
                    val config =
                        runCatching { configParser.fetchConfig(videoId, useLoginCookies = false) }
                            .getOrElse { error ->
                                log("config fetch failed videoId=$videoId: ${error.message}")
                                continue
                            }
                    if (!config.visitorData.isNullOrBlank()) {
                        innerTube.visitorData = config.visitorData
                    }
                    log(
                        "config ready videoId=$videoId sts=${config.signatureTimestamp ?: "none"} " +
                            "playerJs=${config.playerUrl.take(72)}",
                    )

                    clients.forEach { client ->
                        delay(DELAY_BETWEEN_PROBES_MS.milliseconds)
                        val result =
                            runCatching { probeClient(httpClient, innerTube, cipherService, config, client, videoId) }
                                .getOrElse { error ->
                                    VideoProbeResult(
                                        videoId = videoId,
                                        clientName = client.clientName,
                                        requestError = error.message ?: error::class.simpleName,
                                    )
                                }
                        results += result
                        log(
                            "probe done ${result.label} http=${result.httpStatus} " +
                                "status=${result.playabilityStatus ?: result.requestError ?: result.decodeError} " +
                                "videoFormats=${result.videoFormatCount} " +
                                "directVideo=${result.directVideoUrlCount} cipherVideo=${result.cipherVideoCount} " +
                                "processedVideo=${result.processedVideoUrlCount} " +
                                "best=${result.bestVideoFormat ?: "none"} " +
                                "rangeHttp=${result.videoRangeProbeStatus ?: "n/a"} " +
                                "elapsed=${result.elapsedMs}ms",
                        )
                    }
                }

                println(buildReport(results))
                println(buildSummary(results))
            }
        }

    private suspend fun probeClient(
        httpClient: HttpClient,
        innerTube: InnerTube,
        cipherService: YouTubeCipherService,
        config: PlayerConfig,
        client: YouTubeClient,
        videoId: String,
    ): VideoProbeResult {
        val start = Clock.System.now().toEpochMilliseconds()
        val httpResponse =
            try {
                withTimeout(PLAYER_TIMEOUT_MS.milliseconds) {
                    innerTube.player(
                        client = client,
                        videoId = videoId,
                        signatureTimestamp = config.signatureTimestamp,
                    )
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                return VideoProbeResult(
                    videoId = videoId,
                    clientName = client.clientName,
                    httpStatus = 0,
                    elapsedMs = Clock.System.now().toEpochMilliseconds() - start,
                    requestError = error.message ?: error::class.simpleName,
                )
            }
        val body = httpResponse.bodyAsText()
        val elapsed = Clock.System.now().toEpochMilliseconds() - start
        if (httpResponse.status.value !in 200..299) {
            return VideoProbeResult(
                videoId = videoId,
                clientName = client.clientName,
                httpStatus = httpResponse.status.value,
                elapsedMs = elapsed,
                playabilityStatus = "HTTP_${httpResponse.status.value}",
                requestError = "http ${httpResponse.status.value}",
            )
        }
        val response =
            runCatching { json.decodeFromString<PlayerResponse>(body) }.getOrElse { error ->
                return VideoProbeResult(
                    videoId = videoId,
                    clientName = client.clientName,
                    httpStatus = httpResponse.status.value,
                    elapsedMs = elapsed,
                    decodeError = error.message ?: error::class.simpleName,
                )
            }
        val allFormats =
            (response.streamingData?.formats ?: emptyList()) +
                response.streamingData?.adaptiveFormats.orEmpty()
        val videoFormats = allFormats.filter { it.width != null }
        val audioFormats = allFormats.filter { it.width == null }
        val processedVideoFormats = cipherService.processFormats(config.playerUrl, videoFormats)
        val usableVideoFormats = processedVideoFormats.filter { !it.url.isNullOrBlank() }
        val bestVideoFormat = usableVideoFormats.maxWithOrNull(compareBy({ it.height ?: 0 }, { it.bitrate }))
        val rangeProbe =
            if (response.playabilityStatus.status == "OK" && bestVideoFormat != null) {
                probeRange(httpClient, client, bestVideoFormat)
            } else {
                null
            }
        return VideoProbeResult(
            videoId = videoId,
            clientName = client.clientName,
            videoTitle = response.videoDetails?.title,
            musicVideoType = response.videoDetails?.musicVideoType,
            httpStatus = httpResponse.status.value,
            playabilityStatus = response.playabilityStatus.status,
            playabilityReason = response.playabilityStatus.reason,
            formatCount = allFormats.size,
            audioFormatCount = audioFormats.size,
            videoFormatCount = videoFormats.size,
            videoMimeCounts =
                videoFormats
                    .groupingBy { it.mimeType.substringBefore(";").trim() }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .joinToString { "${it.key}=${it.value}" },
            directVideoUrlCount = videoFormats.count { !it.url.isNullOrBlank() },
            cipherVideoCount = videoFormats.count { !it.signatureCipher.isNullOrBlank() || !it.cipher.isNullOrBlank() },
            processedVideoUrlCount = usableVideoFormats.size,
            bestVideoFormat = bestVideoFormat?.describe(),
            videoRangeProbeStatus = rangeProbe?.first,
            videoRangeProbeError = rangeProbe?.second,
            elapsedMs = elapsed,
        )
    }

    private fun Format.describe(): String {
        val height = height ?: 0
        return "itag=$itag ${mimeType.substringBefore(";").trim()} ${height}p ${bitrate / 1000}kbps"
    }

    private suspend fun probeRange(
        httpClient: HttpClient,
        client: YouTubeClient,
        format: Format,
    ): Pair<Int?, String?> {
        val url = format.url ?: return null to "missing final URL"
        val targetBytes =
            format.contentLength
                ?.takeIf { it > 0L }
                ?.coerceAtMost(RANGE_PROBE_TARGET_BYTES)
                ?: RANGE_PROBE_TARGET_BYTES
        var start = 0L
        var lastStatus: Int? = null
        return try {
            while (start < targetBytes) {
                val end = minOf(start + RANGE_PROBE_CHUNK_BYTES - 1L, targetBytes - 1L)
                val response =
                    httpClient.get(url) {
                        header(HttpHeaders.UserAgent, client.userAgent)
                        header(HttpHeaders.Accept, "*/*")
                        header(HttpHeaders.AcceptLanguage, "en-US,en;q=0.9")
                        header("Range", "bytes=$start-$end")
                        applyPlaybackOriginHeaders(client.clientName)
                        timeout {
                            requestTimeoutMillis = RANGE_PROBE_TIMEOUT_MS
                            connectTimeoutMillis = RANGE_PROBE_TIMEOUT_MS
                            socketTimeoutMillis = RANGE_PROBE_TIMEOUT_MS
                        }
                    }
                response.bodyAsChannel().cancel(CancellationException("range probe complete"))
                lastStatus = response.status.value
                if (response.status.value !in 200..299) {
                    return lastStatus to "range bytes=$start-$end HTTP ${response.status.value}"
                }
                start = end + 1L
            }
            lastStatus to null
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            lastStatus to (error.message ?: error::class.simpleName)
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

    private fun buildReport(results: List<VideoProbeResult>): String =
        buildString {
            appendLine()
            appendLine(
                "| Video | Client | HTTP | Status | Fmt | Aud | Vid | Video MIME | Direct | Cipher | Proc | Best video | Range | Range err |",
            )
            appendLine("|---|---:|---:|---|---:|---:|---:|---|---:|---:|---:|---|---:|---|")
            results.forEach { result ->
                appendLine(
                    "| ${result.videoId} | ${result.clientName} | ${result.httpStatus} | " +
                        "${result.playabilityStatus ?: result.decodeError ?: result.requestError.orEmpty()} | " +
                        "${result.formatCount} | ${result.audioFormatCount} | ${result.videoFormatCount} | " +
                        "${result.videoMimeCounts} | ${result.directVideoUrlCount} | ${result.cipherVideoCount} | " +
                        "${result.processedVideoUrlCount} | ${result.bestVideoFormat ?: "-"} | " +
                        "${result.videoRangeProbeStatus ?: "-"} | ${result.videoRangeProbeError.orEmpty()} |",
                )
            }
        }

    private fun buildSummary(results: List<VideoProbeResult>): String =
        buildString {
            appendLine()
            appendLine("VIDEO FORMAT PROBE SUMMARY")
            val byVideo = results.groupBy { it.videoId }
            byVideo.forEach { (videoId, videoResults) ->
                val title = videoResults.firstNotNullOfOrNull { it.videoTitle }
                val musicType = videoResults.firstNotNullOfOrNull { it.musicVideoType }
                val clientsWithVideo = videoResults.filter { it.videoFormatCount > 0 }
                val clientsWithUsable = videoResults.filter { it.processedVideoUrlCount > 0 }
                val clientsWithRangeOk = videoResults.filter { it.videoRangeProbeStatus in 200..299 }
                appendLine(
                    "- $videoId \"${title.orEmpty()}\" musicVideoType=$musicType: " +
                        "videoFormatsClients=${clientsWithVideo.size}/${videoResults.size} " +
                        "usableUrlClients=${clientsWithUsable.size}/${videoResults.size} " +
                        "rangeOkClients=${clientsWithRangeOk.size}/${videoResults.size}",
                )
            }
            val anyUsable = byVideo.values.all { videoResults -> videoResults.any { it.processedVideoUrlCount > 0 } }
            appendLine(
                if (anyUsable) {
                    "RESULT: every probed video exposes usable video stream URLs"
                } else {
                    "RESULT: some videos expose NO usable video stream URLs - video rendering needs a fallback"
                },
            )
        }

    private fun probeEnabled(): Boolean = System.getProperty(PROBE_FLAG) == "true" || System.getenv(PROBE_ENV) == "true"

    private fun log(message: String) {
        println("[${Clock.System.now()}] [live-video-probe] $message")
        System.out.flush()
    }
}
