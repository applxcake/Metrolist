package com.metrolist.shared.viewmodels

import coil3.ImageLoader
import coil3.PlatformContext
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.shared.api.artwork.AnimatedArtworkService
import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.api.lyrics.MlxBuilder
import com.metrolist.shared.api.lyrics.MlxWord
import com.metrolist.shared.api.lyrics.YouTubeLyricsApi
import com.metrolist.shared.api.lyrics.YouTubeTranscriptCue
import com.metrolist.shared.api.lyrics.lyricsTimingKind
import com.metrolist.shared.api.musicvideo.CounterpartPositionMap
import com.metrolist.shared.api.musicvideo.CounterpartSegment
import com.metrolist.shared.api.musicvideo.MusicVideoCounterpart
import com.metrolist.shared.api.musicvideo.MusicVideoResolver
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.LyricsEntity
import com.metrolist.shared.db.getDesktopDatabaseBuilder
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.model.LyricsTimingKind
import com.metrolist.shared.model.LyricsWithProvider
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.repository.LOCAL_LYRICS_PROVIDER
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.playback.PlaybackControllerPlayerSession
import com.metrolist.shared.ui.playback.PlaybackUiState
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import java.nio.file.Files
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlayerLyricsRetryTest {
    @Test
    fun cachedLyricsBecomeReadyWhileOfflineSongwriterLookupIsPending() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            Settings.shared.enableAnimatedCovers = false
            Settings.shared.lyricsRomanizationEnabled = false
            Settings.shared.lyricsAiTranslationEnabled = false
            val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val client = HttpClient(MockEngine { error("Unexpected network request") })
            val imageLoader = ImageLoader.Builder(PlatformContext.INSTANCE).build()
            val path = Files.createTempFile("metrolist-offline-lyrics", ".db")
            Files.deleteIfExists(path)
            val database = getDesktopDatabaseBuilder(path.toFile()).build()
            val songwriterRequested = CompletableDeferred<Unit>()
            val api =
                object : YouTubeLyricsApi {
                    override suspend fun browse(browseId: String): JsonObject {
                        songwriterRequested.complete(Unit)
                        awaitCancellation()
                    }

                    override suspend fun watchNext(videoId: String): JsonObject = error("Unexpected request")

                    override suspend fun player(videoId: String): JsonObject = error("Unexpected request")

                    override suspend fun transcript(videoId: String): List<YouTubeTranscriptCue> = error("Unexpected request")

                    override suspend fun getText(url: String): String = error("Unexpected request")
                }
            val fetcher =
                object : LyricsFetcher {
                    override suspend fun getLyrics(
                        title: String,
                        artist: String,
                        duration: Long?,
                        album: String?,
                        videoId: String?,
                        provider: LyricsProvider,
                        isVideoContext: Boolean,
                    ): LyricsWithProvider = error("Cached lyrics must not require a provider request")
                }
            try {
                val song = SongItem("song", "Song", null, emptyList(), AlbumTiny("album", "Album"))
                database.dao().saveLyrics(LyricsEntity(song.id, "[00:01.00]Cached lyrics", "LRCLIB"))
                val vm =
                    withContext(dispatcher) {
                        PlayerViewModel(
                            PlaybackControllerPlayerSession(TestController(song), scope),
                            imageLoader,
                            PlatformContext.INSTANCE,
                            TestPlatform,
                            LyricsRepository(fetcher, LyricsTranslationClient(client), database.dao(), api),
                            AnimatedArtworkService(client),
                            MusicVideoResolver(),
                            scope,
                        )
                    }
                withTimeout(5_000L) { vm.uiState.first { it.currentSong?.id == song.id } }
                withContext(dispatcher) { vm.loadLyrics(song.id, song.title) }
                withTimeout(5_000L) { songwriterRequested.await() }
                withContext(dispatcher) {
                    assertEquals(
                        "Cached lyrics",
                        vm.uiState.value.lyrics
                            .single()
                            .text,
                    )
                    assertFalse(vm.uiState.value.isLyricsLoading)
                }
            } finally {
                scope.cancel()
                imageLoader.shutdown()
                client.close()
                database.close()
                Files.deleteIfExists(path)
                dispatcher.close()
                Settings.replaceSharedForTest(null)
            }
        }

    @Test
    fun failedRequestCanRetryAndSuccessfulRequestStaysDeduplicated() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            Settings.shared.enableAnimatedCovers = false
            Settings.shared.lyricsRomanizationEnabled = false
            Settings.shared.lyricsAiTranslationEnabled = false
            val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            val client = HttpClient(MockEngine { error("Unexpected network request") })
            val imageLoader = ImageLoader.Builder(PlatformContext.INSTANCE).build()
            val calls = AtomicInteger()
            val available = AtomicBoolean(false)
            val fetched = CompletableDeferred<Unit>()
            val fetcher =
                object : LyricsFetcher {
                    override suspend fun getLyrics(
                        title: String,
                        artist: String,
                        duration: Long?,
                        album: String?,
                        videoId: String?,
                        provider: LyricsProvider,
                        isVideoContext: Boolean,
                    ): LyricsWithProvider {
                        calls.incrementAndGet()
                        fetched.complete(Unit)
                        check(available.get()) { "Offline" }
                        return LyricsWithProvider(
                            MlxBuilder()
                                .meta(provider.name)
                                .line(1_000, 2_000, words = listOf(MlxWord("Recovered lyrics", 1_000, 2_000)))
                                .build(),
                            provider.name,
                        )
                    }
                }
            try {
                val song = SongItem("song", "Song", null, emptyList(), AlbumTiny("album", "Album"), customTitle = "Edited song")
                val controller = TestController(song)
                val vm =
                    withContext(dispatcher) {
                        PlayerViewModel(
                            PlaybackControllerPlayerSession(controller, scope),
                            imageLoader,
                            PlatformContext.INSTANCE,
                            TestPlatform,
                            LyricsRepository(fetcher, LyricsTranslationClient(client)),
                            AnimatedArtworkService(client),
                            MusicVideoResolver(),
                            scope,
                        )
                    }
                withTimeout(5_000L) { vm.uiState.first { it.currentSong?.id == song.id && it.queueItems.isNotEmpty() } }
                assertEquals(
                    "Edited song",
                    vm.uiState.value.queueItems
                        .single()
                        .title,
                )
                withContext(dispatcher) { vm.loadLyrics(song.id, song.title) }
                fetched.await()
                withTimeout(5_000L) { vm.uiState.first { !it.isLyricsLoading } }
                available.set(true)
                withContext(dispatcher) { vm.loadLyrics(song.id, song.title) }
                withTimeout(5_000L) { vm.uiState.first { !it.isLyricsLoading && it.lyrics.isNotEmpty() } }
                val successfulCalls = calls.get()
                withContext(dispatcher) { vm.loadLyrics(song.id, song.title) }
                assertEquals(successfulCalls, calls.get())
                assertEquals(
                    "Recovered lyrics",
                    vm.uiState.value.lyrics
                        .single()
                        .text,
                )
            } finally {
                scope.cancel()
                imageLoader.shutdown()
                client.close()
                dispatcher.close()
                Settings.replaceSharedForTest(null)
            }
        }

    @Test
    fun selectedPlainAndTimedSourcesSurviveVideoTogglesAndTrackReload() =
        withLyricsPlayer { vm, controller, _, requests ->
            val song = requireNotNull(controller.state.value.currentSong)
            vm.loadLyrics(song.id, song.title)
            withTimeout(5_000) { vm.uiState.first { it.rawLyrics != null && !it.isLyricsLoading } }
            controller.state.value = controller.state.value.copy(isVideoModeActive = true)
            withTimeout(5_000) { vm.uiState.first { it.lyricsProvider == "SimpMusic" } }
            val plain = LyricsProviderResult(LyricsProvider.LYPRIO, "Lyprio/AUDIOMACK", "Chosen plain lyrics", LyricsTimingKind.UNSYNCED)
            vm.selectLyricsProviderResult(song.id, plain)
            withTimeout(5_000) { vm.uiState.first { it.lyricsUserSelected && it.rawLyrics == plain.lyrics } }
            delay(150)
            assertEquals(plain.providerName, vm.uiState.value.lyricsProvider)
            assertEquals(LyricsTimingKind.UNSYNCED, lyricsTimingKind(vm.uiState.value.lyrics))
            assertFalse(vm.uiState.value.mvLyricsRetimed)
            val videoLookups = requests.count { it.startsWith("video:") }

            for (video in listOf(false, true)) {
                controller.state.value = controller.state.value.copy(isVideoModeActive = video)
                withTimeout(5_000) { vm.uiState.first { it.isVideoModeActive == video } }
            }
            val other = song.copy(id = "other")
            controller.state.value = controller.state.value.copy(currentSong = other)
            withTimeout(5_000) { vm.uiState.first { it.currentSong?.id == other.id } }
            controller.state.value = controller.state.value.copy(currentSong = song)
            withTimeout(5_000) { vm.uiState.first { it.currentSong?.id == song.id } }
            vm.loadLyrics(song.id, song.title)
            withTimeout(5_000) { vm.uiState.first { it.lyricsUserSelected && !it.isLyricsLoading } }
            delay(150)
            assertEquals(plain.providerName, vm.uiState.value.lyricsProvider)
            assertEquals(plain.lyrics, vm.uiState.value.rawLyrics)
            assertEquals(LyricsTimingKind.UNSYNCED, lyricsTimingKind(vm.uiState.value.lyrics))
            assertEquals(videoLookups, requests.count { it.startsWith("video:") })

            val timed =
                plain.copy(
                    providerName = "Lyprio/KKBOX",
                    lyrics = "[00:01.00]Chosen timed lyrics",
                    timingKind = LyricsTimingKind.LINE_SYNCED,
                )
            vm.selectLyricsProviderResult(song.id, timed)
            withTimeout(5_000) { vm.uiState.first { it.rawLyrics == timed.lyrics && it.mvLyricsRetimed } }
            assertEquals(
                6_000L,
                vm.uiState.value.lyrics
                    .single()
                    .time,
            )
            assertEquals(timed.providerName, vm.uiState.value.lyricsProvider)
            controller.state.value = controller.state.value.copy(isVideoModeActive = false)
            withTimeout(5_000) { vm.uiState.first { !it.mvLyricsRetimed } }
            assertEquals(
                1_000L,
                vm.uiState.value.lyrics
                    .single()
                    .time,
            )
            assertEquals(timed.lyrics, vm.uiState.value.rawLyrics)
            controller.state.value = controller.state.value.copy(isVideoModeActive = true)
            withTimeout(5_000) { vm.uiState.first { it.mvLyricsRetimed } }
            assertEquals(
                6_000L,
                vm.uiState.value.lyrics
                    .single()
                    .time,
            )
            assertEquals(timed.providerName, vm.uiState.value.lyricsProvider)
            val wordLyrics = MlxBuilder().meta("Chosen").line(1_000, 2_000, words = listOf(MlxWord("Words", 1_000, 2_000))).build()
            vm.selectLyricsProviderResult(song.id, timed.copy(lyrics = wordLyrics, timingKind = LyricsTimingKind.WORD_SYNCED))
            withTimeout(5_000) { vm.uiState.first { it.rawLyrics == wordLyrics && it.mvLyricsRetimed } }
            assertEquals(
                6.0,
                vm.uiState.value.lyrics
                    .single()
                    .words
                    ?.single()
                    ?.startTime,
            )
            assertEquals(timed.providerName, vm.uiState.value.lyricsProvider)
            assertEquals(wordLyrics, vm.uiState.value.rawLyrics)
        }

    @Test
    fun automaticVideoFallbackRestoresAudioProviderAndKeepsRawSource() =
        withLyricsPlayer { vm, controller, _, _ ->
            val song = requireNotNull(controller.state.value.currentSong)
            vm.loadLyrics(song.id, song.title)
            withTimeout(5_000) { vm.uiState.first { it.lyricsProvider == "LRCLIB" } }
            val raw = vm.uiState.value.rawLyrics
            controller.state.value = controller.state.value.copy(isVideoModeActive = true)
            withTimeout(5_000) { vm.uiState.first { it.lyricsProvider == "SimpMusic" && it.mvLyricsRetimed } }
            assertEquals(LyricsTimingKind.WORD_SYNCED, lyricsTimingKind(vm.uiState.value.lyrics))
            assertEquals(raw, vm.uiState.value.rawLyrics)
            assertFalse(vm.uiState.value.lyricsUserSelected)
            controller.state.value = controller.state.value.copy(isVideoModeActive = false)
            withTimeout(5_000) { vm.uiState.first { !it.mvLyricsRetimed && it.lyricsProvider == "LRCLIB" } }
            assertEquals(
                1_000L,
                vm.uiState.value.lyrics
                    .single()
                    .time,
            )
        }

    @Test
    fun lowerQualityAndLowerPriorityVideoSourcesKeepTheRetimedAudioSource() {
        for (videoLyrics in listOf("Automatic video lyrics", "[00:20]Automatic video lyrics")) {
            withLyricsPlayer(videoResponse = { LyricsWithProvider(videoLyrics, "SimpMusic") }) { vm, controller, _, _ ->
                val song = requireNotNull(controller.state.value.currentSong)
                vm.loadLyrics(song.id, song.title)
                withTimeout(5_000) { vm.uiState.first { it.lyricsProvider == "LRCLIB" } }
                val raw = vm.uiState.value.rawLyrics
                controller.state.value = controller.state.value.copy(isVideoModeActive = true)
                withTimeout(5_000) { vm.uiState.first { it.mvLyricsRetimed } }
                assertEquals("LRCLIB", vm.uiState.value.lyricsProvider)
                assertEquals(raw, vm.uiState.value.rawLyrics)
                assertEquals(
                    "Automatic audio lyrics",
                    vm.uiState.value.lyrics
                        .single()
                        .text,
                )
                assertEquals(
                    6_000L,
                    vm.uiState.value.lyrics
                        .single()
                        .time,
                )
                assertFalse(vm.uiState.value.lyricsUserSelected)
                controller.state.value = controller.state.value.copy(isVideoModeActive = false)
                withTimeout(5_000) { vm.uiState.first { !it.mvLyricsRetimed } }
                assertEquals("LRCLIB", vm.uiState.value.lyricsProvider)
                assertEquals(raw, vm.uiState.value.rawLyrics)
                assertEquals(
                    1_000L,
                    vm.uiState.value.lyrics
                        .single()
                        .time,
                )
            }
        }
    }

    @Test
    fun localEditsAndIgnoreRetimingKeepTheirSourceInVideoMode() =
        withLyricsPlayer { vm, controller, _, requests ->
            val song = requireNotNull(controller.state.value.currentSong)
            controller.state.value = controller.state.value.copy(isVideoModeActive = true)
            withTimeout(5_000) { vm.uiState.first { it.isVideoModeActive } }
            vm.saveCustomLyrics(song.id, "My plain edit")
            withTimeout(5_000) { vm.uiState.first { it.rawLyrics == "My plain edit" } }
            delay(150)
            assertEquals(LOCAL_LYRICS_PROVIDER, vm.uiState.value.lyricsProvider)
            assertEquals(LyricsTimingKind.UNSYNCED, lyricsTimingKind(vm.uiState.value.lyrics))
            val ignored = MlxBuilder().meta("Chosen", ignoreRetiming = true).line(1_000, "Keep this timing").build()
            vm.selectLyricsProviderResult(
                song.id,
                LyricsProviderResult(LyricsProvider.LYPRIO, "Chosen", ignored, LyricsTimingKind.LINE_SYNCED),
            )
            withTimeout(5_000) { vm.uiState.first { it.rawLyrics == ignored } }
            delay(150)
            assertEquals(
                1_000L,
                vm.uiState.value.lyrics
                    .single()
                    .time,
            )
            assertEquals("Chosen", vm.uiState.value.lyricsProvider)
            assertTrue(requests.isEmpty())
        }

    @Test
    fun videoCompletionCannotReplaceLyricsAfterSwitchingBackToAudio() {
        val requested = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        withLyricsPlayer(
            videoResponse = {
                requested.complete(Unit)
                withContext(NonCancellable) { release.await() }
                LyricsWithProvider("[00:20]Stale video lyrics", "SimpMusic")
            },
        ) { vm, controller, _, _ ->
            val song = requireNotNull(controller.state.value.currentSong)
            vm.loadLyrics(song.id, song.title)
            withTimeout(5_000) { vm.uiState.first { it.lyricsProvider == "LRCLIB" } }
            controller.state.value = controller.state.value.copy(isVideoModeActive = true)
            withTimeout(5_000) { requested.await() }
            controller.state.value = controller.state.value.copy(isVideoModeActive = false)
            withTimeout(5_000) { vm.uiState.first { !it.isVideoModeActive } }
            release.complete(Unit)
            delay(150)
            assertEquals("LRCLIB", vm.uiState.value.lyricsProvider)
            assertFalse(vm.uiState.value.mvLyricsRetimed)
        }
    }

    @Test
    fun explicitSelectionCancelsAnOlderVideoLookup() {
        val requested = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        withLyricsPlayer(
            videoResponse = {
                requested.complete(Unit)
                withContext(NonCancellable) { release.await() }
                LyricsWithProvider("[00:20]Stale video lyrics", "SimpMusic")
            },
        ) { vm, controller, _, _ ->
            val song = requireNotNull(controller.state.value.currentSong)
            vm.loadLyrics(song.id, song.title)
            withTimeout(5_000) { vm.uiState.first { it.lyricsProvider == "LRCLIB" } }
            controller.state.value = controller.state.value.copy(isVideoModeActive = true)
            withTimeout(5_000) { requested.await() }
            vm.selectLyricsProviderResult(
                song.id,
                LyricsProviderResult(LyricsProvider.LYPRIO, "Chosen", "My source", LyricsTimingKind.UNSYNCED),
            )
            release.complete(Unit)
            withTimeout(5_000) { vm.uiState.first { it.lyricsUserSelected && it.rawLyrics == "My source" } }
            delay(150)
            assertEquals("Chosen", vm.uiState.value.lyricsProvider)
            assertEquals(LyricsTimingKind.UNSYNCED, lyricsTimingKind(vm.uiState.value.lyrics))
        }
    }

    @Test
    fun selectedNativeVideoLyricsKeepTheirTimelineAcrossViewerChangesAndReload() =
        withLyricsPlayer { vm, controller, database, requests ->
            val audio = requireNotNull(controller.state.value.currentSong)
            val video = audio.copy(id = "video", musicVideoType = "MUSIC_VIDEO_TYPE_OMV")
            controller.state.value = controller.state.value.copy(currentSong = video, isVideoModeActive = true)
            withTimeout(5_000) {
                vm.uiState.first { it.currentSong?.id == video.id && it.counterpartTrackId == audio.id && it.mvPositionMap != null }
            }
            assertEquals(25_000L, requireNotNull(vm.uiState.value.mvPositionMap).mapPosition(20_000L))
            val wordLyrics =
                MlxBuilder()
                    .meta(
                        "YouTube",
                    ).line(20_000, 21_000, words = listOf(MlxWord("Video words", 20_000, 21_000)))
                    .build()
            for (result in listOf(
                LyricsProviderResult(
                    LyricsProvider.YOUTUBESUBTITLE,
                    "YouTube subtitles",
                    "[00:20]Video line",
                    LyricsTimingKind.LINE_SYNCED,
                ),
                LyricsProviderResult(LyricsProvider.YOUTUBESUBTITLE, "YouTube subtitles", wordLyrics, LyricsTimingKind.WORD_SYNCED),
            )) {
                vm.selectLyricsProviderResult(video.id, result)
                withTimeout(5_000) { vm.uiState.first { it.lyricsUserSelected && it.rawLyrics == result.lyrics } }
                delay(150)
                assertEquals(
                    20_000L,
                    vm.uiState.value.lyrics
                        .single()
                        .time,
                )
                assertEquals(result.providerName, vm.uiState.value.lyricsProvider)
                assertFalse(vm.uiState.value.mvLyricsRetimed)
            }
            for (viewer in listOf(false, true, false)) {
                controller.state.value = controller.state.value.copy(isVideoModeActive = viewer)
                withTimeout(5_000) { vm.uiState.first { it.isVideoModeActive == viewer } }
                delay(150)
                assertEquals(
                    20_000L,
                    vm.uiState.value.lyrics
                        .single()
                        .time,
                )
                assertEquals(
                    20.0,
                    vm.uiState.value.lyrics
                        .single()
                        .words
                        ?.single()
                        ?.startTime,
                )
                assertFalse(vm.uiState.value.mvLyricsRetimed)
            }
            controller.state.value = controller.state.value.copy(currentSong = audio)
            withTimeout(5_000) { vm.uiState.first { it.currentSong?.id == audio.id } }
            controller.state.value = controller.state.value.copy(currentSong = video)
            withTimeout(5_000) { vm.uiState.first { it.currentSong?.id == video.id && it.counterpartTrackId == audio.id } }
            vm.loadLyrics(video.id, video.title)
            withTimeout(5_000) { vm.uiState.first { it.lyricsUserSelected && !it.isLyricsLoading } }
            delay(150)
            assertEquals(
                20_000L,
                vm.uiState.value.lyrics
                    .single()
                    .time,
            )
            assertEquals(
                20.0,
                vm.uiState.value.lyrics
                    .single()
                    .words
                    ?.single()
                    ?.startTime,
            )
            assertEquals(wordLyrics, vm.uiState.value.rawLyrics)
            assertEquals(wordLyrics, database.dao().cachedLyrics(video.id)?.lyrics)
            assertEquals("YouTube subtitles", vm.uiState.value.lyricsProvider)
            assertTrue(requests.isEmpty())
        }

    @Test
    fun nativeVideoOffsetUsesItsOwnTimelineEvenWhenViewerIsClosed() =
        withLyricsPlayer { vm, controller, database, _ ->
            val audio = requireNotNull(controller.state.value.currentSong)
            database.dao().setLyricsOffset(audio.id, 450)
            database.dao().setLyricsOffset("video", 150)
            val video = audio.copy(id = "video", musicVideoType = "MUSIC_VIDEO_TYPE_OMV")
            controller.state.value = controller.state.value.copy(currentSong = video, isVideoModeActive = false)
            withTimeout(5_000) { vm.uiState.first { it.currentSong?.id == video.id && it.counterpartTrackId == audio.id } }
            vm.loadLyrics(video.id, video.title)
            withTimeout(5_000) { vm.uiState.first { it.rawLyrics != null && !it.isLyricsLoading } }
            assertEquals(150, vm.uiState.value.lyricsOffsetMs)
            vm.setLyricsOffset(video.id, 300)
            withTimeout(5_000) { database.dao().lyrics(video.id).first { it?.offsetMs == 300 } }
            assertEquals(450, database.dao().lyricsOffset(audio.id))
            controller.state.value = controller.state.value.copy(currentSong = audio)
            withTimeout(5_000) { vm.uiState.first { it.currentSong?.id == audio.id } }
            controller.state.value = controller.state.value.copy(currentSong = video)
            withTimeout(5_000) { vm.uiState.first { it.currentSong?.id == video.id && it.counterpartTrackId == audio.id } }
            vm.loadLyrics(video.id, video.title)
            withTimeout(5_000) { vm.uiState.first { it.rawLyrics != null && !it.isLyricsLoading } }
            assertEquals(300, vm.uiState.value.lyricsOffsetMs)
        }

    @Test
    fun automaticLyricsDisplayBeforeLaterQualityUpgrade() {
        val requested = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val words =
            MlxBuilder()
                .meta("Words")
                .line(1_000, 2_000, words = listOf(MlxWord("Better words", 1_000, 2_000)))
                .build()
        withLyricsPlayer(
            audioResponse = { provider ->
                if (provider == LyricsProvider.LRCLIB) {
                    LyricsWithProvider("[00:01]Early lyrics", "LRCLIB")
                } else {
                    requested.complete(Unit)
                    release.await()
                    LyricsWithProvider(words, "LYRICSPLUS")
                }
            },
        ) { vm, controller, database, _ ->
            val song = requireNotNull(controller.state.value.currentSong)
            vm.loadLyrics(song.id, song.title)
            withTimeout(5_000) { requested.await() }
            assertEquals(
                "Early lyrics",
                vm.uiState.value.lyrics
                    .single()
                    .text,
            )
            assertFalse(vm.uiState.value.isLyricsLoading)
            vm.setLyricsOffset(song.id, 450)
            release.complete(Unit)
            withTimeout(5_000) { vm.uiState.first { it.rawLyrics == words } }
            withTimeout(5_000) { database.dao().lyrics(song.id).first { it?.lyrics == words } }
            assertEquals(LyricsTimingKind.WORD_SYNCED, lyricsTimingKind(vm.uiState.value.lyrics))
            assertEquals(450, vm.uiState.value.lyricsOffsetMs)
        }
    }

    @Test
    fun manualSelectionCancelsAutomaticQualityUpgrade() {
        val requested = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        withLyricsPlayer(
            audioResponse = { provider ->
                if (provider == LyricsProvider.LRCLIB) {
                    LyricsWithProvider("[00:01]Early lyrics", "LRCLIB")
                } else {
                    requested.complete(Unit)
                    withContext(NonCancellable) { release.await() }
                    LyricsWithProvider(
                        MlxBuilder()
                            .meta("Late")
                            .line(1_000, 2_000, words = listOf(MlxWord("Late automatic lyrics", 1_000, 2_000)))
                            .build(),
                        "LYRICSPLUS",
                    )
                }
            },
        ) { vm, controller, database, _ ->
            val song = requireNotNull(controller.state.value.currentSong)
            vm.loadLyrics(song.id, song.title)
            withTimeout(5_000) { requested.await() }
            assertEquals(
                "Early lyrics",
                vm.uiState.value.lyrics
                    .single()
                    .text,
            )
            vm.selectLyricsProviderResult(
                song.id,
                LyricsProviderResult(LyricsProvider.LYPRIO, "Chosen", "My chosen lyrics", LyricsTimingKind.UNSYNCED),
            )
            release.complete(Unit)
            withTimeout(5_000) { vm.uiState.first { it.lyricsUserSelected && it.rawLyrics == "My chosen lyrics" } }
            assertEquals("My chosen lyrics", database.dao().cachedLyrics(song.id)?.lyrics)
            assertEquals("Chosen", vm.uiState.value.lyricsProvider)
        }
    }

    @Test
    fun changingTracksCancelsAutomaticQualityUpgrade() {
        val requested = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        withLyricsPlayer(
            audioResponse = { provider ->
                if (provider == LyricsProvider.LRCLIB) {
                    LyricsWithProvider("[00:01]Early lyrics", "LRCLIB")
                } else {
                    requested.complete(Unit)
                    withContext(NonCancellable) { release.await() }
                    LyricsWithProvider("[00:02]Stale lyrics", "LYRICSPLUS")
                }
            },
        ) { vm, controller, _, _ ->
            val song = requireNotNull(controller.state.value.currentSong)
            vm.loadLyrics(song.id, song.title)
            withTimeout(5_000) { requested.await() }
            controller.state.value = controller.state.value.copy(currentSong = song.copy(id = "other"))
            withTimeout(5_000) { vm.uiState.first { it.currentSong?.id == "other" } }
            release.complete(Unit)
            vm.selectLyricsProviderResult(
                "other",
                LyricsProviderResult(LyricsProvider.LYPRIO, "Chosen", "Other song lyrics", LyricsTimingKind.UNSYNCED),
            )
            withTimeout(5_000) { vm.uiState.first { it.rawLyrics == "Other song lyrics" } }
            assertEquals("Chosen", vm.uiState.value.lyricsProvider)
        }
    }

    private fun withLyricsPlayer(
        audioResponse: (suspend (LyricsProvider) -> LyricsWithProvider?)? = null,
        videoResponse: suspend () -> LyricsWithProvider = {
            // The video source must beat the cached audio's line timing to replace it.
            val lyrics =
                MlxBuilder()
                    .meta("SimpMusic")
                    .line(20_000, 21_000, words = listOf(MlxWord("Automatic video lyrics", 20_000, 21_000)))
                    .build()
            LyricsWithProvider(lyrics, "SimpMusic")
        },
        block: suspend (PlayerViewModel, TestController, MusicDatabase, ConcurrentLinkedQueue<String>) -> Unit,
    ) = runBlocking {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        Settings.shared.enableAnimatedCovers = false
        Settings.shared.lyricsRomanizationEnabled = false
        Settings.shared.lyricsAiTranslationEnabled = false
        if (audioResponse != null) {
            Settings.shared.lyricsProviderOrder = "LRCLIB,LYRICSPLUS"
            Settings.shared.lyricsEnabledProviders = "LRCLIB,LYRICSPLUS"
        }
        val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val client = HttpClient(MockEngine { error("Unexpected network request") })
        val imageLoader = ImageLoader.Builder(PlatformContext.INSTANCE).build()
        val path = Files.createTempFile("lyrics-player-selection", ".db")
        Files.delete(path)
        val database = getDesktopDatabaseBuilder(path.toFile()).build()
        val requests = ConcurrentLinkedQueue<String>()
        val fetcher =
            object : LyricsFetcher {
                override suspend fun getLyrics(
                    title: String,
                    artist: String,
                    duration: Long?,
                    album: String?,
                    videoId: String?,
                    provider: LyricsProvider,
                    isVideoContext: Boolean,
                ): LyricsWithProvider? {
                    requests.add("$videoId:$provider")
                    if (videoId == "song" && audioResponse != null) return audioResponse(provider)
                    return if (videoId == "video" && provider == LyricsProvider.SIMPMUSIC) videoResponse() else null
                }
            }
        try {
            val song = SongItem("song", "Song", null, emptyList(), AlbumTiny("album", "Album"), musicVideoType = "MUSIC_VIDEO_TYPE_ATV")
            if (audioResponse == null) database.dao().saveLyrics(LyricsEntity(song.id, "[00:01]Automatic audio lyrics", "LRCLIB"))
            val controller = TestController(song)
            val vm =
                withContext(dispatcher) {
                    PlayerViewModel(
                        PlaybackControllerPlayerSession(controller, scope),
                        imageLoader,
                        PlatformContext.INSTANCE,
                        TestPlatform,
                        LyricsRepository(fetcher, LyricsTranslationClient(client), database.dao()),
                        AnimatedArtworkService(client),
                        MusicVideoResolver(
                            counterpartLookup = {
                                MusicVideoCounterpart(
                                    it.id,
                                    if (it.isVideoSong) song.id else "video",
                                    if (it.isVideoSong) "MUSIC_VIDEO_TYPE_ATV" else "MUSIC_VIDEO_TYPE_OMV",
                                    CounterpartPositionMap(
                                        listOf(
                                            if (it.isVideoSong) {
                                                CounterpartSegment(
                                                    5_000,
                                                    0,
                                                    120_000,
                                                )
                                            } else {
                                                CounterpartSegment(0, 5_000, 120_000)
                                            },
                                        ),
                                    ),
                                )
                            },
                            songLookup = { song },
                        ),
                        scope,
                    )
                }
            withTimeout(5_000) { vm.uiState.first { it.currentSong?.id == song.id } }
            withContext(dispatcher) { block(vm, controller, database, requests) }
        } finally {
            scope.cancel()
            imageLoader.shutdown()
            client.close()
            database.close()
            Files.deleteIfExists(path)
            dispatcher.close()
            Settings.replaceSharedForTest(null)
        }
    }

    private class TestController(
        song: SongItem,
    ) : PlaybackController {
        override val state = MutableStateFlow(PlaybackUiState(currentSong = song, queue = listOf(song)))

        override fun play(
            song: SongItem,
            queue: List<SongItem>,
            songsOnly: Boolean,
        ) = Unit

        override fun togglePlayPause() = Unit

        override fun seekTo(positionMs: Long) = Unit

        override fun skipToNext() = Unit

        override fun skipToPrevious() = Unit

        override fun setPlaybackSpeed(speed: Float) = Unit

        override fun startRadio(song: SongItem) = Unit

        override fun playNext(songs: List<SongItem>) = Unit

        override fun addToQueue(songs: List<SongItem>) = Unit
    }

    private object TestPlatform : PlayerPlatformServices {
        override suspend fun extractArtworkColors(
            songId: String,
            thumbnailUrl: String,
        ): PlayerArtworkColors? = null

        override fun shareText(text: String) = Unit

        override suspend fun spotifyCanvas(
            title: String,
            artist: String,
            album: String?,
            durationMs: Long?,
            primaryArtist: String?,
        ): String? = null

        override fun musicVideoCanvasHints(song: SongItem): ContentHints = ContentHints()
    }
}
