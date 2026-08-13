package com.metrolist.shared.settings

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.russhwolf.settings.MapSettings
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BlockedContentTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        AiSlopBlocklist.replaceForTest(emptySet())
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun snapshotKeepsBulkFilteringConsistent() {
        Settings.shared.blockedSongIds = "blocked-song"
        Settings.shared.blockedArtistIds = "blocked-artist"
        Settings.shared.blockAiSlopArtists = true
        AiSlopBlocklist.replaceForTest(setOf("@ai-artist"))
        val snapshot = BlockedContent.snapshot()

        Settings.shared.blockedSongIds = "newly-blocked"
        Settings.shared.blockAiSlopArtists = false
        AiSlopBlocklist.replaceForTest(emptySet())

        assertTrue(snapshot.isBlocked(song("blocked-song")))
        assertTrue(snapshot.isBlocked(song("clean", artistId = "blocked-artist")))
        assertTrue(snapshot.isBlocked(song("ai-song", artistName = "AI-Artist")))
        assertFalse(snapshot.isBlocked(song("newly-blocked")))
    }

    private fun song(
        id: String,
        artistId: String? = "artist",
        artistName: String = "Artist",
    ) = SongItem(
        id = id,
        title = "Song",
        thumbnail = null,
        artists = listOf(ArtistTiny(artistId, artistName)),
        album = null,
    )
}
