package com.metrolist.shared.youtube.innertube

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.PoTokenResult
import com.metrolist.innertubex.extraction.selectBestVideoFormat
import com.metrolist.innertubex.extraction.strategy.PlaybackClientCatalog
import com.metrolist.innertubex.extraction.strategy.PoTokenRequirement
import com.metrolist.innertubex.models.PoTokenBinding
import com.metrolist.innertubex.models.response.PlayerResponse
import com.metrolist.innertubex.sabr.ExperimentalSabrApi
import com.metrolist.innertubex.sabr.SabrAudioStream
import com.metrolist.innertubex.sabr.SabrVideoStream
import com.metrolist.innertubex.sabr.sabrRequestOrigin
import com.metrolist.innertubex.sabr.toSabrBootstrap
import com.metrolist.shared.youtube.playback.DesktopTokenProvider
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource

@OptIn(ExperimentalSabrApi::class)
class LiveSabrAudioStreamTest {
    @Test
    fun selectedSabrVideoProducesMediaBytes() =
        runBlocking {
            if (!LiveInnerTubeSuite.liveClientTestsEnabled()) return@runBlocking

            withLiveInnerTubeClient { httpClient, innerTube ->
                val case =
                    LiveInnerTubeSuite
                        .liveYouTubeClients(sabrOnly = true)
                        .firstOrNull { it.propertyName == "WEB_REMIX_SABR" }
                        ?: error("WEB_REMIX_SABR live client is unavailable")
                val videoId =
                    System.getProperty("sabrVideoId")?.takeIf { it.isNotBlank() }
                        ?: LiveInnerTubeSuite
                            .liveContentTypes()
                            .first()
                            .streams
                            .first()
                            .videoId
                val playerConfig = LiveInnerTubeSuite.fetchPlayerConfig(httpClient, innerTube, videoId)
                val visitorData = innerTube.visitorData ?: innerTube.fetchFreshVisitorData() ?: error("No visitor data")
                val response =
                    innerTube
                        .player(
                            client = case.client,
                            videoId = videoId,
                            signatureTimestamp = playerConfig.signatureTimestamp,
                            requestVisitorData = visitorData,
                        ).bodyLimitedForLive<PlayerResponse>()
                assertEquals("OK", response.playabilityStatus.status, response.playabilityStatus.reason)
                val formats = response.streamingData?.adaptiveFormats.orEmpty()
                val audioFormat =
                    formats
                        .filter(PlayerResponse.StreamingData.Format::isAudio)
                        .maxByOrNull(PlayerResponse.StreamingData.Format::bitrate)
                        ?: error("SABR response has no audio format")
                val videoFormat =
                    selectBestVideoFormat(formats.filterNot(PlayerResponse.StreamingData.Format::isAudio), requireUrl = false)
                        ?: error("SABR response has no video format")
                val rawSabrUrl = response.streamingData?.serverAbrStreamingUrl ?: error("SABR response has no endpoint")
                val solvedSabrUrl =
                    YouTubeCipherService(httpClient)
                        .processFormats(
                            playerUrl = playerConfig.playerUrl,
                            formats = listOf(audioFormat.copy(url = rawSabrUrl, signatureCipher = null, cipher = null)),
                        ).single()
                        .url ?: error("SABR endpoint n parameter was not solved")
                val bootstrap =
                    response.toSabrBootstrap(
                        clientId = case.client.clientId.toInt(),
                        clientVersion = case.client.clientVersion,
                        audioFormat = audioFormat,
                        requestUserAgent = case.client.userAgent,
                        requestOrigin = sabrRequestOrigin(case.client.clientName),
                        serverAbrStreamingUrlOverride = solvedSabrUrl,
                        videoFormat = videoFormat,
                    )

                val chunks =
                    withTimeout(2.minutes) {
                        SabrVideoStream(httpClient, bootstrap).chunks().take(2).toList()
                    }

                assertEquals(listOf(true, false), chunks.map { it.isInitialization })
                assertTrue(
                    isExpectedContainerHeader(bootstrap.selectedVideoMimeType.orEmpty(), chunks.first().data),
                    "SABR video initialization does not match ${bootstrap.selectedVideoMimeType}",
                )
                assertTrue(chunks.sumOf { it.data.size } > chunks.first().data.size)
            }
        }

    @Test
    fun selectedSabrClientsReceiveSubsequentMediaBytes() =
        runBlocking {
            if (!LiveInnerTubeSuite.liveClientTestsEnabled()) return@runBlocking

            withLiveInnerTubeClient { httpClient, innerTube ->
                val clients = LiveInnerTubeSuite.liveYouTubeClients(sabrOnly = true)
                val stream =
                    LiveInnerTubeSuite
                        .liveContentTypes()
                        .first()
                        .streams
                        .first()
                val videoId = System.getProperty("sabrVideoId")?.takeIf { it.isNotBlank() } ?: stream.videoId
                val usePlaybackClock = System.getProperty("sabrUsePlaybackClock")?.toBooleanStrictOrNull() ?: true
                val tokenProvider = DesktopTokenProvider()
                val playerConfig = LiveInnerTubeSuite.fetchPlayerConfig(httpClient, innerTube, videoId)
                val visitorData =
                    innerTube.visitorData
                        ?: innerTube.fetchFreshVisitorData()
                        ?: error("SABR live test could not obtain visitor data")

                try {
                    var poToken: PoTokenResult? = null
                    clients.forEachIndexed { index, case ->
                        if (index > 0) LiveInnerTubeSuite.pauseBetweenGroups("SABR client ${case.propertyName}")
                        LiveInnerTubeSuite.log("SABR CLIENT ${index + 1}/${clients.size}: ${case.displayName}")
                        val manifest =
                            PlaybackClientCatalog.findManifest(case.propertyName)
                                ?: error("Missing manifest for ${case.propertyName}")
                        val requiredRules =
                            listOf(manifest.poTokens.player, manifest.poTokens.gvs).filter {
                                it.requirement == PoTokenRequirement.REQUIRED
                            }
                        if (requiredRules.any { rule -> rule.providers.none { it in tokenProvider.capabilities.providers } }) {
                            LiveInnerTubeSuite.log(
                                "SABR SKIP client=${case.propertyName} reason=compatible PO-token provider unavailable",
                            )
                            return@forEachIndexed
                        }
                        val canMintPoToken =
                            listOf(manifest.poTokens.player, manifest.poTokens.gvs).any { rule ->
                                rule.requirement != PoTokenRequirement.NONE &&
                                    rule.providers.any { it in tokenProvider.capabilities.providers }
                            }
                        val clientPoToken =
                            if (canMintPoToken) {
                                poToken ?: tokenProvider
                                    .getPoToken(videoId, visitorData, innerTube.cookie)
                                    ?.also { poToken = it }
                                    ?: error("SABR live test could not mint a PO token")
                            } else {
                                null
                            }
                        val response =
                            innerTube
                                .player(
                                    client = case.client,
                                    videoId = videoId,
                                    signatureTimestamp = playerConfig.signatureTimestamp,
                                    poToken =
                                        manifest.poTokens.player.binding
                                            ?.let { clientPoToken?.tokenFor(it) },
                                    requestVisitorData = clientPoToken?.visitorData ?: visitorData,
                                ).bodyLimitedForLive<PlayerResponse>()
                        assertEquals("OK", response.playabilityStatus.status, response.playabilityStatus.reason)
                        val audioFormat =
                            response.streamingData
                                ?.adaptiveFormats
                                .orEmpty()
                                .filter(PlayerResponse.StreamingData.Format::isAudio)
                                .maxByOrNull(PlayerResponse.StreamingData.Format::bitrate)
                                ?: error("SABR response has no audio format")
                        val rawSabrUrl = response.streamingData?.serverAbrStreamingUrl ?: error("SABR response has no endpoint")
                        val solvedSabrUrl =
                            YouTubeCipherService(httpClient)
                                .processFormats(
                                    playerUrl = playerConfig.playerUrl,
                                    formats = listOf(audioFormat.copy(url = rawSabrUrl, signatureCipher = null, cipher = null)),
                                ).single()
                                .url ?: error("SABR endpoint n parameter was not solved")
                        val bootstrap =
                            response.toSabrBootstrap(
                                clientId = case.client.clientId.toInt(),
                                clientVersion = case.client.clientVersion,
                                audioFormat = audioFormat,
                                poToken =
                                    manifest.poTokens.gvs.binding
                                        ?.let { clientPoToken?.tokenFor(it) },
                                requestUserAgent = case.client.userAgent,
                                requestOrigin = sabrRequestOrigin(case.client.clientName),
                                serverAbrStreamingUrlOverride = solvedSabrUrl,
                            )
                        var byteCount = 0
                        var firstChunk: ByteArray? = null
                        val playbackStarted = TimeSource.Monotonic.markNow()
                        val playbackPositionMs: (() -> Long)? =
                            if (usePlaybackClock) {
                                { playbackStarted.elapsedNow().inWholeMilliseconds }
                            } else {
                                null
                            }
                        withTimeout(5.minutes) {
                            SabrAudioStream(
                                httpClient = httpClient,
                                bootstrap = bootstrap,
                                playbackPositionMs = playbackPositionMs,
                                onResponse = { diagnostics ->
                                    LiveInnerTubeSuite.log(
                                        "SABR RESPONSE client=${case.propertyName} request=${diagnostics.requestNumber} " +
                                            "requestTime=${diagnostics.requestPlayerTimeMs} " +
                                            "playbackTime=${diagnostics.observedPlaybackPositionMs} " +
                                            "buffered=${diagnostics.bufferedRanges.joinToString {
                                                "${it.startSegmentIndex}-${it.endSegmentIndex}"
                                            }} " +
                                            "received=${diagnostics.receivedSequences.indices.joinToString { receivedIndex ->
                                                "${diagnostics.receivedSequences[receivedIndex]}@" +
                                                    "${diagnostics.receivedStartRanges[receivedIndex]}+" +
                                                    diagnostics.receivedContentLengths[receivedIndex]
                                            }} " +
                                            "init=${diagnostics.initializationReceived} cookie=${diagnostics.playbackCookieSize} " +
                                            "contexts=${diagnostics.activeContextTypes}/${diagnostics.contextTypes} " +
                                            "readahead=${diagnostics.minAudioReadaheadMs}..${diagnostics.targetAudioReadaheadMs} " +
                                            "maxInterval=${diagnostics.maxTimeSinceLastRequestMs} backoff=${diagnostics.backoffTimeMs}",
                                    )
                                },
                            ).bytes()
                                .collect { chunk ->
                                    if (firstChunk == null) firstChunk = chunk
                                    byteCount += chunk.size
                                    check(byteCount <= MAX_PROBE_BYTES) { "SABR probe exceeded its byte limit" }
                                }
                        }
                        bootstrap.contentLengthBytes?.let { expected ->
                            assertEquals(expected, byteCount.toLong(), "SABR emitted an incomplete audio stream")
                        }
                        assertTrue(
                            firstChunk?.let { isExpectedContainerHeader(bootstrap.mimeType, it) } == true,
                            "SABR initialization segment does not match ${bootstrap.mimeType}",
                        )
                        LiveInnerTubeSuite.log("SABR PASS client=${case.propertyName} bytes=$byteCount")
                    }
                } finally {
                    tokenProvider.close()
                }
            }
        }

    private companion object {
        const val MAX_PROBE_BYTES = 64 * 1024 * 1024

        fun isExpectedContainerHeader(
            mimeType: String,
            bytes: ByteArray,
        ): Boolean =
            when (mimeType.substringBefore(';')) {
                "audio/mp4" -> {
                    bytes.size >= 8 && bytes.copyOfRange(4, 8).decodeToString() == "ftyp"
                }

                "audio/webm" -> {
                    bytes.size >= 4 &&
                        bytes[0] == 0x1a.toByte() &&
                        bytes[1] == 0x45.toByte() &&
                        bytes[2] == 0xdf.toByte() &&
                        bytes[3] == 0xa3.toByte()
                }

                "video/mp4" -> {
                    bytes.size >= 8 && bytes.copyOfRange(4, 8).decodeToString() == "ftyp"
                }

                "video/webm" -> {
                    bytes.size >= 4 &&
                        bytes[0] == 0x1a.toByte() &&
                        bytes[1] == 0x45.toByte() &&
                        bytes[2] == 0xdf.toByte() &&
                        bytes[3] == 0xa3.toByte()
                }

                else -> {
                    bytes.isNotEmpty()
                }
            }
    }

    private fun PoTokenResult.tokenFor(binding: PoTokenBinding): String =
        when (binding) {
            PoTokenBinding.VIDEO_ID -> streamingDataToken
            PoTokenBinding.VISITOR_DATA -> playerRequestToken
        }
}
