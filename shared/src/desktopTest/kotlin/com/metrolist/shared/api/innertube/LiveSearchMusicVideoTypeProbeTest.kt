package com.metrolist.shared.api.innertube

import com.metrolist.shared.api.innertube.cipher.RemotePlayerConfigStore
import com.metrolist.shared.api.innertube.cipher.YouTubeCipherService
import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.api.innertube.models.response.PlayerResponse
import com.metrolist.shared.network.createHttpClient
import com.metrolist.shared.youtube.extraction.YtConfigParserImpl
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

/**
 * Live probe (opt-in) that checks whether InnerTube search responses carry a `musicVideoType`
 * marker on song items, which is what drives video playback (`SongItem.isVideoSong`).
 *
 * Run with: ./gradlew :shared:desktopTest --tests com.metrolist.shared.api.innertube.LiveSearchMusicVideoTypeProbeTest -DrunLiveSearchMusicVideoTypeProbe=true
 */
class LiveSearchMusicVideoTypeProbeTest {
    companion object {
        private const val PROBE_FLAG = "runLiveSearchMusicVideoTypeProbe"
        private const val PROBE_ENV = "RUN_LIVE_SEARCH_MUSIC_VIDEO_TYPE_PROBE"
        private const val DELAY_BETWEEN_QUERIES_MS = 3_000L
        private val QUERIES = listOf("never gonna give you up", "bohemian rhapsody", "darude sandstorm")
    }

    @Test
    fun probeSearchMusicVideoTypeMarkers() =
        runBlocking {
            if (!probeEnabled()) return@runBlocking
            createHttpClient().use { httpClient ->
                val innerTube = InnerTube(httpClient)
                var firstQuery = true
                QUERIES.forEach { query ->
                    if (!firstQuery) delay(DELAY_BETWEEN_QUERIES_MS.milliseconds)
                    firstQuery = false
                    log("searching \"$query\"")
                    val response =
                        runCatching { innerTube.search(client = YouTubeClient.WEB_REMIX, query = query) }
                            .getOrElse { error ->
                                log("search failed query=\"$query\": ${error.message}")
                                return@forEach
                            }
                    if (response.status.value !in 200..299) {
                        log("search http ${response.status.value} query=\"$query\"")
                        return@forEach
                    }
                    val root = Json.parseToJsonElement(response.bodyAsText()).jsonObject
                    val contents =
                        root["contents"]
                            ?.jsonObject
                            ?.get("tabbedSearchResultsRenderer")
                            ?.jsonObject
                            ?.get("tabs")
                            ?.jsonArray
                            ?.getOrNull(0)
                            ?.jsonObject
                            ?.get("tabRenderer")
                            ?.jsonObject
                            ?.get("content")
                            ?.jsonObject
                            ?.get("sectionListRenderer")
                            ?.jsonObject
                            ?.get("contents")
                            ?.jsonArray
                            ?: return@forEach
                    var songItems = 0
                    var songItemsWithType = 0
                    val typesSeen = mutableListOf<String>()
                    val sampleVideoIdsByType = mutableMapOf<String, String>()
                    contents.forEach { section ->
                        val shelf = section.jsonObject["musicShelfRenderer"]?.jsonObject
                        val items =
                            shelf?.get("contents")?.jsonArray
                                ?: section.jsonObject["itemSectionRenderer"]
                                    ?.jsonObject
                                    ?.get("contents")
                                    ?.jsonArray
                                ?: return@forEach
                        items.forEach { rawItem ->
                            val itemObj = rawItem.jsonObject
                            val renderer =
                                itemObj["musicResponsiveListItemRenderer"]?.jsonObject
                                    ?: itemObj["musicTwoRowItemRenderer"]?.jsonObject
                                    ?: return@forEach
                            songItems++
                            val type = findMusicVideoType(renderer)
                            if (type != null) {
                                songItemsWithType++
                                typesSeen += type
                                val videoId = findWatchVideoId(renderer)
                                if (videoId != null) {
                                    sampleVideoIdsByType.putIfAbsent(type, videoId)
                                }
                            }
                        }
                    }
                    log(
                        "search result query=\"$query\" songItems=$songItems " +
                            "withMusicVideoType=$songItemsWithType types=${typesSeen.distinct()}",
                    )
                    sampleVideoIdsByType.forEach { (type, videoId) ->
                        log("probing player videoId=$videoId type=$type")
                        val player = probePlayer(httpClient, videoId)
                        log(
                            "player probe videoId=$videoId type=$type status=${player.playabilityStatus} " +
                                "videoFormats=${player.videoFormatCount} body=${player.rawBodySample.take(160)}",
                        )
                    }
                }
            }
        }

    private suspend fun probePlayer(
        httpClient: HttpClient,
        videoId: String,
    ): PlayerProbeResult {
        val innerTube = InnerTube(httpClient)
        val configParser = YtConfigParserImpl(httpClient, innerTube, RemotePlayerConfigStore(httpClient))
        val config = runCatching { configParser.fetchConfig(videoId, useLoginCookies = false) }.getOrNull()
        if (config?.visitorData?.isNotBlank() == true) {
            innerTube.visitorData = config.visitorData
        }
        val response =
            runCatching {
                innerTube.player(
                    client = YouTubeClient.WEB_REMIX,
                    videoId = videoId,
                    signatureTimestamp = config?.signatureTimestamp,
                )
            }.getOrNull()
        val body = response?.bodyAsText() ?: return PlayerProbeResult(playabilityStatus = "request failed")
        val decoded =
            runCatching { Json { ignoreUnknownKeys = true }.decodeFromString<PlayerResponse>(body) }
                .getOrElse { error ->
                    return PlayerProbeResult(
                        playabilityStatus = "decode failed: ${error.message?.take(120)}",
                        rawBodySample = body.take(200),
                    )
                }
        val allFormats =
            (decoded.streamingData?.formats ?: emptyList()) +
                decoded.streamingData?.adaptiveFormats.orEmpty()
        return PlayerProbeResult(
            playabilityStatus = decoded.playabilityStatus.status,
            videoFormatCount = allFormats.count { it.width != null },
        )
    }

    private data class PlayerProbeResult(
        val playabilityStatus: String,
        val videoFormatCount: Int = 0,
        val rawBodySample: String = "",
    )

    private fun findWatchVideoId(element: JsonElement?): String? =
        when (element) {
            is JsonObject -> {
                val endpoint = element["navigationEndpoint"]?.jsonObject
                val watchId =
                    endpoint
                        ?.get("watchEndpoint")
                        ?.jsonObject
                        ?.get("videoId")
                        ?.jsonPrimitive
                        ?.content
                        ?: endpoint
                            ?.get("watchPlaylistEndpoint")
                            ?.jsonObject
                            ?.get("videoId")
                            ?.jsonPrimitive
                            ?.content
                watchId ?: element.values.firstNotNullOfOrNull { findWatchVideoId(it) }
            }

            is JsonArray -> {
                element.firstNotNullOfOrNull { findWatchVideoId(it) }
            }

            else -> {
                null
            }
        }

    private fun findMusicVideoType(element: JsonElement?): String? =
        when (element) {
            is JsonObject -> {
                (element["musicVideoType"] as? JsonPrimitive)?.content
                    ?: element.values.firstNotNullOfOrNull { findMusicVideoType(it) }
            }

            is JsonArray -> {
                element.firstNotNullOfOrNull { findMusicVideoType(it) }
            }

            else -> {
                null
            }
        }

    private fun probeEnabled(): Boolean = System.getProperty(PROBE_FLAG) == "true" || System.getenv(PROBE_ENV) == "true"

    private fun log(message: String) {
        println("[${Clock.System.now()}] [live-search-type-probe] $message")
        System.out.flush()
    }
}
