package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.cipher.YouTubeCipherService
import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.extraction.models.ExtractedStream
import com.metrolist.shared.youtube.extraction.models.PlayerConfig
import com.metrolist.shared.youtube.logging.YtLogger
import kotlinx.datetime.Instant
import kotlin.time.Clock

class InnerTubeExtractor(
    private val configParser: YtConfigParser,
    private val clientDirector: PlayerClientDirector,
    private val cipherService: YouTubeCipherService,
    private val innerTube: InnerTube,
) {
    companion object {
        private const val TAG = "InnerTubeExtractor"
        private const val DEFAULT_BOUNDED_RANGE_CHUNK_BYTES = 1_048_576L
    }

    suspend fun extract(
        videoId: String,
        hints: ContentHints,
        excludedClients: Set<String> = emptySet(),
    ): ExtractedStream? {
        val totalStart = Clock.System.now().toEpochMilliseconds()
        YtLogger.d(TAG, "extract start videoId=$videoId hints=$hints")

        val cookieFirst =
            hints.isExplicit == true && innerTube.hasSapCookieAuth()
        val configStart = Clock.System.now().toEpochMilliseconds()
        var config = configParser.fetchConfig(videoId, cookieFirst)
        YtLogger.d(
            TAG,
            "watch page fetch videoId=$videoId cookieFirst=$cookieFirst elapsed=${Clock.System.now().toEpochMilliseconds() - configStart}ms",
        )
        var stream =
            extractWithConfig(
                videoId = videoId,
                hints = hints,
                excludedClients = excludedClients,
                playerConfig = config,
                totalStartMs = totalStart,
            )
        if (stream != null) return stream

        if (!cookieFirst && innerTube.hasSapCookieAuth()) {
            YtLogger.w(
                TAG,
                "extract retry watch page with login cookies (no usable audio or empty clients) videoId=$videoId",
            )
            val retryStart = Clock.System.now().toEpochMilliseconds()
            config = configParser.fetchConfig(videoId, useLoginCookies = true)
            YtLogger.d(
                TAG,
                "watch page fetch (auth retry) videoId=$videoId elapsed=${Clock.System.now().toEpochMilliseconds() - retryStart}ms",
            )
            stream =
                extractWithConfig(
                    videoId = videoId,
                    hints = hints,
                    excludedClients = excludedClients,
                    playerConfig = config,
                    totalStartMs = totalStart,
                )
        }
        return stream
    }

    private suspend fun extractWithConfig(
        videoId: String,
        hints: ContentHints,
        excludedClients: Set<String>,
        playerConfig: PlayerConfig,
        totalStartMs: Long,
    ): ExtractedStream? {
        YtLogger.d(
            TAG,
            "extract pass videoId=$videoId sts=${playerConfig.signatureTimestamp != null} hasVisitorData=${!playerConfig.visitorData.isNullOrBlank()} playerJs=${playerConfig.playerUrl.take(72)}…",
        )

        val playerStart = Clock.System.now().toEpochMilliseconds()
        val results =
            clientDirector.fetchPlayerResponses(
                videoId = videoId,
                playerConfig = playerConfig,
                hints = hints,
                excludedClients = excludedClients,
            )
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
                YtLogger.w(TAG, "extract skip response missing streamingData videoId=$videoId client=${result.clientName}")
                continue
            }

            val allFormats =
                (streamingData.formats ?: emptyList()) +
                    streamingData.adaptiveFormats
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
            val directFastPathCandidate = selectBestAudioFormat(directAudioFormats)
            if (directFastPathCandidate != null) {
                val directUrl = directFastPathCandidate.url.orEmpty()
                // Fast path: if the selected direct URL is already playback-ready, skip cipher/ejs work.
                if (!directUrl.contains("&n=") && !directUrl.contains("?n=")) {
                    val expireSeconds = extractExpire(directUrl)
                    val expiresAt = expireSeconds?.let { Instant.fromEpochSeconds(it) }
                    val requireBoundedRange = shouldUseBoundedRange(result.clientName)
                    val totalElapsed = Clock.System.now().toEpochMilliseconds() - totalStartMs
                    YtLogger.d(
                        TAG,
                        "extract success fastPath videoId=$videoId client=${result.clientName} itag=${directFastPathCandidate.itag} bitrate=${directFastPathCandidate.bitrate} mime=${directFastPathCandidate.mimeType} selectedDirectUrl=true profile=${buildProfileId(result.clientName, result.usedPoToken)} excluded=${excludedClients.joinToString()} expiresAt=${expiresAt ?: "none"} boundedRange=$requireBoundedRange totalElapsed=${totalElapsed}ms",
                    )

                    return ExtractedStream(
                        videoId = videoId,
                        audioUrl = directUrl,
                        headers =
                            buildHeaders(
                                clientName = result.clientName,
                                userAgent = result.userAgent,
                            ),
                        loudnessDb = null,
                        expiresAt = expiresAt,
                        contentLengthBytes = directFastPathCandidate.contentLength,
                        itag = directFastPathCandidate.itag,
                        clientName = result.clientName,
                        profileId = buildProfileId(result.clientName, result.usedPoToken),
                        requireBoundedRange = requireBoundedRange,
                        rangeChunkSizeBytes = DEFAULT_BOUNDED_RANGE_CHUNK_BYTES,
                    )
                }
            }

            val cipherStart = Clock.System.now().toEpochMilliseconds()
            val processedFormats =
                cipherService.processFormats(
                    playerUrl = playerConfig.playerUrl,
                    formats = allFormats,
                )
            YtLogger.d(
                TAG,
                "cipher processed videoId=$videoId client=${result.clientName} processed=${processedFormats.size} elapsed=${Clock.System.now().toEpochMilliseconds() - cipherStart}ms",
            )

            val audioFormats = processedFormats.filter { it.width == null }
            val usableAudioFormats = audioFormats.filter { !it.url.isNullOrBlank() }
            val directUrlAudioFormats = usableAudioFormats.filter { it.itag in directAudioItags }
            val selectionPool =
                if (directUrlAudioFormats.isNotEmpty()) directUrlAudioFormats else usableAudioFormats

            val audioFormat = selectBestAudioFormat(selectionPool)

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
                YtLogger.w(
                    TAG,
                    "extract candidate failed no usable audio urls videoId=$videoId client=${result.clientName} totalAudio=$totalAudio audioWithUrl=$audioWithUrl directAudioWithUrl=$directAudioWithUrl sample=[$sample]",
                )
                continue
            }

            val url = audioFormat.url
            if (url.isNullOrBlank()) {
                YtLogger.w(TAG, "extract candidate failed selected audio format has null URL videoId=$videoId client=${result.clientName} itag=${audioFormat.itag}")
                continue
            }
            val expireSeconds = extractExpire(url)
            val expiresAt = expireSeconds?.let { Instant.fromEpochSeconds(it) }
            val requireBoundedRange = shouldUseBoundedRange(result.clientName)
            val totalElapsed = Clock.System.now().toEpochMilliseconds() - totalStartMs
            val selectedDirectUrl = audioFormat.itag in directAudioItags
            YtLogger.d(
                TAG,
                "extract success videoId=$videoId client=${result.clientName} itag=${audioFormat.itag} bitrate=${audioFormat.bitrate} mime=${audioFormat.mimeType} selectedDirectUrl=$selectedDirectUrl profile=${buildProfileId(result.clientName, result.usedPoToken)} excluded=${excludedClients.joinToString()} expiresAt=${expiresAt ?: "none"} boundedRange=$requireBoundedRange totalElapsed=${totalElapsed}ms",
            )

            return ExtractedStream(
                videoId = videoId,
                audioUrl = url,
                headers =
                    buildHeaders(
                        clientName = result.clientName,
                        userAgent = result.userAgent,
                    ),
                loudnessDb = null,
                expiresAt = expiresAt,
                contentLengthBytes = audioFormat.contentLength,
                itag = audioFormat.itag,
                clientName = result.clientName,
                profileId = buildProfileId(result.clientName, result.usedPoToken),
                requireBoundedRange = requireBoundedRange,
                rangeChunkSizeBytes = DEFAULT_BOUNDED_RANGE_CHUNK_BYTES,
            )
        }

        YtLogger.w(TAG, "extract failed all playable client candidates produced no usable audio videoId=$videoId")
        return null
    }

    private fun extractExpire(url: String): Long? {
        val match = Regex("[?&]expire=([0-9]+)").find(url)
        return match?.groupValues?.get(1)?.toLongOrNull()
    }

    private fun buildHeaders(
        clientName: String,
        userAgent: String,
    ): Map<String, String> {
        val headers = linkedMapOf<String, String>()
        headers["User-Agent"] = userAgent
        headers["Accept"] = "*/*"
        headers["Accept-Language"] = "en-US,en;q=0.9"
        headers["Connection"] = "keep-alive"

        when (clientName) {
            "WEB_REMIX" -> {
                headers["Referer"] = "https://music.youtube.com/"
                headers["Origin"] = "https://music.youtube.com"
            }
            "WEB_CREATOR" -> {
                headers["Referer"] = "https://studio.youtube.com/"
                headers["Origin"] = "https://studio.youtube.com"
            }
            "WEB",
            "WEB_SAFARI",
            "TVHTML5",
            "TVHTML5_SIMPLY_EMBEDDED_PLAYER" -> {
                headers["Referer"] = "https://www.youtube.com/"
                headers["Origin"] = "https://www.youtube.com"
            }
        }
        return headers
    }

    private fun buildProfileId(
        clientName: String,
        usedPoToken: Boolean,
    ): String = "${clientName}_${if (usedPoToken) "po" else "nopo"}"

    private fun shouldUseBoundedRange(clientName: String): Boolean {
        return clientName == "IOS"
    }

    private fun selectBestAudioFormat(
        formats: List<com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format>,
    ): com.metrolist.shared.api.innertube.models.response.PlayerResponse.StreamingData.Format? =
        formats
            .asSequence()
            .filter { !it.url.isNullOrBlank() }
            .sortedByDescending { it.bitrate }
            .firstOrNull { it.mimeType.contains("audio/webm") }
            ?: formats.maxByOrNull { it.bitrate }
}
