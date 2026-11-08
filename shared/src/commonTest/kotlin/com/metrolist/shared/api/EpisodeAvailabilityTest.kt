package com.metrolist.shared.api

import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.playback.MusicQueue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class EpisodeAvailabilityTest {
    @Test
    fun greyedEpisodeRowsKeepTheirAvailabilityThroughEveryRendererAndQueueConversion() {
        val watch =
            """{"watchEndpoint":{"videoId":"episode",
              "watchEndpointMusicSupportedConfigs":{"watchEndpointMusicConfig":{
                "musicVideoType":"MUSIC_VIDEO_TYPE_PODCAST_EPISODE"
              }}}}"""
        val browse = """{"browseEndpoint":{"browseId":"MPEDepisode"}}"""
        val title = """"title":{"runs":[{"text":"Episode"}]}"""
        val flex = """"flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Episode"}]}}}]"""
        val renderers =
            listOf(
                "musicMultiRowListItemRenderer" to """$title,"onTap":$watch""",
                "musicTwoRowItemRenderer" to """$title,"navigationEndpoint":$watch""",
                "musicResponsiveListItemRenderer" to """$flex,"navigationEndpoint":$watch""",
                "musicTwoRowItemRenderer" to """$title,"navigationEndpoint":$browse""",
                "musicResponsiveListItemRenderer" to """$flex,"navigationEndpoint":$browse""",
            )
        for ((renderer, fields) in renderers) {
            val response =
                Json
                    .parseToJsonElement(
                        """{"$renderer":{$fields,"musicItemRendererDisplayPolicy":"MUSIC_ITEM_RENDERER_DISPLAY_POLICY_GREY_OUT"}}""",
                    ).jsonObject
            val episode = assertIs<EpisodeItem>(YouTubeItemParser.parseItem(response), renderer)
            assertTrue(episode.isUnavailable, renderer)
            assertTrue((episode as YTItem).isUnavailable, renderer)
            val song = episode.toSongItem()
            assertTrue(song.isUnavailable, renderer)
            assertTrue(song.toEpisodeItem().isUnavailable, renderer)
            val playable = song.copy(id = "playable", isUnavailable = false)
            val queue = MusicQueue().apply { setQueue(listOf(song, playable)) }
            assertEquals(listOf(playable), queue.items.value, renderer)
            assertEquals("episode", episode.id)
        }
    }

    @Test
    fun serializedEpisodesDefaultToAvailableAndRetainExplicitAvailability() {
        val old = """{"id":"episode","title":"Episode","thumbnail":null}"""
        assertFalse(Json.decodeFromString<EpisodeItem>(old).isUnavailable)
        val episode = EpisodeItem("episode", "Episode", null, saved = true, playlistSetVideoId = "entry", isUnavailable = true)
        assertEquals(episode, Json.decodeFromString<EpisodeItem>(Json.encodeToString(episode)))
        val song = SongItem("episode", "Episode", null, emptyList(), null, isUnavailable = true)
        assertTrue(song.toEpisodeItem().toSongItem().isUnavailable)
        assertEquals("entry", episode.toSongItem().playlistSetVideoId)
    }
}
