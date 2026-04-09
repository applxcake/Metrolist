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
    }

    suspend fun extract(videoId: String, hints: ContentHints): ExtractedStream? {
        val totalStart = Clock.System.now().toEpochMilliseconds()
        YtLogger.d(TAG, "extract start videoId=$videoId hints=$hints")

        val configStart = Clock.System.now().toEpochMilliseconds()
        val playerConfig = configParser.fetchConfig(videoId)
        YtLogger.d(
            TAG,
            "config fetched videoId=$videoId sts=${playerConfig.signatureTimestamp != null} hasVisitorData=${!playerConfig.visitorData.isNullOrBlank()} elapsed=${Clock.System.now().toEpochMilliseconds() - configStart}ms",
        )

        val playerStart = Clock.System.now().toEpochMilliseconds()
        val results = clientDirector.fetchPlayerResponses(videoId, playerConfig, hints)
        YtLogger.d(
            TAG,
            "player responses videoId=$videoId count=${results.size} elapsed=${Clock.System.now().toEpochMilliseconds() - playerStart}ms",
        )
        if (results.isEmpty()) {
            YtLogger.w(TAG, "extract failed no playable clients videoId=$videoId")
            return null
        }

        val bestResult = results.first()
        val response = bestResult.response
        val streamingData = response.streamingData
        if (streamingData == null) {
            YtLogger.w(TAG, "extract failed playable response missing streamingData videoId=$videoId client=${bestResult.clientName}")
            return null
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
            "format inventory videoId=$videoId client=${bestResult.clientName} formats=${streamingData.formats?.size ?: 0} adaptive=${streamingData.adaptiveFormats.size} total=${allFormats.size}",
        )

        val cipherStart = Clock.System.now().toEpochMilliseconds()
        cipherService.initialize()
        val processedFormats = cipherService.processFormats(
            playerUrl = playerConfig.playerUrl,
            formats = allFormats,
        )
        YtLogger.d(
            TAG,
            "cipher processed videoId=$videoId client=${bestResult.clientName} processed=${processedFormats.size} elapsed=${Clock.System.now().toEpochMilliseconds() - cipherStart}ms",
        )

        val audioFormats = processedFormats.filter { it.width == null }
        val usableAudioFormats = audioFormats.filter { !it.url.isNullOrBlank() }
        val directUrlAudioFormats = usableAudioFormats.filter { it.itag in directAudioItags }

        // Prefer direct URL formats from player responses over deciphered-only formats.
        // This avoids selecting high-bitrate entries that were decoded from fragile ciphers
        // when a lower-bitrate but directly playable URL is available.
        val selectionPool = if (directUrlAudioFormats.isNotEmpty()) directUrlAudioFormats else usableAudioFormats

        val audioFormat = selectionPool
            .filter { !it.url.isNullOrBlank() }
            .sortedByDescending { it.bitrate }
            .firstOrNull { it.mimeType.contains("audio/webm") }
            ?: selectionPool
                .maxByOrNull { it.bitrate }
            ?: run {
                val totalAudio = audioFormats.size
                val audioWithUrl = usableAudioFormats.size
                val directAudioWithUrl = directUrlAudioFormats.size
                YtLogger.w(
                    TAG,
                    "extract failed no usable audio urls videoId=$videoId client=${bestResult.clientName} totalAudio=$totalAudio audioWithUrl=$audioWithUrl directAudioWithUrl=$directAudioWithUrl",
                )
                return null
            }

        val url = audioFormat.url ?: run {
            YtLogger.w(TAG, "extract failed selected audio format has null URL videoId=$videoId itag=${audioFormat.itag}")
            return null
        }
        val expireSeconds = extractExpire(url)
        val expiresAt = expireSeconds?.let { Instant.fromEpochSeconds(it) }

        val totalElapsed = Clock.System.now().toEpochMilliseconds() - totalStart
        val selectedDirectUrl = audioFormat.itag in directAudioItags
        YtLogger.d(
            TAG,
            "extract success videoId=$videoId client=${bestResult.clientName} itag=${audioFormat.itag} bitrate=${audioFormat.bitrate} mime=${audioFormat.mimeType} selectedDirectUrl=$selectedDirectUrl expiresAt=${expiresAt ?: "none"} totalElapsed=${totalElapsed}ms",
        )

        return ExtractedStream(
            videoId = videoId,
            audioUrl = url,
            headers = buildHeaders(bestResult.clientName, bestResult.usedPoToken),
            loudnessDb = null,
            expiresAt = expiresAt,
            itag = audioFormat.itag,
            clientName = bestResult.clientName,
        )
    }

    private fun extractExpire(url: String): Long? {
        val match = Regex("[?&]expire=([0-9]+)").find(url)
        return match?.groupValues?.get(1)?.toLongOrNull()
    }

    private fun buildHeaders(
        clientName: String,
        usedPoToken: Boolean,
    ): Map<String, String> {
        if (!usedPoToken && clientName == "IOS") {
            return mapOf(
                "User-Agent" to "com.google.ios.youtube/21.03.1 (iPhone16,2; U; CPU iOS 18_2 like Mac OS X;)",
            )
        }

        return when (clientName) {
            "WEB",
            "WEB_SAFARI",
            "WEB_REMIX",
            "WEB_CREATOR",
            "TVHTML5",
            "TVHTML5_SIMPLY_EMBEDDED_PLAYER" -> mapOf(
                "Referer" to "https://music.youtube.com/",
                "Origin" to "https://music.youtube.com",
            )

            else -> emptyMap()
        }
    }
}
