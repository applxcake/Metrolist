package com.metrolist.shared.api

import com.metrolist.shared.model.EpisodeItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class NewPodcastEpisodeParserTest {
    @Test
    fun parsesSecondaryShelfMultiRowEpisodesWithoutARepositoryOrSession() {
        val response =
            Json
                .parseToJsonElement(
                    """
                    {
                      "contents": {
                        "twoColumnBrowseResultsRenderer": {
                          "secondaryContents": {
                            "sectionListRenderer": {
                              "contents": [{
                                "musicShelfRenderer": {
                                  "contents": [{
                                    "musicMultiRowListItemRenderer": {
                                      "onTap": {"watchEndpoint": {"videoId": "episode-one"}},
                                      "title": {"runs": [{"text": "Episode one"}]},
                                      "secondSubtitle": {"runs": [{"text": "Podcast creator", "navigationEndpoint": {"browseEndpoint": {"browseId": "UCcreator"}}}]},
                                      "fixedColumns": [{"musicResponsiveListItemFixedColumnRenderer": {"text": {"runs": [{"text": "1:02"}]}}}]
                                    }
                                  }]
                                }
                              }]
                            }
                          }
                        }
                      }
                    }
                    """.trimIndent(),
                ).jsonObject

        val episode = YouTubePodcastEpisodeParser.parseNewPodcastEpisodes(response).single()
        assertEquals("episode-one", episode.id)
        assertEquals("Episode one", episode.title)
        assertEquals("Podcast creator", episode.artists.single().name)
        assertEquals(62L, episode.duration)
        assertEquals("MUSIC_VIDEO_TYPE_PODCAST_EPISODE", episode.musicVideoType)
    }

    @Test
    fun parsesMultiRowClockDurationWithOrWithoutAProgressSeparator() {
        for (durationText in listOf(
            """{"runs": [{"text": "1:02:03"}]}""",
            """{"runs": [{"text": " • "}, {"text": "1:02:03"}]}""",
            """{"runs": [{"text": " · "}, {"text": "1:02:03"}]}""",
            """{"simpleText": "1:02:03"}""",
        )) {
            val item =
                Json
                    .parseToJsonElement(
                        """
                        {"musicMultiRowListItemRenderer": {
                          "onTap": {"watchEndpoint": {"videoId": "ep", "watchEndpointMusicSupportedConfigs": {"watchEndpointMusicConfig": {"musicVideoType": "MUSIC_VIDEO_TYPE_PODCAST_EPISODE"}}}},
                          "title": {"runs": [{"text": "Episode"}]},
                          "playbackProgress": {"musicPlaybackProgressRenderer": {"durationText": $durationText}}
                        }}
                        """.trimIndent(),
                    ).jsonObject

            val episode = YouTubeResponseParser.parseItem(item) as EpisodeItem
            assertEquals(3723L, episode.duration)
        }
    }

    @Test
    fun parsesEpisodeDescriptionFromMultiRow() {
        val item =
            Json
                .parseToJsonElement(
                    """
                    {"musicMultiRowListItemRenderer": {
                      "onTap": {"watchEndpoint": {"videoId": "ep", "watchEndpointMusicSupportedConfigs": {"watchEndpointMusicConfig": {"musicVideoType": "MUSIC_VIDEO_TYPE_PODCAST_EPISODE"}}}},
                      "title": {"runs": [{"text": "Episode"}]},
                      "subtitle": {"runs": [{"text": "4.9K views"}, {"text": " • "}, {"text": "4d ago"}]},
                      "playbackProgress": {"musicPlaybackProgressRenderer": {"durationText": {"runs": [{"text": " • "}, {"text": "1 hr 18 min"}]}}},
                      "description": {"runs": [{"text": "Hello "}, {"text": "world"}]}
                    }}
                    """.trimIndent(),
                ).jsonObject
        val episode = YouTubeResponseParser.parseItem(item) as EpisodeItem
        assertEquals("Hello world", episode.description)
        assertEquals("4.9K views", episode.viewCountText)
        assertEquals("4d ago", episode.publishDateText)
        assertEquals(4680L, episode.duration)
    }
}
