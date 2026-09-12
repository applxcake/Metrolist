package com.metrolist.shared.ui.screens

import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals

class BrowseContentTest {
    @Test
    fun playableSongsIncludePodcastEpisodes() {
        val song = SongItem("song", "Song", null, emptyList(), null)
        val episode = EpisodeItem("episode", "Episode", null, podcastId = "podcast")

        val playable = listOf(song, episode, BrowseItem("browse", "Browse")).toPlayableSongs()

        assertEquals(listOf("song", "episode"), playable.map { it.id })
        assertEquals("podcast", playable.last().podcastId)
    }
}
