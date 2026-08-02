package com.metrolist.shared.viewmodels

import com.metrolist.shared.api.lastfm.LastFmFriend
import com.metrolist.shared.api.lastfm.LastFmNowPlayingAttr
import com.metrolist.shared.api.lastfm.LastFmRecentTrack
import com.metrolist.shared.api.lastfm.LastFmTrackDate
import com.metrolist.shared.api.lastfm.LastFmUserImage
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FriendsViewModelTest {
    private val nowSeconds = 1_700_000_000L
    private val daySeconds = 24 * 60 * 60L

    private fun track(
        name: String,
        artist: String,
        isNowPlaying: Boolean = false,
        playedAtSeconds: Long? = null,
    ) = LastFmRecentTrack(
        name = name,
        artist = buildJsonObject { put("#text", artist) },
        attr = LastFmNowPlayingAttr(nowplaying = if (isNowPlaying) "true" else ""),
        date = playedAtSeconds?.let { LastFmTrackDate(uts = it.toString()) },
    )

    private fun friend(
        name: String,
        realname: String = "",
        image: List<LastFmUserImage> = emptyList(),
    ) = LastFmFriend(name = name, realname = realname, image = image)

    @Test
    fun toFriendEntry_mapsNowPlayingFriend() {
        val entry =
            friend(name = "alice", realname = "Alice")
                .toFriendEntry(track("Karma Police", "Radiohead", isNowPlaying = true), nowSeconds)

        assertEquals("alice", entry.name)
        assertEquals("Alice", entry.realName)
        assertEquals("Karma Police", entry.track)
        assertEquals("Radiohead", entry.artist)
        assertTrue(entry.isNowPlaying)
        assertNull(entry.lastPlayedAtSeconds)
    }

    @Test
    fun toFriendEntry_mapsRecentlyPlayedFriend() {
        val entry =
            friend(name = "bob")
                .toFriendEntry(track("Roygbiv", "Boards of Canada", playedAtSeconds = 100), nowSeconds)

        assertFalse(entry.isNowPlaying)
        assertEquals(100L, entry.lastPlayedAtSeconds)
        assertEquals("Boards of Canada", entry.artist)
    }

    @Test
    fun toFriendEntry_keepsLargestAvatarAtOriginalResolution() {
        val entry =
            friend(
                name = "carol",
                image =
                    listOf(
                        LastFmUserImage(url = "https://lastfm.freetls.fastly.net/i/u/34s/xyz.png"),
                        LastFmUserImage(url = "https://lastfm.freetls.fastly.net/i/u/300x300/xyz.png"),
                    ),
            ).toFriendEntry(null, nowSeconds)

        assertEquals("https://lastfm.freetls.fastly.net/i/u/300x300/xyz.png", entry.avatarUrl)
        assertFalse(entry.avatarUrl.orEmpty().contains("ar0"))
    }

    @Test
    fun toFriendEntry_leavesIdleFriendEmpty() {
        val entry = friend("dave").toFriendEntry(null, nowSeconds)

        assertNull(entry.track)
        assertNull(entry.artist)
        assertFalse(entry.isNowPlaying)
    }

    @Test
    fun toDisplayEntries_ordersNowPlayingFirstThenRecency() {
        val old =
            friend("old").toFriendEntry(track("A", "Artist", playedAtSeconds = nowSeconds - 30 * daySeconds), nowSeconds)
        val live =
            friend("live").toFriendEntry(track("B", "Artist", isNowPlaying = true), nowSeconds)
        val recent =
            friend("recent").toFriendEntry(track("C", "Artist", playedAtSeconds = nowSeconds - 60 * 60), nowSeconds)

        val entries = listOf(old, live, recent).toDisplayEntries(nowSeconds)

        assertEquals(listOf("live", "recent", "old"), entries.map { it.name })
    }

    @Test
    fun toDisplayEntries_dropsFriendsOutsideActivityWindow() {
        val ancient =
            friend("ancient").toFriendEntry(track("A", "Artist", playedAtSeconds = nowSeconds - 400 * daySeconds), nowSeconds)
        val recent =
            friend("recent").toFriendEntry(track("B", "Artist", playedAtSeconds = nowSeconds - 2 * daySeconds), nowSeconds)

        val entries = listOf(ancient, recent).toDisplayEntries(nowSeconds)

        assertEquals(listOf("recent"), entries.map { it.name })
    }

    @Test
    fun relativeTimeText_formatsElapsedDurations() {
        assertEquals("now", relativeTimeText(0))
        assertEquals("now", relativeTimeText(59))
        assertEquals("1m", relativeTimeText(60))
        assertEquals("5m", relativeTimeText(300))
        assertEquals("2h", relativeTimeText(7_200))
        assertEquals("3d", relativeTimeText(259_200))
        assertEquals("30d", relativeTimeText(2_592_000))
    }

    @Test
    fun shouldRestartPolling_noActiveJobReturnsTrue() {
        assertTrue(shouldRestartPolling(pollingJob = null, activeIntervalMs = 60_000, requestedIntervalMs = 60_000))
    }

    @Test
    fun shouldRestartPolling_sameActiveIntervalReturnsFalse() {
        assertFalse(shouldRestartPolling(Job(), activeIntervalMs = 60_000, requestedIntervalMs = 60_000))
    }

    @Test
    fun shouldRestartPolling_changedIntervalReturnsTrue() {
        assertTrue(shouldRestartPolling(Job(), activeIntervalMs = 60_000, requestedIntervalMs = 300_000))
    }

    @Test
    fun shouldRestartPolling_cancelledJobReturnsTrue() {
        val cancelledJob = Job().apply { cancel() }
        assertTrue(shouldRestartPolling(cancelledJob, activeIntervalMs = 60_000, requestedIntervalMs = 60_000))
    }

    @Test
    fun encodeFriendsCache_roundTripsAllFields() {
        val entries =
            listOf(
                friend("alice", realname = "Alice")
                    .toFriendEntry(track("Karma Police", "Radiohead", isNowPlaying = true), nowSeconds),
                friend("bob").toFriendEntry(track("Roygbiv", "Boards of Canada", playedAtSeconds = 100), nowSeconds),
                friend("carol").toFriendEntry(null, nowSeconds),
            )

        val decoded = decodeFriendsCache(encodeFriendsCache(entries))

        assertEquals(entries, decoded)
    }

    @Test
    fun decodeFriendsCache_returnsEmptyForMalformedInput() {
        assertTrue(decodeFriendsCache("not json").isEmpty())
        assertTrue(decodeFriendsCache("").isEmpty())
        assertTrue(decodeFriendsCache("""{"not": "an array"}""").isEmpty())
    }

    @Test
    fun decodeFriendsCache_ignoresMissingOptionalFields() {
        val decoded = decodeFriendsCache("""[{"name":"alice"}]""")

        assertEquals(1, decoded.size)
        assertEquals("alice", decoded[0].name)
        assertEquals("", decoded[0].realName)
        assertNull(decoded[0].artist)
        assertNull(decoded[0].lastPlayedAtSeconds)
        assertFalse(decoded[0].isNowPlaying)
    }

    @Test
    fun toDisplayEntries_deduplicatesFriendsByName() {
        val idleDuplicate =
            friend("alice").toFriendEntry(track("Old", "Artist", playedAtSeconds = nowSeconds - 60), nowSeconds)
        val liveDuplicate =
            friend("alice").toFriendEntry(track("New", "Artist", isNowPlaying = true), nowSeconds)

        val entries = listOf(idleDuplicate, liveDuplicate).toDisplayEntries(nowSeconds)

        assertEquals(listOf("alice"), entries.map { it.name })
        assertEquals("New", entries.single().track)
        assertTrue(entries.single().isNowPlaying)
    }

    @Test
    fun toDisplayEntries_capsAtMaxDisplayed() {
        val entries =
            (1..25).map { index ->
                friend("friend$index")
                    .toFriendEntry(track("T$index", "Artist", playedAtSeconds = nowSeconds - index * 60), nowSeconds)
            }

        val displayed = entries.toDisplayEntries(nowSeconds)

        assertEquals(20, displayed.size)
    }

    @Test
    fun toDisplayEntries_includesSelfEntryAtFirstPosition() {
        val self =
            FriendEntry(
                name = "me",
                track = "My Song",
                artist = "My Artist",
                isNowPlaying = true,
                isSelf = true,
            )
        val other =
            friend("other")
                .toFriendEntry(track("Other Song", "Other Artist", playedAtSeconds = nowSeconds - 60), nowSeconds)

        val entries = listOf(self, other).toDisplayEntries(nowSeconds)

        assertEquals(2, entries.size)
        assertEquals("me", entries[0].name)
        assertTrue(entries[0].isSelf)
        assertEquals("other", entries[1].name)
    }

    @Test
    fun toDisplayEntries_handlesEmptyList() {
        val entries = emptyList<FriendEntry>().toDisplayEntries(nowSeconds)

        assertTrue(entries.isEmpty())
    }

    @Test
    fun toDisplayEntries_keepsNowPlayingEvenOutsideWindow() {
        val ancient =
            friend("ancient")
                .toFriendEntry(track("A", "Artist", playedAtSeconds = nowSeconds - 400 * daySeconds), nowSeconds)
        val live =
            friend("live")
                .toFriendEntry(track("B", "Artist", isNowPlaying = true), nowSeconds)

        val entries = listOf(ancient, live).toDisplayEntries(nowSeconds)

        assertEquals(listOf("live"), entries.map { it.name })
    }
}
