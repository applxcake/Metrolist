package com.metrolist.shared.api

import com.metrolist.innertubex.models.response.BrowseResponse
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.PodcastPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PodcastContinuationTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun loadsEveryEpisodePageAndPreservesSavedMembership() =
        runBlocking {
            val responses =
                mapOf(
                    "first" to response("episode-21", "second"),
                    "second" to response("episode-22", null),
                )
            val requested = mutableListOf<String>()
            val page =
                YouTubePodcastParser.loadContinuations(
                    initial =
                        PodcastPage(
                            PodcastItem("podcast", "Podcast", null, author = "Creator"),
                            (1..20).map { EpisodeItem("episode-$it", "Episode $it", null) },
                            continuation = "first",
                        ),
                    savedEpisodes = listOf(EpisodeItem("episode-22", "Episode 22", null, playlistSetVideoId = "saved-22")),
                ) { token ->
                    requested += token
                    responses.getValue(token)
                }

            assertEquals(listOf("first", "second"), requested)
            assertEquals((1..22).map { "episode-$it" }, page.episodes.map { it.id })
            assertEquals("22", page.podcast.episodeCount)
            assertEquals("podcast", page.episodes.last().podcastId)
            assertEquals(
                "Creator",
                page.episodes
                    .last()
                    .author
                    ?.name,
            )
            assertTrue(page.episodes.last().saved)
            assertEquals("saved-22", page.episodes.last().playlistSetVideoId)
            assertNull(page.continuation)
        }

    @Test
    fun preservesLoadedEpisodesOnContinuationFailure() =
        runBlocking {
            val initial =
                PodcastPage(PodcastItem("podcast", "Podcast", null), listOf(EpisodeItem("first", "First", null)), continuation = "next")
            val page = YouTubePodcastParser.loadContinuations(initial, emptyList()) { error("offline") }
            assertEquals(initial, page)
        }

    @Test
    fun streamEmitsFirstPageWithoutLoadingAndDeduplicatesOnlyNewEpisodes() =
        runBlocking {
            val initial =
                PodcastPage(PodcastItem("podcast", "Podcast", null), listOf(EpisodeItem("first", "First", null)), continuation = "next")
            var calls = 0
            val pages =
                YouTubePodcastParser.pages(initial, emptyList()) { token ->
                    calls++
                    if (token == "next") response("first", "last") else response("second", null)
                }
            assertEquals(initial, pages.first())
            assertEquals(0, calls)
            val all = pages.toList()
            assertEquals(listOf(listOf("first"), emptyList(), listOf("second")), all.map { it.episodes.map { it.id } })
            assertEquals("2", all.last().podcast.episodeCount)
            assertEquals(2, calls)
        }

    @Test
    fun streamAndCollectorPropagateCancellation() =
        runBlocking<Unit> {
            val initial = PodcastPage(PodcastItem("podcast", "Podcast", null), emptyList(), continuation = "next")
            assertFailsWith<CancellationException> {
                YouTubePodcastParser.loadContinuations(initial, emptyList()) { throw CancellationException() }
            }
        }

    private fun response(
        id: String,
        next: String?,
    ): BrowseResponse =
        json.decodeFromString(
            """
            {
              "continuationContents": {
                "musicShelfContinuation": {
                  "contents": [{
                    "musicMultiRowListItemRenderer": {
                      "onTap": {"watchEndpoint": {"videoId": "$id"}},
                      "title": {"runs": [{"text": "$id"}]}
                    }
                  }]
                  ${next?.let { ", \"continuations\": [{\"nextContinuationData\": {\"continuation\": \"$it\"}}]" }.orEmpty()}
                }
              }
            }
            """.trimIndent(),
        )
}
