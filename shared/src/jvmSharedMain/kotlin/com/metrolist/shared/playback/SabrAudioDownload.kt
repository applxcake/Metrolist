package com.metrolist.shared.playback

import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.sabr.ExperimentalSabrApi
import com.metrolist.innertubex.sabr.SabrAudioStream
import com.metrolist.innertubex.sabr.SabrChunk
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.youtube.logging.MetrolistInnerTubeLogger
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

@OptIn(ExperimentalSabrApi::class)
suspend fun downloadSabrAudio(
    resource: PlaybackResource,
    destination: File,
    awaitReady: suspend () -> Unit = {},
    onProgress: (Long, Long?) -> Unit = { _, _ -> },
    maxBytes: Long = 512L * 1024 * 1024,
) {
    val bootstrap = requireNotNull(resource.sabrBootstrap)
    // Without a playback clock, the existing transport advances with downloaded segments.
    val quality = runCatching { AudioQuality.valueOf(Settings.shared.audioQuality) }.getOrDefault(AudioQuality.AUTO)
    val chunks =
        renewingSabrDownload(
            resource,
            openStream = { current, positionMs ->
                SabrAudioStream(
                    GlobalYouTube.client,
                    checkNotNull(current.sabrBootstrap),
                    initialPlayerTimeMs = positionMs,
                    logger = MetrolistInnerTubeLogger,
                ).chunks()
            },
            renew = { current ->
                val resolver =
                    GlobalYouTubeRepository.streamResolver
                        ?: throw IncompleteAudioDownloadException("SABR download renewal is unavailable")
                resolver.resolveRemote(
                    current.videoId,
                    ContentHints(
                        wantVideo = false,
                        sabrFirst = true,
                        playbackClientOverrideId = current.profileId.removeSuffix("__nopo").removeSuffix("__po"),
                    ).withStreamCapabilities(allowHls = false, allowSabr = true, allowBoundedRange = true),
                    quality,
                    refresh = true,
                )
            },
        )
    writeSabrAudio(chunks, destination, bootstrap.contentLengthBytes ?: resource.contentLengthBytes, awaitReady, onProgress, maxBytes)
}

internal suspend fun writeSabrAudio(
    chunks: Flow<SabrChunk>,
    destination: File,
    contentLength: Long?,
    awaitReady: suspend () -> Unit = {},
    onProgress: (Long, Long?) -> Unit = { _, _ -> },
    maxBytes: Long = 512L * 1024 * 1024,
) {
    try {
        withContext(Dispatchers.IO) {
            var written = 0L
            if (contentLength != null && contentLength !in 1..maxBytes) throw IOException("Invalid SABR audio size")
            destination.outputStream().buffered().use { output ->
                chunks.collect { chunk ->
                    currentCoroutineContext().ensureActive()
                    awaitReady()
                    if (chunk.startRange != written || chunk.endRangeExclusive > minOf(contentLength ?: maxBytes, maxBytes)) {
                        throw IOException("SABR audio has an invalid byte range")
                    }
                    if (destination.absoluteFile.parentFile!!.usableSpace <= chunk.data.size + 16L * 1024 * 1024) {
                        throw IOException("Insufficient space for audio download")
                    }
                    output.write(chunk.data)
                    written += chunk.data.size
                    onProgress(written, contentLength)
                }
            }
            currentCoroutineContext().ensureActive()
            awaitReady()
            if (written < 1024L || (contentLength != null && written != contentLength)) {
                throw IncompleteAudioDownloadException("SABR audio ended before the complete file was downloaded")
            }
        }
    } catch (error: Throwable) {
        destination.delete()
        throw error
    }
}
