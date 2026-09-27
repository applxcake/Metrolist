package com.metrolist.shared.discord

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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

    @Test
    fun rendersCanonicalDotAndAlternativePlaceholders() {
        assertEquals(
            "Song - Song - Artist - Album - https://music.youtube.com/watch?v=s123 - " +
                "https://music.youtube.com/channel/a123 - https://music.youtube.com/playlist?list=al123 - s123",
            DiscordTemplateRenderer.render(
                template =
                    "{song.name} - {song.title} - {artist.name} - {album.name} - " +
                        "{song.url} - {artist.url} - {album.url} - {song.id}",
                title = "Song",
                artist = "Artist",
                album = "Album",
                songId = "s123",
                artistId = "a123",
                albumId = "al123",
            ),
        )
        assertEquals(
            "Song - Artist - Album - https://music.youtube.com/watch?v=s123 - " +
                "https://music.youtube.com/channel/a123 - https://music.youtube.com/playlist?list=al123 - s123 - s123",
            DiscordTemplateRenderer.render(
                template =
                    "{song_title} - {artist_name} - {album_name} - {song_url} - " +
                        "{artist_url} - {album_url} - {song_id} - {video.id}",
                title = "Song",
                artist = "Artist",
                album = "Album",
                songId = "s123",
                artistId = "a123",
                albumId = "al123",
            ),
        )
    }

    @Test
    fun placeholderListContainsAllSupportedPlaceholders() {
        listOf(
            "{song.name}",
            "{song_name}",
            "{song.title}",
            "{song_title}",
            "{artist.name}",
            "{artist_name}",
            "{album.name}",
            "{album_name}",
            "{video_id}",
            "{video.id}",
            "{song.id}",
            "{song_id}",
            "{song.url}",
            "{song_url}",
            "{artist.url}",
            "{artist_url}",
            "{album.url}",
            "{album_url}",
        ).forEach { placeholder ->
            assertTrue(DiscordTemplateRenderer.PLACEHOLDERS.contains(placeholder), "Missing $placeholder in PLACEHOLDERS")
        }
    }
}
