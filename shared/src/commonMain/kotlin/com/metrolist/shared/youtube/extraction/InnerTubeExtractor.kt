package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.cipher.YouTubeCipherService
import com.metrolist.shared.api.innertube.models.response.PlayerResponse
import com.metrolist.shared.api.innertube.sabr.ExperimentalSabrApi
import com.metrolist.shared.api.innertube.sabr.sabrRequestOrigin
import com.metrolist.shared.api.innertube.sabr.toSabrBootstrap
import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.extraction.models.ExtractedStream
import com.metrolist.shared.youtube.extraction.models.PlayerConfig
import com.metrolist.shared.youtube.extraction.models.diagnosticSummary
import com.metrolist.shared.youtube.logging.YtLogger
import com.metrolist.shared.youtube.playback.AudioQuality
import com.metrolist.shared.youtube.playback.PlaybackTrackingData
import com.metrolist.shared.youtube.playback.StreamAttemptDiagnostic
import com.metrolist.shared.youtube.playback.StreamDiagnostics
import com.metrolist.shared.youtube.playback.StreamResolveException
import com.metrolist.shared.youtube.playback.appendClientPlaybackNonce
import com.metrolist.shared.youtube.strategy.PlaybackClientCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(ExperimentalSabrApi::class)
class InnerTubeExtractor(
    private val configParser: YtConfigParser,
    private val clientDirector: PlayerClientDirector,
    private val cipherService: YouTubeCipherService,
    private val innerTube: InnerTube,
) : StreamExtractor {
    companion object {
        private const val TAG = "InnerTubeExtractor"
        private const val DEFAULT_BOUNDED_RANGE_CHUNK_BYTES = 1_048_576L
        private const val PLAYER_CONFIG_CACHE_TTL_MS = 30 * 60 * 1000L
        private const val PREWARM_VIDEO_ID = "dQw4w9WgXcQ"
        private const val WEB_EMBEDDED_PLAYER_ID = "WEB_EMBEDDED_PLAYER"
        private const val WEB_KIDS_ID = "WEB_KIDS"
        private const val MAX_PLAYER_REQUESTS_PER_EXTRACTION = 4
    }

    private data class CachedPlayerConfig(
        val config: PlayerConfig,
        val cachedAtMs: Long,
        val usedLoginCookies: Boolean,
    )

    private var playerConfigCache: CachedPlayerConfig? = null
    private val playerConfigFetchMutex = Mutex()

    override suspend fun prewarm() {
        val startMs = Clock.System.now().toEpochMilliseconds()
        try {
            val config =
                coroutineScope {
                    val configFetch =
                        async {
                            playerConfigFetchMutex.withLock {
                                getCachedPlayerConfig(
                                    useLoginCookies = false,
                                    nowMs = Clock.System.now().toEpochMilliseconds(),
                                )?.config
                                    ?: configParser
                                        .fetchConfig(PREWARM_VIDEO_ID, useLoginCookies = false)
                                        .let { fetched -> cachePlayerConfig(useLoginCookies = false, fetched).config }
                            }
                        }
                    cipherService.initialize()
                    configFetch.await()
                }
            if (config.playerUrl.isNotBlank()) {
                cipherService.preloadPlayerCode(config.playerUrl)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.d(TAG, "player config prewarm failed: ${e.message}")
            cipherService.prewarmEjs()
        }
        YtLogger.d(TAG, "prewarm done elapsed=${Clock.System.now().toEpochMilliseconds() - startMs}ms")
    }

    override suspend fun extract(
        videoId: String,
        hints: ContentHints,
        excludedClients: Set<String>,
        audioQuality: AudioQuality,
        clientPlaybackNonce: String,
    ): ExtractedStream? {
        val totalStart = Clock.System.now().toEpochMilliseconds()
        val diagnostics =
            ExtractionDiagnostics(
                maxPlayerRequests = if (hints.playbackClientOverrideId != null) 1 else MAX_PLAYER_REQUESTS_PER_EXTRACTION,
            )
        return try {
            extractWithDiagnostics(videoId, hints, excludedClients, audioQuality, clientPlaybackNonce, totalStart, diagnostics)
        } catch (e: CancellationException) {
            throw e
        } catch (e: StreamResolveException) {
            if (e.diagnostics != null) throw e
            throw StreamResolveException(
                reason = e.reason,
                message = e.message ?: "Unable to resolve stream data.",
                cause = e,
                diagnostics = diagnostics.snapshot(),
            )
        } catch (e: Exception) {
            throw StreamResolveException(
                reason = StreamResolveException.Reason.NETWORK,
                message = "Unable to fetch stream data from YouTube.",
                cause = e,
                diagnostics = diagnostics.snapshot(),
            )
        }
    }

    private suspend fun extractWithDiagnostics(
        videoId: String,
        hints: ContentHints,
        excludedClients: Set<String>,
        audioQuality: AudioQuality,
        clientPlaybackNonce: String,
        totalStart: Long,
        diagnostics: ExtractionDiagnostics,
    ): ExtractedStream? {
        YtLogger.d(TAG, "extract start videoId=$videoId hints=${hints.diagnosticSummary()} quality=$audioQuality")

        val embeddedOverrideId =
            hints.playbackClientOverrideId?.takeIf { id ->
                PlaybackClientCatalog.findManifest(id)?.let { manifest ->
                    manifest.request.embedded
                } == true
            }
        val embeddedOverride = embeddedOverrideId != null
        if (embeddedOverride) {
            val embeddedStream =
                extractWithEmbeddedConfig(
                    videoId = videoId,
                    hints = hints,
                    excludedClients = excludedClients,
                    clientPlaybackNonce = clientPlaybackNonce,
                    totalStartMs = totalStart,
                    audioQuality = audioQuality,
                    diagnostics = diagnostics,
                )
            if (embeddedStream != null) return embeddedStream
            throwExtractionFailure(hints, diagnostics)
        }

        val cookieFirst = hints.isExplicit == true && innerTube.hasSapCookieAuth()
        val stream =
            extractWithCachedConfig(
                videoId = videoId,
                hints = hints,
                excludedClients = excludedClients,
                clientPlaybackNonce = clientPlaybackNonce,
                useLoginCookies = cookieFirst,
                totalStartMs = totalStart,
                audioQuality = audioQuality,
                diagnostics = diagnostics,
            )
        if (stream != null) return stream

        if (!cookieFirst && innerTube.hasSapCookieAuth()) {
            YtLogger.w(
                TAG,
                "extract retry watch page with login cookies (no usable audio or empty clients) videoId=$videoId",
            )
            val authenticatedStream =
                extractWithCachedConfig(
                    videoId = videoId,
                    hints = hints,
                    excludedClients = excludedClients,
                    clientPlaybackNonce = clientPlaybackNonce,
                    useLoginCookies = true,
                    totalStartMs = totalStart,
                    audioQuality = audioQuality,
                    diagnostics = diagnostics,
                )
            if (authenticatedStream != null) return authenticatedStream
        }

        // Age-restricted videos can require the embedded player context even when
        // the regular watch-page clients have already been retried with cookies.
        // Uploaded songs intentionally do not use this path because embedded
        // playback does not expose the user's private upload library.
        if (hints.isAgeRestricted == true && hints.playbackClientOverrideId == null) {
            val embeddedStream =
                extractWithEmbeddedConfig(
                    videoId = videoId,
                    hints = hints,
                    excludedClients = excludedClients,
                    clientPlaybackNonce = clientPlaybackNonce,
                    totalStartMs = totalStart,
                    audioQuality = audioQuality,
                    diagnostics = diagnostics,
                )
            if (embeddedStream != null) return embeddedStream
        }

        val classifiedFailure = classifyPlayabilityFailures(diagnostics.failures)
        if (shouldTryUnknownKidsFallback(hints, classifiedFailure)) {
            val kidsStream =
                extractWithWebKidsFallback(
                    videoId = videoId,
                    hints = hints,
                    excludedClients = excludedClients,
                    clientPlaybackNonce = clientPlaybackNonce,
                    totalStartMs = totalStart,
                    audioQuality = audioQuality,
                    diagnostics = diagnostics,
                )
            if (kidsStream != null) return kidsStream
        }

        throwExtractionFailure(hints, diagnostics)
    }

    private fun shouldTryUnknownKidsFallback(
        hints: ContentHints,
        classifiedFailure: StreamResolveException.Reason?,
    ): Boolean =
        hints.playbackClientOverrideId == null &&
            hints.isKidsContent == null &&
            hints.isExplicit != true &&
            hints.isAgeRestricted != true &&
            hints.isLive != true &&
            hints.isUploaded != true &&
            !hints.wantVideo &&
            classifiedFailure != StreamResolveException.Reason.AGE_RESTRICTED

    private suspend fun extractWithWebKidsFallback(
        videoId: String,
        hints: ContentHints,
        excludedClients: Set<String>,
        clientPlaybackNonce: String,
        totalStartMs: Long,
        audioQuality: AudioQuality,
        diagnostics: ExtractionDiagnostics,
    ): ExtractedStream? {
        val config =
            getCachedPlayerConfig(
                useLoginCookies = false,
                nowMs = Clock.System.now().toEpochMilliseconds(),
            )?.config ?: return null
        YtLogger.d(TAG, "trying Web Kids as final unknown-content fallback videoId=$videoId")
        return extractWithConfig(
            videoId = videoId,
            hints =
                hints.copy(
                    isKidsContent = true,
                    playbackClientOverrideId = WEB_KIDS_ID,
                ),
            excludedClients = excludedClients,
            clientPlaybackNonce = clientPlaybackNonce,
            playerConfig = config,
            totalStartMs = totalStartMs,
            audioQuality = audioQuality,
            diagnostics = diagnostics,
        )
    }

    private suspend fun extractWithEmbeddedConfig(
        videoId: String,
        hints: ContentHints,
        excludedClients: Set<String>,
        clientPlaybackNonce: String,
        totalStartMs: Long,
        audioQuality: AudioQuality,
        diagnostics: ExtractionDiagnostics,
    ): ExtractedStream? {
        val configStart = Clock.System.now().toEpochMilliseconds()
        val config =
            try {
                configParser.fetchEmbeddedConfig(videoId, useLoginCookies = false)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                diagnostics.requestFailures += error
                YtLogger.w(TAG, "embedded config unavailable videoId=$videoId: ${error.message}")
                return null
            }
        if (config.encryptedHostFlags.isNullOrBlank()) {
            YtLogger.w(TAG, "embedded config missing encryptedHostFlags videoId=$videoId")
            return null
        }
        if (config.signatureTimestamp == null) {
            YtLogger.w(TAG, "embedded config missing signatureTimestamp videoId=$videoId")
            return null
        }
        YtLogger.d(
            TAG,
            "embedded config ready videoId=$videoId elapsed=${Clock.System.now().toEpochMilliseconds() - configStart}ms",
        )
        return extractWithConfig(
            videoId = videoId,
            hints =
                hints.copy(
                    isAgeRestricted = true,
                    playbackClientOverrideId =
                        hints.playbackClientOverrideId?.takeIf { id ->
                            PlaybackClientCatalog.findManifest(id)?.request?.embedded == true
                        } ?: WEB_EMBEDDED_PLAYER_ID,
                ),
            excludedClients = excludedClients,
            clientPlaybackNonce = clientPlaybackNonce,
            playerConfig = config,
            totalStartMs = totalStartMs,
            audioQuality = audioQuality,
            diagnostics = diagnostics,
        )
    }

    private fun throwExtractionFailure(
        hints: ContentHints,
        diagnostics: ExtractionDiagnostics,
    ): Nothing {
        if (!diagnostics.sawPlayableResponse) {
            classifyPlayabilityFailures(diagnostics.failures)?.let { reason ->
                throw StreamResolveException(
                    reason = reason,
                    message =
                        when (reason) {
                            StreamResolveException.Reason.AGE_RESTRICTED -> "This track is age-restricted."
                            else -> "This track is unavailable."
                        },
                    diagnostics = diagnostics.snapshot(),
                )
            }
            diagnostics.requestFailures.lastOrNull()?.let { failure ->
                throw StreamResolveException(
                    reason = StreamResolveException.Reason.NETWORK,
                    message = "Unable to fetch stream data from YouTube.",
                    cause = failure,
                    diagnostics = diagnostics.snapshot(),
                )
            }
        }
        throw StreamResolveException(
            reason =
                if (hints.isExplicit == true) {
                    StreamResolveException.Reason.EXPLICIT_UNSUPPORTED
                } else {
                    StreamResolveException.Reason.NO_PLAYABLE_STREAM
                },
            message = "No playable stream found for this track.",
            diagnostics = diagnostics.snapshot(),
        )
    }

    private suspend fun extractWithCachedConfig(
        videoId: String,
        hints: ContentHints,
        excludedClients: Set<String>,
        clientPlaybackNonce: String,
        useLoginCookies: Boolean,
        totalStartMs: Long,
        audioQuality: AudioQuality = AudioQuality.AUTO,
        diagnostics: ExtractionDiagnostics,
    ): ExtractedStream? {
        val nowMs = Clock.System.now().toEpochMilliseconds()
        val cachedConfig = getCachedPlayerConfig(useLoginCookies, nowMs)
        if (cachedConfig != null) {
            diagnostics.usedAuthenticatedWatchPage =
                diagnostics.usedAuthenticatedWatchPage || cachedConfig.usedLoginCookies
            val cacheAgeMs = nowMs - cachedConfig.cachedAtMs
            YtLogger.d(
                TAG,
                "watch page cache hit videoId=$videoId requestedLoginCookies=$useLoginCookies " +
                    "sourceLoginCookies=${cachedConfig.usedLoginCookies} age=${cacheAgeMs}ms",
            )
            val cachedStream =
                extractWithConfig(
                    videoId = videoId,
                    hints = hints,
                    excludedClients = excludedClients,
                    clientPlaybackNonce = clientPlaybackNonce,
                    playerConfig = cachedConfig.config,
                    totalStartMs = totalStartMs,
                    audioQuality = audioQuality,
                    diagnostics = diagnostics,
                )
            if (cachedStream != null) return cachedStream
            clearCachedPlayerConfig()
            YtLogger.w(
                TAG,
                "watch page cache stale for extraction videoId=$videoId useLoginCookies=$useLoginCookies, fetching fresh config",
            )
        }

        val configStart = Clock.System.now().toEpochMilliseconds()
        var fetchedFreshConfig = false
        val freshCachedConfig =
            playerConfigFetchMutex.withLock {
                getCachedPlayerConfig(useLoginCookies, Clock.System.now().toEpochMilliseconds())
                    ?: configParser.fetchConfig(videoId, useLoginCookies).let { config ->
                        fetchedFreshConfig = true
                        cachePlayerConfig(useLoginCookies, config)
                    }
            }
        diagnostics.usedAuthenticatedWatchPage =
            diagnostics.usedAuthenticatedWatchPage || freshCachedConfig.usedLoginCookies
        YtLogger.d(
            TAG,
            "watch page ${if (fetchedFreshConfig) "fetch" else "joined"} videoId=$videoId " +
                "requestedLoginCookies=$useLoginCookies sourceLoginCookies=${freshCachedConfig.usedLoginCookies} " +
                "elapsed=${Clock.System.now().toEpochMilliseconds() - configStart}ms",
        )
        return extractWithConfig(
            videoId = videoId,
            hints = hints,
            excludedClients = excludedClients,
            clientPlaybackNonce = clientPlaybackNonce,
            playerConfig = freshCachedConfig.config,
            totalStartMs = totalStartMs,
            audioQuality = audioQuality,
            diagnostics = diagnostics,
        )
    }

    private fun getCachedPlayerConfig(
        useLoginCookies: Boolean,
        nowMs: Long,
    ): CachedPlayerConfig? {
        val cached = playerConfigCache ?: return null

        val ageMs = nowMs - cached.cachedAtMs
        if (ageMs <= PLAYER_CONFIG_CACHE_TTL_MS) {
            if (cached.usedLoginCookies == useLoginCookies) return cached

            // Player JS, STS, and web client version are global player metadata. Reuse them
            // across watch-page cookie scopes, but never carry visitor or embed-only data
            // from one session scope into another.
            return cached.copy(
                config =
                    cached.config.copy(
                        visitorData = innerTube.visitorData,
                        encryptedHostFlags = null,
                    ),
            )
        }

        clearCachedPlayerConfig()
        YtLogger.d(
            TAG,
            "watch page cache expired sourceLoginCookies=${cached.usedLoginCookies} " +
                "age=${ageMs}ms ttlMs=$PLAYER_CONFIG_CACHE_TTL_MS",
        )
        return null
    }

    private fun cachePlayerConfig(
        useLoginCookies: Boolean,
        config: PlayerConfig,
    ): CachedPlayerConfig =
        CachedPlayerConfig(
            config = config,
            cachedAtMs = Clock.System.now().toEpochMilliseconds(),
            usedLoginCookies = useLoginCookies,
        ).also { playerConfigCache = it }

    private fun clearCachedPlayerConfig() {
        playerConfigCache = null
    }

    private suspend fun extractWithConfig(
        videoId: String,
        hints: ContentHints,
        excludedClients: Set<String>,
        clientPlaybackNonce: String,
        playerConfig: PlayerConfig,
        totalStartMs: Long,
        allowCipherProcessing: Boolean = true,
        audioQuality: AudioQuality = AudioQuality.AUTO,
        diagnostics: ExtractionDiagnostics,
    ): ExtractedStream? {
        if (diagnostics.requestBudget.remaining <= 0) return null
        YtLogger.d(
            TAG,
            "extract pass videoId=$videoId sts=${playerConfig.signatureTimestamp != null} hasVisitorData=${!playerConfig.visitorData
                .isNullOrBlank()} playerJs=${playerConfig.playerUrl.take(
                72,
            )}…",
        )

        val playerStart = Clock.System.now().toEpochMilliseconds()
        val batch =
            clientDirector.fetchPlayerResponses(
                videoId = videoId,
                playerConfig = playerConfig,
                hints = hints,
                excludedClients = excludedClients,
                acceptCipherOnlyResponse = allowCipherProcessing,
                directAudioOnlyClients = !allowCipherProcessing,
                wantVideo = hints.wantVideo,
                requestBudget = diagnostics.requestBudget,
            )
        diagnostics.failures += batch.failures
        diagnostics.requestFailures += batch.requestFailures
        diagnostics.attempts += batch.attempts
        val results = batch.playableResponses
        if (results.isNotEmpty()) diagnostics.sawPlayableResponse = true
        YtLogger.d(
            TAG,
            "player responses videoId=$videoId count=${results.size} elapsed=${Clock.System.now().toEpochMilliseconds() - playerStart}ms",
        )
        if (results.isEmpty()) {
            YtLogger.w(TAG, "extract failed no playable clients videoId=$videoId")
            return null
        }

        for (result in results) {
            val response = result.response
            val streamingData = response.streamingData
            if (streamingData == null) {
                YtLogger.w(
                    TAG,
                    "extract skip response missing streamingData videoId=$videoId client=${result.clientName}",
                )
                continue
            }
            val playbackTracking =
                response.playbackTracking.toPlaybackTrackingData(clientPlaybackNonce)

            val allFormats =
                (streamingData.formats ?: emptyList()) +
                    streamingData.adaptiveFormats
            val availableVideoHeights =
                allFormats
                    .mapNotNull { format -> format.height?.takeIf { format.width != null && it > 0 } }
                    .distinct()
                    .sorted()

            val isLive = response.videoDetails?.isLiveContent == true

            if (result.useSabr) {
                val audioFormat =
                    selectBestAudioFormat(
                        formats = allFormats.filter(PlayerResponse.StreamingData.Format::isAudio),
                        audioQuality = audioQuality,
                        requireUrl = false,
                    )
                if (audioFormat == null) {
                    YtLogger.d(TAG, "extract skip SABR response without an audio format videoId=$videoId")
                    continue
                }
                val videoFormat =
                    if (hints.wantVideo) {
                        selectBestVideoFormat(
                            formats = allFormats.filterNot(PlayerResponse.StreamingData.Format::isAudio),
                            requireUrl = false,
                            quality = hints.videoQuality,
                        )
                    } else {
                        null
                    }
                if (hints.wantVideo && videoFormat == null) {
                    YtLogger.d(TAG, "extract skip SABR response without a video format videoId=$videoId")
                    continue
                }
                val rawSabrUrl = streamingData.serverAbrStreamingUrl
                if (rawSabrUrl?.hasNParameter() == true && !allowCipherProcessing) {
                    YtLogger.d(
                        TAG,
                        "extract skip SABR n-solving in optimistic pass videoId=$videoId client=${result.clientName}",
                    )
                    continue
                }
                val processedSabrUrl =
                    if (rawSabrUrl?.hasNParameter() == true) {
                        cipherService
                            .processFormats(
                                playerUrl = playerConfig.playerUrl,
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
                    } else {
                        rawSabrUrl
                    }
                if (rawSabrUrl?.hasNParameter() == true && processedSabrUrl == null) {
                    YtLogger.w(TAG, "extract rejected SABR endpoint with unresolved n parameter videoId=$videoId")
                    continue
                }
                val trackedSabrUrl = processedSabrUrl?.let { appendClientPlaybackNonce(it, clientPlaybackNonce) }
                val bootstrapResult =
                    runCatching {
                        response.toSabrBootstrap(
                            clientId = result.clientId,
                            clientVersion = result.clientVersion,
                            audioFormat = audioFormat,
                            poToken = result.streamingDataPoToken,
                            requestUserAgent = result.userAgent,
                            requestOrigin = sabrRequestOrigin(result.clientName),
                            serverAbrStreamingUrlOverride = trackedSabrUrl,
                            videoFormat = videoFormat,
                        )
                    }
                val bootstrap = bootstrapResult.getOrNull()
                if (bootstrap == null) {
                    YtLogger.w(
                        TAG,
                        "extract rejected invalid SABR bootstrap videoId=$videoId: ${bootstrapResult.exceptionOrNull()?.message}",
                    )
                    continue
                }
                val expiresAt =
                    streamingData.expiresInSeconds
                        ?.takeIf { it > 0 }
                        ?.let { Clock.System.now() + it.seconds }
                YtLogger.d(
                    TAG,
                    "extract success SABR videoId=$videoId client=${result.clientName} itag=${audioFormat.itag} profile=${result.profileId}",
                )
                return ExtractedStream(
                    videoId = videoId,
                    audioUrl = "sabr://$videoId",
                    headers = emptyMap(),
                    loudnessDb = audioFormat.loudnessDb,
                    expiresAt = expiresAt,
                    contentLengthBytes = audioFormat.contentLength,
                    itag = audioFormat.itag,
                    mimeType = audioFormat.mimeType.substringBefore(';').trim(),
                    codecs = audioFormat.mimeType.extractCodecs(),
                    bitrate = audioFormat.bitrate,
                    sampleRate = audioFormat.audioSampleRate,
                    clientName = result.clientName,
                    profileId = result.profileId,
                    requireBoundedRange = false,
                    rangeChunkSizeBytes = DEFAULT_BOUNDED_RANGE_CHUNK_BYTES,
                    playbackTracking = playbackTracking,
                    streamDiagnostics = diagnostics.snapshot(),
                    videoUrl = videoFormat?.let { "sabr-video://$videoId" },
                    videoWidth = videoFormat?.width,
                    videoHeight = videoFormat?.height,
                    videoMimeType = videoFormat?.mimeType?.substringBefore(';')?.trim(),
                    videoCodecs = videoFormat?.mimeType?.extractCodecs(),
                    videoBitrate = videoFormat?.bitrate,
                    videoItag = videoFormat?.itag,
                    videoContentLengthBytes = videoFormat?.contentLength,
                    sabrBootstrap = bootstrap,
                    sabrVideoBootstrap = bootstrap.takeIf { videoFormat != null },
                    availableVideoHeights = availableVideoHeights,
                )
            }

            val hlsManifestUrl =
                streamingData.hlsManifestUrl
                    ?.withPoToken(result.streamingDataPoToken)
                    ?.let { appendClientPlaybackNonce(it, clientPlaybackNonce) }
            val hasAnyVideoFormat = allFormats.any { it.width != null }
            val needsVideoButNoVideoFormats = hints.wantVideo && !hasAnyVideoFormat

            if (
                !hlsManifestUrl.isNullOrBlank() &&
                (isLive || allFormats.isEmpty() || needsVideoButNoVideoFormats || result.clientName == "TVHTML5_SIMPLY")
            ) {
                YtLogger.d(TAG, "extract success HLS videoId=$videoId client=${result.clientName}")
                return ExtractedStream(
                    videoId = videoId,
                    audioUrl = hlsManifestUrl,
                    videoUrl = hlsManifestUrl,
                    headers = buildHeaders(result.clientName, result.userAgent),
                    loudnessDb = null,
                    expiresAt = null,
                    contentLengthBytes = null,
                    itag = 96,
                    mimeType = "application/x-mpegURL",
                    codecs = null,
                    bitrate = null,
                    sampleRate = null,
                    clientName = result.clientName,
                    profileId = result.profileId,
                    requireBoundedRange = false,
                    useRangeChunks = false,
                    rangeChunkSizeBytes = mediaRangeChunkSize(result.clientName),
                    playbackTracking = playbackTracking,
                    streamDiagnostics = diagnostics.snapshot(),
                )
            }

            val directAudioItags =
                allFormats
                    .asSequence()
                    .filter { it.width == null && !it.url.isNullOrBlank() }
                    .map { it.itag }
                    .toSet()

            YtLogger.d(
                TAG,
                "format inventory videoId=$videoId client=${result.clientName} formats=${streamingData.formats?.size ?: 0} adaptive=${streamingData.adaptiveFormats.size} total=${allFormats.size}",
            )

            val directAudioFormats =
                allFormats.filter {
                    it.width == null &&
                        !it.url.isNullOrBlank() &&
                        (it.itag in directAudioItags)
                }
            val directFastPathCandidate = selectBestAudioFormat(directAudioFormats, audioQuality)
            val wantVideo = hints.wantVideo
            val directVideoFormats =
                if (wantVideo) allFormats.filter { it.width != null && !it.url.isNullOrBlank() } else emptyList()
            val directFastPathVideo = selectBestVideoFormat(directVideoFormats, quality = hints.videoQuality)
            if (directFastPathCandidate != null && (!wantVideo || directFastPathVideo != null)) {
                val directUrl =
                    appendClientPlaybackNonce(
                        directFastPathCandidate.url.orEmpty().withPoToken(result.streamingDataPoToken),
                        clientPlaybackNonce,
                    )
                val directVideoUrl =
                    directFastPathVideo
                        ?.url
                        ?.withPoToken(result.streamingDataPoToken)
                        ?.let { appendClientPlaybackNonce(it, clientPlaybackNonce) }
                // Fast path: if the selected URLs are already playback-ready, skip cipher/ejs work.
                if (!directUrl.hasNParameter() && directVideoUrl?.hasNParameter() != true) {
                    val expireSeconds = extractExpire(directUrl)
                    val expiresAt = expireSeconds?.let { Instant.fromEpochSeconds(it) }
                    val requireBoundedRange = requiresBoundedMediaRange(result.clientName)
                    val directHeaders = buildHeaders(result.clientName, result.userAgent)
                    val contentLength =
                        resolveBoundedContentLength(
                            directFastPathCandidate.contentLength,
                            directUrl,
                            directHeaders,
                            requireBoundedRange,
                        )
                    if (requireBoundedRange && contentLength == null) {
                        YtLogger.d(
                            TAG,
                            "extract skip bounded media without content length " +
                                "videoId=$videoId client=${result.clientName}",
                        )
                        continue
                    }
                    val totalElapsed = Clock.System.now().toEpochMilliseconds() - totalStartMs
                    YtLogger.d(
                        TAG,
                        "extract success fastPath videoId=$videoId client=${result.clientName} itag=${directFastPathCandidate.itag} bitrate=${directFastPathCandidate.bitrate} mime=${directFastPathCandidate.mimeType} channels=${directFastPathCandidate.audioChannels} sampleRate=${directFastPathCandidate.audioSampleRate} loudnessDb=${directFastPathCandidate.loudnessDb} videoItag=${directFastPathVideo?.itag ?: "none"} selectedDirectUrl=true profile=${result.profileId} excluded=${excludedClients.joinToString()} expiresAt=${expiresAt ?: "none"} boundedRange=$requireBoundedRange totalElapsed=${totalElapsed}ms",
                    )

                    return ExtractedStream(
                        videoId = videoId,
                        audioUrl = directUrl,
                        headers = directHeaders,
                        loudnessDb = directFastPathCandidate.loudnessDb,
                        expiresAt = expiresAt,
                        contentLengthBytes = contentLength,
                        itag = directFastPathCandidate.itag,
                        mimeType = directFastPathCandidate.mimeType.substringBefore(";").trim(),
                        codecs = directFastPathCandidate.mimeType.extractCodecs(),
                        bitrate = directFastPathCandidate.bitrate,
                        sampleRate = directFastPathCandidate.audioSampleRate,
                        clientName = result.clientName,
                        profileId = result.profileId,
                        requireBoundedRange = requireBoundedRange,
                        useRangeChunks = usesChunkedMediaRanges(result.clientName),
                        rangeChunkSizeBytes = mediaRangeChunkSize(result.clientName),
                        playbackTracking = playbackTracking,
                        streamDiagnostics = diagnostics.snapshot(),
                        videoUrl = directVideoUrl,
                        videoWidth = directFastPathVideo?.width,
                        videoHeight = directFastPathVideo?.height,
                        videoMimeType = directFastPathVideo?.mimeType?.substringBefore(";")?.trim(),
                        videoCodecs = directFastPathVideo?.mimeType?.extractCodecs(),
                        videoBitrate = directFastPathVideo?.bitrate,
                        videoItag = directFastPathVideo?.itag,
                        videoContentLengthBytes = directFastPathVideo?.contentLength,
                        availableVideoHeights = availableVideoHeights,
                    )
                }
            }

            if (!allowCipherProcessing) {
                YtLogger.d(
                    TAG,
                    "extract skip cipher pass videoId=$videoId client=${result.clientName} reason=optimisticNoWatch",
                )
                continue
            }

            val cipherStart = Clock.System.now().toEpochMilliseconds()
            val rawAudioFormats = allFormats.filter { it.width == null }
            val preferredRawAudioFormat = selectBestAudioFormat(rawAudioFormats, audioQuality, requireUrl = false)
            val formatsForCipher = preferredRawAudioFormat?.let { listOf(it) } ?: rawAudioFormats
            var processedFormats =
                cipherService.processFormats(
                    playerUrl = playerConfig.playerUrl,
                    formats = formatsForCipher,
                )
            val rawVideoFormats = if (hints.wantVideo) allFormats.filter { it.width != null } else emptyList()
            val preferredRawVideoFormat = selectBestVideoFormat(rawVideoFormats, requireUrl = false, quality = hints.videoQuality)
            val processedVideoFormat =
                if (preferredRawVideoFormat != null) {
                    cipherService
                        .processFormats(
                            playerUrl = playerConfig.playerUrl,
                            formats = listOf(preferredRawVideoFormat),
                        ).firstOrNull { !it.url.isNullOrBlank() }
                } else {
                    null
                }
            YtLogger.d(
                TAG,
                "cipher processed videoId=$videoId client=${result.clientName} requested=${formatsForCipher.size}/${rawAudioFormats.size} processed=${processedFormats.size} videoRequested=${preferredRawVideoFormat != null} videoProcessed=${processedVideoFormat != null} elapsed=${Clock.System.now().toEpochMilliseconds() - cipherStart}ms",
            )

            var audioFormats = processedFormats
            var usableAudioFormats = audioFormats.filter { !it.url.isNullOrBlank() }
            var directUrlAudioFormats = usableAudioFormats.filter { it.itag in directAudioItags }
            var selectionPool =
                directUrlAudioFormats.ifEmpty { usableAudioFormats }
            var audioFormat = selectBestAudioFormat(selectionPool, audioQuality)

            if (audioFormat == null && formatsForCipher.size != rawAudioFormats.size) {
                val fallbackCipherStart = Clock.System.now().toEpochMilliseconds()
                processedFormats =
                    cipherService.processFormats(
                        playerUrl = playerConfig.playerUrl,
                        formats = rawAudioFormats,
                    )
                YtLogger.d(
                    TAG,
                    "cipher fallback processed videoId=$videoId client=${result.clientName} requested=${rawAudioFormats.size} processed=${processedFormats.size} elapsed=${Clock.System.now().toEpochMilliseconds() - fallbackCipherStart}ms",
                )
                audioFormats = processedFormats
                usableAudioFormats = audioFormats.filter { !it.url.isNullOrBlank() }
                directUrlAudioFormats = usableAudioFormats.filter { it.itag in directAudioItags }
                selectionPool =
                    directUrlAudioFormats.ifEmpty { usableAudioFormats }
                audioFormat = selectBestAudioFormat(selectionPool, audioQuality)
            }

            if (audioFormat == null) {
                val totalAudio = audioFormats.size
                val audioWithUrl = usableAudioFormats.size
                val directAudioWithUrl = directUrlAudioFormats.size
                val rawAudio = allFormats.filter { it.width == null }
                val sample =
                    rawAudio.take(3).joinToString("; ") { f ->
                        "itag=${f.itag} mime=${f.mimeType} hasRawUrl=${!f.url.isNullOrBlank()} " +
                            "scLen=${f.signatureCipher?.length ?: 0} cLen=${f.cipher?.length ?: 0}"
                    }
                YtLogger.d(
                    TAG,
                    "extract candidate failed no usable audio urls videoId=$videoId client=${result.clientName} totalAudio=$totalAudio audioWithUrl=$audioWithUrl directAudioWithUrl=$directAudioWithUrl sample=[$sample]",
                )
                continue
            }

            val url =
                audioFormat.url
                    ?.withPoToken(result.streamingDataPoToken)
                    ?.let { appendClientPlaybackNonce(it, clientPlaybackNonce) }
            if (url.isNullOrBlank()) {
                YtLogger.d(
                    TAG,
                    "extract candidate failed selected audio format has null URL videoId=$videoId client=${result.clientName} itag=${audioFormat.itag}",
                )
                continue
            }
            val videoUrl =
                processedVideoFormat
                    ?.url
                    ?.withPoToken(result.streamingDataPoToken)
                    ?.let { appendClientPlaybackNonce(it, clientPlaybackNonce) }
            val expireSeconds = extractExpire(url)
            val expiresAt = expireSeconds?.let { Instant.fromEpochSeconds(it) }
            val requireBoundedRange = requiresBoundedMediaRange(result.clientName)
            val directHeaders = buildHeaders(result.clientName, result.userAgent)
            val contentLength =
                resolveBoundedContentLength(
                    audioFormat.contentLength,
                    url,
                    directHeaders,
                    requireBoundedRange,
                )
            if (requireBoundedRange && contentLength == null) {
                YtLogger.d(
                    TAG,
                    "extract skip bounded media without content length " +
                        "videoId=$videoId client=${result.clientName}",
                )
                continue
            }
            val totalElapsed = Clock.System.now().toEpochMilliseconds() - totalStartMs
            val selectedDirectUrl = audioFormat.itag in directAudioItags
            YtLogger.d(
                TAG,
                "extract success videoId=$videoId client=${result.clientName} itag=${audioFormat.itag} bitrate=${audioFormat.bitrate} mime=${audioFormat.mimeType} channels=${audioFormat.audioChannels} sampleRate=${audioFormat.audioSampleRate} loudnessDb=${audioFormat.loudnessDb} videoItag=${processedVideoFormat?.itag ?: "none"} selectedDirectUrl=$selectedDirectUrl profile=${result.profileId} excluded=${excludedClients.joinToString()} expiresAt=${expiresAt ?: "none"} boundedRange=$requireBoundedRange totalElapsed=${totalElapsed}ms",
            )

            return ExtractedStream(
                videoId = videoId,
                audioUrl = url,
                headers = directHeaders,
                loudnessDb = audioFormat.loudnessDb,
                expiresAt = expiresAt,
                contentLengthBytes = contentLength,
                itag = audioFormat.itag,
                mimeType = audioFormat.mimeType.substringBefore(";").trim(),
                codecs = audioFormat.mimeType.extractCodecs(),
                bitrate = audioFormat.bitrate,
                sampleRate = audioFormat.audioSampleRate,
                clientName = result.clientName,
                profileId = result.profileId,
                requireBoundedRange = requireBoundedRange,
                useRangeChunks = usesChunkedMediaRanges(result.clientName),
                rangeChunkSizeBytes = mediaRangeChunkSize(result.clientName),
                playbackTracking = playbackTracking,
                streamDiagnostics = diagnostics.snapshot(),
                videoUrl = videoUrl,
                videoWidth = processedVideoFormat?.width,
                videoHeight = processedVideoFormat?.height,
                videoMimeType = processedVideoFormat?.mimeType?.substringBefore(";")?.trim(),
                videoCodecs = processedVideoFormat?.mimeType?.extractCodecs(),
                videoBitrate = processedVideoFormat?.bitrate,
                videoItag = processedVideoFormat?.itag,
                videoContentLengthBytes = processedVideoFormat?.contentLength,
                availableVideoHeights = availableVideoHeights,
            )
        }

        // Fallback to HLS if no playable direct URLs were found across all clients
        val fallbackResult = results.firstOrNull { it.response.streamingData?.hlsManifestUrl != null }
        if (fallbackResult != null) {
            val hlsManifestUrl =
                fallbackResult.response.streamingData
                    ?.hlsManifestUrl
                    ?.withPoToken(fallbackResult.streamingDataPoToken)
                    ?.let { appendClientPlaybackNonce(it, clientPlaybackNonce) }
            if (!hlsManifestUrl.isNullOrBlank()) {
                YtLogger.d(TAG, "extract success HLS fallback videoId=$videoId client=${fallbackResult.clientName}")
                return ExtractedStream(
                    videoId = videoId,
                    audioUrl = hlsManifestUrl,
                    videoUrl = hlsManifestUrl,
                    headers = buildHeaders(fallbackResult.clientName, fallbackResult.userAgent),
                    loudnessDb = null,
                    expiresAt = null,
                    contentLengthBytes = null,
                    itag = 96,
                    mimeType = "application/x-mpegURL",
                    codecs = null,
                    bitrate = null,
                    sampleRate = null,
                    clientName = fallbackResult.clientName,
                    profileId = fallbackResult.profileId,
                    requireBoundedRange = false,
                    useRangeChunks = false,
                    rangeChunkSizeBytes = mediaRangeChunkSize(fallbackResult.clientName),
                    playbackTracking =
                        fallbackResult.response.playbackTracking.toPlaybackTrackingData(clientPlaybackNonce),
                    streamDiagnostics = diagnostics.snapshot(),
                )
            }
        }

        YtLogger.d(TAG, "extract failed all playable client candidates produced no usable audio videoId=$videoId")
        val failedProfiles =
            results
                .flatMap { result -> listOf(result.profileId, result.clientName) }
                .filter(String::isNotBlank)
                .toSet()
        val nextExcludedClients = excludedClients + failedProfiles
        if (nextExcludedClients.size == excludedClients.size) return null
        YtLogger.d(
            TAG,
            "extract retrying after unusable resolved response videoId=$videoId excludedProfiles=${failedProfiles.size}",
        )
        return extractWithConfig(
            videoId = videoId,
            hints = hints,
            excludedClients = nextExcludedClients,
            clientPlaybackNonce = clientPlaybackNonce,
            playerConfig = playerConfig,
            totalStartMs = totalStartMs,
            allowCipherProcessing = allowCipherProcessing,
            audioQuality = audioQuality,
            diagnostics = diagnostics,
        )
    }

    private class ExtractionDiagnostics(
        maxPlayerRequests: Int,
    ) {
        val requestBudget = PlayerRequestBudget(maxPlayerRequests)
        val failures = mutableListOf<PlayabilityFailure>()
        val requestFailures = mutableListOf<Throwable>()
        val attempts = mutableListOf<StreamAttemptDiagnostic>()
        var sawPlayableResponse = false
        var usedAuthenticatedWatchPage = false

        fun snapshot() =
            StreamDiagnostics(
                attempts = attempts.takeLast(32),
                usedAuthenticatedWatchPage = usedAuthenticatedWatchPage,
            )
    }

    private fun extractExpire(url: String): Long? {
        val match = Regex("[?&]expire=([0-9]+)").find(url)
        return match?.groupValues?.get(1)?.toLongOrNull()
    }

    private fun String.hasNParameter(): Boolean = contains("&n=") || contains("?n=")

    private suspend fun resolveBoundedContentLength(
        contentLength: Long?,
        url: String,
        headers: Map<String, String>,
        requireBoundedRange: Boolean,
    ): Long? {
        contentLength?.takeIf { it > 0L }?.let { return it }
        if (!requireBoundedRange) return null
        return withTimeoutOrNull(8.seconds) {
            innerTube.mediaContentLength(url, headers)
        }
    }

    private fun buildHeaders(
        clientName: String,
        userAgent: String,
    ): Map<String, String> {
        if (clientName == "ANDROID_VR" || clientName == "VISIONOS" || clientName == "TVHTML5_SIMPLY") {
            return emptyMap()
        }
        val headers = linkedMapOf<String, String>()
        headers["User-Agent"] = userAgent
        headers["Accept"] = "*/*"
        headers["Accept-Language"] = "${innerTube.locale.hl}-${innerTube.locale.gl},${innerTube.locale.hl};q=0.9"

        when (clientName) {
            "WEB_REMIX" -> {
                headers["Referer"] = "https://music.youtube.com/"
                headers["Origin"] = "https://music.youtube.com"
            }

            "MWEB" -> {
                headers["Referer"] = "https://m.youtube.com/"
                headers["Origin"] = "https://m.youtube.com"
            }

            "WEB_CREATOR" -> {
                headers["Referer"] = "https://studio.youtube.com/"
                headers["Origin"] = "https://studio.youtube.com"
            }

            "WEB",
            "WEB_EMBEDDED_PLAYER",
            "TVHTML5",
            "TVHTML5_SIMPLY",
            "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
            "IOS",
            "ANDROID",
            "ANDROID_CREATOR",
            "ANDROID_VR",
            "VISIONOS",
            -> {
                headers["Referer"] = "https://www.youtube.com/"
                headers["Origin"] = "https://www.youtube.com"
            }
        }
        return headers
    }

    private fun String.withPoToken(poToken: String?): String {
        if (poToken.isNullOrBlank() || contains("&pot=") || contains("?pot=")) return this
        val separator = if ('?' in this) "&" else "?"
        return "$this${separator}pot=${poToken.replace("+", "%2B").replace("/", "%2F").replace("=", "%3D")}"
    }

    private fun PlayerResponse.PlaybackTracking?.toPlaybackTrackingData(clientPlaybackNonce: String) =
        PlaybackTrackingData(
            clientPlaybackNonce = clientPlaybackNonce,
            playbackUrl = this?.videostatsPlaybackUrl?.baseUrl,
            watchtimeUrl = this?.videostatsWatchtimeUrl?.baseUrl,
            scheduledFlushWalltimeSeconds = this?.videostatsScheduledFlushWalltimeSeconds,
            defaultFlushIntervalSeconds = this?.videostatsDefaultFlushIntervalSeconds,
            resolvedAtEpochMs = Clock.System.now().toEpochMilliseconds(),
        )

    private fun String.extractCodecs(): String? = Regex("codecs=\"([^\"]+)\"").find(this)?.groupValues?.getOrNull(1)

    private fun selectBestAudioFormat(
        formats: List<com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format>,
        audioQuality: AudioQuality = AudioQuality.AUTO,
        requireUrl: Boolean = true,
    ): com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format? =
        com.metrolist.shared.youtube.extraction
            .selectBestAudioFormat(formats, audioQuality, requireUrl)
}

internal fun requiresBoundedMediaRange(clientName: String): Boolean =
    clientName == "ANDROID_VR" || clientName == "IOS" || clientName == "TVHTML5_SIMPLY"

internal fun usesChunkedMediaRanges(clientName: String): Boolean = clientName == "ANDROID_VR" || clientName == "TVHTML5_SIMPLY"

internal fun mediaRangeChunkSize(clientName: String): Long = if (usesChunkedMediaRanges(clientName)) 512L * 1_024L else 1_024L * 1_024L
