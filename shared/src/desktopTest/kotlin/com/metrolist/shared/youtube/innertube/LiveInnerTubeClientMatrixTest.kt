package com.metrolist.shared.youtube.innertube

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.cipher.YouTubeCipherService
import kotlin.test.Test
import kotlin.test.assertTrue

class LiveInnerTubeClientMatrixTest {
    @Test
    fun everyDeclaredDirectYouTubeClientIsProbedAcrossContentMatrix() =
        kotlinx.coroutines.runBlocking {
            if (!LiveInnerTubeSuite.liveClientTestsEnabled()) return@runBlocking

            withLiveInnerTubeClient { httpClient, innerTube ->
                val clients = LiveInnerTubeSuite.liveYouTubeClients()
                val contentTypes = LiveInnerTubeSuite.liveContentTypes()
                val streamCases = contentTypes.flatMap { it.streams }
                val firstStream = streamCases.first()
                LiveInnerTubeSuite.log(
                    "Starting InnerTube client matrix: clients=${clients.size} " +
                        "contentTypes=${contentTypes.size} streams=${streamCases.size} " +
                        "streamDelay=${LiveInnerTubeSuite.streamDelayMs() / 1000}s " +
                        "groupDelay=${LiveInnerTubeSuite.groupDelayMs() / 1000}s " +
                        "strictFailures=${LiveInnerTubeSuite.failOnClientFailures()}",
                )
                LiveInnerTubeSuite.log("Fetching player config from ${firstStream.url}")
                val playerConfig = LiveInnerTubeSuite.fetchPlayerConfig(httpClient, innerTube, firstStream.videoId)
                val cipherService = YouTubeCipherService(httpClient)
                LiveInnerTubeSuite.log(
                    "Player config ready: sts=${playerConfig.signatureTimestamp ?: "none"} " +
                        "visitorData=${!playerConfig.visitorData.isNullOrBlank()}",
                )
                val results = mutableListOf<LiveInnerTubeSuite.PlayerProbeResult>()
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
                    LiveInnerTubeSuite.log("CLIENT ${clientIndex + 1}/${clients.size}: ${case.displayName}")

                    contentTypes.forEachIndexed { typeIndex, contentType ->
                        if (typeIndex > 0) delayBeforeGroup("content type ${contentType.name} for ${case.propertyName}")
                        LiveInnerTubeSuite.log(
                            "TYPE ${typeIndex + 1}/${contentTypes.size}: ${contentType.name} " +
                                "client=${case.propertyName} hints=${contentType.hints}",
                        )

                        contentType.streams.forEach { stream ->
                            delayBeforeProbe("${case.propertyName} ${stream.displayName} ${stream.videoId}")
                            val result =
                                runCatching {
                                    LiveInnerTubeSuite.probePlayer(innerTube, case, playerConfig, stream, cipherService)
                                }.getOrElse { error ->
                                    LiveInnerTubeSuite.failedProbeResult(case, stream, error)
                                }
                            results += result
                        }
                    }
                }

                val failures = results.mapNotNull { it.validationFailure() }
                val streamsWithoutUsableClient = LiveInnerTubeSuite.resultsMissingAnyUsableClient(results, streamCases)
                LiveInnerTubeSuite.log("InnerTube client matrix complete: probes=${results.size} failures=${failures.size}")
                println(LiveInnerTubeSuite.probeTable(results))
                assertTrue(
                    streamsWithoutUsableClient.isEmpty(),
                    "No usable client was found for these streams: " +
                        streamsWithoutUsableClient.joinToString { "${it.displayName} ${it.videoId}" },
                )
                if (LiveInnerTubeSuite.failOnClientFailures()) {
                    assertTrue(
                        failures.isEmpty(),
                        "InnerTube client matrix found failing client/stream combinations.\n${failures.joinToString("\n")}",
                    )
                }
            }
        }
}
