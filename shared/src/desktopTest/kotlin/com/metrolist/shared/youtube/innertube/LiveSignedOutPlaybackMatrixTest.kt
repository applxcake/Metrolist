package com.metrolist.shared.youtube.innertube

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.PlayerConfig
import com.metrolist.innertubex.extraction.PoTokenResult
import com.metrolist.innertubex.extraction.strategy.AuthenticationPolicy
import com.metrolist.innertubex.extraction.strategy.PlaybackTransport
import com.metrolist.innertubex.models.PoTokenBinding
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.models.response.PlayerResponse
import com.metrolist.innertubex.sabr.ExperimentalSabrApi
import com.metrolist.innertubex.sabr.SabrAudioStream
import com.metrolist.innertubex.sabr.SabrBootstrap
import com.metrolist.innertubex.sabr.requireAllowedSabrUrl
import com.metrolist.innertubex.sabr.toSabrBootstrap
import com.metrolist.shared.youtube.playback.DesktopTokenProvider
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.utils.io.cancel
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalSabrApi::class)
class LiveSignedOutPlaybackMatrixTest {
    @Test
    fun probesEveryAuthNoneOrOptionalClientThroughRealMedia() =
        runBlocking {
            if (!LiveInnerTubeSuite.signedOutPlaybackMatrixEnabled()) return@runBlocking

            withSignedOutInnerTubeClient { httpClient, innerTube ->
                val tokenProvider = DesktopTokenProvider()
                val plans =
                    SignedOutPlaybackProbePlanner.create(
                        providerKinds = tokenProvider.capabilities.providers,
                        manifestIds = LiveInnerTubeSuite.liveClientFilterIds(),
                    )
                val videoId =
                    System
                        .getProperty("signedOutProbeVideoId")
                        ?.takeIf { it.isNotBlank() }
                        ?: LiveInnerTubeSuite.NORMAL_VIDEO_ID
                var configError: String? = null
                val playerConfig =
                    try {
                        LiveInnerTubeSuite.fetchPlayerConfig(
                            httpClient = httpClient,
                            innerTube = innerTube,
                            videoId = videoId,
                            signedOut = true,
                        )
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        configError = error.message ?: error::class.simpleName
                        null
                    }
                val embeddedPlayerConfig =
                    if (plans.any { it.manifest.request.encryptedHostFlags }) {
                        try {
                            LiveInnerTubeSuite.fetchEmbeddedPlayerConfig(
                                httpClient = httpClient,
                                innerTube = innerTube,
                                videoId = videoId,
                                signedOut = true,
                            )
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            configError =
                                listOfNotNull(
                                    configError,
                                    "embedded config: ${error.message ?: error::class.simpleName}",
                                ).joinToString("; ")
                            null
                        }
                    } else {
                        null
                    }
                val visitorData =
                    embeddedPlayerConfig?.visitorData
                        ?: playerConfig?.visitorData
                        ?: innerTube.visitorData
                        ?: try {
                            innerTube.fetchFreshVisitorData()
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            configError =
                                listOfNotNull(configError, "visitor data: ${error.message ?: error::class.simpleName}")
                                    .joinToString("; ")
                            null
                        }
                val tokenSupplier = CachedWebToken(tokenProvider, videoId, visitorData)
                val cipherService = YouTubeCipherService(httpClient)
                val pacer = ProbePacer()
                val mediaProbeGate = MediaProbeGate()
                val results = mutableListOf<ClientProbeResult>()

                LiveInnerTubeSuite.log(
                    "Starting signed-out playback matrix: clients=${plans.size} videoId=$videoId " +
                        "visitorData=${visitorData != null} playerConfig=${playerConfig != null} " +
                        "embeddedPlayerConfig=${embeddedPlayerConfig != null}",
                )
                try {
                    plans.forEachIndexed { index, plan ->
                        LiveInnerTubeSuite.log(
                            "SIGNED-OUT CLIENT ${index + 1}/${plans.size}: ${plan.manifest.id} " +
                                "transport=${plan.manifest.transports.joinToString()} token=${plan.tokenStrategy}",
                        )
                        val result =
                            probeClient(
                                httpClient = httpClient,
                                innerTube = innerTube,
                                cipherService = cipherService,
                                playerConfig = playerConfig,
                                embeddedPlayerConfig = embeddedPlayerConfig,
                                visitorData = visitorData,
                                videoId = videoId,
                                plan = plan,
                                tokenSupplier = tokenSupplier,
                                mediaProbeGate = mediaProbeGate,
                                beforeAttempt = { mode -> pacer.beforeAttempt(plan.manifest.id, mode) },
                            )
                        results += result
                        LiveInnerTubeSuite.log(
                            "SIGNED-OUT ${result.outcome} client=${plan.manifest.id} " +
                                "attempts=${result.attempts.size} detail=${result.detail.orEmpty()}",
                        )
                    }
                } finally {
                    tokenProvider.close()
                    writeReports(
                        videoId = videoId,
                        playerConfig = playerConfig,
                        embeddedPlayerConfig = embeddedPlayerConfig,
                        configError = configError,
                        visitorDataAvailable = visitorData != null,
                        results = results,
                    )
                }

                assertEquals(plans.size, results.size, "Not every signed-out manifest received a probe result")
                if (LiveInnerTubeSuite.failOnClientFailures()) {
                    val failures = results.filter(ClientProbeResult::isStrictFailure)
                    assertTrue(
                        failures.isEmpty(),
                        "Signed-out playback failures:\n${failures.joinToString("\n") {
                            "${it.plan.manifest.id}: ${it.detail ?: it.attempts.lastOrNull()?.failureMessage}"
                        }}",
                    )
                }
            }
        }

    private suspend fun probeClient(
        httpClient: HttpClient,
        innerTube: InnerTube,
        cipherService: YouTubeCipherService,
        playerConfig: PlayerConfig?,
        embeddedPlayerConfig: PlayerConfig?,
        visitorData: String?,
        videoId: String,
        plan: SignedOutClientProbePlan,
        tokenSupplier: CachedWebToken,
        mediaProbeGate: MediaProbeGate,
        beforeAttempt: suspend (ProbeTokenMode) -> Unit,
    ): ClientProbeResult {
        suspend fun attempt(
            mode: ProbeTokenMode,
            token: PoTokenResult?,
        ): PlaybackProbeAttempt {
            beforeAttempt(mode)
            return probeAttempt(
                httpClient = httpClient,
                innerTube = innerTube,
                cipherService = cipherService,
                playerConfig = playerConfig,
                embeddedPlayerConfig = embeddedPlayerConfig,
                visitorData = visitorData,
                videoId = videoId,
                plan = plan,
                tokenMode = mode,
                token = token,
                mediaProbeGate = mediaProbeGate,
            )
        }

        suspend fun tokenOrResult(attempts: List<PlaybackProbeAttempt>): Pair<PoTokenResult?, ClientProbeResult?> {
            val token = tokenSupplier.get()
            return if (token != null) {
                token to null
            } else {
                null to
                    ClientProbeResult(
                        plan = plan,
                        outcome = ClientProbeOutcome.TOKEN_UNAVAILABLE,
                        attempts = attempts,
                        detail = tokenSupplier.error ?: "Web PO-token provider returned no token",
                    )
            }
        }

        return when (plan.tokenStrategy) {
            SignedOutTokenStrategy.TOKENLESS -> {
                val result = attempt(ProbeTokenMode.TOKENLESS, null)
                ClientProbeResult(
                    plan = plan,
                    outcome = result.outcomeOr(ClientProbeOutcome.PASS_TOKENLESS),
                    attempts = listOf(result),
                    detail = result.failureMessage,
                )
            }

            SignedOutTokenStrategy.OPTIONAL_FALLBACK -> {
                val tokenless = attempt(ProbeTokenMode.TOKENLESS, null)
                if (tokenless.success) {
                    ClientProbeResult(
                        plan = plan,
                        outcome = ClientProbeOutcome.PASS_TOKENLESS,
                        attempts = listOf(tokenless),
                    )
                } else if (tokenless.infrastructureBlocked) {
                    ClientProbeResult(
                        plan = plan,
                        outcome = ClientProbeOutcome.INFRASTRUCTURE_BLOCKED,
                        attempts = listOf(tokenless),
                        detail = tokenless.failureMessage,
                    )
                } else {
                    val (token, unavailable) = tokenOrResult(listOf(tokenless))
                    if (unavailable != null) {
                        unavailable
                    } else {
                        val tokened = attempt(ProbeTokenMode.TOKENED, token)
                        ClientProbeResult(
                            plan = plan,
                            outcome = tokened.outcomeOr(ClientProbeOutcome.PASS_TOKENED),
                            attempts = listOf(tokenless, tokened),
                            detail = tokened.failureMessage,
                        )
                    }
                }
            }

            SignedOutTokenStrategy.REQUIRED -> {
                val tokenless = attempt(ProbeTokenMode.TOKENLESS, null)
                when {
                    tokenless.success -> {
                        ClientProbeResult(
                            plan = plan,
                            outcome = ClientProbeOutcome.MANIFEST_MISMATCH,
                            attempts = listOf(tokenless),
                            detail = "Media passed without the manifest's required PO token",
                        )
                    }

                    tokenless.infrastructureBlocked -> {
                        ClientProbeResult(
                            plan = plan,
                            outcome = ClientProbeOutcome.INFRASTRUCTURE_BLOCKED,
                            attempts = listOf(tokenless),
                            detail = tokenless.failureMessage,
                        )
                    }

                    else -> {
                        val (token, unavailable) = tokenOrResult(listOf(tokenless))
                        if (unavailable != null) return unavailable
                        val tokened = attempt(ProbeTokenMode.TOKENED, token)
                        ClientProbeResult(
                            plan = plan,
                            outcome = tokened.outcomeOr(ClientProbeOutcome.PASS_TOKENED),
                            attempts = listOf(tokenless, tokened),
                            detail = tokened.failureMessage,
                        )
                    }
                }
            }

            SignedOutTokenStrategy.UNAVAILABLE_REQUIRED_PROVIDER -> {
                val tokenless = attempt(ProbeTokenMode.TOKENLESS, null)
                val providerDetail = "Unavailable required provider: ${plan.unavailableRequiredRules.joinToString()}"
                ClientProbeResult(
                    plan = plan,
                    outcome =
                        when {
                            tokenless.success -> ClientProbeOutcome.MANIFEST_MISMATCH
                            tokenless.infrastructureBlocked -> ClientProbeOutcome.INFRASTRUCTURE_BLOCKED
                            else -> ClientProbeOutcome.SKIPPED_REQUIRED_PROVIDER
                        },
                    attempts = listOf(tokenless),
                    detail =
                        if (tokenless.success) {
                            "$providerDetail, but tokenless media unexpectedly passed"
                        } else {
                            "$providerDetail; tokenless observation: ${tokenless.failureStage} ${tokenless.failureMessage.orEmpty()}"
                        },
                )
            }
        }
    }

    private suspend fun probeAttempt(
        httpClient: HttpClient,
        innerTube: InnerTube,
        cipherService: YouTubeCipherService,
        playerConfig: PlayerConfig?,
        embeddedPlayerConfig: PlayerConfig?,
        visitorData: String?,
        videoId: String,
        plan: SignedOutClientProbePlan,
        tokenMode: ProbeTokenMode,
        token: PoTokenResult?,
        mediaProbeGate: MediaProbeGate,
    ): PlaybackProbeAttempt {
        val recorder = AttemptRecorder(tokenMode)
        val startedAt = Clock.System.now().toEpochMilliseconds()
        return try {
            withTimeout(CLIENT_PROBE_TIMEOUT_SECONDS.seconds) {
                val manifest = plan.manifest
                val requestPlayerConfig =
                    if (manifest.request.encryptedHostFlags) {
                        val embeddedConfig =
                            embeddedPlayerConfig
                                ?: throw ProbeFailure("EMBED_CONFIG", "Embedded client requires per-video host flags")
                        if (embeddedConfig.encryptedHostFlags.isNullOrBlank()) {
                            throw ProbeFailure("EMBED_CONFIG", "Embedded client config has no host flags")
                        }
                        if (embeddedConfig.signatureTimestamp == null) {
                            throw ProbeFailure("EMBED_CONFIG", "Embedded client config has no signature timestamp")
                        }
                        embeddedConfig
                    } else {
                        playerConfig
                    }
                val playerToken = plan.playerBinding?.let { binding -> token?.tokenFor(binding) }
                val gvsToken = plan.gvsBinding?.let { binding -> token?.tokenFor(binding) }
                val response =
                    innerTube.player(
                        client = manifest.client,
                        videoId = videoId,
                        signatureTimestamp = requestPlayerConfig?.signatureTimestamp,
                        poToken = playerToken,
                        requestVisitorData = token?.visitorData ?: visitorData,
                        encryptedHostFlags = requestPlayerConfig?.encryptedHostFlags,
                    )
                recorder.playerHttpStatus = response.status.value
                val body = response.bodyAsTextLimitedForLive()
                if (response.status.value !in 200..299) {
                    throw ProbeFailure("PLAYER_HTTP", "HTTP ${response.status.value}: ${body.take(180)}")
                }
                val playerResponse =
                    runCatching { RESPONSE_JSON.decodeFromString<PlayerResponse>(body) }
                        .getOrElse { throw ProbeFailure("PLAYER_DECODE", it.message ?: it::class.simpleName.orEmpty()) }
                recorder.playabilityStatus = playerResponse.playabilityStatus.status
                recorder.playabilityReason = playerResponse.playabilityStatus.reason
                if (playerResponse.playabilityStatus.status != "OK") {
                    throw ProbeFailure(
                        "PLAYABILITY",
                        "${playerResponse.playabilityStatus.status}: ${playerResponse.playabilityStatus.reason.orEmpty()}",
                    )
                }
                val streamingData =
                    playerResponse.streamingData
                        ?: throw ProbeFailure("PLAYER_DATA", "Player response has no streamingData")
                val formats = streamingData.formats.orEmpty() + streamingData.adaptiveFormats
                val audioFormats = formats.filter(PlayerResponse.StreamingData.Format::isAudio)
                recorder.audioFormatCount = audioFormats.size
                recorder.directAudioUrlCount = audioFormats.count { !it.url.isNullOrBlank() }
                recorder.cipherAudioCount =
                    audioFormats.count { !it.signatureCipher.isNullOrBlank() || !it.cipher.isNullOrBlank() }
                recorder.nParameterCount = audioFormats.count { it.hasNParameter() }
                recorder.observedTransports = playerResponse.observedTransports()
                if (audioFormats.isEmpty()) {
                    throw ProbeFailure("PLAYER_DATA", "Player response has no audio formats")
                }
                mediaProbeGate.blocker?.let { blocker ->
                    recorder.infrastructureBlocked = true
                    throw ProbeFailure(
                        "MEDIA_INFRASTRUCTURE",
                        "Media probe skipped after the environment blocked googlevideo: $blocker",
                    )
                }

                val mediaProbe =
                    if (PlaybackTransport.SABR in manifest.transports) {
                        recorder.mediaTransport = PlaybackTransport.SABR.name
                        val audioFormat =
                            audioFormats.maxByOrNull { it.bitrate }
                                ?: throw ProbeFailure("SABR_BOOTSTRAP", "No SABR audio format")
                        val rawSabrUrl =
                            streamingData.serverAbrStreamingUrl
                                ?: throw ProbeFailure("SABR_BOOTSTRAP", "Player response has no SABR URL")
                        val processedSabrUrl =
                            if (rawSabrUrl.hasNParameter()) {
                                val config =
                                    requestPlayerConfig
                                        ?: throw ProbeFailure(
                                            "CIPHER_CONFIG",
                                            "SABR n-transform requires a player config",
                                        )
                                cipherService
                                    .processFormats(
                                        playerUrl = config.playerUrl,
                                        formats =
                                            listOf(
                                                audioFormat.copy(
                                                    url = rawSabrUrl,
                                                    signatureCipher = null,
                                                    cipher = null,
                                                ),
                                            ),
                                    ).firstOrNull()
                                    ?.url
                                    ?: throw ProbeFailure("CIPHER_PROCESSING", "Failed to n-transform SABR URL")
                            } else {
                                rawSabrUrl
                            }
                        val bootstrap =
                            runCatching {
                                playerResponse
                                    .toSabrBootstrap(manifest.client, audioFormat, gvsToken)
                                    .copy(serverAbrStreamingUrl = requireAllowedSabrUrl(processedSabrUrl))
                            }.getOrElse {
                                throw ProbeFailure("SABR_BOOTSTRAP", it.message ?: it::class.simpleName.orEmpty())
                            }
                        probeSabrMedia(httpClient, bootstrap) { recorder.sabrResponseCount++ }
                    } else {
                        recorder.mediaTransport = PlaybackTransport.DIRECT.name
                        val safeRawFormats =
                            audioFormats.filter { format ->
                                !format.url.isNullOrBlank() && !format.hasNParameter()
                            }
                        val processedFormats =
                            if (
                                audioFormats.any {
                                    !it.signatureCipher.isNullOrBlank() || !it.cipher.isNullOrBlank() || it.hasNParameter()
                                }
                            ) {
                                val config =
                                    requestPlayerConfig
                                        ?: if (safeRawFormats.isNotEmpty()) {
                                            null
                                        } else {
                                            throw ProbeFailure(
                                                "CIPHER_CONFIG",
                                                "Cipher/n-transform formats require a player config",
                                            )
                                        }
                                if (config == null) {
                                    safeRawFormats
                                } else {
                                    runCatching { cipherService.processFormats(config.playerUrl, audioFormats) }
                                        .getOrElse {
                                            if (safeRawFormats.isNotEmpty()) {
                                                recorder.warning = "Cipher processing failed: ${it.message ?: it::class.simpleName}"
                                                safeRawFormats
                                            } else {
                                                throw ProbeFailure(
                                                    "CIPHER_PROCESSING",
                                                    it.message ?: it::class.simpleName.orEmpty(),
                                                )
                                            }
                                        }
                                }
                            } else {
                                audioFormats
                            }
                        recorder.processedAudioUrlCount = processedFormats.count { !it.url.isNullOrBlank() }
                        val format =
                            processedFormats
                                .filter { !it.url.isNullOrBlank() }
                                .maxByOrNull { it.bitrate }
                                ?: throw ProbeFailure("DIRECT_URL", "No final direct audio URL")
                        probeDirectMedia(
                            httpClient = httpClient,
                            client = manifest.client,
                            format = format.copy(url = format.url?.withPoToken(gvsToken)),
                        )
                    }
                recorder.mediaHttpStatuses = mediaProbe.httpStatuses
                recorder.mediaBytes = mediaProbe.bytes
                recorder.mediaResponseCount = mediaProbe.responseCount
                recorder.containerValid = mediaProbe.containerValid
                recorder.infrastructureBlocked = mediaProbe.infrastructureBlocked
                if (mediaProbe.infrastructureBlocked) {
                    mediaProbeGate.blocker = mediaProbe.failure ?: "googlevideo media transport was blocked"
                }
                mediaProbe.failure?.let { failure ->
                    throw ProbeFailure("${recorder.mediaTransport}_MEDIA", failure)
                }
            }
            recorder.result(elapsedMs = Clock.System.now().toEpochMilliseconds() - startedAt)
        } catch (error: ProbeFailure) {
            recorder.result(
                elapsedMs = Clock.System.now().toEpochMilliseconds() - startedAt,
                failureStage = error.stage,
                failureMessage = error.message,
            )
        } catch (error: TimeoutCancellationException) {
            recorder.result(
                elapsedMs = Clock.System.now().toEpochMilliseconds() - startedAt,
                failureStage = "TIMEOUT",
                failureMessage = "Probe exceeded ${CLIENT_PROBE_TIMEOUT_SECONDS}s",
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            recorder.result(
                elapsedMs = Clock.System.now().toEpochMilliseconds() - startedAt,
                failureStage = "REQUEST",
                failureMessage = error.message ?: error::class.simpleName,
            )
        }
    }

    private suspend fun probeDirectMedia(
        httpClient: HttpClient,
        client: YouTubeClient,
        format: PlayerResponse.StreamingData.Format,
    ): MediaProbe {
        val url = format.url ?: return MediaProbe(failure = "Missing direct media URL")
        val targetBytes =
            format.contentLength
                ?.takeIf { it > 0 }
                ?.coerceAtMost(DIRECT_PROBE_TARGET_BYTES)
                ?: DIRECT_PROBE_TARGET_BYTES
        val statuses = mutableListOf<Int>()
        var totalBytes = 0L
        var start = 0L
        var firstBytes = byteArrayOf()
        return try {
            while (start < targetBytes) {
                val end = minOf(start + DIRECT_PROBE_CHUNK_BYTES - 1, targetBytes - 1)
                val response =
                    httpClient.get(url) {
                        header(HttpHeaders.UserAgent, client.userAgent)
                        header(HttpHeaders.Accept, "*/*")
                        header(HttpHeaders.AcceptLanguage, "en-US,en;q=0.9")
                        header(HttpHeaders.AcceptEncoding, "identity")
                        header(HttpHeaders.Range, "bytes=$start-$end")
                        applyPlaybackOriginHeaders(client.clientName)
                        timeout {
                            requestTimeoutMillis = DIRECT_REQUEST_TIMEOUT_SECONDS * 1_000
                            connectTimeoutMillis = DIRECT_REQUEST_TIMEOUT_SECONDS * 1_000
                            socketTimeoutMillis = DIRECT_REQUEST_TIMEOUT_SECONDS * 1_000
                        }
                    }
                statuses += response.status.value
                val responseDetails = response.headers.mediaDiagnostics()
                val channel = response.bodyAsChannel()
                if (response.status.value !in 200..299) {
                    channel.cancel(null)
                    return MediaProbe(
                        httpStatuses = statuses,
                        bytes = totalBytes,
                        responseCount = statuses.size,
                        failure =
                            "range bytes=$start-$end returned HTTP ${response.status.value}" +
                                responseDetails.asDiagnosticSuffix(),
                        infrastructureBlocked = response.headers.isInfrastructureBlocker(),
                    )
                }
                if (response.status.value != 206) {
                    channel.cancel(null)
                    return MediaProbe(
                        httpStatuses = statuses,
                        bytes = totalBytes,
                        responseCount = statuses.size,
                        failure =
                            "range bytes=$start-$end was not honored (HTTP ${response.status.value})" +
                                responseDetails.asDiagnosticSuffix(),
                        infrastructureBlocked = response.headers.isInfrastructureBlocker(),
                    )
                }
                val wanted = (end - start + 1).toInt()
                val buffer = ByteArray(minOf(DIRECT_READ_BUFFER_BYTES, wanted))
                var responseBytes = 0
                while (responseBytes < wanted) {
                    val count = channel.readAvailable(buffer, 0, minOf(buffer.size, wanted - responseBytes))
                    if (count < 0) break
                    if (count == 0) continue
                    if (firstBytes.size < CONTAINER_PREFIX_BYTES) {
                        val copyCount = minOf(count, CONTAINER_PREFIX_BYTES - firstBytes.size)
                        firstBytes += buffer.copyOf(copyCount)
                    }
                    responseBytes += count
                    totalBytes += count
                }
                channel.cancel(null)
                if (responseBytes != wanted) {
                    return MediaProbe(
                        httpStatuses = statuses,
                        bytes = totalBytes,
                        responseCount = statuses.size,
                        failure =
                            "range bytes=$start-$end returned $responseBytes/$wanted media bytes" +
                                responseDetails.asDiagnosticSuffix(),
                        infrastructureBlocked = response.headers.isInfrastructureBlocker(),
                    )
                }
                start = end + 1
            }
            val containerValid = isExpectedContainerHeader(format.mimeType, firstBytes)
            MediaProbe(
                httpStatuses = statuses,
                bytes = totalBytes,
                responseCount = statuses.size,
                containerValid = containerValid,
                failure = if (containerValid) null else "Media prefix does not match ${format.mimeType}",
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            MediaProbe(
                httpStatuses = statuses,
                bytes = totalBytes,
                responseCount = statuses.size,
                failure = error.message ?: error::class.simpleName,
            )
        }
    }

    private suspend fun probeSabrMedia(
        httpClient: HttpClient,
        bootstrap: SabrBootstrap,
        onResponse: () -> Unit,
    ): MediaProbe {
        var responseCount = 0
        var chunkCount = 0
        var byteCount = 0L
        var firstChunk: ByteArray? = null
        var completedNaturally = false
        val stream =
            SabrAudioStream(
                httpClient = httpClient,
                bootstrap = bootstrap,
                onResponse = {
                    responseCount++
                    onResponse()
                },
            )
        return try {
            try {
                withTimeout(SABR_MEDIA_TIMEOUT_SECONDS.seconds) {
                    stream.bytes().collect { chunk ->
                        if (firstChunk == null) firstChunk = chunk
                        chunkCount++
                        byteCount += chunk.size
                        if (
                            byteCount >= SABR_PROBE_MAX_BYTES ||
                            (
                                responseCount >= SABR_PROBE_MIN_RESPONSES &&
                                    chunkCount >= SABR_PROBE_MIN_CHUNKS &&
                                    byteCount >= SABR_PROBE_MIN_BYTES
                            )
                        ) {
                            throw SabrProbeComplete
                        }
                    }
                    completedNaturally = true
                }
            } catch (_: SabrProbeComplete) {
            }
            val containerValid = firstChunk?.let { isExpectedContainerHeader(bootstrap.mimeType, it) } == true
            MediaProbe(
                bytes = byteCount,
                responseCount = responseCount,
                containerValid = containerValid,
                failure =
                    when {
                        chunkCount < 2 -> {
                            "SABR returned no initialization plus media pair"
                        }

                        !containerValid -> {
                            "SABR initialization does not match ${bootstrap.mimeType}"
                        }

                        responseCount < SABR_PROBE_MIN_RESPONSES && !completedNaturally -> {
                            "SABR exceeded the byte bound before a subsequent response"
                        }

                        else -> {
                            null
                        }
                    },
            )
        } catch (error: TimeoutCancellationException) {
            MediaProbe(
                bytes = byteCount,
                responseCount = responseCount,
                failure = "SABR media probe exceeded ${SABR_MEDIA_TIMEOUT_SECONDS}s",
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val failure = error.message ?: error::class.simpleName
            MediaProbe(
                bytes = byteCount,
                responseCount = responseCount,
                failure = failure,
                infrastructureBlocked = failure.isInfrastructureBlocker(),
            )
        }
    }

    private fun writeReports(
        videoId: String,
        playerConfig: PlayerConfig?,
        embeddedPlayerConfig: PlayerConfig?,
        configError: String?,
        visitorDataAvailable: Boolean,
        results: List<ClientProbeResult>,
    ) {
        val reportDir: File = LiveInnerTubeSuite.benchmarkReportDir()
        reportDir.mkdirs()
        val generatedAt = Clock.System.now().toString()
        val markdown =
            buildString {
                appendLine("# Signed-out InnerTube playback matrix")
                appendLine()
                appendLine("Generated: `$generatedAt`")
                appendLine("Video: `$videoId`")
                appendLine("Visitor data: `${if (visitorDataAvailable) "available" else "unavailable"}`")
                appendLine("Player config: `${if (playerConfig != null) "available" else "unavailable"}`")
                appendLine(
                    "Embedded player config: `${if (embeddedPlayerConfig != null) "available" else "unavailable"}` " +
                        "(host flags: `${!embeddedPlayerConfig?.encryptedHostFlags.isNullOrBlank()}`)",
                )
                configError?.let { appendLine("Player-config warning: `${escapeTableCell(it)}`") }
                appendLine()
                appendLine(
                    "A pass requires real audio bytes and a matching container header. Direct probes read sequential " +
                        "256 KiB ranges through 2 MiB; SABR probes stop after bounded initialization and media chunks.",
                )
                appendLine()
                appendLine(
                    "| Client | Lifecycle / mode | Auth | Declared | Token plan | Outcome | Attempts | Observed | Player | Media | Bytes | Detail |",
                )
                appendLine("|---|---|---|---|---|---|---:|---|---|---|---:|---|")
                results.forEach { result ->
                    val manifest = result.plan.manifest
                    val last = result.attempts.lastOrNull()
                    appendLine(
                        "| ${manifest.id} | ${manifest.lifecycle} / ${manifest.selectionMode} | " +
                            "${manifest.authentication.reportName()} | ${manifest.transports.joinToString()} | " +
                            "${result.plan.tokenStrategy} | ${result.outcome} | ${result.attempts.size} | " +
                            "${last?.observedTransports?.joinToString().orEmpty()} | " +
                            "${last?.playerHttpStatus ?: 0} ${last?.playabilityStatus.orEmpty()} | " +
                            "${last?.mediaTransport.orEmpty()} ${last?.mediaHttpStatuses?.joinToString("/").orEmpty()} | " +
                            "${last?.mediaBytes ?: 0} | ${escapeTableCell(
                                result.detail ?: last?.warning ?: last?.failureMessage.orEmpty(),
                            )} |",
                    )
                }
                appendLine()
                appendLine("## Attempt detail")
                appendLine()
                appendLine(
                    "| Client | Token | Player HTTP | Status | Audio | Direct | Cipher | n | Final URLs | Transport | Responses | Bytes | Container | Time | Failure |",
                )
                appendLine("|---|---|---:|---|---:|---:|---:|---:|---:|---|---:|---:|---|---:|---|")
                results.forEach { result ->
                    result.attempts.forEach { attempt ->
                        appendLine(
                            "| ${result.plan.manifest.id} | ${attempt.tokenMode} | ${attempt.playerHttpStatus ?: 0} | " +
                                "${attempt.playabilityStatus.orEmpty()} | ${attempt.audioFormatCount} | " +
                                "${attempt.directAudioUrlCount} | ${attempt.cipherAudioCount} | " +
                                "${attempt.nParameterCount} | ${attempt.processedAudioUrlCount} | " +
                                "${attempt.mediaTransport.orEmpty()} | ${attempt.mediaResponseCount} | " +
                                "${attempt.mediaBytes} | ${attempt.containerValid ?: false} | ${attempt.elapsedMs}ms | " +
                                "${escapeTableCell(
                                    listOfNotNull(attempt.failureStage, attempt.failureMessage, attempt.warning)
                                        .joinToString(": "),
                                )} |",
                        )
                    }
                }
            }
        reportDir.resolve("signed-out-playback-matrix.md").writeText(markdown)
        val json =
            buildJsonObject {
                put("generatedAt", generatedAt)
                put("videoId", videoId)
                put("visitorDataAvailable", visitorDataAvailable)
                put("playerConfigAvailable", playerConfig != null)
                put("embeddedPlayerConfigAvailable", embeddedPlayerConfig != null)
                put("encryptedHostFlagsAvailable", !embeddedPlayerConfig?.encryptedHostFlags.isNullOrBlank())
                put("playerConfigError", configError)
                putJsonArray("results") {
                    results.forEach { result -> add(result.toJson()) }
                }
            }
        reportDir.resolve("signed-out-playback-matrix.json").writeText(
            REPORT_JSON.encodeToString(JsonElement.serializer(), json),
        )
        println(markdown)
        LiveInnerTubeSuite.log(
            "Signed-out playback report written to ${reportDir.resolve("signed-out-playback-matrix.md")}",
        )
    }

    private fun ClientProbeResult.toJson(): JsonElement =
        buildJsonObject {
            put("clientId", plan.manifest.id)
            put("lifecycle", plan.manifest.lifecycle.name)
            put("selectionMode", plan.manifest.selectionMode.name)
            put("authentication", plan.manifest.authentication.reportName())
            putJsonArray("declaredTransports") {
                plan.manifest.transports.forEach { transport -> add(transport.name) }
            }
            put("tokenStrategy", plan.tokenStrategy.name)
            put("playerTokenBinding", plan.playerBinding?.name)
            put("gvsTokenBinding", plan.gvsBinding?.name)
            putJsonArray("unavailableRequiredRules") {
                plan.unavailableRequiredRules.forEach(::add)
            }
            put("outcome", outcome.name)
            put("detail", detail)
            putJsonArray("attempts") {
                attempts.forEach { attempt ->
                    add(
                        buildJsonObject {
                            put("tokenMode", attempt.tokenMode.name)
                            put("playerHttpStatus", attempt.playerHttpStatus)
                            put("playabilityStatus", attempt.playabilityStatus)
                            put("playabilityReason", attempt.playabilityReason)
                            put("audioFormatCount", attempt.audioFormatCount)
                            put("directAudioUrlCount", attempt.directAudioUrlCount)
                            put("cipherAudioCount", attempt.cipherAudioCount)
                            put("nParameterCount", attempt.nParameterCount)
                            put("processedAudioUrlCount", attempt.processedAudioUrlCount)
                            putJsonArray("observedTransports") {
                                attempt.observedTransports.forEach(::add)
                            }
                            put("mediaTransport", attempt.mediaTransport)
                            putJsonArray("mediaHttpStatuses") {
                                attempt.mediaHttpStatuses.forEach(::add)
                            }
                            put("mediaResponseCount", attempt.mediaResponseCount)
                            put("sabrResponseCount", attempt.sabrResponseCount)
                            put("mediaBytes", attempt.mediaBytes)
                            put("containerValid", attempt.containerValid)
                            put("elapsedMs", attempt.elapsedMs)
                            put("failureStage", attempt.failureStage)
                            put("failureMessage", attempt.failureMessage)
                            put("warning", attempt.warning)
                            put("infrastructureBlocked", attempt.infrastructureBlocked)
                        },
                    )
                }
            }
        }

    private fun PlayerResponse.observedTransports(): Set<String> =
        buildSet {
            val streaming = streamingData ?: return@buildSet
            val formats = streaming.formats.orEmpty() + streaming.adaptiveFormats
            if (formats.any { !it.url.isNullOrBlank() || !it.signatureCipher.isNullOrBlank() || !it.cipher.isNullOrBlank() }) {
                add(PlaybackTransport.DIRECT.name)
            }
            if (!streaming.serverAbrStreamingUrl.isNullOrBlank()) add(PlaybackTransport.SABR.name)
            if (!streaming.hlsManifestUrl.isNullOrBlank()) add(PlaybackTransport.HLS.name)
            if (!streaming.dashManifestUrl.isNullOrBlank()) add(PlaybackTransport.DASH.name)
        }

    private fun PlayerResponse.StreamingData.Format.hasNParameter(): Boolean =
        listOfNotNull(url, signatureCipher, cipher).any { value -> value.hasNParameter() }

    private fun String.hasNParameter(): Boolean = Regex("(?:[?&]|%26)n(?:=|%3[dD])", RegexOption.IGNORE_CASE).containsMatchIn(this)

    private fun Headers.mediaDiagnostics(): String =
        listOfNotNull(
            get(HttpHeaders.ContentType)?.let { "type=$it" },
            get(HttpHeaders.ContentLength)?.let { "length=$it" },
            get(HttpHeaders.ContentRange)?.let { "range=$it" },
            get(HttpHeaders.Allow)?.let { "allow=$it" },
            get(HttpHeaders.Server)?.let { "server=$it" },
        ).joinToString()

    private fun Headers.isInfrastructureBlocker(): Boolean =
        get(HttpHeaders.ContentType)?.startsWith("text/html", ignoreCase = true) == true &&
            get(HttpHeaders.Server)?.contains("openresty", ignoreCase = true) == true

    private fun String?.isInfrastructureBlocker(): Boolean {
        val value = this ?: return false
        return value.contains("type=text/html", ignoreCase = true) &&
            value.contains("server=openresty", ignoreCase = true)
    }

    private fun String.asDiagnosticSuffix(): String = takeIf(String::isNotEmpty)?.let { " ($it)" }.orEmpty()

    private fun String.withPoToken(poToken: String?): String {
        if (poToken.isNullOrBlank() || contains("&pot=") || contains("?pot=")) return this
        val separator =
            if ('?' in this) {
                "&"
            } else {
                "?"
            }
        return "$this${separator}pot=${poToken.replace("+", "%2B").replace("/", "%2F").replace("=", "%3D")}"
    }

    private fun io.ktor.client.request.HttpRequestBuilder.applyPlaybackOriginHeaders(clientName: String) {
        when (clientName) {
            "WEB_REMIX" -> {
                header(HttpHeaders.Referrer, "https://music.youtube.com/")
                header(HttpHeaders.Origin, "https://music.youtube.com")
            }

            "MWEB" -> {
                header(HttpHeaders.Referrer, "https://m.youtube.com/")
                header(HttpHeaders.Origin, "https://m.youtube.com")
            }

            "WEB_EMBEDDED_PLAYER" -> {
                header(HttpHeaders.Referrer, "https://www.youtube-nocookie.com/")
                header(HttpHeaders.Origin, "https://www.youtube-nocookie.com")
            }

            "WEB_CREATOR" -> {
                header(HttpHeaders.Referrer, "https://studio.youtube.com/")
                header(HttpHeaders.Origin, "https://studio.youtube.com")
            }

            else -> {
                header(HttpHeaders.Referrer, "https://www.youtube.com/")
                header(HttpHeaders.Origin, "https://www.youtube.com")
            }
        }
    }

    private fun isExpectedContainerHeader(
        mimeType: String,
        bytes: ByteArray,
    ): Boolean =
        when (mimeType.substringBefore(';').trim()) {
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

            else -> {
                bytes.isNotEmpty()
            }
        }

    private fun PoTokenResult.tokenFor(binding: PoTokenBinding): String =
        when (binding) {
            PoTokenBinding.VIDEO_ID -> streamingDataToken
            PoTokenBinding.VISITOR_DATA -> playerRequestToken
        }

    private fun AuthenticationPolicy.reportName(): String =
        when (this) {
            AuthenticationPolicy.UNSUPPORTED -> "NONE"
            AuthenticationPolicy.OPTIONAL -> "OPTIONAL"
            AuthenticationPolicy.REQUIRED -> "REQUIRED"
        }

    private fun escapeTableCell(value: String): String = value.replace("|", "\\|").replace("\n", " ")

    private class CachedWebToken(
        private val provider: DesktopTokenProvider,
        private val videoId: String,
        private val visitorData: String?,
    ) {
        private var attempted = false
        private var value: PoTokenResult? = null
        var error: String? = null
            private set

        suspend fun get(): PoTokenResult? {
            if (attempted) return value
            attempted = true
            val binding = visitorData
            if (binding.isNullOrBlank()) {
                error = "Cannot mint a signed-out Web PO token without visitor data"
                return null
            }
            value =
                try {
                    provider.getPoToken(videoId, binding)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    error = failure.message ?: failure::class.simpleName
                    null
                }
            if (value == null && error == null) error = "Web PO-token provider returned no token"
            return value
        }
    }

    private class ProbePacer {
        private var previousClientId: String? = null

        suspend fun beforeAttempt(
            clientId: String,
            mode: ProbeTokenMode,
        ) {
            val previous = previousClientId
            if (previous != null) {
                if (previous == clientId) {
                    LiveInnerTubeSuite.pauseBetweenStreams("$clientId $mode retry")
                } else {
                    LiveInnerTubeSuite.pauseBetweenGroups("$clientId $mode")
                }
            }
            previousClientId = clientId
        }
    }

    private data class MediaProbe(
        val httpStatuses: List<Int> = emptyList(),
        val bytes: Long = 0,
        val responseCount: Int = 0,
        val containerValid: Boolean? = null,
        val failure: String? = null,
        val infrastructureBlocked: Boolean = false,
    )

    private data class PlaybackProbeAttempt(
        val tokenMode: ProbeTokenMode,
        val playerHttpStatus: Int?,
        val playabilityStatus: String?,
        val playabilityReason: String?,
        val audioFormatCount: Int,
        val directAudioUrlCount: Int,
        val cipherAudioCount: Int,
        val nParameterCount: Int,
        val processedAudioUrlCount: Int,
        val observedTransports: Set<String>,
        val mediaTransport: String?,
        val mediaHttpStatuses: List<Int>,
        val mediaResponseCount: Int,
        val sabrResponseCount: Int,
        val mediaBytes: Long,
        val containerValid: Boolean?,
        val elapsedMs: Long,
        val failureStage: String?,
        val failureMessage: String?,
        val warning: String?,
        val infrastructureBlocked: Boolean,
    ) {
        val success: Boolean
            get() = failureMessage == null && mediaBytes > 0 && containerValid == true
    }

    private class AttemptRecorder(
        private val tokenMode: ProbeTokenMode,
    ) {
        var playerHttpStatus: Int? = null
        var playabilityStatus: String? = null
        var playabilityReason: String? = null
        var audioFormatCount: Int = 0
        var directAudioUrlCount: Int = 0
        var cipherAudioCount: Int = 0
        var nParameterCount: Int = 0
        var processedAudioUrlCount: Int = 0
        var observedTransports: Set<String> = emptySet()
        var mediaTransport: String? = null
        var mediaHttpStatuses: List<Int> = emptyList()
        var mediaResponseCount: Int = 0
        var sabrResponseCount: Int = 0
        var mediaBytes: Long = 0
        var containerValid: Boolean? = null
        var warning: String? = null
        var infrastructureBlocked: Boolean = false

        fun result(
            elapsedMs: Long,
            failureStage: String? = null,
            failureMessage: String? = null,
        ) = PlaybackProbeAttempt(
            tokenMode = tokenMode,
            playerHttpStatus = playerHttpStatus,
            playabilityStatus = playabilityStatus,
            playabilityReason = playabilityReason,
            audioFormatCount = audioFormatCount,
            directAudioUrlCount = directAudioUrlCount,
            cipherAudioCount = cipherAudioCount,
            nParameterCount = nParameterCount,
            processedAudioUrlCount = processedAudioUrlCount,
            observedTransports = observedTransports,
            mediaTransport = mediaTransport,
            mediaHttpStatuses = mediaHttpStatuses,
            mediaResponseCount = mediaResponseCount,
            sabrResponseCount = sabrResponseCount,
            mediaBytes = mediaBytes,
            containerValid = containerValid,
            elapsedMs = elapsedMs,
            failureStage = failureStage,
            failureMessage = failureMessage,
            warning = warning,
            infrastructureBlocked = infrastructureBlocked,
        )
    }

    private data class ClientProbeResult(
        val plan: SignedOutClientProbePlan,
        val outcome: ClientProbeOutcome,
        val attempts: List<PlaybackProbeAttempt> = emptyList(),
        val detail: String? = null,
    ) {
        val isStrictFailure: Boolean
            get() =
                outcome in
                    setOf(
                        ClientProbeOutcome.FAILED,
                        ClientProbeOutcome.TOKEN_UNAVAILABLE,
                        ClientProbeOutcome.MANIFEST_MISMATCH,
                    )
    }

    private fun PlaybackProbeAttempt.outcomeOr(pass: ClientProbeOutcome): ClientProbeOutcome =
        when {
            success -> pass
            infrastructureBlocked -> ClientProbeOutcome.INFRASTRUCTURE_BLOCKED
            else -> ClientProbeOutcome.FAILED
        }

    private class MediaProbeGate {
        var blocker: String? = null
    }

    private enum class ProbeTokenMode {
        TOKENLESS,
        TOKENED,
    }

    private enum class ClientProbeOutcome {
        PASS_TOKENLESS,
        PASS_TOKENED,
        SKIPPED_REQUIRED_PROVIDER,
        TOKEN_UNAVAILABLE,
        MANIFEST_MISMATCH,
        INFRASTRUCTURE_BLOCKED,
        FAILED,
    }

    private class ProbeFailure(
        val stage: String,
        message: String?,
    ) : Exception(message)

    private object SabrProbeComplete : CancellationException("bounded SABR probe complete")

    private companion object {
        val RESPONSE_JSON = Json { ignoreUnknownKeys = true }
        val REPORT_JSON = Json { prettyPrint = true }

        const val CLIENT_PROBE_TIMEOUT_SECONDS = 120L
        const val DIRECT_REQUEST_TIMEOUT_SECONDS = 15L
        const val DIRECT_PROBE_CHUNK_BYTES = 256L * 1024
        const val DIRECT_PROBE_TARGET_BYTES = 2L * 1024 * 1024
        const val DIRECT_READ_BUFFER_BYTES = 64 * 1024
        const val CONTAINER_PREFIX_BYTES = 16
        const val SABR_MEDIA_TIMEOUT_SECONDS = 60L
        const val SABR_PROBE_MIN_RESPONSES = 2
        const val SABR_PROBE_MIN_CHUNKS = 2
        const val SABR_PROBE_MIN_BYTES = 256L * 1024
        const val SABR_PROBE_MAX_BYTES = 4L * 1024 * 1024
    }
}
