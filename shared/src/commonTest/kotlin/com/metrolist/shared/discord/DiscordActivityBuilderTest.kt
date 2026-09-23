package com.metrolist.shared.discord

import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals

class DiscordActivityBuilderTest {
    private val song =
        SongItem(
            id = "song-id",
            title = "Song",
            thumbnail = null,
            artists = listOf(ArtistTiny("artist-id", "Artist")),
            album = AlbumTiny("album-id", "Album"),
        )

    @Test
    fun localizesOnlyDefaultButtons() {
        assertEquals(
            "Ascolta su YouTube Music",
            resolveDiscordButtonLabel(DiscordDefaults.BUTTON1_LABEL, DiscordDefaults.BUTTON1_LABEL, "Ascolta su YouTube Music"),
        )
        assertEquals("Ascolta su YouTube Music", resolveDiscordButtonLabel("", DiscordDefaults.BUTTON1_LABEL, "Ascolta su YouTube Music"))
        assertEquals(
            "Play this song",
            resolveDiscordButtonLabel("Play this song", DiscordDefaults.BUTTON1_LABEL, "Ascolta su YouTube Music"),
        )
    }

    @Test
    fun basicPresenceIgnoresAdvancedLabelsAndUrls() {
        val activity =
            DiscordActivityBuilder.build(
                song = song,
                artistName = "Artist",
                albumName = "Album",
                artistThumbnail = null,
                songTitle = "Song",
                startTimestamp = 0,
                endTimestamp = null,
                advancedMode = false,
                btn1Label = "Open {artist.name}",
                btn1Url = "{artist.url}",
                btn2Label = "Open {song.name}",
                btn2Url = "{song.url}",
                basicBtn1Label = "Ascolta su YouTube Music",
                basicBtn2Label = "Visita Metrolist",
            )
        assertEquals("Ascolta su YouTube Music", activity.button1Label)
        assertEquals("${DiscordDefaults.YOUTUBE_WATCH_URL}song-id", activity.button1Url)
        assertEquals("Visita Metrolist", activity.button2Label)
        assertEquals(DiscordDefaults.BUTTON2_URL, activity.button2Url)
    }

    @Test
    fun rendersCustomTemplatesAndKeepsEmptySettingsDefaults() {
        val custom =
            DiscordActivityBuilder.build(
                song = song,
                artistName = "Artist",
                albumName = "Album",
                artistThumbnail = null,
                songTitle = "Song",
                startTimestamp = 0,
                endTimestamp = null,
                advancedMode = true,
                activityName = "Listening to {song.name}",
                stateTemplate = "{artist.name} / {album.name}",
                detailsTemplate = "Track: {song_name}",
                btn1Label = "Play {song.name}",
                btn1Url = "{song.url}",
                btn2Label = "Artist: {artist_name}",
                btn2Url = "{artist.url}",
            )

        assertEquals("Listening to Song", custom.name)
        assertEquals("Artist / Album", custom.state)
        assertEquals("Track: Song", custom.details)
        assertEquals("Play Song", custom.button1Label)
        assertEquals("${DiscordDefaults.YOUTUBE_WATCH_URL}song-id", custom.button1Url)
        assertEquals("Artist: Artist", custom.button2Label)
        assertEquals("https://music.youtube.com/channel/artist-id", custom.button2Url)

        val defaults =
            DiscordActivityBuilder.build(
                song = song,
                artistName = "Artist",
                albumName = "Album",
                artistThumbnail = null,
                songTitle = "Song",
                startTimestamp = 0,
                endTimestamp = null,
                advancedMode = true,
                activityName = "",
                stateTemplate = "",
                detailsTemplate = "",
                btn1Label = "",
                btn1Url = "",
                btn2Label = "",
                btn2Url = "",
            )

        assertEquals("Song", defaults.name)
        assertEquals("Artist", defaults.state)
        assertEquals("Song", defaults.details)
        assertEquals(DiscordDefaults.BUTTON1_LABEL, defaults.button1Label)
        assertEquals("${DiscordDefaults.YOUTUBE_WATCH_URL}song-id", defaults.button1Url)
        assertEquals(DiscordDefaults.BUTTON2_LABEL, defaults.button2Label)
        assertEquals(DiscordDefaults.BUTTON2_URL, defaults.button2Url)
    }
}
