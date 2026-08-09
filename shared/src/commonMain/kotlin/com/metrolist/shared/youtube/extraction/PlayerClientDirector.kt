package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.models.PoTokenBinding
import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.api.innertube.models.response.PlayerResponse
import com.metrolist.shared.youtube.extraction.models.ClientResult
import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.extraction.models.PlayerConfig
import com.metrolist.shared.youtube.logging.YtLogger
import com.metrolist.shared.youtube.playback.StreamAttemptDiagnostic
import com.metrolist.shared.youtube.playback.TokenProvider
import com.metrolist.shared.youtube.strategy.ClientFallbackStrategy
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

class PlayerClientDirector(
    val innerTube: InnerTube,
    private val fallbackStrategy: ClientFallbackStrategy,
    private val tokenProvider: TokenProvider,
) {
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        private const val TAG = "PlayerClientDirector"
        private const val PO_TOKEN_FETCH_TIMEOUT_MS = 18_000L
    }

    internal suspend fun fetchPlayerResponses(
        videoId: String,
        playerConfig: PlayerConfig,
        hints: ContentHints,
        excludedClients: Set<String> = emptySet(),
        acceptCipherOnlyResponse: Boolean = false,
        directAudioOnlyClients: Boolean = false,
        wantVideo: Boolean = false,
    ): PlayerResponseBatch {
        val startTime = Clock.System.now().toEpochMilliseconds()
        val initialSession = innerTube.sessionSnapshot()
        val requestVisitorData = resolveVisitorData(initialSession, playerConfig)
        val requestSession = initialSession.copy(visitorData = requestVisitorData)
        val clients =
            fallbackStrategy
                .resolveClients(hints)
                .filterNot {
                    it.clientName in excludedClients ||
                        (!it.useWebPoTokens && it.profileId(usedPoToken = false) in excludedClients)
                }.let { resolvedClients ->
                    if (directAudioOnlyClients) resolvedClients.filterNot { it.useWebPoTokens } else resolvedClients
                }
        YtLogger.d(
            TAG,
            "fetchPlayerResponses start videoId=$videoId clients=${clients.joinToString {
                it.clientName
            }} excluded=${excludedClients.joinToString()} directAudioOnlyClients=$directAudioOnlyClients hints=$hints",
        )
        val playableResults = mutableListOf<ClientResult>()
        val failures = mutableListOf<PlayabilityFailure>()
        val requestFailures = mutableListOf<Throwable>()
        val attempts = mutableListOf<StreamAttemptDiagnostic>()
        var forceTokenizedTvHtml5 = false
        for (client in clients) {
            val untokenizedProfileFailed =
                client.useWebPoTokens && client.profileId(usedPoToken = false) in excludedClients
            val attemptResult =
                tryPlayer(
                    client = client,
                    videoId = videoId,
                    playerConfig = playerConfig,
                    allowUntokenizedWebPoClient =
                        client.useWebPoTokens && !requestSession.sapisid.isNullOrBlank(),
                    forcePoToken =
                        untokenizedProfileFailed ||
                            (
                                forceTokenizedTvHtml5 &&
                                    client.clientName == YouTubeClient.TVHTML5.clientName
                            ),
                    requestSession = requestSession,
                )
            val attempt = attemptResult.attempt
            attempts +=
                StreamAttemptDiagnostic(
                    clientName = client.clientName,
                    profileId = attempt?.let { client.profileId(it.usedPoToken) },
                    userAgent = client.userAgent,
                    outcome =
                        when {
                            attempt != null -> {
                                "playable_response"
                            }

                            attemptResult.failure?.status != null -> {
                                "playability:${attemptResult.failure.status}"
                            }

                            attemptResult.requestFailure != null -> {
                                "request:${attemptResult.requestFailure::class.simpleName ?: "unknown"}"
                            }

                            else -> {
                                "no_playable_response"
                            }
                        },
                )
            if (attempt != null) {
                val result =
                    ClientResult(
                        clientName = client.clientName,
                        profileId = client.profileId(attempt.usedPoToken),
                        userAgent = client.userAgent,
                        response = attempt.response,
                        usedPoToken = attempt.usedPoToken,
                        streamingDataPoToken = attempt.streamingDataPoToken,
                        clientId = client.clientId.toIntOrNull() ?: 0,
                        clientVersion = client.clientVersion,
                        useSabr = client.useSabr,
                    )
                if (result.profileId in excludedClients) {
                    YtLogger.d(TAG, "client=${client.clientName} profile=${result.profileId} skipped; recently failed")
                    continue
                }
                playableResults += result

                if (
                    (client.useSabr && hasUsableSabrAudio(attempt.response)) ||
                    (
                        !client.useSabr &&
                            hasPlaybackReadyDirectAudioUrl(attempt.response) &&
                            (!wantVideo || hasPlaybackReadyDirectVideoUrl(attempt.response))
                    )
                ) {
                    YtLogger.d(
                        TAG,
                        "client=${client.clientName} yielded playback-ready direct audio URL poTokenUsed=${attempt.usedPoToken}",
                    )
                    val elapsed = Clock.System.now().toEpochMilliseconds() - startTime
                    YtLogger.d(
                        TAG,
                        "fetchPlayerResponses done videoId=$videoId playableClients=1/${clients.size} selected=${client.clientName} elapsed=${elapsed}ms",
                    )
                    return PlayerResponseBatch(listOf(result), failures, requestFailures, attempts)
                }

                YtLogger.d(
                    TAG,
                    "client=${client.clientName} requires cipher or n processing; trying next direct-url fallback acceptCipherOnly=$acceptCipherOnlyResponse",
                )
            } else {
                attemptResult.failure?.let(failures::add)
                attemptResult.requestFailure?.let(requestFailures::add)
                YtLogger.d(TAG, "client=${client.clientName} returned no playable response")
                if (client == YouTubeClient.ANDROID_VR_1_43_32 &&
                    attemptResult.failure?.status == "UNPLAYABLE"
                ) {
                    forceTokenizedTvHtml5 = true
                    YtLogger.d(TAG, "client=${client.clientName} unplayable; requiring tokenized TVHTML5 fallback")
                }
            }
        }

        val elapsed = Clock.System.now().toEpochMilliseconds() - startTime
        if (playableResults.isNotEmpty()) {
            YtLogger.d(
                TAG,
                "fetchPlayerResponses done videoId=$videoId playableClients=${playableResults.size}/${clients.size} selected=${playableResults.first().clientName} elapsed=${elapsed}ms",
            )
            return PlayerResponseBatch(playableResults, failures, requestFailures, attempts)
        }

        YtLogger.d(
            TAG,
            "fetchPlayerResponses done videoId=$videoId playableClients=0/${clients.size} elapsed=${elapsed}ms",
        )
        return PlayerResponseBatch(emptyList(), failures, requestFailures, attempts)
    }

    private suspend fun resolveVisitorData(
        requestSession: InnerTube.SessionSnapshot,
        playerConfig: PlayerConfig,
    ): String? {
        requestSession.visitorData?.takeIf { it.isNotBlank() }?.let { return it }
        playerConfig.visitorData?.takeIf { it.isNotBlank() }?.let { visitorData ->
            YtLogger.d(TAG, "Applied visitorData from parsed player config")
            return visitorData
        }
        YtLogger.d(TAG, "visitorData missing, fetching fresh visitorData")
        return innerTube.fetchFreshVisitorData(requestSession)
    }

    private suspend fun tryPlayer(
        client: YouTubeClient,
        videoId: String,
        playerConfig: PlayerConfig,
        allowUntokenizedWebPoClient: Boolean,
        forcePoToken: Boolean,
        requestSession: InnerTube.SessionSnapshot,
    ): ClientAttemptResult =
        try {
            if ((forcePoToken || client.requirePoToken) && client.useWebPoTokens) {
                YtLogger.d(
                    TAG,
                    "client=${client.clientName} skipping untokenized request; poToken required by fallback policy",
                )
                return tryTokenizedPlayer(
                    client,
                    videoId,
                    playerConfig,
                    requestSession,
                    fallbackFailure = null,
                )
            }

            // Fast path: try once without PO token first.
            val initialResponse =
                requestPlayer(
                    client,
                    videoId,
                    playerConfig.signatureTimestamp,
                    poToken = null,
                    requestSession = requestSession,
                )
                    ?: return ClientAttemptResult(null, null)
            val initialPlayable = isPlayable(initialResponse, client)
            val initialStatus = initialResponse.playabilityStatus.status
            val initialFailure =
                PlayabilityFailure(
                    status = initialStatus,
                    reason = initialResponse.playabilityStatus.reason,
                )
            if (initialPlayable) {
                if (!client.useWebPoTokens || allowUntokenizedWebPoClient) {
                    if (client.useWebPoTokens) {
                        YtLogger.d(
                            TAG,
                            "client=${client.clientName} allowing untokenized playable response with SAPISID session",
                        )
                    }
                    return ClientAttemptResult(ClientAttempt(initialResponse, usedPoToken = false), null)
                }
                YtLogger.d(
                    TAG,
                    "client=${client.clientName} playableWithoutPoToken=true enforcingPoTokenForGvsStability=true",
                )
            }

            if (!client.useWebPoTokens) return ClientAttemptResult(null, initialFailure)
            // Only attempt PO token extraction if the response was playable but needed
            // a PO token for GVS stability. For non-playable responses (UNPLAYABLE,
            // LOGIN_REQUIRED, etc.), a PO token won't help.
            if (!initialPlayable) {
                YtLogger.d(
                    TAG,
                    "client=${client.clientName} skipping poToken fetch because response not playable status=${initialResponse.playabilityStatus.status}",
                )
                return ClientAttemptResult(null, initialFailure)
            }

            tryTokenizedPlayer(
                client = client,
                videoId = videoId,
                playerConfig = playerConfig,
                requestSession = requestSession,
                fallbackFailure = initialFailure.takeUnless { initialPlayable },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.w(TAG, "client=${client.clientName} request failed: ${e.message}")
            ClientAttemptResult(attempt = null, failure = null, requestFailure = e)
        }

    private suspend fun tryTokenizedPlayer(
        client: YouTubeClient,
        videoId: String,
        playerConfig: PlayerConfig,
        requestSession: InnerTube.SessionSnapshot,
        fallbackFailure: PlayabilityFailure?,
    ): ClientAttemptResult {
        val tokenStart = Clock.System.now().toEpochMilliseconds()
        val tokenRequestSession =
            if (requestSession.visitorData.isNullOrBlank()) {
                YtLogger.d(TAG, "client=${client.clientName} poTokenRequired=true fetchingVisitorData=true")
                val visitorData = innerTube.fetchFreshVisitorData(requestSession)
                if (visitorData.isNullOrBlank()) {
                    YtLogger.d(TAG, "client=${client.clientName} poTokenRequired=true visitorDataAvailable=false")
                    return ClientAttemptResult(null, fallbackFailure)
                }
                requestSession.copy(visitorData = visitorData)
            } else {
                requestSession
            }
        val visitorData = checkNotNull(tokenRequestSession.visitorData)
        val token =
            withTimeoutOrNull(PO_TOKEN_FETCH_TIMEOUT_MS.milliseconds) {
                tokenProvider.getPoToken(videoId, visitorData, tokenRequestSession.cookie)
            }
        val tokenElapsed = Clock.System.now().toEpochMilliseconds() - tokenStart
        YtLogger.d(
            TAG,
            "client=${client.clientName} poTokenRequired=true tokenAvailable=${token != null} tokenFetchElapsed=${tokenElapsed}ms",
        )
        if (token == null || token.visitorData != visitorData || token.playerRequestToken.isBlank()) {
            if (token != null) {
                YtLogger.w(TAG, "client=${client.clientName} rejected PO token with mismatched visitor binding")
            }
            return ClientAttemptResult(null, fallbackFailure)
        }

        val tokenizedResponse =
            requestPlayer(
                client,
                videoId,
                playerConfig.signatureTimestamp,
                poToken =
                    when (client.poTokenBinding) {
                        PoTokenBinding.VIDEO_ID -> token.streamingDataToken
                        PoTokenBinding.VISITOR_DATA -> token.playerRequestToken
                    },
                requestSession = tokenRequestSession,
            )
                ?: return ClientAttemptResult(null, fallbackFailure)
        val tokenizedStatus = tokenizedResponse.playabilityStatus.status
        return if (isPlayable(tokenizedResponse, client)) {
            ClientAttemptResult(
                ClientAttempt(
                    response = tokenizedResponse,
                    usedPoToken = true,
                    streamingDataPoToken = token.streamingDataToken,
                ),
                null,
            )
        } else {
            YtLogger.d(
                TAG,
                "client=${client.clientName} tokenized response not playable status=$tokenizedStatus",
            )
            ClientAttemptResult(
                attempt = null,
                failure =
                    PlayabilityFailure(
                        status = tokenizedStatus,
                        reason = tokenizedResponse.playabilityStatus.reason,
                    ),
            )
        }
    }

    private suspend fun requestPlayer(
        client: YouTubeClient,
        videoId: String,
        signatureTimestamp: Int?,
        poToken: String?,
        requestSession: InnerTube.SessionSnapshot,
    ): PlayerResponse? {
        val startTime = Clock.System.now().toEpochMilliseconds()
        val httpResponse =
            innerTube.playerWithSession(
                client = client,
                videoId = videoId,
                playlistId = null,
                signatureTimestamp = signatureTimestamp,
                poToken = poToken,
                requestVisitorData = requestSession.visitorData,
                requestSession = requestSession,
            )
        val payload = httpResponse.bodyAsText()
        val response = runCatching { json.decodeFromString<PlayerResponse>(payload) }.getOrNull()
        if (response == null) {
            val root = runCatching { json.parseToJsonElement(payload).jsonObject }.getOrNull()
            val errorMessage =
                root
                    ?.get("error")
                    ?.jsonObject
                    ?.get("message")
                    ?.jsonPrimitive
                    ?.contentOrNull
            val elapsed = Clock.System.now().toEpochMilliseconds() - startTime
            if (root == null) {
                YtLogger.w(
                    TAG,
                    "client=${client.clientName} invalid JSON payload http=${httpResponse.status.value} poTokenUsed=${!poToken
                        .isNullOrBlank()} elapsed=${elapsed}ms",
                )
            } else if ("playabilityStatus" !in root) {
                YtLogger.d(
                    TAG,
                    "client=${client.clientName} missing playabilityStatus http=${httpResponse.status.value} poTokenUsed=${!poToken
                        .isNullOrBlank()} error=${errorMessage ?: "unknown"} elapsed=${elapsed}ms",
                )
            } else {
                YtLogger.w(
                    TAG,
                    "client=${client.clientName} failed to decode PlayerResponse http=${httpResponse.status.value} poTokenUsed=${!poToken
                        .isNullOrBlank()} elapsed=${elapsed}ms",
                )
            }
            return null
        }

        val elapsed = Clock.System.now().toEpochMilliseconds() - startTime
        val formatCount =
            (response.streamingData?.formats?.size ?: 0) +
                response.streamingData
                    ?.adaptiveFormats
                    .orEmpty()
                    .size
        val poTokenUsed = !poToken.isNullOrBlank()
        YtLogger.d(
            TAG,
            "client=${client.clientName} status=${response.playabilityStatus.status} " +
                "hasStreaming=${response.streamingData != null} formats=$formatCount " +
                "poTokenUsed=$poTokenUsed elapsed=${elapsed}ms",
        )
        return response
    }

    private fun isPlayable(
        response: PlayerResponse,
        client: YouTubeClient,
    ): Boolean =
        response.playabilityStatus.status == "OK" &&
            if (client.useSabr) hasUsableSabrAudio(response) else hasUsableAudioFormat(response)

    private fun hasUsableSabrAudio(response: PlayerResponse): Boolean {
        val streamingData = response.streamingData ?: return false
        return !streamingData.serverAbrStreamingUrl.isNullOrBlank() &&
            !response.playerConfig
                ?.mediaCommonConfig
                ?.mediaUstreamerRequestConfig
                ?.videoPlaybackUstreamerConfig
                .isNullOrBlank() &&
            streamingData.adaptiveFormats.any { it.isAudio && it.itag > 0 }
    }

    private fun hasUsableAudioFormat(response: PlayerResponse): Boolean {
        val streamingData = response.streamingData ?: return false
        val allFormats = (streamingData.formats ?: emptyList()) + streamingData.adaptiveFormats
        return allFormats.any { format ->
            format.isAudio && (
                !format.url.isNullOrBlank() ||
                    !format.signatureCipher.isNullOrBlank() ||
                    !format.cipher.isNullOrBlank()
            )
        }
    }

    private fun hasPlaybackReadyDirectAudioUrl(response: PlayerResponse): Boolean {
        val streamingData = response.streamingData ?: return false
        val allFormats = (streamingData.formats ?: emptyList()) + streamingData.adaptiveFormats
        return allFormats.any { format ->
            val url = format.url
            format.isAudio &&
                !url.isNullOrBlank() &&
                !url.hasNParameter()
        }
    }

    private fun hasPlaybackReadyDirectVideoUrl(response: PlayerResponse): Boolean {
        val streamingData = response.streamingData ?: return false
        val allFormats = (streamingData.formats ?: emptyList()) + streamingData.adaptiveFormats
        return allFormats.any { format ->
            val url = format.url
            format.width != null &&
                !url.isNullOrBlank() &&
                !url.hasNParameter()
        }
    }

    private fun String.hasNParameter(): Boolean = Regex("[?&]n=[^&]+", RegexOption.IGNORE_CASE).containsMatchIn(this)

    private fun YouTubeClient.profileId(usedPoToken: Boolean): String {
        val base =
            buildString {
                append(clientName)
                append('_')
                append(friendlyName ?: clientVersion)
                if (isEmbedded) append("_embedded")
            }
        val safeBase = base.replace(Regex("[^A-Za-z0-9_.-]"), "_")
        return "${safeBase}_${if (usedPoToken) "po" else "nopo"}"
    }

    private data class ClientAttempt(
        val response: PlayerResponse,
        val usedPoToken: Boolean,
        val streamingDataPoToken: String? = null,
    )

    private data class ClientAttemptResult(
        val attempt: ClientAttempt?,
        val failure: PlayabilityFailure?,
        val requestFailure: Throwable? = null,
    )
}
