package com.metrolist.shared.state

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SongLikeStateTest {
    private val testSong =
        SongItem(
            id = "test_song_123",
            title = "Test Song",
            thumbnail = null,
            artists = listOf(ArtistTiny(id = null, name = "Test Artist")),
            album = null,
        )

    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        SongLikeState.replaceLikesFromRemote(emptyList())
    }

    @AfterTest
    fun tearDown() {
        SongLikeState.replaceLikesFromRemote(emptyList())
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun testIsLikedTogglesCorrectly() {
        assertFalse(SongLikeState.isLiked(testSong.id))

        val liked = SongLikeState.toggleLike(testSong)
        assertTrue(liked)
        assertTrue(SongLikeState.isLiked(testSong.id))

        val unliked = SongLikeState.toggleLike(testSong)
        assertFalse(unliked)
        assertFalse(SongLikeState.isLiked(testSong.id))
    }

    @Test
    fun testIsLikedWithBlankOrNull() {
        assertFalse(SongLikeState.isLiked(""))
        assertFalse(SongLikeState.isLiked("   "))
    }

    @Test
    fun testReplaceLikesFromRemote() {
        assertFalse(SongLikeState.isLiked(testSong.id))
        SongLikeState.replaceLikesFromRemote(listOf(testSong))
        assertTrue(SongLikeState.isLiked(testSong.id))
    }
}
