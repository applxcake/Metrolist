package com.metrolist.shared.youtube.innertube

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.shared.playback.ffmpeg.AudioDecoder
import com.metrolist.shared.youtube.extraction.InnerTubeExtractor
import com.metrolist.shared.youtube.extraction.PlayerClientDirector
import com.metrolist.shared.youtube.extraction.YtConfigParserImpl
import com.metrolist.shared.youtube.playback.DefaultStreamResolver
import com.metrolist.shared.youtube.playback.MetrolistPlayerConfigRepository
import com.metrolist.shared.youtube.playback.PoTokenResult
import com.metrolist.shared.youtube.playback.TokenProvider
import com.metrolist.shared.youtube.strategy.ContentAwareFallbackStrategy
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.utils.io.readAvailable
import java.io.File
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.TimeSource

class LivePlaybackResolutionBenchmarkTest {
    @Test
    fun benchmarkFocusedPlaybackResolutionAndMediaFetch() =
        kotlinx.coroutines.runBlocking {
            if (!LiveInnerTubeSuite.liveBenchmarksEnabled()) return@runBlocking

            withLiveInnerTubeClient { httpClient, innerTube ->
                val stream = LiveInnerTubeSuite.liveContentTypes().flatMap { it.streams }.first()
                val remoteConfigStore = RemotePlayerConfigStore(httpClient, MetrolistPlayerConfigRepository)
                val extractor =
                    InnerTubeExtractor(
                        configParser = YtConfigParserImpl(httpClient, innerTube, remoteConfigStore),
                        clientDirector =
                            PlayerClientDirector(
                                innerTube = innerTube,
                                fallbackStrategy = ContentAwareFallbackStrategy(),
                                tokenProvider = NoOpTokenProvider,
                            ),
                        cipherService = YouTubeCipherService(httpClient, remoteConfigStore),
                        innerTube = innerTube,
                    )
                val iterations = LiveInnerTubeSuite.benchmarkIterations()
                val results = mutableListOf<ResolutionResult>()

                repeat(iterations) { index ->
                    if (index > 0) {
                        LiveInnerTubeSuite.pauseBetweenStreams("playback resolution iteration ${index + 1}/$iterations")
                    }
                    val resolver = DefaultStreamResolver(extractor, innerTube)
                    try {
                        val resolveStart = Clock.System.now().toEpochMilliseconds()
                        val resource = resolver.resolve(stream.videoId, stream.hints)
                        val resolveMs = Clock.System.now().toEpochMilliseconds() - resolveStart

                        val cacheStart = TimeSource.Monotonic.markNow()
                        resolver.resolve(stream.videoId, stream.hints)
                        val cacheMicros = cacheStart.elapsedNow().inWholeMicroseconds

                        val fetchStart = Clock.System.now().toEpochMilliseconds()
                        var status = 0
                        var bytesRead = 0
                        httpClient
                            .prepareGet(resource.url) {
                                resource.headers.forEach { (name, value) -> header(name, value) }
                                header(HttpHeaders.Range, "bytes=0-${MEDIA_PROBE_BYTES - 1}")
                            }.execute { response ->
                                status = response.status.value
                                val channel = response.bodyAsChannel()
                                val buffer = ByteArray(MEDIA_PROBE_BYTES)
                                while (bytesRead < buffer.size) {
                                    val read = channel.readAvailable(buffer, bytesRead, buffer.size - bytesRead)
                                    if (read < 0) break
                                    bytesRead += read
                                }
                            }
                        val mediaFetchMs = Clock.System.now().toEpochMilliseconds() - fetchStart
                        check(status in 200..299) { "Media probe returned HTTP $status" }
                        check(bytesRead > 0) { "Media probe returned no bytes" }

                        val decoderOpenStart = Clock.System.now().toEpochMilliseconds()
                        val decoder = AudioDecoder(resource.url, resource.headers)
                        val decoderOpenMs = Clock.System.now().toEpochMilliseconds() - decoderOpenStart
                        val decodeStart = Clock.System.now().toEpochMilliseconds()
                        var decodedFrames = 0
                        var decodedBytes = 0L
                        try {
                            while (decodedFrames < DECODE_PROBE_FRAMES) {
                                val frame = decoder.readPCMFrame() ?: break
                                decodedFrames++
                                decodedBytes += frame.size
                            }
                        } finally {
                            decoder.close()
                        }
                        val decodeMs = Clock.System.now().toEpochMilliseconds() - decodeStart
                        check(decodedFrames > 0) { "FFmpeg decoded no audio frames" }
                        results +=
                            ResolutionResult(
                                resolveMs = resolveMs,
                                cacheMicros = cacheMicros,
                                mediaFetchMs = mediaFetchMs,
                                bytesRead = bytesRead,
                                decoderOpenMs = decoderOpenMs,
                                decodeMs = decodeMs,
                                decodedFrames = decodedFrames,
                                decodedBytes = decodedBytes,
                                clientName = resource.clientName,
                            )
                        LiveInnerTubeSuite.log(
                            "PLAYBACK iteration=${index + 1}/$iterations client=${resource.clientName} " +
                                "resolve=${resolveMs}ms cache=${cacheMicros}us media64k=${mediaFetchMs}ms " +
                                "decoderOpen=${decoderOpenMs}ms decode$decodedFrames=${decodeMs}ms status=$status bytes=$bytesRead",
                        )
                    } finally {
                        resolver.close()
                    }
                }

                val report =
                    buildString {
                        appendLine("Focused playback resolution benchmark")
                        appendLine("stream=${stream.displayName} videoId=${stream.videoId}")
                        appendLine("iterations=$iterations")
                        appendLine(
                            "resolveMs=${results.joinToString { it.resolveMs.toString() }} median=${results.map { it.resolveMs }.median()}",
                        )
                        appendLine(
                            "cacheMicros=${results.joinToString {
                                it.cacheMicros.toString()
                            }} median=${results.map { it.cacheMicros }.median()}",
                        )
                        appendLine(
                            "media64kMs=${results.joinToString {
                                it.mediaFetchMs.toString()
                            }} median=${results.map { it.mediaFetchMs }.median()}",
                        )
                        appendLine(
                            "decoderOpenMs=${results.joinToString {
                                it.decoderOpenMs.toString()
                            }} median=${results.map { it.decoderOpenMs }.median()}",
                        )
                        appendLine(
                            "decodeMs=${results.joinToString { it.decodeMs.toString() }} median=${results.map { it.decodeMs }.median()}",
                        )
                        appendLine("clients=${results.joinToString { it.clientName }}")
                    }
                val reportFile = File(LiveInnerTubeSuite.benchmarkReportDir(), "playback-resolution-benchmark.txt")
                reportFile.parentFile.mkdirs()
                reportFile.writeText(report)
                LiveInnerTubeSuite.log(report.trim())
            }
        }

    private fun List<Long>.median(): Long = sorted()[size / 2]

    private data class ResolutionResult(
        val resolveMs: Long,
        val cacheMicros: Long,
        val mediaFetchMs: Long,
        val bytesRead: Int,
        val decoderOpenMs: Long,
        val decodeMs: Long,
        val decodedFrames: Int,
        val decodedBytes: Long,
        val clientName: String,
    )

    private object NoOpTokenProvider : TokenProvider {
        override suspend fun getPoToken(
            videoId: String,
            visitorData: String,
            cookie: String?,
        ): PoTokenResult? = null
    }

    private companion object {
        const val MEDIA_PROBE_BYTES = 64 * 1024
        const val DECODE_PROBE_FRAMES = 100
    }
}
