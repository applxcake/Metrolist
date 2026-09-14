package com.metrolist.shared.state

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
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

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun testIsLikedTogglesCorrectly() =
        runTest {
            val changes = mutableListOf<List<String>>()
            backgroundScope.launch {
                SongLikeState.likedSongsFlow.collect { songs -> changes.add(songs.map { it.id }) }
            }
            runCurrent()
            assertFalse(SongLikeState.isLiked(testSong.id))

            val liked = SongLikeState.toggleLike(testSong)
            runCurrent()
            assertTrue(liked)
            assertTrue(SongLikeState.isLiked(testSong.id))

            val unliked = SongLikeState.toggleLike(testSong)
            runCurrent()
            assertFalse(unliked)
            assertFalse(SongLikeState.isLiked(testSong.id))
            assertEquals(listOf(emptyList(), listOf(testSong.id), emptyList()), changes)
        }

    @Test
    fun addingMixedSelectionsKeepsExistingLikesAndIgnoresDuplicates() {
        SongLikeState.replaceLikesFromRemote(listOf(testSong))
        val added = testSong.copy(id = "new-song")
        val selected = listOf(testSong, added, added)
        assertEquals(listOf(false, true, false), selected.map(SongLikeState::addLike))
        assertEquals(listOf(added, testSong), SongLikeState.likedSongsFlow.value)
        assertEquals(listOf(false, false, false), selected.map(SongLikeState::addLike))
        assertEquals(listOf(added, testSong), SongLikeState.likedSongsFlow.value)
    }

    @Test
    fun importedLikesAppendWithoutReorderingExistingLikes() {
        val existing = testSong.copy(id = "existing")
        val first = testSong.copy(id = "first")
        val second = testSong.copy(id = "second")
        SongLikeState.replaceLikesFromRemote(listOf(existing))

        SongLikeState.appendLikes(listOf(first, second, first))

        assertEquals(listOf(existing, first, second), SongLikeState.likedSongsFlow.value)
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
