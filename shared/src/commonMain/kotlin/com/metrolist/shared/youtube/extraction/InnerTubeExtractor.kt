package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.api.innertube.cipher.YouTubeCipherService
import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.extraction.models.ExtractedStream
import com.metrolist.shared.youtube.logging.YtLogger
import kotlinx.datetime.Instant
import kotlin.time.Clock

class InnerTubeExtractor(
    private val configParser: YtConfigParser,
    private val clientDirector: PlayerClientDirector,
    private val cipherService: YouTubeCipherService,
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

        val configStart = Clock.System.now().toEpochMilliseconds()
        val playerConfig = configParser.fetchConfig(videoId)
        YtLogger.d(
            TAG,
            "config fetched videoId=$videoId sts=${playerConfig.signatureTimestamp != null} hasVisitorData=${!playerConfig.visitorData.isNullOrBlank()} elapsed=${Clock.System.now().toEpochMilliseconds() - configStart}ms",
        )

        val playerStart = Clock.System.now().toEpochMilliseconds()
        val results = clientDirector.fetchPlayerResponses(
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

        cipherService.initialize()
        for (result in results) {
            val response = result.response
            val streamingData = response.streamingData
            if (streamingData == null) {
                YtLogger.w(TAG, "extract skip response missing streamingData videoId=$videoId client=${result.clientName}")
                continue
            }

            val allFormats = (streamingData.formats ?: emptyList()) +
                streamingData.adaptiveFormats
            val directAudioItags = allFormats
                .asSequence()
                .filter { it.width == null && !it.url.isNullOrBlank() }
                .map { it.itag }
                .toSet()

            YtLogger.d(
                TAG,
                "format inventory videoId=$videoId client=${result.clientName} formats=${streamingData.formats?.size ?: 0} adaptive=${streamingData.adaptiveFormats.size} total=${allFormats.size}",
            )

            val cipherStart = Clock.System.now().toEpochMilliseconds()
            val processedFormats = cipherService.processFormats(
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
            val selectionPool = if (directUrlAudioFormats.isNotEmpty()) directUrlAudioFormats else usableAudioFormats

            val audioFormat = selectionPool
                .filter { !it.url.isNullOrBlank() }
                .sortedByDescending { it.bitrate }
                .firstOrNull { it.mimeType.contains("audio/webm") }
                ?: selectionPool.maxByOrNull { it.bitrate }

            if (audioFormat == null) {
                val totalAudio = audioFormats.size
                val audioWithUrl = usableAudioFormats.size
                val directAudioWithUrl = directUrlAudioFormats.size
                YtLogger.w(
                    TAG,
                    "extract candidate failed no usable audio urls videoId=$videoId client=${result.clientName} totalAudio=$totalAudio audioWithUrl=$audioWithUrl directAudioWithUrl=$directAudioWithUrl",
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
            val totalElapsed = Clock.System.now().toEpochMilliseconds() - totalStart
            val selectedDirectUrl = audioFormat.itag in directAudioItags
            YtLogger.d(
                TAG,
                "extract success videoId=$videoId client=${result.clientName} itag=${audioFormat.itag} bitrate=${audioFormat.bitrate} mime=${audioFormat.mimeType} selectedDirectUrl=$selectedDirectUrl profile=${buildProfileId(result.clientName, result.usedPoToken)} excluded=${excludedClients.joinToString()} expiresAt=${expiresAt ?: "none"} boundedRange=$requireBoundedRange totalElapsed=${totalElapsed}ms",
            )

            return ExtractedStream(
                videoId = videoId,
                audioUrl = url,
                headers = buildHeaders(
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
            "WEB",
            "WEB_SAFARI",
            "WEB_REMIX",
            "WEB_CREATOR",
            "TVHTML5",
            "TVHTML5_SIMPLY_EMBEDDED_PLAYER" -> {
                headers["Referer"] = "https://music.youtube.com/"
                headers["Origin"] = "https://music.youtube.com"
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
}
