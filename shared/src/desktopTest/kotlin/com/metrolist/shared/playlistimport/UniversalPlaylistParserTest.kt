package com.metrolist.shared.playlistimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UniversalPlaylistParserTest {
    @Test
    fun parsesJsonTrackList() {
        val jsonInput =
            """
            [
                {"title": "Bohemian Rhapsody", "artist": "Queen"},
                {"name": "Hotel California", "artist": "Eagles", "videoId": "abcdefghijk"},
                {"trackName": "Stairway to Heaven", "artists": [{"name": "Led Zeppelin"}]}
            ]
            """.trimIndent()

        val tracks = UniversalPlaylistParser.parse(jsonInput)
        assertEquals(3, tracks.size)
        assertEquals("Bohemian Rhapsody", tracks[0].title)
        assertEquals("Queen", tracks[0].artist)
        assertEquals("Hotel California", tracks[1].title)
        assertEquals("abcdefghijk", tracks[1].videoId)
        assertEquals("Stairway to Heaven", tracks[2].title)
        assertEquals("Led Zeppelin", tracks[2].artist)
    }

    @Test
    fun parsesM3uFileWithExtInf() {
        val m3uInput =
            """
            #EXTM3U
            #EXTINF:354,Queen - Bohemian Rhapsody
            https:  // music.youtube.com/watch?v=fJ9rUzIMcZQ
            #EXTINF:390,Eagles - Hotel California
            /storage/emulated/0/Music/hotel_california.mp3
            """.trimIndent()

        val tracks = UniversalPlaylistParser.parse(m3uInput)
        assertEquals(2, tracks.size)
        assertEquals("Bohemian Rhapsody", tracks[0].title)
        assertEquals("Queen", tracks[0].artist)
        assertEquals("fJ9rUzIMcZQ", tracks[0].videoId)
        assertEquals("Hotel California", tracks[1].title)
        assertEquals("Eagles", tracks[1].artist)
    }

    @Test
    fun parsesPlainTextTracklist() {
        val textInput =
            """
            1. Queen - Bohemian Rhapsody
            2. "Hotel California" by Eagles
            3. Pink Floyd - Comfortably Numb
            4. https:  // music.youtube.com/watch?v=dQw4w9WgXcQ
            """.trimIndent()

        val tracks = UniversalPlaylistParser.parse(textInput)
        assertEquals(4, tracks.size)
        assertEquals("Bohemian Rhapsody", tracks[0].title)
        assertEquals("Queen", tracks[0].artist)
        assertEquals("Hotel California", tracks[1].title)
        assertEquals("Eagles", tracks[1].artist)
        assertEquals("Comfortably Numb", tracks[2].title)
        assertEquals("Pink Floyd", tracks[2].artist)
        assertEquals("dQw4w9WgXcQ", tracks[3].videoId)
    }

    @Test
    fun parsesTabAndSemicolonDelimitedLists() {
        val tsvInput =
            """
            Track	Artist
            Song A	Artist A
            Song B	Artist B
            """.trimIndent()

        val tsvTracks = UniversalPlaylistParser.parse(tsvInput)
        assertEquals(2, tsvTracks.size)
        assertEquals("Song A", tsvTracks[0].title)
        assertEquals("Artist A", tsvTracks[0].artist)

        val csvSemicolon =
            """
            Song X;Artist X
            Song Y;Artist Y
            """.trimIndent()

        val semiTracks = UniversalPlaylistParser.parse(csvSemicolon)
        assertEquals(2, semiTracks.size)
        assertEquals("Song X", semiTracks[0].title)
        assertEquals("Artist X", semiTracks[0].artist)
    }

    @Test
    fun detectsProviderUrlsCorrectly() {
        assertEquals(
            ImportSourceType.SPOTIFY,
            UnifiedPlaylistImporter.detectSource("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M"),
        )
        assertEquals(
            ImportSourceType.APPLE_MUSIC,
            UnifiedPlaylistImporter.detectSource("https://music.apple.com/us/playlist/todays-hits/pl.f4d106fed2bd41149aaacabb233eb5eb"),
        )
        assertEquals(
            ImportSourceType.DEEZER,
            UnifiedPlaylistImporter.detectSource("https://www.deezer.com/playlist/3155776842"),
        )
        assertEquals(
            ImportSourceType.YOUTUBE,
            UnifiedPlaylistImporter.detectSource("https://music.youtube.com/playlist?list=RDCLAK5uy_kset8DisdE7LSD4TNjEVvrKRTmG7a56sY"),
        )
        assertEquals(
            ImportSourceType.TIDAL,
            UnifiedPlaylistImporter.detectSource("https://tidal.com/browse/playlist/12345"),
        )
        assertEquals(
            ImportSourceType.AMAZON,
            UnifiedPlaylistImporter.detectSource("https://music.amazon.com/playlists/B012345"),
        )
    }

    @Test
    fun extractsAppleMusicUserTokenFromCookieHeader() {
        val cookie1 = "media-user-token=AgAAAA...xyz; other-cookie=123"
        assertEquals("AgAAAA...xyz", AppleMusicPlaylistImporter.extractAppleMusicUserToken(cookie1))

        val cookie2 = "itunes=test; media-user-token=token_abc_123"
        assertEquals("token_abc_123", AppleMusicPlaylistImporter.extractAppleMusicUserToken(cookie2))

        val cookieNone = "session=xyz; token=abc"
        assertEquals(null, AppleMusicPlaylistImporter.extractAppleMusicUserToken(cookieNone))

        assertEquals(null, AppleMusicPlaylistImporter.extractAppleMusicUserToken(null))
        assertEquals(null, AppleMusicPlaylistImporter.extractAppleMusicUserToken(""))
    }

    @Test
    fun handlesLargeTracklistSafely() {
        val largeBuilder = StringBuilder()
        for (i in 1..15_000) {
            largeBuilder.append("Artist $i - Song $i\n")
        }
        val tracks = UniversalPlaylistParser.parse(largeBuilder.toString())
        assertEquals(15_000, tracks.size)
        assertEquals("Song 10000", tracks[9999].title)
        assertEquals("Artist 10000", tracks[9999].artist)
    }
}
