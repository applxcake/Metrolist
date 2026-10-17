package com.metrolist.shared.api.lyrics

import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class LyricsClientTest {
    @Test
    fun autoUsesTimingQualityThenConfiguredOrderAndEnabledProviders() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val paths = mutableListOf<String>()
            var syllabus = "null"
            val api =
                object : YouTubeLyricsApi {
                    override suspend fun watchNext(videoId: String): JsonObject = error("Unexpected YouTube request")

                    override suspend fun browse(browseId: String): JsonObject = error("Unexpected YouTube request")

                    override suspend fun player(videoId: String): JsonObject = error("Unexpected YouTube request")

                    override suspend fun transcript(videoId: String): List<YouTubeTranscriptCue> = error("Unexpected YouTube request")

                    override suspend fun getText(url: String): String = error("Unexpected YouTube request")
                }
            try {
                HttpClient(
                    MockEngine { request ->
                        paths += request.url.encodedPath
                        when (request.url.encodedPath) {
                            "/api/search" -> {
                                respond(
                                    """[{"id":1,"name":"Song","artistName":"Artist","duration":180,"instrumental":false,"syncedLyrics":"[00:01.000]Hello"}]""",
                                )
                            }

                            "/v2/lyrics/get" -> {
                                respond(
                                    """{"type":"Line","lyrics":[{"time":1000,"duration":1000,"text":"Hello","syllabus":$syllabus}]}""",
                                )
                            }

                            else -> {
                                error("Unexpected request: ${request.url}")
                            }
                        }
                    },
                ).use { httpClient ->
                    val client = LyricsClient(httpClient, api, null)
                    Settings.shared.lyricsEnabledProviders = "LRCLIB,LYRICSPLUS"
                    Settings.shared.lyricsProviderOrder = "LRCLIB,LYRICSPLUS"
                    assertEquals("LrcLib", client.getLyrics("Song", "Artist", null, null, null, LyricsProvider.AUTO)?.provider)
                    Settings.shared.lyricsProviderOrder = "LYRICSPLUS,LRCLIB"
                    assertEquals("LyricsPlus", client.getLyrics("Song", "Artist", null, null, null, LyricsProvider.AUTO)?.provider)
                    Settings.shared.lyricsProviderOrder = "LRCLIB,LYRICSPLUS"
                    syllabus = """[{"text":"Hello","time":1000,"duration":1000}]"""
                    assertEquals("LyricsPlus", client.getLyrics("Song", "Artist", null, null, null, LyricsProvider.AUTO)?.provider)
                    Settings.shared.lyricsEnabledProviders = "LRCLIB"
                    paths.clear()
                    assertEquals("LrcLib", client.getLyrics("Song", "Artist", null, null, null, LyricsProvider.AUTO)?.provider)
                    assertEquals(listOf("/api/search"), paths)
                }
            } finally {
                Settings.replaceSharedForTest(null)
            }
        }
}
