package com.metrolist.shared.db

import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.viewmodels.contentMatchedSongs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock

class LibraryContentSearchTest {
    @Test
    fun contentSearchMatchesSongTitles() =
        runBlocking {
            val path = Files.createTempFile("metrolist-library-search", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                val dao = database.dao()
                val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
                dao.upsert(SongEntity(id = "s1", title = "Golden Hour", albumId = "al1", albumName = "Golden Album", inLibrary = now))
                dao.upsert(SongEntity(id = "s2", title = "Other Song", inLibrary = now))

                assertEquals(listOf("s1"), contentMatchedSongs(database, "golden").map { it.id })
            } finally {
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun contentSearchMatchesByArtistAndAlbumName() =
        runBlocking {
            val path = Files.createTempFile("metrolist-library-search-name", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                val dao = database.dao()
                val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
                dao.upsert(SongEntity(id = "s1", title = "Golden Hour", albumId = "al1", albumName = "Golden Album", inLibrary = now))
                dao.upsert(ArtistEntity(id = "ar1", name = "Artist X"))
                dao.upsert(SongArtistMap(songId = "s1", artistId = "ar1", position = 0))

                assertEquals(listOf("s1"), contentMatchedSongs(database, "artist").map { it.id })
                assertEquals(listOf("s1"), contentMatchedSongs(database, "album").map { it.id })
            } finally {
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun editedTitleAndArtistMatchBothDatabaseSearches() =
        runBlocking {
            val path = Files.createTempFile("metrolist-library-search-edited", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                val dao = database.dao()
                val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
                dao.upsert(
                    SongEntity(
                        id = "edited",
                        title = "Original title",
                        customTitle = "Updated title",
                        customArtist = "Updated artist",
                        inLibrary = now,
                    ),
                )
                dao.upsert(
                    SongEntity(id = "not-in-library", title = "Other", customTitle = "Updated title", customArtist = "Updated artist"),
                )

                for (query in listOf("Updated title", "Updated artist")) {
                    assertEquals(listOf("edited"), dao.searchSongs(query).first().map { it.id })
                    assertEquals(listOf("edited"), contentMatchedSongs(database, query).map { it.id })
                }
            } finally {
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun blankAndSingleCharacterQueriesReturnNoContentMatches() =
        runBlocking {
            val path = Files.createTempFile("metrolist-library-search-empty", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            try {
                assertEquals(emptyList(), contentMatchedSongs(database, "   "))
                assertEquals(emptyList(), contentMatchedSongs(database, "a"))
            } finally {
                database.close()
                Files.deleteIfExists(path)
            }
        }
}
