package com.metrolist.shared.youtube.innertube

import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.network.createHttpClient
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LivePodcastParserTest {
    @Test
    fun parsesRSlashTwoColumnEpisodeShelf() =
        runBlocking {
            if (System.getProperty("runLivePodcastParserTest") != "true") return@runBlocking

            val client = createHttpClient()
            client.use { client ->
                val repository = YouTubeRepository(LiveInnerTubeSuite.createConfiguredInnerTube(client))
                val page = assertNotNull(repository.getPodcast(RSLASH_PODCAST_ID))
                assertNotNull(page.podcast.thumbnail, "Podcast header artwork should be parsed")
                assertTrue(page.podcast.title.contains("rSlash", ignoreCase = true))
                assertTrue(page.episodes.size >= 50, "Expected the multi-row episode shelf, got ${page.episodes.size} episodes")
                assertTrue(page.episodes.all { it.id.isNotBlank() && it.title.isNotBlank() })
                assertNull(page.continuation, "Podcast pagination must reach the final page")
                println("Loaded ${page.episodes.size} podcast episodes")
            }
        }

    @Test
    fun followsPlaylistContinuationPastOneHundredTracks() =
        runBlocking {
            if (System.getProperty("runLivePodcastParserTest") != "true") return@runBlocking
            createHttpClient().use { client ->
                val repository = YouTubeRepository(LiveInnerTubeSuite.createConfiguredInnerTube(client))
                val first = repository.getPlaylistPageData("PLAtJIkhj_beD7LsfPnMsTJjl_O5wkNYVx")
                assertTrue(first.hasMore)
                val next = repository.continuePlaylistPage(first)
                assertTrue(next.songs.size > 100, "Expected more than the initial 100 tracks, got ${next.songs.size}")
                println("Playlist tracks: ${first.songs.size} on the first page, ${next.songs.size} after continuation")
            }
        }

    private companion object {
        const val RSLASH_PODCAST_ID = "MPSPPLQWFBACAObMj6W6NyJvSBp_kj2HI33iXN"
    }
}
