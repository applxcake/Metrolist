package com.metrolist.shared.youtube.innertube

import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.extraction.strategy.ContentAwareFallbackStrategy
import com.metrolist.innertubex.sabr.ExperimentalSabrApi
import com.metrolist.innertubex.sabr.SabrAudioStream
import com.metrolist.shared.playback.ffmpeg.AudioDecoder
import com.metrolist.shared.playback.ffmpeg.HttpRangeInputStream
import com.metrolist.shared.playback.ffmpeg.SabrInputStream
import com.metrolist.shared.youtube.playback.DefaultStreamResolver
import com.metrolist.shared.youtube.playback.DesktopTokenProvider
import com.metrolist.shared.youtube.playback.MetrolistPlayerConfigRepository
import com.metrolist.shared.youtube.playback.PlaybackResource
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.utils.io.cancel
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import kotlin.math.roundToLong
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

@OptIn(ExperimentalSabrApi::class)
class LivePlaybackResolutionBenchmarkTest {
    @Test
    fun benchmarkAutomaticPlaybackResolutionAndFirstMedia() =
        runBlocking {
            if (!LiveInnerTubeSuite.liveBenchmarksEnabled()) return@runBlocking

            withLiveInnerTubeClient { httpClient, innerTube ->
                val tokenProvider = DesktopTokenProvider()
                val cipherService = YouTubeCipherService(httpClient)
                val extractor =
                    InnerTubeExtractor(
                        configParser =
                            YtConfigParserImpl(
                                httpClient,
                                innerTube,
                                RemotePlayerConfigStore(httpClient, MetrolistPlayerConfigRepository),
                            ),
                        cipherService = cipherService,
                        innerTube = innerTube,
                        fallbackStrategy = ContentAwareFallbackStrategy(),
                        tokenProvider = tokenProvider,
                        logger = InnerTubeLogger { event -> LiveInnerTubeSuite.log("${event.tag}: ${event.message} ${event.details}") },
                    )
                val cases = LiveInnerTubeSuite.liveContentTypes().flatMap { it.streams }
                val iterations = LiveInnerTubeSuite.benchmarkIterations()
                val results = mutableListOf<ResolutionSample>()
                var caseNumber = 0
                val prewarmMs =
                    if (System.getenv("INNERTUBE_BENCHMARK_PREWARM").toBoolean()) {
                        val resolver = DefaultStreamResolver(extractor, innerTube, tokenProvider = tokenProvider)
                        val startedAt = Clock.System.now().toEpochMilliseconds()
                        try {
                            resolver.prewarm()
                            Clock.System.now().toEpochMilliseconds() - startedAt
                        } finally {
                            resolver.close()
                        }
                    } else {
                        null
                    }

                try {
                    repeat(iterations) { iteration ->
                        cases.forEach { stream ->
                            if (caseNumber++ > 0) {
                                LiveInnerTubeSuite.pauseBetweenStreams(
                                    "resolution ${stream.displayName} iteration=${iteration + 1}",
                                )
                            }
                            val resolver = DefaultStreamResolver(extractor, innerTube, tokenProvider = tokenProvider)
                            try {
                                val startedAt = Clock.System.now().toEpochMilliseconds()
                                val resource = resolver.resolve(stream.videoId, stream.hints)
                                val resolvedAt = Clock.System.now().toEpochMilliseconds()
                                LiveInnerTubeSuite.log(
                                    "PROBE type=${stream.typeName} client=${resource.clientName} profile=${resource.profileId} " +
                                        "resolve=${resolvedAt - startedAt}ms",
                                )
                                val firstMediaStatus = probeFirstMedia(httpClient, resource)
                                val firstMediaAt = Clock.System.now().toEpochMilliseconds()
                                resolver.resolve(stream.videoId, stream.hints)
                                val cacheMs =
                                    Clock.System.now().toEpochMilliseconds() - firstMediaAt
                                val attempts =
                                    resource.streamDiagnostics
                                        ?.attempts
                                        .orEmpty()
                                        .filterNot { it.outcome.startsWith("selection:") }
                                results +=
                                    ResolutionSample(
                                        type = stream.typeName,
                                        iteration = iteration + 1,
                                        resolutionMs = resolvedAt - startedAt,
                                        firstMediaMs = firstMediaAt - resolvedAt,
                                        timeToFirstMediaMs = firstMediaAt - startedAt,
                                        cacheMs = cacheMs,
                                        client = resource.clientName,
                                        profile = resource.profileId,
                                        transport = if (resource.isSabr) "SABR" else "DIRECT",
                                        usedPoToken = resource.profileId.endsWith("__po"),
                                        usedAuthenticatedWatchPage =
                                            resource.streamDiagnostics?.usedAuthenticatedWatchPage == true,
                                        attempts = attempts.size,
                                        hops = (attempts.size - 1).coerceAtLeast(0),
                                        outcomes = attempts.joinToString(" → ") { it.outcome },
                                        firstMediaStatus = firstMediaStatus,
                                    )
                                LiveInnerTubeSuite.log(
                                    "RESOLUTION type=${stream.typeName} iteration=${iteration + 1} " +
                                        "resolve=${resolvedAt - startedAt}ms media=${firstMediaAt - resolvedAt}ms " +
                                        "startup=${firstMediaAt - startedAt}ms cache=${cacheMs}ms " +
                                        "client=${resource.clientName} profile=${resource.profileId} " +
                                        "transport=${if (resource.isSabr) "SABR" else "DIRECT"} " +
                                        "poToken=${resource.profileId.endsWith("__po")} attempts=${attempts.size}",
                                )
                                verifyDecodableAudio(httpClient, resource)
                            } finally {
                                resolver.close()
                            }
                        }
                    }
                } finally {
                    try {
                        cipherService.dispose()
                    } finally {
                        tokenProvider.close()
                    }
                }

                val report = buildReport(results, prewarmMs)
                println(report)
                val reportDir: File = LiveInnerTubeSuite.benchmarkReportDir()
                reportDir.mkdirs()
                reportDir.resolve("playback-resolution-benchmark.md").writeText(report)
            }
        }

    private suspend fun probeFirstMedia(
        httpClient: HttpClient,
        resource: PlaybackResource,
    ): Int? {
        var httpStatus: Int? = null
        return try {
            withTimeout(FIRST_MEDIA_TIMEOUT_MS.milliseconds) {
                resource.sabrBootstrap?.let { bootstrap ->
                    var status: Int? = null
                    SabrAudioStream(
                        httpClient = httpClient,
                        bootstrap = bootstrap,
                        onResponse = { diagnostics ->
                            diagnostics.httpStatus?.let {
                                status = it
                                httpStatus = it
                            }
                        },
                    ).chunks().first { !it.isInitialization && it.data.isNotEmpty() }
                    // first() cancels before the end-of-response diagnostics callback.
                    // SabrAudioStream rejects non-successful HTTP responses before emitting media.
                    return@withTimeout status
                }
                httpClient
                    .prepareGet(resource.url) {
                        resource.headers.forEach { (name, value) -> header(name, value) }
                        header(HttpHeaders.Range, "bytes=0-${FIRST_MEDIA_RANGE_BYTES - 1}")
                        timeout {
                            requestTimeoutMillis = FIRST_MEDIA_TIMEOUT_MS
                            connectTimeoutMillis = FIRST_MEDIA_TIMEOUT_MS
                            socketTimeoutMillis = FIRST_MEDIA_TIMEOUT_MS
                        }
                    }.execute { response ->
                        httpStatus = response.status.value
                        val channel = response.bodyAsChannel()
                        val read = channel.readAvailable(ByteArray(1))
                        channel.cancel()
                        check(response.status.value in 200..299) { "First-media request returned HTTP ${response.status.value}" }
                        check(read > 0) { "First-media request returned no bytes" }
                        response.status.value
                    }
            }
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            throw IllegalStateException(
                "First-media probe failed (HTTP $httpStatus, ${failure::class.simpleName} at ${failure.stackTrace.firstOrNull()})",
            )
        }
    }

    private fun verifyDecodableAudio(
        httpClient: HttpClient,
        resource: PlaybackResource,
    ) {
        val prepareStarted = TimeSource.Monotonic.markNow()
        val input =
            resource.sabrBootstrap?.let { bootstrap ->
                SabrInputStream(resource.contentLengthBytes, { initialPosition, playbackClock ->
                    SabrAudioStream(
                        httpClient,
                        bootstrap,
                        initialPlayerTimeMs = initialPosition,
                        playbackPositionMs = playbackClock,
                        logger = InnerTubeLogger { event -> LiveInnerTubeSuite.log("${event.tag}: ${event.message} ${event.details}") },
                    ).chunks()
                })
            } ?: HttpRangeInputStream(url = resource.url, requestHeaders = resource.headers, mediaSize = resource.contentLengthBytes ?: 0L)
        input.use {
            val decoder = AudioDecoder(it, 0)
            try {
                val target = decoder.sampleRate.toLong() * decoder.audioChannels * 2 * 30
                check(target > 0L) { "Decoder did not discover an audio format" }
                var decoded = checkNotNull(decoder.readPCMFrame()) { "Stream produced no audio" }.size.toLong()
                val firstPcmMs = prepareStarted.elapsedNow().inWholeMilliseconds
                decoder.getCurrentPosition()
                while (decoded < target) {
                    decoded +=
                        checkNotNull(decoder.readPCMFrame()) {
                            "Stream ended after $decoded/$target PCM bytes (${decoder.streamFailure?.javaClass?.simpleName})"
                        }.size
                    decoder.getCurrentPosition()
                }
                check(decoder.streamFailure == null) { "Media source failed while decoding" }
                LiveInnerTubeSuite.log("DECODE client=${resource.clientName} seconds=30 pcmBytes=$decoded firstPcmMs=$firstPcmMs")
            } finally {
                decoder.close()
            }
        }
    }

    private fun buildReport(
        results: List<ResolutionSample>,
        prewarmMs: Long?,
    ): String =
        buildString {
            appendLine("# Playback Resolution Benchmark")
            appendLine()
            appendLine("Prewarm: ${prewarmMs?.let { "${it}ms" } ?: "disabled"}")
            appendLine()
            appendLine(
                "Measures automatic client selection through the first bounded media byte. " +
                    "No credentials or signed URLs are recorded.",
            )
            appendLine()
            appendLine("## Summary")
            appendLine()
            appendLine(
                "| Type | Runs | Resolve p50 | First-media p50 | Total p50 | Cache p50 | Clients | " +
                    "Transports | PO token | Max hops |",
            )
            appendLine("|---|---:|---:|---:|---:|---:|---|---|---|---:|")
            results.groupBy { it.type }.forEach { (type, samples) ->
                appendLine(
                    "| $type | ${samples.size} | ${samples.map { it.resolutionMs }.median()}ms | " +
                        "${samples.map { it.firstMediaMs }.median()}ms | ${samples.map { it.timeToFirstMediaMs }.median()}ms | " +
                        "${samples.map { it.cacheMs }.median()}ms | ${samples.map { it.client }.distinct().joinToString()} | " +
                        "${samples.map { it.transport }.distinct().joinToString()} | " +
                        "${samples.count { it.usedPoToken }}/${samples.size} | ${samples.maxOf { it.hops }} |",
                )
            }
            appendLine()
            appendLine("## Samples")
            appendLine()
            appendLine(
                "| Type | Run | Resolve | First media | Total | Cache | Client | Profile | Transport | PO | " +
                    "Auth watch | Attempts | Hops | HTTP | Outcomes |",
            )
            appendLine("|---|---:|---:|---:|---:|---:|---|---|---|---|---|---:|---:|---:|---|")
            results.forEach { sample ->
                appendLine(
                    "| ${sample.type} | ${sample.iteration} | ${sample.resolutionMs}ms | ${sample.firstMediaMs}ms | " +
                        "${sample.timeToFirstMediaMs}ms | ${sample.cacheMs}ms | ${sample.client} | ${sample.profile} | " +
                        "${sample.transport} | ${sample.usedPoToken} | ${sample.usedAuthenticatedWatchPage} | " +
                        "${sample.attempts} | ${sample.hops} | ${sample.firstMediaStatus ?: "not observed"} | ${sample.outcomes} |",
                )
            }
        }

    private data class ResolutionSample(
        val type: String,
        val iteration: Int,
        val resolutionMs: Long,
        val firstMediaMs: Long,
        val timeToFirstMediaMs: Long,
        val cacheMs: Long,
        val client: String,
        val profile: String,
        val transport: String,
        val usedPoToken: Boolean,
        val usedAuthenticatedWatchPage: Boolean,
        val attempts: Int,
        val hops: Int,
        val outcomes: String,
        val firstMediaStatus: Int?,
    )

    private fun List<Long>.median(): Long {
        val sorted = sorted()
        return sorted[((sorted.size - 1) * 0.5).roundToLong().toInt()]
    }

    private companion object {
        const val FIRST_MEDIA_TIMEOUT_MS = 30_000L
        const val FIRST_MEDIA_RANGE_BYTES = 64 * 1024L
    }
}
