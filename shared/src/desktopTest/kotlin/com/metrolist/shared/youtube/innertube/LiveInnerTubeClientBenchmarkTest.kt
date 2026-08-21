package com.metrolist.shared.youtube.innertube

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.cipher.YouTubeCipherService
import java.io.File
import kotlin.math.roundToLong
import kotlin.test.Test

class LiveInnerTubeClientBenchmarkTest {
    @Test
    fun benchmarkEveryDeclaredYouTubeClientPlayerRequest() =
        kotlinx.coroutines.runBlocking {
            if (!LiveInnerTubeSuite.liveBenchmarksEnabled()) return@runBlocking

            withLiveInnerTubeClient { httpClient, innerTube ->
                val clients = LiveInnerTubeSuite.liveYouTubeClients()
                val contentTypes = LiveInnerTubeSuite.liveContentTypes()
                val streamCases = contentTypes.flatMap { it.streams }
                val firstStream = streamCases.first()
                LiveInnerTubeSuite.log(
                    "Starting InnerTube client benchmark: clients=${clients.size} " +
                        "contentTypes=${contentTypes.size} streams=${streamCases.size} " +
                        "streamDelay=${LiveInnerTubeSuite.streamDelayMs() / 1000}s groupDelay=${LiveInnerTubeSuite.groupDelayMs() / 1000}s",
                )
                LiveInnerTubeSuite.log("Fetching player config from ${firstStream.url}")
                val playerConfig = LiveInnerTubeSuite.fetchPlayerConfig(httpClient, innerTube, firstStream.videoId)
                val cipherService = YouTubeCipherService(httpClient)
                LiveInnerTubeSuite.log(
                    "Player config ready: sts=${playerConfig.signatureTimestamp ?: "none"} " +
                        "visitorData=${!playerConfig.visitorData.isNullOrBlank()}",
                )
                val iterations = LiveInnerTubeSuite.benchmarkIterations()
                val summaries = mutableListOf<ClientBenchmarkSummary>()
                var needsStreamDelay = false

                suspend fun delayBeforeProbe(reason: String) {
                    if (needsStreamDelay) LiveInnerTubeSuite.pauseBetweenStreams(reason)
                    needsStreamDelay = true
                }

                suspend fun delayBeforeGroup(reason: String) {
                    LiveInnerTubeSuite.pauseBetweenGroups(reason)
                    needsStreamDelay = false
                }

                clients.forEachIndexed { clientIndex, case ->
                    if (clientIndex > 0) delayBeforeGroup("client ${clientIndex + 1}/${clients.size} ${case.propertyName}")
                    LiveInnerTubeSuite.log("BENCHMARK CLIENT ${clientIndex + 1}/${clients.size}: ${case.displayName}")

                    contentTypes.forEachIndexed { typeIndex, contentType ->
                        if (typeIndex > 0) delayBeforeGroup("content type ${contentType.name} for ${case.propertyName}")
                        LiveInnerTubeSuite.log(
                            "BENCHMARK TYPE ${typeIndex + 1}/${contentTypes.size}: ${contentType.name} " +
                                "client=${case.propertyName} hints=${contentType.hints}",
                        )

                        contentType.streams.forEach { stream ->
                            val results = mutableListOf<LiveInnerTubeSuite.PlayerProbeResult>()
                            var skippedIterations = 0

                            suspend fun runIteration(iteration: Int): LiveInnerTubeSuite.PlayerProbeResult {
                                delayBeforeProbe(
                                    "${case.propertyName} ${stream.displayName} ${stream.videoId} iteration=$iteration/$iterations",
                                )
                                return runCatching {
                                    LiveInnerTubeSuite.probePlayer(
                                        innerTube = innerTube,
                                        case = case,
                                        playerConfig = playerConfig,
                                        stream = stream,
                                        cipherService = cipherService,
                                        iteration = iteration,
                                    )
                                }.getOrElse { error ->
                                    LiveInnerTubeSuite.failedProbeResult(case, stream, error, iteration)
                                }
                            }

                            val firstResult = runIteration(1)
                            results += firstResult
                            if (firstResult.validationFailure() == null) {
                                for (iteration in 2..iterations) {
                                    results += runIteration(iteration)
                                }
                            } else {
                                skippedIterations = iterations - 1
                                LiveInnerTubeSuite.log(
                                    "BENCHMARK SKIP repeats client=${case.propertyName} stream=${stream.displayName} " +
                                        "videoId=${stream.videoId} skipped=$skippedIterations reason=${firstResult.validationFailure()}",
                                )
                            }
                            summaries += ClientBenchmarkSummary.from(case, stream, iterations, skippedIterations, results)
                        }
                    }
                }

                val report = buildReport(iterations, streamCases, summaries)
                println(report)
                writeReport(report)
                LiveInnerTubeSuite.log(
                    "InnerTube client benchmark complete: rows=${summaries.size} " +
                        "failures=${summaries.sumOf { it.failureCount }} report=${LiveInnerTubeSuite.benchmarkReportDir().resolve(
                            "client-player-benchmark.md",
                        )}",
                )
            }
        }

    private data class ClientBenchmarkSummary(
        val typeName: String,
        val streamOrdinal: Int,
        val videoId: String,
        val propertyName: String,
        val attemptedCount: Int,
        val skippedCount: Int,
        val successCount: Int,
        val failureCount: Int,
        val p50Ms: Long?,
        val p95Ms: Long?,
        val minMs: Long?,
        val maxMs: Long?,
        val statuses: String,
        val audioFormats: Int,
        val directAudioUrls: Int,
        val cipherAudioFormats: Int,
    ) {
        companion object {
            fun from(
                case: LiveInnerTubeSuite.ClientCase,
                stream: LiveInnerTubeSuite.StreamCase,
                plannedIterations: Int,
                skippedIterations: Int,
                results: List<LiveInnerTubeSuite.PlayerProbeResult>,
            ): ClientBenchmarkSummary {
                val timings = results.map { it.elapsedMs }.sorted()
                val successful = results.count { it.validationFailure() == null }
                return ClientBenchmarkSummary(
                    typeName = stream.typeName,
                    streamOrdinal = stream.ordinal,
                    videoId = stream.videoId,
                    propertyName = case.propertyName,
                    attemptedCount = results.size,
                    skippedCount = skippedIterations.coerceIn(0, plannedIterations - results.size),
                    successCount = successful,
                    failureCount = results.size - successful,
                    p50Ms = percentile(timings, 0.50),
                    p95Ms = percentile(timings, 0.95),
                    minMs = timings.minOrNull(),
                    maxMs = timings.maxOrNull(),
                    statuses =
                        results
                            .map { it.playabilityStatus ?: it.decodeError ?: it.requestError ?: "unknown" }
                            .distinct()
                            .joinToString(
                                ", ",
                            ),
                    audioFormats = results.lastOrNull()?.audioFormatCount ?: 0,
                    directAudioUrls = results.lastOrNull()?.directAudioUrlCount ?: 0,
                    cipherAudioFormats = results.lastOrNull()?.cipherAudioCount ?: 0,
                )
            }
        }
    }

    private fun buildReport(
        iterations: Int,
        streams: List<LiveInnerTubeSuite.StreamCase>,
        summaries: List<ClientBenchmarkSummary>,
    ): String =
        buildString {
            appendLine("# Live InnerTube Client Benchmark")
            appendLine()
            appendLine("Streams: `${streams.joinToString { "${it.displayName}:${it.videoId}" }}`")
            appendLine("Iterations per client: `$iterations`")
            appendLine(
                "Stream delay: `${LiveInnerTubeSuite.streamDelayMs() / 1000}s`; client/type delay: `${LiveInnerTubeSuite.groupDelayMs() / 1000}s`",
            )
            appendLine(
                "Client incompatibilities are reported here but do not fail the benchmark task. Failed first probes skip the remaining iterations for that client/stream.",
            )
            appendLine()

            appendLine("## Usable Clients By Stream")
            appendLine()
            streams.forEach { stream ->
                val usableClients =
                    summaries
                        .filter { it.typeName == stream.typeName && it.streamOrdinal == stream.ordinal && it.successCount > 0 }
                        .joinToString { it.propertyName }
                        .ifBlank { "none" }
                appendLine("- ${stream.displayName} `${stream.videoId}`: $usableClients")
            }
            appendLine()

            appendLine("## Client Outcome Summary")
            appendLine()
            appendLine("| Client | Usable Streams | Success Attempts | Failed Attempts | Skipped |")
            appendLine("|---|---:|---:|---:|---:|")
            summaries
                .groupBy { it.propertyName }
                .toSortedMap()
                .forEach { (client, clientSummaries) ->
                    appendLine(
                        "| $client | ${clientSummaries.count { it.successCount > 0 }}/${streams.size} | " +
                            "${clientSummaries.sumOf { it.successCount }} | ${clientSummaries.sumOf { it.failureCount }} | " +
                            "${clientSummaries.sumOf { it.skippedCount }} |",
                    )
                }
            appendLine()

            appendLine("## Detailed Results")
            appendLine()
            appendLine(
                "| Type | Stream | Video | Client | Attempts | Success | Failures | Skipped | p50 | p95 | Min | Max | Statuses | Audio | Direct | Cipher |",
            )
            appendLine("|---|---:|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---|---:|---:|---:|")
            summaries.forEach { summary ->
                appendLine(
                    "| ${summary.typeName} | ${summary.streamOrdinal} | ${summary.videoId} | ${summary.propertyName} | " +
                        "${summary.attemptedCount}/$iterations | ${summary.successCount}/${summary.attemptedCount} | " +
                        "${summary.failureCount} | ${summary.skippedCount} | ${summary.p50Ms.formatMs()} | " +
                        "${summary.p95Ms.formatMs()} | ${summary.minMs.formatMs()} | ${summary.maxMs.formatMs()} | " +
                        "${summary.statuses} | ${summary.audioFormats} | ${summary.directAudioUrls} | ${summary.cipherAudioFormats} |",
                )
            }
        }

    private fun writeReport(report: String) {
        val reportDir: File = LiveInnerTubeSuite.benchmarkReportDir()
        reportDir.mkdirs()
        reportDir.resolve("client-player-benchmark.md").writeText(report)
    }

    private fun Long?.formatMs(): String = this?.let { "${it}ms" } ?: "n/a"
}

private fun percentile(
    values: List<Long>,
    percentile: Double,
): Long? {
    if (values.isEmpty()) return null
    val index = ((values.size - 1) * percentile).roundToLong().toInt().coerceIn(values.indices)
    return values[index]
}
