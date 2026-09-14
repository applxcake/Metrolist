package com.metrolist.desktop.state

import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.db.getDatabaseBuilder
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueueSnapshot
import com.metrolist.shared.playlistimport.PlaylistImportManager
import com.metrolist.shared.playlistimport.UniversalPlaylistParser
import com.metrolist.shared.viewmodels.toSongItem
import com.metrolist.shared.youtube.extraction.models.toContentHints
import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackStatePersistenceTest {
    @Test
    fun importedLocalPlaylistEntryResolvesThroughDatabaseMappingToLocalPlayback() =
        runBlocking {
            val directory = Files.createTempDirectory("metrolist-local-import-playback")
            val media = Files.createFile(directory.resolve("song.audio"))
            val database = getDatabaseBuilder(directory.resolve("music.db").toFile()).build()
            val client = HttpClient()
            try {
                val tracks =
                    UniversalPlaylistParser.parse("#EXTM3U\n#EXTINF:-1,Artist - Song\nsong.audio") { reference ->
                        validatedLocalMediaUrl(reference, directory)
                    }
                val manager = PlaylistImportManager(database, YouTubeRepository(InnerTube(client)))
                val songs = manager.resolveCsvTracks(tracks)
                val playlist =
                    manager
                        .import("Local files", songs, PlaylistImportManager.Destination.NewLocal)
                        .getOrThrow()
                        .playlist
                val restored =
                    database
                        .dao()
                        .playlistSongs(playlist.id)
                        .first()
                        .single()
                        .song
                        .toSongItem()
                val resource = localPlaybackResource(restored.id, restored.toContentHints())

                assertTrue(restored.isLocal)
                assertEquals(media.toRealPath().toUri().toString(), restored.endpointParams)
                assertEquals(media.toRealPath().toUri().toString(), resource?.url)
                assertEquals("device-file", resource?.profileId)
            } finally {
                client.close()
                database.close()
                directory.toFile().deleteRecursively()
            }
        }

    @Test
    fun restoredLocalMediaMustResolveToAnExistingLocalFile() {
        val directory = Files.createTempDirectory("metrolist local media")
        val file = Files.createFile(directory.resolve("song with spaces.audio"))
        try {
            val expected = file.toRealPath().toUri().toString()
            val nativePath = file.toString()

            assertEquals(expected, validatedLocalMediaUrl(nativePath))
            assertEquals(expected, validatedLocalMediaUrl(file.toUri().toString()))
            assertEquals(expected, validatedLocalMediaUrl(file.fileName.toString(), file.parent))

            val parsed =
                UniversalPlaylistParser.parse("#EXTM3U\n#EXTINF:-1,Artist - Song\n$nativePath") { reference ->
                    validatedLocalMediaUrl(reference)
                }
            assertEquals(expected, parsed.single().directReference)
            assertTrue(parsed.single().isResolvedLocalReference)
            val csv =
                UniversalPlaylistParser.parse("title,artist,url\nLocal song,Local artist,$nativePath") { reference ->
                    validatedLocalMediaUrl(reference)
                }
            assertEquals(expected, csv.single().directReference)
            assertTrue(csv.single().isResolvedLocalReference)

            if (File.separatorChar != '\\') {
                assertNull(validatedLocalMediaUrl("C:\\\\Music\\\\song with spaces.mp3"))
            }
            assertNull(validatedLocalMediaUrl("https://attacker.invalid/audio"))
            assertNull(validatedLocalMediaUrl("file://attacker.invalid/share/audio"))
            assertNull(validatedLocalMediaUrl(file.resolveSibling("missing.audio").toString()))
            assertTrue(Files.isRegularFile(file))
        } finally {
            directory.toFile().deleteRecursively()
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
