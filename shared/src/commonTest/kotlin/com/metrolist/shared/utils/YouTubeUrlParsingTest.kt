package com.metrolist.shared.utils

import com.metrolist.innertubex.utils.YouTubeUrlParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class YouTubeUrlParsingTest {
    @Test
    fun parsesWatchUrlWithTimestamp() {
        val parsed = parseYouTubeUrl("https://www.youtube.com/watch?v=R93xV3v718s&t=143s")

        assertEquals("R93xV3v718s", assertIs<YouTubeUrlParser.ParsedUrl.Video>(parsed).id)
    }

    @Test
    fun rejectsLookalikeHost() {
        assertNull(parseYouTubeUrl("https://youtube.com.example/watch?v=R93xV3v718s"))
    }

    @Test
    fun parsesMusicWatchUrl() {
        val parsed = parseYouTubeUrl("https://music.youtube.com/watch?v=R93xV3v718s")
        assertEquals("R93xV3v718s", assertIs<YouTubeUrlParser.ParsedUrl.Video>(parsed).id)
    }

    @Test
    fun parsesMusicPlaylistUrl() {
        val parsed = parseYouTubeUrl("https://music.youtube.com/playlist?list=PL1234567890abcdef")
        assertEquals("PL1234567890abcdef", assertIs<YouTubeUrlParser.ParsedUrl.Playlist>(parsed).id)
    }

    @Test
    fun parsesMusicChannelUrl() {
        val parsed = parseYouTubeUrl("https://music.youtube.com/channel/UC1234567890abcdef")
        assertEquals("UC1234567890abcdef", assertIs<YouTubeUrlParser.ParsedUrl.Artist>(parsed).id)
    }

    @Test
    fun parsesMusicAlbumBrowseUrl() {
        val parsed = parseYouTubeUrl("https://music.youtube.com/browse/MPREb_1234567890")
        assertEquals("MPREb_1234567890", assertIs<YouTubeUrlParser.ParsedUrl.Album>(parsed).id)
    }

    @Test
    fun parsesMusicWatchUrlWithRadioList() {
        val parsed = parseYouTubeUrl("https://music.youtube.com/watch?v=R93xV3v718s&list=RDAMVMR93xV3v718s")
        assertEquals("R93xV3v718s", assertIs<YouTubeUrlParser.ParsedUrl.Video>(parsed).id)
    }

    @Test
    fun parsesLocalhostWatchUrl() {
        val parsed = parseYouTubeUrl("http://localhost:8080/watch?v=R93xV3v718s")
        assertEquals("R93xV3v718s", assertIs<YouTubeUrlParser.ParsedUrl.Video>(parsed).id)
    }

    @Test
    fun parsesLocalhostPlaylistUrl() {
        val parsed = parseYouTubeUrl("http://localhost:8080/playlist?list=PL1234567890abcdef")
        assertEquals("PL1234567890abcdef", assertIs<YouTubeUrlParser.ParsedUrl.Playlist>(parsed).id)
    }

    @Test
    fun parsesMetrolistCcWatchUrl() {
        val parsed = parseYouTubeUrl("https://metrolist.cc/watch?v=R93xV3v718s")
        assertEquals("R93xV3v718s", assertIs<YouTubeUrlParser.ParsedUrl.Video>(parsed).id)
    }

    @Test
    fun parsesMetrolistCustomScheme() {
        val parsed = parseYouTubeUrl("metrolist://watch?v=R93xV3v718s")
        assertEquals("R93xV3v718s", assertIs<YouTubeUrlParser.ParsedUrl.Video>(parsed).id)
    }

    @Test
    fun parsesMetrolistCustomSchemeNineDigitId() {
        val parsed = parseYouTubeUrl("metrolist://watch?v=123456789")
        assertEquals("123456789", assertIs<YouTubeUrlParser.ParsedUrl.Video>(parsed).id)
    }

    @Test
    fun extractsListenTogetherRoomCodes() {
        assertEquals("LISTENTOGETHERID", extractListenTogetherRoomCode("metrolist://party?r=listentogetherid"))
        assertEquals("LISTENTOGETHERID", extractListenTogetherRoomCode("https://metrolist.cc/party?r=listentogetherid"))
        assertEquals("LISTENTOGETHERID", extractListenTogetherRoomCode("http://localhost:8080/party?r=listentogetherid"))
        assertEquals("ROOM1234", extractListenTogetherRoomCode("metrolist://party?r=ROOM1234"))
        assertEquals("ROOM1234", extractListenTogetherRoomCode("metrolist://listen?code=ROOM1234"))
        assertEquals("ROOM1234", extractListenTogetherRoomCode("https://metrolist.cc/listen?code=ROOM1234"))
        assertEquals("ROOM1234", extractListenTogetherRoomCode("metrolist://listen-together/ROOM1234"))
        assertTrue(isListenTogetherUrl("metrolist://party?r=listentogetherid"))
        assertNull(extractListenTogetherRoomCode("https://example.com/party?r=listentogetherid"))
        assertNull(extractListenTogetherRoomCode("not a url"))
    }

    @Test
    fun generatesExpectedShareUrls() {
        assertEquals("https://music.youtube.com/watch?v=123456789", ShareUrls.song("123456789", false))
        assertEquals("https://metrolist.cc/watch?v=123456789", ShareUrls.song("123456789", true))
        assertEquals("https://metrolist.cc/listen?code=listentogetherid", ShareUrls.party("listentogetherid", false))
        assertEquals("https://metrolist.cc/party?r=listentogetherid", ShareUrls.party("listentogetherid", true))
    }
}
