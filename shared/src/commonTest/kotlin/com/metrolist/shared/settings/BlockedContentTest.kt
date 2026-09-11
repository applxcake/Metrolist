package com.metrolist.shared.settings

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.viewmodels.HomeViewModel
import com.metrolist.shared.viewmodels.homeContentAfterBlockedContentChange
import com.metrolist.shared.viewmodels.withoutBlockedContent
import com.russhwolf.settings.MapSettings
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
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
    fun videoFilteringRemovesNowEmptyHomeSections() {
        Settings.shared.hideVideoSongs = true
        val video =
            SongItem(
                id = "video",
                title = "Video",
                thumbnail = null,
                artists = emptyList(),
                album = null,
                musicVideoType = "MUSIC_VIDEO_TYPE_OMV",
            )

        assertTrue(BlockedContent.filterSections(listOf(HomeSection("Videos", listOf(video)))).isEmpty())
    }

    @Test
    fun unfilteredHomeSnapshotRestoresContentAfterFilterIsDisabled() {
        val raw = HomeViewModel.HomeUiState(quickPicks = listOf(song("blocked"), song("clean")))

        Settings.shared.blockedSongIds = "blocked"
        assertEquals(listOf("clean"), raw.withoutBlockedContent().quickPicks.map(SongItem::id))

        Settings.shared.blockedSongIds = ""
        assertEquals(listOf("blocked", "clean"), raw.withoutBlockedContent().quickPicks.map(SongItem::id))
    }

    @Test
    fun selectedChipSnapshotRestoresContentAfterFilterIsDisabledOffline() {
        val chip = Chip(title = "Energy", params = "energy")
        val raw =
            HomeViewModel.HomeUiState(
                selectedChip = chip,
                quickPicks = listOf(song("blocked"), song("clean")),
            )

        Settings.shared.blockedSongIds = "blocked"
        assertEquals(
            listOf("clean"),
            homeContentAfterBlockedContentChange(raw, cachedAllContent = null, cachedSelectedChipContent = raw)
                .quickPicks
                .map(SongItem::id),
        )

        Settings.shared.blockedSongIds = ""
        assertEquals(
            listOf("blocked", "clean"),
            homeContentAfterBlockedContentChange(raw, cachedAllContent = null, cachedSelectedChipContent = raw)
                .quickPicks
                .map(SongItem::id),
        )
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
