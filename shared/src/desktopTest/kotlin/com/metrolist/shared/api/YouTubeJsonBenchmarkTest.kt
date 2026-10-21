package com.metrolist.shared.api

import com.metrolist.innertubex.models.response.BrowseResponse
import com.metrolist.shared.api.YouTubeResponseParser.findAllObjects
import com.metrolist.shared.api.YouTubeResponseParser.parseBrowseResponse
import com.metrolist.shared.api.YouTubeResponseParser.parseItem
import com.sun.management.ThreadMXBean
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import org.junit.Assume.assumeTrue
import java.io.File
import java.lang.management.ManagementFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class YouTubeJsonBenchmarkTest {
    private var sink: Any? = null

    @Test
    fun existingFixturesRetainParserOutputs() {
        val fixtures = fixtures()
        assertTrue(fixtures.size > 50, "Expected the checked-in API fixture corpus")
        for ((name, text) in fixtures) {
            val full = repositoryJson.parseToJsonElement(text).jsonObject
            val selective = decodeYouTubeJson(text)
            assertEquals(withoutTelemetry(full), selective, name)
            assertEquals(legacySongVotes(full), parseSongVotes(selective), name)
            assertEquals(full.findContinuationTokens(), selective.findContinuationTokens(), name)
            for (key in listOf("musicResponsiveListItemRenderer", "musicTwoRowItemRenderer", "musicMultiRowListItemRenderer")) {
                val originalRows = full.findAllObjects(key)
                val reducedRows = selective.findAllObjects(key)
                assertEquals(originalRows.size, reducedRows.size, name)
                originalRows.zip(reducedRows).forEach { (original, reduced) ->
                    assertEquals(parseItem(original), parseItem(reduced), name)
                    assertEquals(legacyFlags(original), reduced.rendererFlags(), name)
                }
            }
            val fullBrowse = runCatching { parseBrowseResponse(repositoryJson.decodeFromJsonElement<BrowseResponse>(full)) }
            val selectiveBrowse = runCatching { parseBrowseResponse(repositoryJson.decodeFromJsonElement<BrowseResponse>(selective)) }
            assertEquals(fullBrowse.exceptionOrNull()?.javaClass, selectiveBrowse.exceptionOrNull()?.javaClass, name)
            assertEquals(fullBrowse.getOrNull(), selectiveBrowse.getOrNull(), name)
        }
        println("JSON fixture parity: ${fixtures.size} embedded API fixtures")
    }

    @Test
    fun benchmark() {
        assumeTrue(System.getenv("RUN_YOUTUBE_JSON_BENCHMARK") == "true")
        val fixtureText = fixtures().map { it.second }
        val rows =
            fixtureText.flatMap {
                repositoryJson.parseToJsonElement(it).findAllObjects("musicResponsiveListItemRenderer")
            }
        assertTrue(rows.isNotEmpty())
        val expanded = List(1000) { rows[it % rows.size] }
        // Synthetic telemetry stress case, explicitly separate from the existing fixture corpus.
        val telemetryRows =
            expanded.map { row ->
                JsonObject(
                    row +
                        mapOf(
                            "trackingParams" to JsonPrimitive("opaque".repeat(100)),
                            "loggingContext" to JsonObject(mapOf("payload" to JsonArray(List(20) { JsonPrimitive("opaque") }))),
                        ),
                )
            }
        val cases =
            mapOf(
                "fixtures" to fixtureText,
                "1000-rows" to listOf(JsonObject(mapOf("contents" to JsonArray(expanded))).toString()),
                "1000-rows-telemetry" to listOf(JsonObject(mapOf("contents" to JsonArray(telemetryRows))).toString()),
            )
        for ((label, texts) in cases) {
            measure("$label stock-decode", texts) { repositoryJson.parseToJsonElement(it) }
            measure("$label selective-decode", texts, ::decodeYouTubeJson)
        }
        val votes =
            JsonObject(
                mapOf(
                    "contents" to
                        JsonArray(
                            expanded.mapIndexed { index, row ->
                                JsonObject(
                                    mapOf(
                                        "musicResponsiveListItemRenderer" to
                                            JsonObject(
                                                row +
                                                    mapOf(
                                                        "playlistItemData" to JsonObject(mapOf("videoId" to JsonPrimitive("song-$index"))),
                                                        "menu" to
                                                            JsonObject(
                                                                mapOf(
                                                                    "likeButtonRenderer" to
                                                                        JsonObject(mapOf("likeStatus" to JsonPrimitive("LIKE"))),
                                                                ),
                                                            ),
                                                    ),
                                            ),
                                    ),
                                )
                            },
                        ),
                ),
            )
        assertEquals(legacySongVotes(votes), parseSongVotes(votes))
        measure("1000-rows legacy-votes", listOf(votes), ::legacySongVotes)
        measure("1000-rows single-pass-votes", listOf(votes), ::parseSongVotes)
        measure("1000-rows legacy-flags", expanded, ::legacyFlags)
        measure("1000-rows structural-flags", expanded) { it.rendererFlags() }
    }

    private fun <T> measure(
        label: String,
        inputs: List<T>,
        operation: (T) -> Any,
    ) {
        val bean = ManagementFactory.getThreadMXBean() as ThreadMXBean
        check(bean.isThreadAllocatedMemorySupported)
        bean.isThreadAllocatedMemoryEnabled = true
        val thread = Thread.currentThread().threadId()
        val repetitions = 20
        repeat(10) { inputs.forEach { sink = operation(it) } }
        val times = mutableListOf<Long>()
        val allocations = mutableListOf<Long>()
        repeat(7) {
            val beforeBytes = bean.getThreadAllocatedBytes(thread)
            val beforeTime = System.nanoTime()
            repeat(repetitions) { inputs.forEach { sink = operation(it) } }
            times += (System.nanoTime() - beforeTime) / repetitions
            allocations += (bean.getThreadAllocatedBytes(thread) - beforeBytes) / repetitions
        }
        println("JSON BENCH $label: ${times.sorted()[3] / 1000} us, ${allocations.sorted()[3]} bytes per batch (${inputs.size} inputs)")
    }

    private fun legacyFlags(element: JsonElement): RendererFlags {
        val text = element.toString()
        return RendererFlags(
            explicit = text.contains("MUSIC_EXPLICIT_BADGE"),
            newRelease = text.contains("MUSIC_NEW_RELEASE_BADGE"),
            podcastEpisode = text.contains("PODCAST_EPISODE"),
            editable = text.contains("editPlaylistEndpoint"),
        )
    }

    private fun fixtures(): List<Pair<String, String>> {
        val root =
            listOf(File("src/commonTest/kotlin/com/metrolist/shared/api"), File("shared/src/commonTest/kotlin/com/metrolist/shared/api"))
                .first { it.isDirectory }
        val literals = Regex("\"\"\"([\\s\\S]*?)\"\"\"")
        return root
            .listFiles()!!
            .filter { it.extension == "kt" && it.name != "YouTubeJsonDecoderTest.kt" }
            .sortedBy { it.name }
            .flatMap { file ->
                literals
                    .findAll(file.readText())
                    .mapIndexedNotNull { index, match ->
                        val text = match.groupValues[1].trimIndent()
                        if ('$' in text) return@mapIndexedNotNull null
                        val json = runCatching { repositoryJson.parseToJsonElement(text) }.getOrNull()
                        if (json is JsonObject) "${file.name}:$index" to text else null
                    }.toList()
            }
    }
}
