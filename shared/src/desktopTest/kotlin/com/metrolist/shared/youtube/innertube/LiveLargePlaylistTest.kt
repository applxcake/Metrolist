package com.metrolist.shared.youtube.innertube

import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.network.createHttpClient
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LiveLargePlaylistTest {
    @Test
    fun followsEveryBranchOfLargePlaylists() =
        runBlocking {
            if (!LiveInnerTubeSuite.liveClientTestsEnabled()) return@runBlocking
            createHttpClient().use { client ->
                val repository = YouTubeRepository(LiveInnerTubeSuite.createConfiguredInnerTube(client))
                val ids =
                    System.getenv("INNERTUBE_PLAYLIST_PROBE_IDS")?.split(',')
                        ?: listOf("PLcb1ZAWRDY7XtwMJ-Dw82WC0VgTDsRtBH", "PLrxRr0gLJuSWd4qSE9_JAiafA35y4rFuo")
                for (id in ids) {
                    val first = repository.getPlaylistPageData(id, applyContentFilters = false)
                    assertTrue(first.hasMore)
                    var page = first
                    while (page.hasMore) {
                        assertTrue(page.seen.size < 100, "Playlist did not terminate")
                        page = repository.continuePlaylistPage(page, applyContentFilters = false)
                        println("Playlist $id: page=${page.seen.size} tracks=${page.songs.size} pending=${page.pending.size}")
                    }
                    assertTrue(page.songs.size >= 1000, "Expected a large playlist, got ${page.songs.size} tracks")
                    assertFalse(page.hasMore)
                    assertTrue(repository.playlistSongIds(id).size >= 1000, "Membership stopped before the full playlist")
                    assertTrue(repository.playlistContainsSong(id, page.songs.last().id))
                }
            }
        }
}
