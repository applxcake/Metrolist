package com.metrolist.shared.api

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.SongItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class YouTubeItemParserTest {
    @Test
    fun parsesResponsiveSongDurationAndPlaylistIdentity() {
        val renderer =
            renderer(
                """
                {
                  "flexColumns": [
                    {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Track"}]}}},
                    {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [
                      {"text": "Artist", "navigationEndpoint": {"browseEndpoint": {"browseId": "UC_artist"}}},
                      {"text": " • "},
                      {"text": "2024"}
                    ]}}}
                  ],
                  "fixedColumns": [{"musicResponsiveListItemFixedColumnRenderer": {"text": {"runs": [{"text": "3:45"}]}}}],
                  "playlistItemData": {"videoId": "video", "playlistSetVideoId": "set-video"}
                }
                """,
            )

        val song = assertIs<SongItem>(YouTubeItemParser.parseItem(renderer))

        assertEquals(225L, song.duration)
        assertEquals("set-video", song.playlistSetVideoId)
        assertEquals("Artist", song.artists.single().name)
        assertNull(song.album)
    }

    @Test
    fun parsesAlbumYearWithoutTreatingItAsDuration() {
        val renderer =
            renderer(
                """
                {
                  "flexColumns": [{"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Album"}]}}}],
                  "subtitle": {"runs": [
                    {"text": "Artist", "navigationEndpoint": {"browseEndpoint": {"browseId": "UC_artist"}}},
                    {"text": " • "},
                    {"text": "2024"}
                  ]},
                  "navigationEndpoint": {"browseEndpoint": {
                    "browseId": "MPREb_album",
                    "browseEndpointContextSupportedConfigs": {"browseEndpointContextMusicConfig": {"pageType": "MUSIC_PAGE_TYPE_ALBUM"}}
                  }}
                }
                """,
            )

        val album = assertIs<AlbumItem>(YouTubeItemParser.parseItem(renderer))

        assertEquals("2024", album.year)
        assertEquals("Artist", album.artists.single().name)
    }

    @Test
    fun treatsFirstAmbiguousSongLinkAsArtistAndSecondAsAlbum() {
        val renderer =
            renderer(
                """
                {
                  "flexColumns": [
                    {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Track"}]}}},
                    {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [
                      {"text": "Artist", "navigationEndpoint": {"browseEndpoint": {"browseId": "artist-id"}}}
                    ]}}},
                    {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [
                      {"text": "Album", "navigationEndpoint": {"browseEndpoint": {"browseId": "album-id"}}}
                    ]}}}
                  ],
                  "playlistItemData": {"videoId": "video"}
                }
                """,
            )

        val song = assertIs<SongItem>(YouTubeItemParser.parseItem(renderer))

        assertEquals("Artist", song.artists.single().name)
        assertEquals("artist-id", song.artists.single().id)
        assertEquals("Album", song.album?.name)
        assertEquals("album-id", song.album?.id)
    }

    @Test
    fun keepsUnlinkedArtistWhenOnlyAmbiguousLinkIsAlbum() {
        val renderer =
            renderer(
                """
                {
                  "flexColumns": [
                    {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Track"}]}}},
                    {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [
                      {"text": "Unknown artist"},
                      {"text": " • "},
                      {"text": "Album", "navigationEndpoint": {"browseEndpoint": {"browseId": "album-id"}}}
                    ]}}}
                  ],
                  "playlistItemData": {"videoId": "video"}
                }
                """,
            )

        val song = assertIs<SongItem>(YouTubeItemParser.parseItem(renderer))

        assertEquals("Unknown artist", song.artists.single().name)
        assertNull(song.artists.single().id)
        assertEquals("Album", song.album?.name)
        assertEquals("album-id", song.album?.id)
    }

    private fun renderer(json: String) = Json.parseToJsonElement(json.trimIndent()).jsonObject
}
