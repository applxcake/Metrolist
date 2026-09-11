package com.metrolist.shared.db

import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.api.lyrics.MlxBuilder
import com.metrolist.shared.db.entities.LyricsEntity
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.model.LyricsTimingKind
import com.metrolist.shared.model.LyricsWithProvider
import com.metrolist.shared.repository.LOCAL_LYRICS_PROVIDER
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.repository.isLocalLyricsProvider
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LyricsPersistenceTest {
    @Test
    fun offsetSurvivesLyricsProviderReplacement() =
        runBlocking {
            val path = Files.createTempFile("metrolist-lyrics", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            val client = HttpClient(MockEngine { error("Translation client must not be called") })
            try {
                database.dao().upsert(LyricsEntity("video", "first", "First"))
                assertEquals(1, database.dao().updateLyricsOffset("video", 750))
                val repository = LyricsRepository(NoOpLyricsFetcher, LyricsTranslationClient(client), database.dao())
                repository.selectProviderResult(
                    "video",
                    LyricsProviderResult(
                        provider = LyricsProvider.YOUTUBE,
                        providerName = "YouTube Music",
                        lyrics = "second",
                        timingKind = LyricsTimingKind.UNSYNCED,
                    ),
                )

                val stored = database.dao().lyrics("video").first()!!
                assertEquals("second", stored.lyrics)
                assertEquals("YouTube Music", stored.provider)
                assertEquals(750, stored.offsetMs)

                repository.saveCustomLyrics("video", "custom")
                val custom = database.dao().lyrics("video").first()!!
                assertEquals(750, custom.offsetMs)
                assertEquals(LOCAL_LYRICS_PROVIDER, custom.provider)
                assertTrue(isLocalLyricsProvider(custom.provider))
                assertTrue(isLocalLyricsProvider("Local"))
            } finally {
                client.close()
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun migrationCopiesLegacySongOffset() {
        val path = Files.createTempFile("metrolist-lyrics-migration", ".db")
        try {
            val connection = JdbcSQLiteDriver().open(path.toString())
            connection.prepare("CREATE TABLE song (id TEXT NOT NULL PRIMARY KEY, lyricsOffset INTEGER NOT NULL DEFAULT 0)").use {
                assertFalse(it.step())
            }
            connection.prepare("CREATE TABLE lyrics (id TEXT NOT NULL PRIMARY KEY, lyrics TEXT NOT NULL)").use {
                assertFalse(it.step())
            }
            connection.prepare("CREATE TABLE speed_dial (id TEXT NOT NULL PRIMARY KEY, type TEXT NOT NULL)").use {
                assertFalse(it.step())
            }
            connection.prepare("INSERT INTO song(id, lyricsOffset) VALUES ('video', 425)").use { assertFalse(it.step()) }
            connection.prepare("INSERT INTO lyrics(id, lyrics) VALUES ('video', 'lyrics')").use { assertFalse(it.step()) }
            connection.prepare("INSERT INTO speed_dial(id, type) VALUES ('MPSPpodcast', 'PLAYLIST')").use { assertFalse(it.step()) }

            MIGRATION_44_45.migrate(connection)

            connection.prepare("SELECT offsetMs FROM lyrics WHERE id = 'video'").use {
                assertEquals(true, it.step())
                assertEquals(425L, it.getLong(0))
            }
            connection.prepare("SELECT type FROM speed_dial WHERE id = 'MPSPpodcast'").use {
                assertEquals(true, it.step())
                assertEquals("PODCAST", it.getText(0))
            }
            connection.close()
        } finally {
            Files.deleteIfExists(path)
        }
    }

    @Test
    fun firstLyricsFetchPreservesLegacyOffsetWithoutCachedLyrics() =
        runBlocking {
            val path = Files.createTempFile("metrolist-lyrics-legacy-offset", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            val client = HttpClient(MockEngine { error("Translation client must not be called") })
            try {
                database.dao().upsert(SongEntity(id = "video", title = "Song", lyricsOffset = 625))
                val repository = LyricsRepository(StaticLyricsFetcher, LyricsTranslationClient(client), database.dao())

                repository.getLyrics(
                    videoId = "video",
                    title = "Song",
                    artist = "Artist",
                    duration = null,
                    preferredProviders = listOf(LyricsProvider.YOUTUBE),
                )

                assertEquals(
                    625,
                    database
                        .dao()
                        .lyrics("video")
                        .first()!!
                        .offsetMs,
                )
            } finally {
                client.close()
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun cachedUnsynchronizedLyricsReturnWithoutWaitingForProviders() =
        runBlocking {
            val path = Files.createTempFile("metrolist-lyrics-cache", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            val client = HttpClient(MockEngine { error("Translation client must not be called") })
            val fetcher = CountingLyricsFetcher()
            val cachedLyrics = MlxBuilder().meta("Cached").unsyncedLine("Cached plain lyrics").build()
            try {
                database.dao().upsert(LyricsEntity("video", cachedLyrics, "Cached"))
                val repository = LyricsRepository(fetcher, LyricsTranslationClient(client), database.dao())

                val result =
                    repository.getLyrics(
                        videoId = "video",
                        title = "Song",
                        artist = "Artist",
                        duration = null,
                        preferredProviders = listOf(LyricsProvider.YOUTUBE),
                    )

                assertEquals(cachedLyrics, result?.lyrics)
                assertEquals(0, fetcher.calls)
            } finally {
                client.close()
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun explicitCacheRefreshCanUpgradeUnsynchronizedLyrics() =
        runBlocking {
            val path = Files.createTempFile("metrolist-lyrics-refresh", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            val client = HttpClient(MockEngine { error("Translation client must not be called") })
            val fetcher = CountingLyricsFetcher()
            val cachedLyrics = MlxBuilder().meta("Cached").unsyncedLine("Cached plain lyrics").build()
            try {
                database.dao().upsert(LyricsEntity("video", cachedLyrics, "Cached"))
                val repository = LyricsRepository(fetcher, LyricsTranslationClient(client), database.dao())

                val result =
                    repository.getLyrics(
                        videoId = "video",
                        title = "Song",
                        artist = "Artist",
                        duration = null,
                        preferredProviders = listOf(LyricsProvider.YOUTUBE),
                        skipCache = true,
                    )

                val expectedLyrics = MlxBuilder().meta("YouTube Music").line(1_000, "Fresh synced lyrics").build()
                assertEquals(expectedLyrics, result?.lyrics)
                assertEquals(1, fetcher.calls)
            } finally {
                client.close()
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun missingLyricsAreCachedUntilExplicitRefresh() =
        runBlocking {
            val path = Files.createTempFile("metrolist-lyrics-missing", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            val client = HttpClient(MockEngine { error("Translation client must not be called") })
            var calls = 0
            val fetcher =
                object : LyricsFetcher {
                    override suspend fun getLyrics(
                        title: String,
                        artist: String,
                        duration: Long?,
                        album: String?,
                        videoId: String?,
                        provider: LyricsProvider,
                    ): LyricsWithProvider? {
                        calls++
                        return null
                    }
                }
            try {
                val repository = LyricsRepository(fetcher, LyricsTranslationClient(client), database.dao())
                repeat(2) {
                    repository.getLyrics(
                        videoId = "video",
                        title = "Song",
                        artist = "Artist",
                        duration = null,
                        preferredProviders = listOf(LyricsProvider.YOUTUBE),
                    )
                }
                assertEquals(1, calls)
                assertEquals(
                    LyricsEntity.LYRICS_NOT_FOUND,
                    database
                        .dao()
                        .lyrics("video")
                        .first()
                        ?.provider,
                )

                repository.getLyrics(
                    videoId = "video",
                    title = "Song",
                    artist = "Artist",
                    duration = null,
                    preferredProviders = listOf(LyricsProvider.YOUTUBE),
                    skipCache = true,
                )
                assertEquals(2, calls)
            } finally {
                client.close()
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun transientProviderFailureIsNotCachedAsMissingLyrics() =
        runBlocking {
            val path = Files.createTempFile("metrolist-lyrics-failure", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            val client = HttpClient(MockEngine { error("Translation client must not be called") })
            val fetcher =
                object : LyricsFetcher {
                    override suspend fun getLyrics(
                        title: String,
                        artist: String,
                        duration: Long?,
                        album: String?,
                        videoId: String?,
                        provider: LyricsProvider,
                    ): LyricsWithProvider? = error("Temporary provider failure")
                }
            try {
                val repository = LyricsRepository(fetcher, LyricsTranslationClient(client), database.dao())
                repository.getLyrics(
                    videoId = "video",
                    title = "Song",
                    artist = "Artist",
                    duration = null,
                    preferredProviders = listOf(LyricsProvider.YOUTUBE),
                )

                assertEquals(null, database.dao().lyrics("video").first())
            } finally {
                client.close()
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun setLyricsOffsetPersistsWithoutPriorLyricsRowAndPreservesOffsetOnFetch() =
        runBlocking {
            val path = Files.createTempFile("metrolist-lyrics-stub-offset", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            val client = HttpClient(MockEngine { error("Translation client must not be called") })
            try {
                val repository = LyricsRepository(StaticLyricsFetcher, LyricsTranslationClient(client), database.dao())
                assertTrue(repository.setLyricsOffset("mv_video_1", -250))
                assertEquals(-250, repository.getLyricsOffset("mv_video_1"))

                // Fetching lyrics should not treat the empty stub as cached lyrics, and should keep the offset
                val lyrics =
                    repository.getLyrics(
                        videoId = "mv_video_1",
                        title = "Song",
                        artist = "Artist",
                        duration = null,
                        preferredProviders = listOf(LyricsProvider.YOUTUBE),
                    )
                val expectedLyrics = MlxBuilder().meta("YouTube Music").line(0, "Lyrics").build()
                assertEquals(expectedLyrics, lyrics?.lyrics)
                assertEquals(-250, repository.getLyricsOffset("mv_video_1"))
            } finally {
                client.close()
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @Test
    fun mvOffsetIsSeparatedFromSongOffset() =
        runBlocking {
            val path = Files.createTempFile("metrolist-lyrics-mv-offset", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            val client = HttpClient(MockEngine { error("Translation client must not be called") })
            try {
                val repository = LyricsRepository(StaticLyricsFetcher, LyricsTranslationClient(client), database.dao())
                repository.setLyricsOffset("song_audio_id", 350)
                repository.setLyricsOffset("song_mv_id", -400)

                assertEquals(350, repository.getLyricsOffset("song_audio_id"))
                assertEquals(-400, repository.getLyricsOffset("song_mv_id"))
            } finally {
                client.close()
                database.close()
                Files.deleteIfExists(path)
            }
        }
}

private object NoOpLyricsFetcher : LyricsFetcher {
    override suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Long?,
        album: String?,
        videoId: String?,
        provider: LyricsProvider,
    ): LyricsWithProvider? = null
}

private object StaticLyricsFetcher : LyricsFetcher {
    override suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Long?,
        album: String?,
        videoId: String?,
        provider: LyricsProvider,
    ): LyricsWithProvider = LyricsWithProvider(MlxBuilder().meta("YouTube Music").line(0, "Lyrics").build(), "YouTube Music")
}

private class CountingLyricsFetcher : LyricsFetcher {
    var calls = 0

    override suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Long?,
        album: String?,
        videoId: String?,
        provider: LyricsProvider,
    ): LyricsWithProvider {
        calls++
        return LyricsWithProvider(MlxBuilder().meta("YouTube Music").line(1_000, "Fresh synced lyrics").build(), "YouTube Music")
    }
}
