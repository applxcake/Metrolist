package com.metrolist.shared.db

import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.api.lyrics.MlxBuilder
import com.metrolist.shared.db.daos.DatabaseDao
import com.metrolist.shared.db.entities.LyricsEntity
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.model.LyricsTimingKind
import com.metrolist.shared.model.LyricsWithProvider
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.repository.LOCAL_LYRICS_PROVIDER
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.repository.isLocalLyricsProvider
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.viewmodels.LyricsViewModel
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class LyricsPersistenceTest {
    @Test
    fun providerFixturesAreRefetchedWithoutCachingAMissAndCustomLyricsArePreserved() =
        runBlocking {
            val path = Files.createTempFile("metrolist-lyrics-placeholder", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            val client = HttpClient(MockEngine { error("Translation must not run") })
            try {
                val placeholder = "[00:01.00]Test line\n[00:02.00]Test line 2"
                var response = placeholder
                val fetcher =
                    object : LyricsFetcher {
                        override suspend fun getLyrics(
                            title: String,
                            artist: String,
                            duration: Long?,
                            album: String?,
                            videoId: String?,
                            provider: LyricsProvider,
                        ) = LyricsWithProvider(response, "Lyprio")
                    }
                val dao = database.dao()
                val repository = LyricsRepository(fetcher, LyricsTranslationClient(client), dao)

                suspend fun fetch(id: String) =
                    repository.getLyrics(id, "Song", "Artist", null, preferredProviders = listOf(LyricsProvider.LYPRIO))
                assertNull(fetch("missing"))
                assertNull(dao.cachedLyrics("missing"))
                dao.upsert(LyricsEntity("cached", placeholder, "Lyprio"))
                response = "[00:01.00]Valid provider content"
                assertEquals(response, fetch("cached")?.lyrics)
                assertEquals(response, dao.cachedLyrics("cached")?.lyrics)
                repository.saveCustomLyrics("custom", placeholder)
                assertEquals(placeholder, fetch("custom")?.lyrics)
                assertEquals(LOCAL_LYRICS_PROVIDER, fetch("custom")?.provider)
            } finally {
                client.close()
                database.close()
                Files.deleteIfExists(path)
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun editedLyricsSurviveDelayedFetchWritesAndSongChanges() {
        for (changeSong in listOf(false, true)) {
            runTest {
                val dispatcher = StandardTestDispatcher(testScheduler)
                val path = Files.createTempFile("metrolist-lyrics-edit", ".db")
                Files.deleteIfExists(path)
                val database = getDesktopDatabaseBuilder(path.toFile()).setQueryCoroutineContext(dispatcher).build()
                val client = HttpClient(MockEngine { error("Translation client must not be called") })
                val fetchWriteStarted = CompletableDeferred<Unit>()
                val releaseFetchWrite = CompletableDeferred<Unit>()
                val actualDao = database.dao()
                val dao =
                    object : DatabaseDao by actualDao {
                        override suspend fun cacheLyricsIfUnchanged(
                            lyrics: LyricsEntity,
                            expected: LyricsEntity?,
                        ): LyricsEntity? =
                            withContext(NonCancellable) {
                                fetchWriteStarted.complete(Unit)
                                releaseFetchWrite.await()
                                actualDao.cacheLyricsIfUnchanged(lyrics, expected)
                            }
                    }
                Settings.replaceSharedForTest(Settings(MapSettings()))
                Settings.shared.lyricsRomanizationEnabled = false
                Settings.shared.lyricsAiTranslationEnabled = false
                try {
                    val repository = LyricsRepository(StaticLyricsFetcher, LyricsTranslationClient(client), dao)
                    val viewModel = LyricsViewModel(repository, backgroundScope, dispatcher)
                    val song = SongItem(id = "video", title = "Song", thumbnail = null, artists = emptyList(), album = null)
                    val editedLyrics = MlxBuilder().meta("Edited").line(0, "Edited lyrics").build()

                    if (changeSong) repository.saveCustomLyrics(song.id, "Previous lyrics")
                    viewModel.loadLyrics(song, skipCache = changeSong)
                    runCurrent()
                    assertTrue(fetchWriteStarted.isCompleted)
                    viewModel.saveCustomLyrics(song.id, editedLyrics)
                    if (changeSong) {
                        viewModel.loadLyrics(song.copy(id = "another-song"))
                        viewModel.clear()
                    }
                    runCurrent()
                    assertEquals(editedLyrics, actualDao.lyrics(song.id).first()?.lyrics)

                    releaseFetchWrite.complete(Unit)
                    runCurrent()

                    assertEquals(editedLyrics, actualDao.lyrics(song.id).first()?.lyrics)
                    assertEquals(LOCAL_LYRICS_PROVIDER, actualDao.lyrics(song.id).first()?.provider)
                    if (changeSong) {
                        assertEquals(null, viewModel.uiState.value.songId)
                    } else {
                        assertEquals(editedLyrics, viewModel.uiState.value.rawLyrics)
                        assertEquals(LOCAL_LYRICS_PROVIDER, viewModel.uiState.value.provider)
                        assertFalse(viewModel.uiState.value.isLoading)
                    }
                    val refreshed = repository.getLyrics(song.id, song.title, "Artist", null, skipCache = true)
                    assertFalse(isLocalLyricsProvider(refreshed?.provider))
                    assertEquals(refreshed?.lyrics, actualDao.lyrics(song.id).first()?.lyrics)

                    val snapshot = actualDao.cachedLyrics(song.id)!!
                    val selected = snapshot.copy(provider = "Chosen provider")
                    actualDao.upsert(selected)
                    assertEquals(selected, actualDao.cacheLyricsIfUnchanged(snapshot, snapshot))
                    actualDao.updateLyricsOffset(song.id, 1200)
                    val updated = selected.copy(lyrics = "Refetched lyrics", offsetMs = 1200)
                    assertEquals(updated, actualDao.cacheLyricsIfUnchanged(updated.copy(offsetMs = 0), selected))
                    assertEquals(updated, actualDao.cachedLyrics(song.id))
                    actualDao.delete(updated)
                    assertEquals(null, actualDao.cacheLyricsIfUnchanged(updated, updated))
                    val cleared = updated.copy(lyrics = "", provider = LOCAL_LYRICS_PROVIDER)
                    actualDao.upsert(cleared)
                    assertEquals(cleared, actualDao.cacheLyricsIfUnchanged(updated, null))
                } finally {
                    releaseFetchWrite.complete(Unit)
                    runCurrent()
                    client.close()
                    database.close()
                    Files.deleteIfExists(path)
                    Settings.replaceSharedForTest(null)
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun manualLyricsWritesKeepSelectionOrderAcrossDispatchDelaysAndSongChanges() {
        for (firstIsCustom in listOf(false, true)) {
            for (secondIsCustom in listOf(false, true)) {
                for (holdFirstWrite in listOf(false, true)) {
                    runTest {
                        val dispatcher = StandardTestDispatcher(testScheduler)
                        val path = Files.createTempFile("metrolist-lyrics-write-order", ".db")
                        Files.deleteIfExists(path)
                        val database = getDesktopDatabaseBuilder(path.toFile()).setQueryCoroutineContext(dispatcher).build()
                        val client = HttpClient(MockEngine { error("Translation client must not be called") })
                        val writeStarted = CompletableDeferred<Unit>()
                        val releaseWrite = CompletableDeferred<Unit>()
                        val actualDao = database.dao()
                        val dao =
                            object : DatabaseDao by actualDao {
                                override suspend fun saveLyrics(lyrics: LyricsEntity) {
                                    if (!writeStarted.isCompleted) {
                                        withContext(NonCancellable) {
                                            writeStarted.complete(Unit)
                                            releaseWrite.await()
                                            actualDao.saveLyrics(lyrics)
                                        }
                                    } else {
                                        actualDao.saveLyrics(lyrics)
                                    }
                                }
                            }
                        Settings.replaceSharedForTest(Settings(MapSettings()))
                        Settings.shared.lyricsRomanizationEnabled = false
                        Settings.shared.lyricsAiTranslationEnabled = false
                        try {
                            val repository = LyricsRepository(StaticLyricsFetcher, LyricsTranslationClient(client), dao)
                            val viewModel = LyricsViewModel(repository, backgroundScope, dispatcher)
                            val song = SongItem(id = "video", title = "Song", thumbnail = null, artists = emptyList(), album = null)

                            fun write(
                                custom: Boolean,
                                text: String,
                            ) {
                                if (custom) {
                                    viewModel.saveCustomLyrics(song.id, text)
                                } else {
                                    viewModel.selectProviderResult(
                                        song,
                                        LyricsProviderResult(
                                            provider = LyricsProvider.LRCLIB,
                                            providerName = "Selected",
                                            lyrics = text,
                                            timingKind = LyricsTimingKind.LINE_SYNCED,
                                        ),
                                    )
                                }
                            }
                            viewModel.loadLyrics(song)
                            runCurrent()
                            write(firstIsCustom, MlxBuilder().meta("First").line(0, "First lyrics").build())
                            if (holdFirstWrite) {
                                runCurrent()
                                assertTrue(writeStarted.isCompleted)
                            } else {
                                releaseWrite.complete(Unit)
                            }
                            val secondLyrics = MlxBuilder().meta("Second").line(0, "Second lyrics").build()
                            write(secondIsCustom, secondLyrics)
                            viewModel.updateLyricsOffset(song.id, 350)
                            runCurrent()
                            if (holdFirstWrite) {
                                assertTrue(viewModel.uiState.value.isLoading)
                                if (firstIsCustom) {
                                    viewModel.loadLyrics(song.copy(id = "another-song"))
                                    viewModel.clear()
                                } else {
                                    viewModel.loadLyrics(song.copy(title = "Renamed song"))
                                    runCurrent()
                                    assertTrue(viewModel.uiState.value.isLoading)
                                }
                                releaseWrite.complete(Unit)
                                runCurrent()
                            }
                            val provider =
                                if (secondIsCustom) {
                                    LOCAL_LYRICS_PROVIDER
                                } else {
                                    "Selected"
                                }
                            assertEquals(secondLyrics, actualDao.cachedLyrics(song.id)?.lyrics)
                            assertEquals(provider, actualDao.cachedLyrics(song.id)?.provider)
                            assertEquals(350, actualDao.cachedLyrics(song.id)?.offsetMs)
                            if (holdFirstWrite && firstIsCustom) {
                                assertEquals(null, viewModel.uiState.value.songId)
                            } else {
                                assertEquals(350, viewModel.uiState.value.timingOffsetMs)
                                assertEquals(secondLyrics, viewModel.uiState.value.rawLyrics)
                                assertEquals(provider, viewModel.uiState.value.provider)
                            }
                            assertFalse(viewModel.uiState.value.isLoading)
                        } finally {
                            releaseWrite.complete(Unit)
                            runCurrent()
                            client.close()
                            database.close()
                            Files.deleteIfExists(path)
                            Settings.replaceSharedForTest(null)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun offsetChangesDuringProviderReplacementAndCustomSaveArePreserved() =
        runBlocking {
            val path = Files.createTempFile("metrolist-lyrics", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            val client = HttpClient(MockEngine { error("Translation client must not be called") })
            try {
                database.dao().upsert(LyricsEntity("video", "first", "First"))
                assertEquals(1, database.dao().updateLyricsOffset("video", 750))
                val actualDao = database.dao()
                var nextOffset = 1200
                val dao =
                    object : DatabaseDao by actualDao {
                        override suspend fun saveLyrics(lyrics: LyricsEntity) {
                            actualDao.setLyricsOffset(lyrics.id, nextOffset)
                            actualDao.saveLyrics(lyrics)
                        }
                    }
                val repository = LyricsRepository(NoOpLyricsFetcher, LyricsTranslationClient(client), dao)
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
                assertEquals(1200, stored.offsetMs)

                nextOffset = -400
                repository.saveCustomLyrics("video", "custom")
                val custom = database.dao().lyrics("video").first()!!
                assertEquals(-400, custom.offsetMs)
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

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun providerTimeoutDoesNotCacheMissingLyricsAndRetries() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val path = Files.createTempFile("metrolist-lyrics-quality-timeout", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).setQueryCoroutineContext(dispatcher).build()
            val client = HttpClient(MockEngine { error("Translation client must not be called") })
            val lyrics = MlxBuilder().meta("YouTube Music").line(1_000, "Lyrics").build()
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
                        if (calls == 1) delay(20_000.milliseconds)
                        return if (calls == 1) null else LyricsWithProvider(lyrics, "YouTube Music")
                    }
                }
            try {
                val repository = LyricsRepository(fetcher, LyricsTranslationClient(client), database.dao())
                assertEquals(
                    null,
                    repository.getLyrics(
                        videoId = "video",
                        title = "Song",
                        artist = "Artist",
                        duration = null,
                        preferredProviders = listOf(LyricsProvider.YOUTUBE),
                    ),
                )
                assertEquals(null, database.dao().cachedLyrics("video"))

                assertEquals(
                    lyrics,
                    repository
                        .getLyrics(
                            videoId = "video",
                            title = "Song",
                            artist = "Artist",
                            duration = null,
                            preferredProviders = listOf(LyricsProvider.YOUTUBE),
                        )?.lyrics,
                )
                assertEquals("YouTube Music", database.dao().cachedLyrics("video")?.provider)
                assertEquals(2, calls)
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
    fun legacyMissingLyricsCacheIsRetried() =
        runBlocking {
            val path = Files.createTempFile("metrolist-lyrics-legacy-missing", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            val client = HttpClient(MockEngine { error("Translation client must not be called") })
            var calls = 0
            val lyrics = MlxBuilder().meta("Recovered").line(1_000, "Recovered lyrics").build()
            val fetcher =
                object : LyricsFetcher {
                    override suspend fun getLyrics(
                        title: String,
                        artist: String,
                        duration: Long?,
                        album: String?,
                        videoId: String?,
                        provider: LyricsProvider,
                    ): LyricsWithProvider {
                        calls++
                        return LyricsWithProvider(lyrics, "LrcLib")
                    }
                }
            try {
                database.dao().saveLyrics(
                    LyricsEntity(
                        id = "video",
                        lyrics = "",
                        provider = "LYRICS_NOT_FOUND",
                    ),
                )
                val repository = LyricsRepository(fetcher, LyricsTranslationClient(client), database.dao())

                val result =
                    repository.getLyrics(
                        videoId = "video",
                        title = "Song",
                        artist = "Artist",
                        duration = null,
                        preferredProviders = listOf(LyricsProvider.LRCLIB),
                    )

                assertEquals(lyrics, result?.lyrics)
                assertEquals(1, calls)
                assertEquals("LrcLib", database.dao().cachedLyrics("video")?.provider)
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
                    ): LyricsWithProvider = error("Temporary provider failure")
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
    fun setLyricsOffsetBeforeOrDuringFirstFetchPreservesLyricsAndOffset() =
        runBlocking {
            val path = Files.createTempFile("metrolist-lyrics-stub-offset", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            val client = HttpClient(MockEngine { error("Translation client must not be called") })
            try {
                for (beforeFetch in listOf(true, false)) {
                    val videoId = "video-$beforeFetch"
                    lateinit var repository: LyricsRepository
                    val fetcher =
                        object : LyricsFetcher {
                            override suspend fun getLyrics(
                                title: String,
                                artist: String,
                                duration: Long?,
                                album: String?,
                                videoId: String?,
                                provider: LyricsProvider,
                            ): LyricsWithProvider {
                                if (!beforeFetch) assertTrue(repository.setLyricsOffset(checkNotNull(videoId), -250))
                                return StaticLyricsFetcher.getLyrics(title, artist, duration, album, videoId, provider)
                            }
                        }
                    repository = LyricsRepository(fetcher, LyricsTranslationClient(client), database.dao())
                    if (beforeFetch) assertTrue(repository.setLyricsOffset(videoId, -250))
                    val lyrics =
                        repository.getLyrics(
                            videoId = videoId,
                            title = "Song",
                            artist = "Artist",
                            duration = null,
                            preferredProviders = listOf(LyricsProvider.YOUTUBE),
                        )
                    val expectedLyrics = MlxBuilder().meta("YouTube Music").line(0, "Lyrics").build()
                    assertEquals(expectedLyrics, lyrics?.lyrics)
                    assertEquals(-250, repository.getLyricsOffset(videoId))
                    assertTrue(repository.setLyricsOffset(videoId, 150))
                    assertEquals(150, repository.getLyricsOffset(videoId))
                    assertEquals(expectedLyrics, database.dao().cachedLyrics(videoId)?.lyrics)
                }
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
