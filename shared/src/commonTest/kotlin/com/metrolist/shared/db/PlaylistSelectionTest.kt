package com.metrolist.shared.db

import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.model.PlaylistItem
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaylistSelectionTest {
    @Test
    fun storedPickerChoicesIncludeSyncedPlaylistsOnlyWhileSignedIn() {
        val local = PlaylistEntity(id = "LPlocal", name = "Local", isLocal = true)
        val synced = PlaylistEntity(id = "LPsynced", name = "Synced", browseId = "PLremote", customThumbnailUrl = "cover")
        val readonly = synced.copy(id = "LPother", browseId = "PLother", isEditable = false)
        val entries = listOf(local, synced, readonly, synced.copy(id = "LPduplicate")).map { Playlist(it, 7) }
        assertEquals(listOf("LPlocal"), entries.selectablePlaylistItems(false).map { it.id })
        val choices = entries.selectablePlaylistItems(true)
        assertEquals(listOf("LPlocal", "PLremote"), choices.map { it.id })
        assertEquals(listOf(true, false), choices.map { it.isLocal })
        assertEquals("cover", choices.last().thumbnail)
        assertEquals("7", choices.last().songCount)
        assertEquals(
            (synced.bookmarkedAt ?: synced.createdAt)?.toInstant(TimeZone.UTC)?.toEpochMilliseconds(),
            choices.last().libraryAddedAt,
        )
        assertEquals(synced.lastUpdateTime?.toInstant(TimeZone.UTC)?.toEpochMilliseconds(), choices.last().libraryUpdatedAt)
    }

    @Test
    fun selectablePlaylistDetailsPreservesCreationOrderAndSongCounts() {
        val first = Playlist(PlaylistEntity(id = "LPfirst", name = "Z", browseId = "PLsame"), 3)
        val duplicate = Playlist(PlaylistEntity(id = "LPduplicate", name = "Duplicate", browseId = "VLPLsame"), 5)
        val last = Playlist(PlaylistEntity(id = "LPlast", name = "A", isLocal = true), 7)
        assertEquals(listOf(first, last), listOf(first, duplicate, last).selectablePlaylistDetails())
    }

    @Test
    fun selectablePlaylistsExcludesNonEditableUnbookmarkedAndSystemPlaylists() {
        val editable = PlaylistEntity(id = "LPeditable", name = "Editable", browseId = "PLeditable")
        val nonEditable = PlaylistEntity(id = "LPreadonly", name = "Readonly", browseId = "PLreadonly", isEditable = false)
        val unbookmarked =
            PlaylistEntity(
                id = "LPcache",
                name = "Cache",
                browseId = "PLcache",
                bookmarkedAt = null,
            )
        val liked = PlaylistEntity(id = PlaylistEntity.LIKED_PLAYLIST_ID, name = "Liked")
        val downloaded = PlaylistEntity(id = PlaylistEntity.DOWNLOADED_PLAYLIST_ID, name = "Downloaded")
        val weekly = PlaylistEntity(id = PlaylistEntity.WEEKLY_MOST_PLAYLIST_ID, name = "Weekly")
        val monthly = PlaylistEntity(id = PlaylistEntity.MONTHLY_MOST_PLAYLIST_ID, name = "Monthly")

        val result =
            listOf(editable, nonEditable, unbookmarked, liked, downloaded, weekly, monthly).selectablePlaylists()

        assertEquals(listOf(editable), result)
    }

    @Test
    fun selectablePlaylistsDeduplicatesSameBrowseIdWithDifferentIdForms() {
        val first = PlaylistEntity(id = "LPaaaa1111", name = "Trip", browseId = "PLtrip")
        val second = PlaylistEntity(id = "VLPLtrip", name = "Trip", browseId = "PLtrip")
        val third = PlaylistEntity(id = "LPbbbb2222", name = "Trip", browseId = "VLPLtrip")
        val local = PlaylistEntity(id = "LPcccc3333", name = "Local", isLocal = true)
        val other = PlaylistEntity(id = "LPdddd4444", name = "Other", browseId = "PLother")

        val result = listOf(first, second, third, local, other).selectablePlaylists()

        assertEquals(listOf(first, local, other), result)
    }

    @Test
    fun selectablePlaylistsKeepsLocalPlaylistsWithNullBrowseId() {
        val firstLocal = PlaylistEntity(id = "LPeeee5555", name = "Gym", isLocal = true)
        val secondLocal = PlaylistEntity(id = "LPffff6666", name = "Run", isLocal = true)

        val result = listOf(firstLocal, secondLocal).selectablePlaylists()

        assertEquals(listOf(firstLocal, secondLocal), result)
    }

    @Test
    fun localPlaylistsKeepsOnlyEditableBookmarkedLocalEntries() {
        val local = PlaylistEntity(id = "LPgggg7777", name = "Local", isLocal = true)
        val legacyLocal = PlaylistEntity(id = "LPhhhh8888", name = "Legacy")
        val synced = PlaylistEntity(id = "LPiiii9999", name = "Synced", browseId = "PLsynced")
        val readonlyLocal =
            PlaylistEntity(id = "LPjjjj0000", name = "Readonly", isLocal = true, isEditable = false)
        val unbookmarkedLocal =
            PlaylistEntity(id = "LPkkkk1111", name = "Removed", isLocal = true, bookmarkedAt = null)

        val result = listOf(local, legacyLocal, synced, readonlyLocal, unbookmarkedLocal).localPlaylists()

        assertEquals(listOf(local, legacyLocal), result)
    }

    @Test
    fun distinctPlaylistItemsDeduplicatesSameRemoteId() {
        val local = PlaylistItem(id = "LPllll2222", title = "Local", thumbnail = null, isLocal = true)
        val remote = PlaylistItem(id = "VLPLremote", title = "Remote", thumbnail = null)
        val remoteDuplicate = PlaylistItem(id = "VLPLremote", title = "Remote", thumbnail = null)

        val result = listOf(local, remote, remoteDuplicate).distinctPlaylistItems()

        assertEquals(listOf(local, remote), result)
    }
}
