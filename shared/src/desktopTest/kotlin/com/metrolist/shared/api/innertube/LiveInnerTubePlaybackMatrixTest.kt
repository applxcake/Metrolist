package com.metrolist.shared.api.innertube

import com.metrolist.shared.api.innertube.cipher.YouTubeCipherService
import com.metrolist.shared.api.innertube.models.PoTokenBinding
import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.api.innertube.models.response.PlayerResponse
import com.metrolist.shared.api.innertube.sabr.ExperimentalSabrApi
import com.metrolist.shared.api.innertube.sabr.SabrAudioStream
import com.metrolist.shared.api.innertube.sabr.SabrProtocolException
import com.metrolist.shared.api.innertube.sabr.requireAllowedSabrUrl
import com.metrolist.shared.api.innertube.sabr.toSabrBootstrap
import com.metrolist.shared.playback.ffmpeg.AudioPlayer
import com.metrolist.shared.playback.ffmpeg.LiveHttpRangeInputStream
import com.metrolist.shared.playback.ffmpeg.SabrInputStream
import com.metrolist.shared.youtube.playback.DesktopTokenProvider
import com.metrolist.shared.youtube.playback.PoTokenResult
import com.metrolist.shared.youtube.strategy.PlaybackClientCatalog
import com.metrolist.shared.youtube.strategy.PlaybackClientManifest
import com.metrolist.shared.youtube.strategy.PlaybackClientOption
import com.metrolist.shared.youtube.strategy.PlaybackTransport
import com.metrolist.shared.youtube.strategy.PoTokenRequirement
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.URLBuilder
import io.ktor.http.Url
import io.ktor.utils.io.cancel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

@OptIn(ExperimentalSabrApi::class)
class LiveInnerTubePlaybackMatrixTest {
    @Test
    fun everyPlaybackClientPlaysThreeUrlsAndSeeksBothDirections() =
        runBlocking {
            if (!LiveInnerTubeSuite.playbackMatrixEnabled()) return@runBlocking

            val reportFile =
                File(LiveInnerTubeSuite.benchmarkReportDir(), "client-playback-matrix.har.json")
            val results = mutableListOf<PlaybackCaseResult>()
            LiveHttpArchive(reportFile).use { archive ->
                createLiveRecordingHttpClient(archive).use { httpClient ->
                    createLiveRecordingHttpClient(archive).use { tokenHttpClient ->
                        val innerTube = InnerTube(httpClient)
                        val decodedToken = LiveInnerTubeSuite.requireToken()
                        LiveInnerTubeSuite.applyToken(innerTube, decodedToken)
                        val streams = LiveInnerTubeSuite.playbackStreamCases()
                        val clientFilter = LiveInnerTubeSuite.playbackClientFilterIds()
                        val clients =
                            PlaybackClientCatalog.options
                                .filter { clientFilter.isEmpty() || it.id.uppercase() in clientFilter }
                                .sortedWith(
                                    compareByDescending<PlaybackClientOption> { it.client.useSabr }
                                        .thenBy { it.id },
                                )
                        require(clients.isNotEmpty()) { "The playback client filter selected no clients." }
                        val tokenProvider = DesktopTokenProvider(tokenHttpClient)
                        val cipherService = YouTubeCipherService(httpClient)

                        try {
                            LiveInnerTubeSuite.log(
                                "SESSION authenticated=${decodedToken.cookie.isNotBlank()} " +
                                    "visitorData=${decodedToken.visitorData.isNotBlank()} " +
                                    "dataSync=${decodedToken.dataSyncId.isNotBlank()} " +
                                    "authUserConfigured=${decodedToken.authUser.isNotBlank()} " +
                                    "poProviders=${tokenProvider.capabilities.providers.joinToString()}",
                            )
                            LiveInnerTubeSuite.log(
                                "Starting playback matrix: clients=${clients.size} urls=${streams.size} " +
                                    "cases=${clients.size * streams.size} sabrClients=${clients.count { it.client.useSabr }} " +
                                    "playback=30s+30s+30s seeks=forward+backward " +
                                    "caseDelay=${LiveInnerTubeSuite.playbackCaseDelayMs() / 1000}s " +
                                    "strictFailures=${LiveInnerTubeSuite.failOnClientFailures()}",
                            )
                            LiveInnerTubeSuite.log("Sanitized HAR report: ${reportFile.absolutePath}")
                            var caseIndex = 0
                            clients.forEachIndexed { clientIndex, option ->
                                val manifest = option.manifest
                                LiveInnerTubeSuite.log(
                                    "CLIENT ${clientIndex + 1}/${clients.size}: id=${manifest.id} " +
                                        "name=${option.displayName} api=${option.client.clientName}/${option.client.clientVersion} " +
                                        "clientId=${option.client.clientId} transport=${manifest.transports.joinToString()} " +
                                        "lifecycle=${manifest.lifecycle} mode=${manifest.selectionMode} auth=${manifest.authentication}",
                                )
                                streams.forEach { stream ->
                                    if (caseIndex > 0) {
                                        LiveInnerTubeSuite.pauseBetweenPlaybackCases(
                                            "${manifest.id} ${stream.displayName} ${stream.videoId}",
                                        )
                                    }
                                    caseIndex++
                                    val context =
                                        LiveHttpArchive.CaseContext(
                                            clientId = manifest.id,
                                            clientName = option.client.clientName,
                                            clientVersion = option.client.clientVersion,
                                            transport =
                                                if (option.client.useSabr) {
                                                    PlaybackTransport.SABR.name
                                                } else {
                                                    PlaybackTransport.DIRECT.name
                                                },
                                            streamName = stream.displayName,
                                            videoId = stream.videoId,
                                        )
                                    archive.beginCase(context)
                                    LiveInnerTubeSuite.log(
                                        "START PLAYBACK case=$caseIndex/${clients.size * streams.size} " +
                                            "client=${manifest.id} transport=${context.transport} " +
                                            "stream=${stream.displayName} videoId=${stream.videoId}",
                                    )
                                    val result =
                                        probePlaybackCase(
                                            innerTube = innerTube,
                                            cipherService = cipherService,
                                            tokenProvider = tokenProvider,
                                            manifest = manifest,
                                            stream = stream,
                                            archive = archive,
                                            archiveContext = context,
                                        )
                                    results += result
                                    archive.endCase(result.toJson())
                                    if (result.failure != null) {
                                        LiveInnerTubeSuite.log(
                                            "PLAYBACK FAILURE client=${manifest.id} stream=${stream.displayName} " +
                                                "stage=${result.stage} detail=${result.failure}",
                                        )
                                    } else if (result.isCapabilityFailure()) {
                                        LiveInnerTubeSuite.log(
                                            "PLAYBACK CAPABILITY FAILURE client=${manifest.id} " +
                                                "stream=${stream.displayName} playbackCompleted=true " +
                                                "unavailableProviders=${result.unavailablePoTokenProviders.joinToString()}",
                                        )
                                    } else {
                                        LiveInnerTubeSuite.log(
                                            "PLAYBACK PASS client=${manifest.id} stream=${stream.displayName} " +
                                                "positions=${result.positionsMs.joinToString("/")}ms " +
                                                "sabrResponses=${result.sabrResponseCount} elapsed=${result.elapsedMs}ms",
                                        )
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
                    }
                }
            }

            val filter = LiveInnerTubeSuite.playbackClientFilterIds()
            val expectedCount =
                PlaybackClientCatalog.options.count { filter.isEmpty() || it.id.uppercase() in filter } *
                    LiveInnerTubeSuite.playbackStreamCases().size
            assertEquals(expectedCount, results.size, "Not every selected client/URL combination produced a result")
            val failures = results.filter { it.failure != null }
            val capabilityFailures = results.filter(PlaybackCaseResult::isCapabilityFailure)
            LiveInnerTubeSuite.log(
                "Playback matrix complete: cases=${results.size} " +
                    "passes=${results.size - failures.size - capabilityFailures.size} " +
                    "failures=${failures.size} capabilityFailures=${capabilityFailures.size} " +
                    "report=${reportFile.absolutePath}",
            )
            if (LiveInnerTubeSuite.failOnClientFailures()) {
                assertTrue(
                    failures.isEmpty() && capabilityFailures.isEmpty(),
                    buildString {
                        appendLine("Playback matrix failures:")
                        failures.forEach { result ->
                            appendLine("${result.clientId} ${result.streamName}: ${result.stage}: ${result.failure}")
                        }
                        capabilityFailures.forEach { result ->
                            appendLine(
                                "${result.clientId} ${result.streamName}: unavailable PO token providers: " +
                                    result.unavailablePoTokenProviders.joinToString(),
                            )
                        }
                    },
                )
            }
        }

    private suspend fun probePlaybackCase(
        innerTube: InnerTube,
        cipherService: YouTubeCipherService,
        tokenProvider: DesktopTokenProvider,
        manifest: PlaybackClientManifest,
        stream: LiveInnerTubeSuite.StreamCase,
        archive: LiveHttpArchive,
        archiveContext: LiveHttpArchive.CaseContext,
    ): PlaybackCaseResult {
        val startedAt = Clock.System.now().toEpochMilliseconds()
        var stage = "setup"
        val positions = mutableListOf<Long>()
        val playbackWindows = mutableListOf<PlaybackWindowResult>()
        val seeks = mutableListOf<PlaybackSeekResult>()
        val sabrResponseCount = AtomicInteger()
        var tokenAvailable = false
        var unavailablePoTokenProviders = emptyList<String>()
        var actualTransport =
            if (manifest.client.useSabr) PlaybackTransport.SABR.name else PlaybackTransport.DIRECT.name
        return try {
            withTimeout(CASE_TIMEOUT) {
                stage = "player_config"
                val playerConfig =
                    if (manifest.request.encryptedHostFlags) {
                        LiveInnerTubeSuite.fetchEmbeddedPlayerConfig(innerTube.httpClient, innerTube, stream.videoId)
                    } else {
                        LiveInnerTubeSuite.fetchPlayerConfig(innerTube.httpClient, innerTube, stream.videoId)
                    }
                val visitorData =
                    innerTube.visitorData
                        ?: innerTube.fetchFreshVisitorData()
                        ?: error("No visitor data is available for this playback session")
                val relevantTokenRules = listOf(manifest.poTokens.player, manifest.poTokens.gvs)
                val canMintPoToken =
                    relevantTokenRules.any { rule ->
                        rule.requirement != PoTokenRequirement.NONE &&
                            rule.providers.any { it in tokenProvider.capabilities.providers }
                    }
                val poToken =
                    if (canMintPoToken) {
                        stage = "po_token"
                        tokenProvider.getPoToken(stream.videoId, visitorData, innerTube.cookie)
                    } else {
                        null
                    }
                tokenAvailable = poToken != null
                unavailablePoTokenProviders =
                    relevantTokenRules
                        .filter { it.requirement == PoTokenRequirement.REQUIRED }
                        .flatMap { rule ->
                            val availableProviders = rule.providers.intersect(tokenProvider.capabilities.providers)
                            when {
                                availableProviders.isEmpty() -> rule.providers
                                poToken == null -> availableProviders
                                else -> emptySet()
                            }
                        }.map { it.name }
                        .distinct()
                LiveInnerTubeSuite.log(
                    "SESSION CASE client=${manifest.id} videoId=${stream.videoId} " +
                        "loginSupported=${manifest.client.loginSupported} loginRequired=${manifest.client.loginRequired} " +
                        "playerToken=${manifest.poTokens.player.requirement}/${manifest.poTokens.player.binding} " +
                        "gvsToken=${manifest.poTokens.gvs.requirement}/${manifest.poTokens.gvs.binding} " +
                        "tokenMinted=$tokenAvailable unavailableProviders=${unavailablePoTokenProviders.joinToString()}",
                )

                stage = "player_request"
                val httpResponse =
                    innerTube.player(
                        client = manifest.client,
                        videoId = stream.videoId,
                        signatureTimestamp = playerConfig.signatureTimestamp,
                        poToken =
                            manifest.poTokens.player.binding
                                ?.let { poToken?.tokenFor(it) },
                        requestVisitorData = poToken?.visitorData ?: visitorData,
                        encryptedHostFlags = playerConfig.encryptedHostFlags,
                    )
                val responseBody = httpResponse.bodyAsText()
                check(httpResponse.status.value in 200..299) { "Player request returned HTTP ${httpResponse.status.value}" }
                val response =
                    try {
                        RESPONSE_JSON.decodeFromString<PlayerResponse>(responseBody)
                    } catch (error: Exception) {
                        throw IllegalStateException("Player response decoding failed", error)
                    }
                check(response.playabilityStatus.status == "OK") {
                    "Player status ${response.playabilityStatus.status}"
                }
                val formats =
                    response.streamingData
                        ?.let { streamingData ->
                            streamingData.formats.orEmpty() + streamingData.adaptiveFormats
                        }.orEmpty()
                val audioFormats = formats.filter(PlayerResponse.StreamingData.Format::isAudio)
                check(audioFormats.isNotEmpty()) { "Player response has no audio formats" }
                val gvsToken =
                    manifest.poTokens.gvs.binding
                        ?.let { poToken?.tokenFor(it) }

                stage = "media_prepare"
                var media =
                    if (manifest.client.useSabr) {
                        val resolvedContext = archive.updateCaseTransport(archiveContext, PlaybackTransport.SABR.name)
                        createSabrMedia(
                            innerTube = innerTube,
                            cipherService = cipherService,
                            client = manifest.client,
                            profileId = manifest.id,
                            playerConfigUrl = playerConfig.playerUrl,
                            response = response,
                            audioFormats = audioFormats,
                            poToken = gvsToken,
                            archive = archive,
                            archiveContext = resolvedContext,
                            responseCount = sabrResponseCount,
                        )
                    } else {
                        val directMedia =
                            try {
                                createDirectMedia(
                                    innerTube = innerTube,
                                    cipherService = cipherService,
                                    client = manifest.client,
                                    playerConfigUrl = playerConfig.playerUrl,
                                    audioFormats = audioFormats,
                                    poToken = gvsToken,
                                )
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                LiveInnerTubeSuite.log(
                                    "DIRECT SETUP UNAVAILABLE client=${manifest.id} videoId=${stream.videoId} " +
                                        "type=${error::class.simpleName}; attempting SABR",
                                )
                                null
                            }
                        directMedia ?: run {
                            actualTransport = PlaybackTransport.SABR.name
                            val resolvedContext = archive.updateCaseTransport(archiveContext, PlaybackTransport.SABR.name)
                            LiveInnerTubeSuite.log(
                                "TRANSPORT FALLBACK client=${manifest.id} videoId=${stream.videoId} " +
                                    "declared=DIRECT resolved=SABR",
                            )
                            createSabrMedia(
                                innerTube = innerTube,
                                cipherService = cipherService,
                                client = manifest.client,
                                profileId = manifest.id,
                                playerConfigUrl = playerConfig.playerUrl,
                                response = response,
                                audioFormats = audioFormats,
                                poToken = gvsToken,
                                archive = archive,
                                archiveContext = resolvedContext,
                                responseCount = sabrResponseCount,
                            )
                        }
                    }
                actualTransport = media.transport
                val playbackFailure = AtomicReference<Throwable?>()
                val completed = AtomicBoolean()
                val player =
                    AudioPlayer(
                        onPlaybackCompleted = { completed.set(true) },
                        onPlaybackFailed = { _, error -> playbackFailure.compareAndSet(null, error) },
                    )
                try {
                    player.setVolume(0f)
                    var prepared = player.loadStream(media.input, media.maximumSize)
                    if (!prepared && media.transport == PlaybackTransport.DIRECT.name) {
                        actualTransport = PlaybackTransport.SABR.name
                        val resolvedContext = archive.updateCaseTransport(archiveContext, PlaybackTransport.SABR.name)
                        LiveInnerTubeSuite.log(
                            "TRANSPORT FALLBACK client=${manifest.id} videoId=${stream.videoId} " +
                                "declared=DIRECT resolved=SABR reason=direct_prepare_failed",
                        )
                        media =
                            createSabrMedia(
                                innerTube = innerTube,
                                cipherService = cipherService,
                                client = manifest.client,
                                profileId = manifest.id,
                                playerConfigUrl = playerConfig.playerUrl,
                                response = response,
                                audioFormats = audioFormats,
                                poToken = gvsToken,
                                archive = archive,
                                archiveContext = resolvedContext,
                                responseCount = sabrResponseCount,
                            )
                        prepared = player.loadStream(media.input, media.maximumSize)
                    }
                    check(prepared) { "FFmpeg could not prepare the media stream" }

                    stage = "initial_playback"
                    awaitPosition(player, minimumMs = 1_000L, playbackFailure, completed)
                    val initialWindow = playWindow("initial", player, playbackFailure, completed)
                    playbackWindows += initialWindow
                    positions += initialWindow.endPositionMs

                    stage = "forward_seek"
                    val forwardStart = player.getCurrentPosition()
                    val forwardTarget = forwardSeekTarget(forwardStart, player.getDuration())
                    LiveInnerTubeSuite.log(
                        "SEEK FORWARD client=${manifest.id} videoId=${stream.videoId} " +
                            "from=${forwardStart}ms target=${forwardTarget}ms duration=${player.getDuration()}ms",
                    )
                    player.seekTo(forwardTarget)
                    awaitSeek(player, forwardTarget, playbackFailure, completed)
                    seeks += PlaybackSeekResult("FORWARD", forwardStart, forwardTarget, player.getCurrentPosition())
                    val forwardWindow = playWindow("after-forward-seek", player, playbackFailure, completed)
                    playbackWindows += forwardWindow
                    positions += forwardWindow.endPositionMs

                    stage = "backward_seek"
                    val backwardStart = player.getCurrentPosition()
                    val backwardTarget = (backwardStart - BACKWARD_SEEK_DISTANCE_MS).coerceAtLeast(MIN_BACKWARD_TARGET_MS)
                    check(backwardTarget < backwardStart - MIN_SEEK_DISTANCE_MS) {
                        "Track did not advance far enough for a backward seek"
                    }
                    LiveInnerTubeSuite.log(
                        "SEEK BACKWARD client=${manifest.id} videoId=${stream.videoId} " +
                            "from=${backwardStart}ms target=${backwardTarget}ms",
                    )
                    player.seekTo(backwardTarget)
                    awaitSeek(player, backwardTarget, playbackFailure, completed)
                    seeks += PlaybackSeekResult("BACKWARD", backwardStart, backwardTarget, player.getCurrentPosition())
                    val backwardWindow = playWindow("after-backward-seek", player, playbackFailure, completed)
                    playbackWindows += backwardWindow
                    positions += backwardWindow.endPositionMs
                    stage = "complete"
                } finally {
                    player.close()
                    runCatching { media.input.close() }
                }
            }
            PlaybackCaseResult(
                clientId = manifest.id,
                transport = actualTransport,
                streamName = stream.displayName,
                videoId = stream.videoId,
                stage = stage,
                tokenAvailable = tokenAvailable,
                unavailablePoTokenProviders = unavailablePoTokenProviders,
                positionsMs = positions,
                playbackWindows = playbackWindows,
                seeks = seeks,
                sabrResponseCount = sabrResponseCount.get(),
                elapsedMs = Clock.System.now().toEpochMilliseconds() - startedAt,
                failure = null,
            )
        } catch (cancelled: CancellationException) {
            if (cancelled is TimeoutCancellationException) {
                PlaybackCaseResult(
                    clientId = manifest.id,
                    transport = actualTransport,
                    streamName = stream.displayName,
                    videoId = stream.videoId,
                    stage = stage,
                    tokenAvailable = tokenAvailable,
                    unavailablePoTokenProviders = unavailablePoTokenProviders,
                    positionsMs = positions,
                    playbackWindows = playbackWindows,
                    seeks = seeks,
                    sabrResponseCount = sabrResponseCount.get(),
                    elapsedMs = Clock.System.now().toEpochMilliseconds() - startedAt,
                    failure = "Case exceeded ${CASE_TIMEOUT.inWholeSeconds}s",
                )
            } else {
                throw cancelled
            }
        } catch (error: Exception) {
            PlaybackCaseResult(
                clientId = manifest.id,
                transport = actualTransport,
                streamName = stream.displayName,
                videoId = stream.videoId,
                stage = stage,
                tokenAvailable = tokenAvailable,
                unavailablePoTokenProviders = unavailablePoTokenProviders,
                positionsMs = positions,
                playbackWindows = playbackWindows,
                seeks = seeks,
                sabrResponseCount = sabrResponseCount.get(),
                elapsedMs = Clock.System.now().toEpochMilliseconds() - startedAt,
                failure = safeFailure(error),
            )
        }
    }

    private suspend fun createSabrMedia(
        innerTube: InnerTube,
        cipherService: YouTubeCipherService,
        client: YouTubeClient,
        profileId: String,
        playerConfigUrl: String,
        response: PlayerResponse,
        audioFormats: List<PlayerResponse.StreamingData.Format>,
        poToken: String?,
        archive: LiveHttpArchive,
        archiveContext: LiveHttpArchive.CaseContext,
        responseCount: AtomicInteger,
    ): PlaybackMedia {
        val audioFormat = audioFormats.maxByOrNull { it.bitrate } ?: error("SABR response has no audio format")
        val rawUrl = response.streamingData?.serverAbrStreamingUrl ?: error("Player response has no SABR URL")
        val processedUrl =
            if (rawUrl.hasNParameter()) {
                cipherService
                    .processFormats(
                        playerConfigUrl,
                        listOf(audioFormat.copy(url = rawUrl, signatureCipher = null, cipher = null)),
                    ).firstOrNull()
                    ?.url
                    ?: error("SABR URL n-transform failed")
            } else {
                rawUrl
            }
        val bootstrap =
            response
                .toSabrBootstrap(
                    client = if (client.useSabr) client else client.copy(useSabr = true),
                    audioFormat = audioFormat,
                    poToken = poToken,
                ).copy(serverAbrStreamingUrl = requireAllowedSabrUrl(processedUrl))
        val input =
            SabrInputStream(
                mediaSize = bootstrap.contentLengthBytes,
                streamFactory = { initialPlayerTimeMs, playbackPositionMs ->
                    SabrAudioStream(
                        httpClient = innerTube.httpClient,
                        bootstrap = bootstrap,
                        playbackPositionMs = playbackPositionMs,
                        initialPlayerTimeMs = initialPlayerTimeMs,
                        onResponse = { diagnostics ->
                            responseCount.incrementAndGet()
                            archive.recordSabrDiagnostics(archiveContext, diagnostics)
                            LiveInnerTubeSuite.log(
                                "SABR RESPONSE client=$profileId request=${diagnostics.requestNumber} " +
                                    "requestTime=${diagnostics.requestPlayerTimeMs}ms " +
                                    "playbackTime=${diagnostics.observedPlaybackPositionMs}ms " +
                                    "segments=${diagnostics.receivedSequences.joinToString()} " +
                                    "buffered=${diagnostics.bufferedRanges.joinToString {
                                        "${it.startSegmentIndex}-${it.endSegmentIndex}"
                                    }} readahead=${diagnostics.minAudioReadaheadMs}..${diagnostics.targetAudioReadaheadMs}ms " +
                                    "backoff=${diagnostics.backoffTimeMs}ms",
                            )
                        },
                    ).chunks()
                },
            )
        return PlaybackMedia(
            input = input,
            maximumSize = maximumInputSize(bootstrap.contentLengthBytes),
            transport = PlaybackTransport.SABR.name,
        )
    }

    private suspend fun createDirectMedia(
        innerTube: InnerTube,
        cipherService: YouTubeCipherService,
        client: YouTubeClient,
        playerConfigUrl: String,
        audioFormats: List<PlayerResponse.StreamingData.Format>,
        poToken: String?,
    ): PlaybackMedia? {
        val directFormats =
            audioFormats.filter { format ->
                !format.url.isNullOrBlank() ||
                    !format.signatureCipher.isNullOrBlank() ||
                    !format.cipher.isNullOrBlank()
            }
        if (directFormats.isEmpty()) return null
        val processedFormats = cipherService.processFormats(playerConfigUrl, directFormats)
        val format =
            processedFormats
                .filter { !it.url.isNullOrBlank() }
                .maxByOrNull { it.bitrate }
                ?: return null
        val url = checkNotNull(format.url).withPoToken(poToken)
        val headers = playbackHeaders(client)
        val contentLength = resolveDirectContentLength(innerTube, format, url, headers)
        return PlaybackMedia(
            input =
                LiveHttpRangeInputStream(
                    httpClient = innerTube.httpClient,
                    url = url,
                    requestHeaders = headers,
                    mediaSize = contentLength,
                ),
            maximumSize = maximumInputSize(contentLength),
            transport = PlaybackTransport.DIRECT.name,
        )
    }

    private suspend fun resolveDirectContentLength(
        innerTube: InnerTube,
        format: PlayerResponse.StreamingData.Format,
        url: String,
        headers: Map<String, String>,
    ): Long {
        format.contentLength?.takeIf { it > 0L }?.let { return it }
        runCatching { Url(url).parameters["clen"]?.toLongOrNull() }
            .getOrNull()
            ?.takeIf { it > 0L }
            ?.let { return it }
        val response =
            innerTube.httpClient.get(url) {
                headers.forEach { (name, value) -> header(name, value) }
                header(HttpHeaders.AcceptEncoding, "identity")
                header(HttpHeaders.Range, "bytes=0-0")
            }
        return try {
            check(response.status.value == 206) { "Direct media length probe returned HTTP ${response.status.value}" }
            response.headers[HttpHeaders.ContentRange]
                ?.substringAfterLast('/')
                ?.toLongOrNull()
                ?.takeIf { it > 0L }
                ?: error("Direct media range response has no total length")
        } finally {
            response.bodyAsChannel().cancel(null)
        }
    }

    private suspend fun playWindow(
        name: String,
        player: AudioPlayer,
        playbackFailure: AtomicReference<Throwable?>,
        completed: AtomicBoolean,
    ): PlaybackWindowResult {
        val startPosition = player.getCurrentPosition()
        val elapsed = TimeSource.Monotonic.markNow()
        while (elapsed.elapsedNow() < PLAYBACK_WINDOW) {
            ensurePlaybackHealthy(player, playbackFailure, completed)
            player.getCurrentPosition()
            delay(PLAYBACK_POLL_INTERVAL)
        }
        val endPosition = player.getCurrentPosition()
        check(endPosition - startPosition >= MIN_WINDOW_PROGRESS_MS) {
            "$name playback advanced only ${endPosition - startPosition}ms during ${PLAYBACK_WINDOW.inWholeSeconds}s"
        }
        LiveInnerTubeSuite.log(
            "PLAYBACK WINDOW $name start=${startPosition}ms end=${endPosition}ms " +
                "progress=${endPosition - startPosition}ms",
        )
        return PlaybackWindowResult(
            name = name,
            startPositionMs = startPosition,
            endPositionMs = endPosition,
            wallClockMs = elapsed.elapsedNow().inWholeMilliseconds,
        )
    }

    private suspend fun awaitPosition(
        player: AudioPlayer,
        minimumMs: Long,
        playbackFailure: AtomicReference<Throwable?>,
        completed: AtomicBoolean,
    ) {
        withTimeout(PLAYBACK_START_TIMEOUT) {
            while (player.getCurrentPosition() < minimumMs) {
                ensurePlaybackHealthy(player, playbackFailure, completed)
                delay(PLAYBACK_POLL_INTERVAL)
            }
        }
    }

    private suspend fun awaitSeek(
        player: AudioPlayer,
        targetMs: Long,
        playbackFailure: AtomicReference<Throwable?>,
        completed: AtomicBoolean,
    ) {
        withTimeout(SEEK_TIMEOUT) {
            while (abs(player.getCurrentPosition() - targetMs) > SEEK_TOLERANCE_MS) {
                ensurePlaybackHealthy(player, playbackFailure, completed)
                delay(PLAYBACK_POLL_INTERVAL)
            }
        }
    }

    private fun ensurePlaybackHealthy(
        player: AudioPlayer,
        playbackFailure: AtomicReference<Throwable?>,
        completed: AtomicBoolean,
    ) {
        playbackFailure.get()?.let { throw IllegalStateException("Audio playback failed", it) }
        check(!completed.get()) { "Audio playback reached EOF before the probe completed" }
        check(player.isPlaying()) { "Audio renderer is not playing" }
    }

    private fun forwardSeekTarget(
        currentMs: Long,
        durationMs: Long,
    ): Long {
        val latestSafeTarget = durationMs - PLAYBACK_WINDOW.inWholeMilliseconds - SEEK_END_MARGIN_MS
        val target = minOf(currentMs + FORWARD_SEEK_DISTANCE_MS, latestSafeTarget)
        check(target > currentMs + MIN_SEEK_DISTANCE_MS) { "Track is too short for the forward playback seek" }
        return target
    }

    private fun playbackHeaders(client: YouTubeClient): Map<String, String> {
        val languageTag = Locale.getDefault().toLanguageTag()
        val origin =
            when (client.clientName) {
                "WEB_REMIX" -> "https://music.youtube.com"
                "MWEB" -> "https://m.youtube.com"
                "WEB_EMBEDDED_PLAYER" -> "https://www.youtube-nocookie.com"
                "WEB_CREATOR" -> "https://studio.youtube.com"
                else -> "https://www.youtube.com"
            }
        return mapOf(
            HttpHeaders.UserAgent to client.userAgent,
            HttpHeaders.Accept to "*/*",
            HttpHeaders.AcceptLanguage to "$languageTag,*;q=0.5",
            HttpHeaders.Origin to origin,
            HttpHeaders.Referrer to "$origin/",
        )
    }

    private fun String.withPoToken(poToken: String?): String {
        if (poToken.isNullOrBlank()) return this
        if (runCatching { Url(this).parameters.contains("pot") }.getOrDefault(false)) return this
        return URLBuilder(this).apply { parameters.append("pot", poToken) }.buildString()
    }

    private fun String.hasNParameter(): Boolean = Regex("(?:[?&]|%26)n(?:=|%3[dD])", RegexOption.IGNORE_CASE).containsMatchIn(this)

    private fun PoTokenResult.tokenFor(binding: PoTokenBinding): String =
        when (binding) {
            PoTokenBinding.VIDEO_ID -> streamingDataToken
            PoTokenBinding.VISITOR_DATA -> playerRequestToken
        }

    private fun maximumInputSize(contentLength: Long?): Int =
        contentLength
            ?.coerceIn(1L, MAX_FFMPEG_INPUT_SIZE.toLong())
            ?.toInt()
            ?: MAX_FFMPEG_INPUT_SIZE

    private fun safeFailure(error: Throwable): String {
        val message =
            error.message
                .orEmpty()
                .replace(Regex("https?://\\S+"), "<url>")
                .replace(
                    Regex("(?i)(cookie|authorization|po.?token|visitor.?data|session.?id)\\s*[:=]\\s*[^\\s,;]+"),
                    "$1=<redacted>",
                ).replace(Regex("(?<![A-Za-z0-9_+/=-])[A-Za-z0-9_+/=-]{40,}"), "<redacted>")
                .take(500)
        val causeTypes =
            generateSequence(error.cause) { it.cause }
                .take(2)
                .mapNotNull { cause ->
                    cause::class.simpleName?.let { type ->
                        if (cause is SabrProtocolException) "$type: ${cause.message}" else type
                    }
                }.toList()
        return buildString {
            append(error::class.simpleName ?: "Playback probe failed")
            message.takeIf(String::isNotBlank)?.let { append(": $it") }
            if (causeTypes.isNotEmpty()) append(" <- ${causeTypes.joinToString(" <- ")}")
        }
    }

    private fun PlaybackCaseResult.toJson(): JsonElement =
        buildJsonObject {
            put("clientId", clientId)
            put("transport", transport)
            put("streamName", streamName)
            put("videoId", videoId)
            put("stage", stage)
            put("tokenAvailable", tokenAvailable)
            putJsonArray("unavailablePoTokenProviders") { unavailablePoTokenProviders.forEach(::add) }
            putJsonArray("positionsMs") { positionsMs.forEach(::add) }
            putJsonArray("playbackWindows") {
                playbackWindows.forEach { window ->
                    add(
                        buildJsonObject {
                            put("name", window.name)
                            put("startPositionMs", window.startPositionMs)
                            put("endPositionMs", window.endPositionMs)
                            put("progressMs", window.endPositionMs - window.startPositionMs)
                            put("wallClockMs", window.wallClockMs)
                        },
                    )
                }
            }
            put("totalPlaybackWallClockMs", playbackWindows.sumOf { it.wallClockMs })
            put("totalPlaybackProgressMs", playbackWindows.sumOf { it.endPositionMs - it.startPositionMs })
            putJsonArray("seeks") {
                seeks.forEach { seek ->
                    add(
                        buildJsonObject {
                            put("direction", seek.direction)
                            put("fromPositionMs", seek.fromPositionMs)
                            put("targetPositionMs", seek.targetPositionMs)
                            put("settledPositionMs", seek.settledPositionMs)
                        },
                    )
                }
            }
            put("sabrResponseCount", sabrResponseCount)
            put("elapsedMs", elapsedMs)
            put(
                "outcome",
                when {
                    failure != null -> "FAIL"
                    isCapabilityFailure() -> "CAPABILITY_FAILURE"
                    else -> "PASS"
                },
            )
            put("failure", failure)
        }

    private data class PlaybackMedia(
        val input: InputStream,
        val maximumSize: Int,
        val transport: String,
    )

    private data class PlaybackCaseResult(
        val clientId: String,
        val transport: String,
        val streamName: String,
        val videoId: String,
        val stage: String,
        val tokenAvailable: Boolean,
        val unavailablePoTokenProviders: List<String>,
        val positionsMs: List<Long>,
        val playbackWindows: List<PlaybackWindowResult>,
        val seeks: List<PlaybackSeekResult>,
        val sabrResponseCount: Int,
        val elapsedMs: Long,
        val failure: String?,
    ) {
        fun isCapabilityFailure(): Boolean = failure == null && unavailablePoTokenProviders.isNotEmpty()
    }

    private data class PlaybackWindowResult(
        val name: String,
        val startPositionMs: Long,
        val endPositionMs: Long,
        val wallClockMs: Long,
    )

    private data class PlaybackSeekResult(
        val direction: String,
        val fromPositionMs: Long,
        val targetPositionMs: Long,
        val settledPositionMs: Long,
    )

    private companion object {
        val RESPONSE_JSON = Json { ignoreUnknownKeys = true }
        val CASE_TIMEOUT = 8.minutes
        val PLAYBACK_WINDOW = 30.seconds
        val PLAYBACK_START_TIMEOUT = 45.seconds
        val SEEK_TIMEOUT = 90.seconds
        val PLAYBACK_POLL_INTERVAL = 250L
        const val MIN_WINDOW_PROGRESS_MS = 25_000L
        const val FORWARD_SEEK_DISTANCE_MS = 60_000L
        const val BACKWARD_SEEK_DISTANCE_MS = 45_000L
        const val MIN_SEEK_DISTANCE_MS = 10_000L
        const val MIN_BACKWARD_TARGET_MS = 5_000L
        const val SEEK_END_MARGIN_MS = 10_000L
        const val SEEK_TOLERANCE_MS = 3_000L
        const val MAX_FFMPEG_INPUT_SIZE = Int.MAX_VALUE - 8
    }
}
