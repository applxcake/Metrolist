package com.metrolist.desktop.state

import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueSnapshot
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackStatePersistenceTest {
    @Test
    fun restoredLocalMediaMustResolveToAnExistingLocalFile() {
        val file = Files.createTempFile("metrolist-local-media", ".audio")
        try {
            val expected = file.toRealPath().toUri().toString()
            val nativePath = file.toString()
            val isWindowsNativePath =
                nativePath.length >= 3 &&
                    nativePath[0].isLetter() &&
                    nativePath[1] == ':' &&
                    (nativePath[2] == '\\' || nativePath[2] == '/')

            // URI parsing treats a Windows drive letter as a URI scheme, so the portable
            // persisted representation is the canonical file URI. Raw paths remain covered
            // on platforms where they are unambiguously path strings.
            if (!isWindowsNativePath) {
                assertEquals(expected, validatedLocalMediaUrl(nativePath))
            }
            assertEquals(expected, validatedLocalMediaUrl(file.toUri().toString()))
            assertNull(validatedLocalMediaUrl("https://attacker.invalid/audio"))
            assertNull(validatedLocalMediaUrl("file://attacker.invalid/share/audio"))
            assertNull(validatedLocalMediaUrl(file.resolveSibling("missing.audio").toString()))
            assertTrue(Files.exists(file))
        } finally {
            Files.deleteIfExists(file)
        }
    }

    @Test
    fun unchangedStateIsWrittenOnlyOnce() {
        val store = InMemoryPlaybackStateStore()
        val persistence = PlaybackStatePersistence(store)
        val snapshot = snapshot()

        persistence.persist(snapshot, positionMs = 1200L, repeatMode = RepeatMode.ALL)
        persistence.persist(snapshot, positionMs = 1200L, repeatMode = RepeatMode.ALL)

        assertEquals(1, store.writeCount)
    }

    @Test
    fun disabledPersistenceClearsStoredState() {
        val store = InMemoryPlaybackStateStore(storedState = "old")
        val persistence = PlaybackStatePersistence(store)
        store.persistentQueue = false

        persistence.persist(snapshot(), positionMs = 0L, repeatMode = RepeatMode.OFF)

        assertEquals("", store.persistentPlaybackState)
        assertNull(persistence.restore())
    }

    @Test
    fun invalidAndEmptyStatesAreCleared() {
        val store = InMemoryPlaybackStateStore(storedState = "not json")
        val persistence = PlaybackStatePersistence(store)

        assertNull(persistence.restore())
        assertEquals("", store.persistentPlaybackState)

        store.persistentPlaybackState = "{\"queue\":{}}"
        assertNull(persistence.restore())
        assertEquals("", store.persistentPlaybackState)
    }

    @Test
    fun restoreNormalizesQueueAndRememberedMetadata() {
        val store = InMemoryPlaybackStateStore(rememberShuffleAndRepeat = false)
        val persistence = PlaybackStatePersistence(store)
        val first = song("first")
        val second = song("second")
        persistence.persist(
            MusicQueueSnapshot(
                displayedItems = listOf(first, second, first),
                originalItems = listOf(first, second, first),
                currentIndex = 0,
                isShuffled = true,
                originalIndices = listOf(2, 1, 0),
            ),
            positionMs = 1234L,
            repeatMode = RepeatMode.ALL,
        )

        val restored = persistence.restore()!!

        assertFalse(restored.queue.isShuffled)
        assertEquals(listOf("first", "second", "first"), restored.queue.displayedItems.map { it.id })
        assertEquals(2, restored.queue.currentIndex)
        assertEquals(RepeatMode.OFF, restored.repeatMode)
        assertEquals(1234L, restored.positionMs)
    }

    private fun snapshot() =
        MusicQueueSnapshot(
            displayedItems = listOf(song("song")),
            originalItems = listOf(song("song")),
            currentIndex = 0,
            isShuffled = false,
        )

    private fun song(id: String) = SongItem(id, id, null, emptyList(), null)
}

private class InMemoryPlaybackStateStore(
    override var persistentQueue: Boolean = true,
    private var storedState: String = "",
    override var rememberShuffleAndRepeat: Boolean = true,
) : PlaybackStateStore {
    var writeCount = 0

    override var persistentPlaybackState: String
        get() = storedState
        set(value) {
            writeCount++
            storedState = value
        }
}
