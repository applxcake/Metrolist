package com.metrolist.shared.youtube.playback

import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.sabr.ExperimentalSabrApi
import com.metrolist.innertubex.sabr.SabrAudioStream
import com.metrolist.innertubex.sabr.SabrBootstrap
import com.metrolist.innertubex.sabr.SabrChunk
import com.metrolist.innertubex.sabr.SabrResponseDiagnostics
import io.ktor.client.HttpClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalSabrApi::class)
fun sabrAudioPlaybackChunks(
    httpClient: HttpClient,
    bootstrap: SabrBootstrap,
    playbackPositionMs: () -> Long,
    initialPlayerTimeMs: Long,
    onResponse: ((SabrResponseDiagnostics) -> Unit)? = null,
    requestRetryDelay: suspend (Long) -> Unit = { delay(it) },
    logger: InnerTubeLogger = InnerTubeLogger.NONE,
    tokenSupplier: (suspend () -> ByteArray?)? = null,
): Flow<SabrChunk> =
    SabrAudioStream(
        httpClient = httpClient,
        bootstrap = bootstrap,
        maxRequestsWithoutProgress = MAX_NO_PROGRESS_REQUESTS,
        playbackPositionMs = playbackPositionMs,
        onResponse = onResponse,
        requestRetryDelay = requestRetryDelay,
        initialPlayerTimeMs = initialPlayerTimeMs,
        logger = logger,
        tokenSupplier = tokenSupplier,
    ).chunks()

// The first response can request a backoff before it supplies audio.
private const val MAX_NO_PROGRESS_REQUESTS = 2
