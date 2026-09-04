package com.metrolist.shared.discord

import kotlin.test.Test
import kotlin.test.assertEquals

class DiscordTemplateRendererTest {
    @Test
    fun rendersLegacyUnderscorePlaceholders() {
        assertEquals(
            "Song | Artist | Album | video",
            DiscordTemplateRenderer.render(
                template = "{song_name} | {artist_name} | {album_name} | {video_id}",
                title = "Song",
                artist = "Artist",
                album = "Album",
                songId = "video",
            ),
        )
    }
}
