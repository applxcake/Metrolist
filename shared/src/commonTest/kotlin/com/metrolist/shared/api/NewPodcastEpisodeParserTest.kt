package com.metrolist.shared.api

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
        assertEquals("MUSIC_VIDEO_TYPE_PODCAST_EPISODE", episode.musicVideoType)
    }
}
