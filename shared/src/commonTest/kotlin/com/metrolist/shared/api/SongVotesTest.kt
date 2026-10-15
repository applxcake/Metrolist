package com.metrolist.shared.api

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class SongVotesTest {
    @Test
    fun readsOnlyExplicitStatusBoundToAVideo() {
        val response =
            Json
                .parseToJsonElement(
                    """{"contents":[
              {"likeButtonRenderer":{"target":{"videoId":"disliked"},"likeStatus":"DISLIKE"}},
              {"likeButtonRenderer":{"target":{"videoId":"neutral"},"likeStatus":"INDIFFERENT"}},
              {"likeButtonRenderer":{"target":{"playlistId":"playlist"},"likeStatus":"DISLIKE"}},
              {"likeButtonRenderer":{"target":{"videoId":"unknown"},"likeStatus":"UNKNOWN"}},
              {"likeButtonRenderer":{"target":{"videoId":"missing"}}},
              {"likeButtonRenderer":{"likeStatus":"DISLIKE"}},
              {"musicResponsiveListItemRenderer":{"playlistItemData":{"videoId":"liked"},
                "menu":{"menuRenderer":{"topLevelButtons":[{"likeButtonRenderer":{"likeStatus":"LIKE"}}]}}}}
            ]}""",
                ).jsonObject
        assertEquals(
            mapOf("disliked" to SongVote.DISLIKE, "neutral" to SongVote.INDIFFERENT, "liked" to SongVote.LIKE),
            parseSongVotes(response),
        )
    }
}
